# SynthScape — Design

SynthScape re-voices Old School RuneScape's existing music. The game's tracks are already MIDI-style
note data played through Jagex's own instrument patches. SynthScape plays the same notes through its
own synthesizer instead, so a player can choose a **vibe** (Synthwave, Chiptune, Ambient, Lo-fi, …):
a set of instrument patches plus an effects chain.

Target: **Plugin Hub release.** That rules out reflection, injected hooks, and bundled third-party
audio, and it keeps all disk access behind RuneLite's `Filepath` utility (see `AGENTS.md`).

## Goals

- The track you would normally hear plays, note for note, with a different sound.
- Switching vibes takes effect live, without restarting the track.
- Vibes are data, not code, so new ones are cheap to add and later user-editable.
- No noticeable cost to the game: rendering stays off the client thread and has a fixed CPU budget.

## Non-goals (for now)

- Replacing tracks with different recordings or remasters.
- Composing or editing note data.
- Sound effects and area sounds. This plugin covers music and jingles only.

## Where the sounds come from

Every note needs an instrument sound. There are two ways to get one:

| | Procedural synthesis | Sample-based soundfont (.sf2) |
|---|---|---|
| How | Oscillators, filters, envelopes and LFOs computed in code | Recorded instrument samples, pitched and looped |
| Plugin Hub fit | Excellent: nothing to license or bundle | Bundling third-party fonts is a licensing problem; users would have to supply their own |
| Fits "synth vibes" | Exactly | Better suited to realistic instruments |
| Size | A few KB of JSON per vibe | Often 10–100+ MB |
| Effort | We write the synth voices | The JDK's built-in Gervill synth can load SF2 for free |

**Recommendation:** start with procedural synthesis as the core engine. Later, add an optional
**user-supplied SF2 mode** that hands the decoded sequence to the JDK's `MidiSystem.getSynthesizer()`
(Gervill) with a soundbank the user picks via `Filepath.Chooser`. Both modes share everything up to
the synthesizer.

## Pipeline

```
 client thread                          │ SynthScape threads
                                        │
 varp/script ─► TrackWatcher ─(chg)─►   │ TrackLoaderService (executor)
 GameTick (jingles) ─┘                  │   bytes = client.getIndex(6 | 11).loadData(archive, 0)
                                        │   TrackDecoder: Jagex format ─► javax.sound.midi.Sequence
                                        │   cache by archive id
                                        │          │
                                        │          ▼
                                        │ Render thread (one, fixed priority)
                                        │   Scheduler: walk Sequence events by sample clock
                                        │   SynthEngine: voice pool, per-channel state, patches from Vibe
                                        │   EffectsChain: filter ─► chorus ─► delay ─► reverb ─► limiter
                                        │   Mixer: master gain, crossfade between outgoing/incoming track
                                        │   SourceDataLine (44.1 kHz, 16-bit stereo)
```

### 1. Track detection — `TrackWatcher` (done)

The `MUSIC_CURRENT_TRACK` varp holds a row of the music table, and `COL_MIDI` of that row is the archive
ID. It updates even while the game's music is muted, so it is our track source. We read it on
`VarbitChanged`, at login and at plugin start, and reset to silence on leaving the game. A
`ScriptPostFired` hook for script 9630 is also in the code, but it has never been seen to fire (see
Findings), so don't rely on it.

Jingles are picked out of `client.getActiveMidiRequests()` each `GameTick`, which only works while the
game's music isn't muted. Track and jingle IDs overlap, so the `jingle` flag always travels with the
ID. Changes, including to silence, go to the `AudioEngine`. A replay of the same track isn't restarted.
Unit tests: `TrackWatcherTest`, and `TrackDetectionTest` for the event wiring with a mocked client.

### 2. Loading and decoding — `TrackDecoder`

