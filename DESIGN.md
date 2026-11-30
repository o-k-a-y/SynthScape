# SynthScape — Design

SynthScape is an instrument you play RuneScape's music through. It plays the notes of the game's current
song on its own synth, and the player reshapes both the **notes** and the **sound** live, from a side panel.

Target: **Plugin Hub release** (see `AGENTS.md`): no reflection, no injected hooks, no bundled third-party
audio, and no file access of our own. This replaces the first design; the code that came out of it is on
the `prototype` branch.

## What the player gets

- Turning SynthScape on quiets the game's music and plays our version. Turning it off restores the game's.
- **Notes** (first release): octave/transpose, scale, tempo, arpeggiate, part mutes.
- **Sound**: wave, brightness, release, echo, reverb, and volume.
- **Styles**: Synthwave, Chiptune, Ambient, Lo-fi. Each sets Notes and Sound as a starting point.
- Edits **apply to everything** that plays. Keeping an edit for one song may come later.
- The login screen's music is included (see below).
- Presets can be saved, reset, and copied as text.

Later: a **note editor**, a window with a scrolling piano roll of the current song for moving, adding and
deleting notes. Its edits belong to one song, unlike the controls.

Not planned: sound effects and area sounds, soundfonts, user MIDI files. Jingles wait until the rest is good.

## How it works

```
 client thread                │ SynthScape threads
 track detection ─► bytes ─►  │ decoder ─► original notes ─► NOTE EDITS ─► synth ─► effects ─► speakers
 (song, login, silence)       │            (never modified)      ▲           ▲         ▲
                              │                              note controls   sound controls
```

### Detection

In game, `MUSIC_CURRENT_TRACK` gives the song even while the game's music is muted. The varp going to -1 is
treated as the end of a song: let notes ring out rather than cutting off. Script 9630 is not used.

**Login screen.** There is no varp to follow there, and no game ticks, so detection as built goes silent on
purpose. The archive named `scape main` is 0. Planned: on `LOGIN_SCREEN`, play archive 0; on the way into
the game, hand over to the varp, without a gap or a burst of the wrong song. Not known yet, and to be checked
in game first:

- Whether archive 0 is what the login screen plays now, including during holidays, which may use other songs.
- Whether `getActiveMidiRequests()` reports login music (read on `ClientTick`). If it does, follow it rather
  than assuming 0, as long as muting doesn't empty it.
- Whether muting works before login, and whether the player's own login music setting can be respected. If
  they've turned login music off, we should stay silent too.
- What logging out, disconnecting (`CONNECTION_LOST`) and the authenticator screen should do. Hopping stays
  silent until the varp returns.

### Decoding (done)

`TrackDecoder` turns an archive from index 6 into standard MIDI, then into a flat list of notes and
controller changes with times. Decoding runs off the client thread.

### Note edits

A pure stage between the original notes and the synth. It's ours alone, as the game's playback can't be
changed, and everything else depends on these rules:

- The original is never modified, so reset always works.
- Edits are applied just before a note plays, so a change is heard within the scheduling lookahead (a few
  hundredths of a second).
- Every sounding note remembers what it became. Its note-off ends *that* note, however the controls have moved
  since. Changing a control must never leave a note stuck.
- Pitch edits skip channel 9, where the note number picks the drum.
- Tempo scales the clock; it doesn't rewrite times. Part mutes work per channel, with no guessing which part
  is the melody.
- Saved edits hold only the player's changes, never the game's notes. Note editor edits also carry a
  fingerprint of the song, so they're dropped rather than misapplied if it's updated.

### Synth and effects

Our own, because the sound controls have to act on notes that are already playing. A fixed pool of voices
(oscillators, filter, envelopes), then echo, reverb and a limiter, rendered on one thread to a
`SourceDataLine`. No allocation or locks in the render loop. Programs are grouped into instrument families;
treating them as General MIDI is the starting guess. Real songs use all 16 channels, 125 programs, banks 0-3,
and drum keys that mostly match General MIDI.

### The game's music

The plugin mutes it on and restores it off. Rules: save the player's volume *before* muting; restore it on
disable, on close, and on the next start if the client crashed; never save 0 from our own mute over the real
value; if the player moves the game's slider themselves, theirs wins. The fallback, if this can't be made
reliable, is a hint asking the player to mute it.

### Settings

RuneLite's config, presets as JSON strings through the injected `Gson`. No files. The config group stays
`synthscape`; the existing `vibe`, `volume` and `reverbMix` keys need a migration if they change.

## Plan

Each step ends with the user deciding whether to go on.

1. **Sound lab.** A desktop window in the test folder that plays real songs from a copy of the cache, with the
   note and sound controls, no game and no login. It never ships. Synthwave first. *Is this exciting?*
2. **In-game checks**, as throwaway code: mute and restore, then the login screen questions above. *Does it
   feel right?*
3. **Ask RuneLite's developers** on Discord whether this would be accepted, before building the rest.
4. **Other styles and the final controls**, tuned in the lab.
5. **The plugin**: synth, side panel, muting, login music, presets.
6. **Hub release.**
7. **Note editor.**

## Risks

- **Muting.** `setMusicVolume(0)` was tried once and restoring was never shown to work. It also emptied
  `getActiveMidiRequests()`, and whether the varp keeps updating under *our* mute hasn't been tested.
- **Sound.** If the lab isn't exciting, the project should be rethought before any plugin work.
- **CPU.** Target under 3% of one core; measured in the lab.
- **Review.** We read the game's music data and change a volume setting. Ask early.
- **Arpeggiate and scale** can sound bad on songs they don't suit. Judge across many songs, not one.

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
- *Cache:* index 6 archives are named by hash. `scape main` is 0; the same lookup gives Sea Shanty 92 and
  Scape Cave 144, as seen in game, and `scape original` 400, `scape santa` 547 and `scape scared` 321.
- *Cache:* the game's songs use 125 programs, banks 0-3 (all by bank LSB), and all MIDI keys.
- *API:* nothing found that reports or controls login music. Nothing accepts MIDI or replaces a music
  archive: RuneLite's overlay list is read once from its own jar, and only script archives were seen in it.

**Not known:** login music and jingles in game, restart behavior when the same track is picked again by
hand, and how the client mixes music (its request queue isn't in the RuneLite source).

**Build state:** `main` has track detection, the decoder, and a developer-mode preview through the JDK's
synth, which this design replaces. `prototype` adds a generated Chiptune soundfont, never heard in game.
