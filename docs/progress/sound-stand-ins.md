## Sound list (exploration stretch, 2026-12-20, `sound-stand-ins`)
- `/vrclient sounds` (`client/debug/SoundsCheck`, `SoundStandIns`): each of our 19 sound events with where it stands, "own" audio (a sound in our namespace), a vanilla "stand-in" or "SILENT", what it plays and its subtitle key, after a line counting each; read from the `sounds.json` every loaded pack gives, merged as the game merges them, so a resource pack with real audio shows as "own" at once. `/vrclient sounds play <event>` plays one as the interface does. Read only; listed in `docs/debug-commands.md`.
- Today every event is a stand-in (`registry/ModSounds`, the datagen `sounds.json`): the list is what a sound pass, or the owner's audio, starts from.
- `SoundStandIns.State` (OWN, STAND_IN, SILENT) is under "Fixed sets" in `docs/design/extension-points.md`: a debug readout's cases.
- Tests: `SoundStandInsTest` (stand-in, own and silent rows; a bare name is vanilla's; a pack above adds sounds unless it replaces, and a subtitle below is kept; the lines' count and order; the shipped `sounds.json` has no silent event).
- Faults (tools/fault.py, run by the ship): a namespaced vanilla sound counted as ours, `"replace": true` ignored, an empty entry counted as a stand-in.
- Not seen in a client: a chat readout of a debug command, its lines fixed by `SoundStandInsTest.linesCountEachStateAndPutSilentFirst`.
- Closes: n1219c-idea-sound-list
- Known issues: none.
- CC: none (a client debug command).

## Decisions pending (for the owner)
- (n1219d-da-sound-list) `/vrclient sounds` lists our sound events as own audio, a vanilla stand-in or silent, from every loaded pack's `sounds.json`, and `play <event>` plays one; read only, client only.