- Track data comes from cache index **6** (music tracks) and index **11** (jingles) via
  `client.getIndex(id).loadData(archiveId, 0)`. Read the bytes on the client thread (it's cheap), then
  hand them to an executor for decoding.
- Jagex stores tracks in a compact MIDI-derived format. RuneLite's own `cache` module has
  `TrackLoader` (BSD-2, ~500 lines), which converts it back to a standard MIDI file. The `cache`
  module isn't on the plugin classpath, so we **vendor a port** and keep its copyright notice.
- `MidiSystem.getSequence(bytes)` turns that into a `Sequence`. Keep a small LRU cache of decoded
  sequences.

### 3. Scheduling

Don't use `javax.sound.midi.Sequencer`: its timing runs on wall-clock threads, so it drifts and
jitters against our renderer. Instead, flatten the `Sequence` into a sorted event list with tempo
changes resolved to **sample positions**. The render thread then fires events exactly at the right
sample inside each buffer. This also makes seeking, looping and crossfading straightforward.

### 4. Synthesis — `SynthEngine`

- **Voice pool:** a fixed size (e.g. 48 voices) with voice stealing (oldest released voice first,
  then the quietest). This puts a hard ceiling on CPU cost.
- **Channel state:** 16 channels tracking program, bank, volume (CC7), expression (CC11), pan
  (CC10), sustain (CC64) and pitch bend.
- **Patch:** 1–2 oscillators (sine/saw/square/triangle/noise, detune, PWM), a state-variable filter
  with its own envelope, an amp ADSR, an LFO, and velocity sensitivity. All of it is plain data.
- **Program → patch mapping:** OSRS program and bank numbers refer to Jagex patches (index 15), not
  General MIDI. Each vibe maps **instrument families** (keys, strings, brass, winds, plucked, bass,
  percussion, pads/other) to patches. A shared table in `resources` maps every OSRS program to a
  family. Building that table is a one-time research task (see open questions).
- **Percussion:** synthesized kick, snare and hat models selected by note number on the drum channel.

### 5. Effects — `EffectsChain`

A per-vibe chain: filter/EQ → chorus → delay → reverb (Freeverb-style) → soft limiter. Some
parameters, like reverb mix, are exposed in config as user overrides on top of the vibe.

### 6. Output and transitions

- One `SourceDataLine` with a small buffer (~20–40 ms) for low latency without underruns.
- **Track change:** crossfade over about 1.5 s. **Jingle:** duck the track, play the jingle, then
  resume. Whether the track resumes or restarts after a jingle is an open question; we should match
  what the game does.
- **Native music must be silent** while SynthScape plays. See risk R1.

## Vibes

A vibe is a JSON resource loaded with the injected `Gson`:

```json
{
  "name": "Synthwave",
  "families": {
    "keys":    { "osc": [{"wave": "saw", "detune": 7}, {"wave": "square", "octave": -1}],
                 "filter": {"cutoff": 2400, "resonance": 0.3, "envAmount": 0.4},
                 "amp": {"a": 0.005, "d": 0.3, "s": 0.6, "r": 0.4} },
    "strings": { "...": "..." }
  },
  "effects": { "chorus": {"mix": 0.3}, "delay": {"time": 0.375, "feedback": 0.35, "mix": 0.2},
               "reverb": {"size": 0.8, "mix": 0.3} }
}
```

The built-in vibes are the `Vibe` enum, backed by `resources/com/synthscape/vibes/*.json`. User vibes
(milestone 5) are the same JSON files, saved through `Filepath`.

## Threading

| Thread | Does | Never does |
|---|---|---|
| Client thread | Polls requests, reads cache bytes, reads config | Decoding, rendering, blocking IO |
| Decode executor | Jagex → MIDI → event list | Touching `client` |
| Render thread | Synthesis, effects, writing to the line | Allocation in the hot loop, locks shared with the client thread |

Commands such as play, silence, vibe change and volume reach the render thread through a lock-free
queue. On `shutDown()`, the plugin signals the render thread, uses `shutdownNow()` on the executor,
and closes the line, without blocking or calling `awaitTermination`.

## Config (current scaffold)

- `vibe`: enum, defaults to Synthwave
- `volume`: 0–100
- `reverbMix`: 0–100

Later: crossfade time, polyphony limit, SF2 mode and file, and per-family overrides.

## Risks

- **R1: silencing native music.** *Decided:* the user mutes music in the game's settings and detection
  follows `MUSIC_CURRENT_TRACK`, so we never touch their volume. Muted jingles won't be detected. See
  Findings for why `getActiveMidiRequests()` and `setMusicVolume(0)` don't work for this.
- **R2: Plugin Hub review.** Re-synthesizing Jagex's note data client-side should be fine, since we
  ship no audio and use only public API. Still, raise it in the Hub PR description, and with RuneLite
  devs on Discord before investing heavily.
- **R3: CPU and audio glitches.** Mitigated by the fixed voice pool, a no-allocation render loop, and a
  measured CPU budget (target: under 3% of one core on a mid-range laptop).
- **R4: program mapping quality.** A bad family table makes everything sound wrong. Mitigated by a
  debug overlay or log line showing which programs a track uses.

## Findings (2026-11-29, updated 2026-11-30)

Client 1.13.8. The 2026-11-30 run was on Pop!_OS 24.04 with JDK 11. "Seen" was observed in game or
reported by the user; "cache" was read from a copy of the local game cache with RuneLite's `cache` module;
"inferred" is neither.

**Detection**
- *Seen:* muting with the in-game control empties `getActiveMidiRequests()` until music is unmuted.
- *Seen, one run:* `setMusicVolume(0)` empties it too, on the same tick. `getMusicVolume()` kept reading
  44. Restoring the volume was never shown to work.
- *Seen:* `MUSIC_CURRENT_TRACK` kept updating while muted, for tracks picked by hand and for area
  changes (the user reports one with the music tab closed). After unmuting, the returning request matched.
- *Seen:* `COL_MIDI` equalled the request archive ID for Sea Shanty (row 3027, 92), Scape Ape (2916, 458)
  and Scape Cave (3012, 144). During a track change both requests are briefly listed, outgoing first.
- *Seen:* `VolumeChanged` also fires when the volume hasn't changed. `MUSIC_CURRENT_ID`,
  `MUSIC_LAST_TRACK` and `MUSIC_OVERRIDE_TRACK` never changed in the one run that logged them.
- *Seen:* with the new detection, logout went silent and the track returned after relogging. In that run
  the varp passed through another track (row 2852) for about two seconds before Sea Shanty.
- *Seen:* across 10 varp changes the `ScriptPostFired` hook for 9630 never logged. Why isn't known: the
  event may not fire for it, or the change may not have come from that script.
- *Seen, 2026-11-30:* Adventure (row 2513, 177) was left to play through and replay. 158 s after it
  started the varp went to -1, then back to the same row about a second later. We report silence, then
  the track again.
- *Inferred:* the varp going to -1 is the natural end of a track. That would also explain an earlier -1
  with no game state change, where a track was picked up a second later (12:14:01). The audio engine
  should let the last notes ring out at -1 rather than cut off.
- *Seen, 2026-11-30:* Al Kharid (row 2514, 50) was detected after the user muted the game's music.
- *Seen, 2026-11-30:* toggling the plugin off and on picked the current track up again at once. A world
  hop and a relog each went silent, then picked up a track (row 3027 both times, though Al Kharid was
  current before the hop). Why the row changed isn't known.
- *Seen, 2026-11-30:* changing the vibe reached `AudioEngine` once. `Play script ran` was never logged.

**Game data and scripts**
- *Cache:* all 893 music rows have one `COL_MIDI` value, all distinct, all in index 6 (899 archives; 6 are
  not in the table).
- *Cache:* all 899 tracks and 316 jingles convert with RuneLite's `TrackLoader` and load as MIDI.
- *Cache:* script 9630 is the only decoded script that calls `sound_song` or sets the varp (one script of
  10,284 failed to decode). It plays the song, then sets the varp, and can exit early without doing either.
- *Cache:* 10 rows have `COL_SECONDARY_TRACK`; 9630 starts both songs with opcode 3221. We play the first.
- *Cache:* `COL_DURATION` is in 0.6 s ticks and is over 1.5 s off the MIDI length in 305 of 893 rows, so
  use the MIDI length.
- *Cache:* tracks run 4-673 s, use all 16 channels (channel 9 has the most notes) and banks 0-3, and have
  no loop markers; the only meta events are tempo and end of track.
- *Inferred:* jingles are started by the server, since no decoded script plays one, so they won't reach
  the varp.

**Decoding and preview (2026-11-30)**
- *Cache:* `TrackDecoder` gives the same bytes as RuneLite's `TrackLoader` for all 899 tracks and 316
  jingles in a copy of the local cache, and all of them load as MIDI.
- *Seen:* loading, decoding and preview playback ran in game without errors through volume changes, 14
  songs picked in 10 seconds, plugin toggle, hop, relog and closing the client. The user said it "seems
  good so far"; clicks, stuck notes, overlap and endings haven't been reported on.
- *Seen:* Adventure replayed again, with -1 157 s after the start. Its notes last 153.6 s, which supports
  -1 being the natural end. Still only one song.
- *Seen:* after a hop or relog the track is often a different one from before. Why isn't known.
- *Seen:* the script 9630 hook still never logged, across about 20 track changes.
- *Seen:* the JDK synth writes `~/.gervill/soundbank-emg.sf2`. Check this against the Hub's file rules
  before shipping anything that uses it.

**Not known:** jingles in game, restart behavior when the same track is picked again by hand, and how the
client mixes music (its request queue isn't in the RuneLite source).

**Build state:** track detection is committed. Two bugs found by the unit tests (quick off/on toggle;
updates while logged out) are fixed. The 2026-11-30 run used that code and exercised an ordinary toggle
and relog, but not those exact races. Tracks are decoded, and heard only in developer mode through
`PreviewPlayer` (the JDK's synth). `mockito-core` is a test-only dependency.

## Milestones

1. **Spike: detection and mute (R1).** Track detection done, see Findings; jingles untested.
2. **Decode.** Vendor `TrackLoader` and decode the current track into a `Sequence`. Dev-only check:
   play it through JDK Gervill to confirm the notes and timing are right. Built and run in game; see
   Findings for what hasn't been confirmed by ear.
3. **Engine MVP.** Scheduler, voice pool, one saw/filter/ADSR patch for everything, and output to
   the line.
4. **Vibes.** Family mapping table, JSON vibes, effects chain, live switching, crossfades and jingles.
5. **Polish.** Side panel with a vibe picker and editor, user vibes, optional SF2 mode, and Hub
   submission.

## Open questions

- Does the game resume or restart a track after a jingle? Match whichever it does.
- Program → family table: derive it from the music patches in index 15 (possibly using patch names
  from community cache tools), or build it by ear?
- Should we follow area loops and the user's in-game music playlist and shuffle exactly? Since we
  react to whatever the client requests, this should come for free. Verify it.
