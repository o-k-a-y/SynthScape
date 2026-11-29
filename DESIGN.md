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
 GameTick ─► TrackWatcher ─(changed)─►  │ TrackLoaderService (executor)
   client.getActiveMidiRequests()       │   bytes = client.getIndex(6 | 11).loadData(archive, 0)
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

Poll `client.getActiveMidiRequests()` on `GameTick`. A `MidiRequest` gives an `archiveId` and
`isJingle()`. When a jingle plays, report the jingle; when it ends, report the track again. Changes,
including a change to silence, go to the `AudioEngine`. Unit tests are in `TrackWatcherTest`.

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

- **R1: silencing native music.** Options: (a) `client.setMusicVolume(0)` while active and restore
  it on shutdown. That may write the user's in-game setting, and the restore could be lost if the
  client crashes. (b) Ask the user to mute music in game. Before committing to either, we must
  confirm that **`getActiveMidiRequests()` still reports tracks when music volume is 0**. If the client
  skips music entirely when muted, detection would need another source, such as the music tab's
  "now playing" widget or a varp. **This is the first spike.**
- **R2: Plugin Hub review.** Re-synthesizing Jagex's note data client-side should be fine, since we
  ship no audio and use only public API. Still, raise it in the Hub PR description, and with RuneLite
  devs on Discord before investing heavily.
- **R3: CPU and audio glitches.** Mitigated by the fixed voice pool, a no-allocation render loop, and a
  measured CPU budget (target: under 3% of one core on a mid-range laptop).
- **R4: program mapping quality.** A bad family table makes everything sound wrong. Mitigated by a
  debug overlay or log line showing which programs a track uses.

## Milestones

1. **Spike: detection and mute (R1).** Log track changes in game (already scaffolded). Test with
   music at 0 and at normal volume.
2. **Decode.** Vendor `TrackLoader` and decode the current track into a `Sequence`. Dev-only check:
   play it through JDK Gervill to confirm the notes and timing are right.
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
