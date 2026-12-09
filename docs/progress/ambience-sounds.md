## World: a vessel hums, a wreck crackles and rock shudders through contact (2026-12-08, ambience-sounds)

- The ambience plan's `ambience-sounds` (IDEA-007, the owner's answers n1207a-audio-source, -ai-sounds, n1207d-sound-contact and -sound-contexts: sound comes through contact, open space stays near silent). Three layered loops on the client (`client/sound/AmbienceSounds`, `AmbienceLoop`), each fading in and out over a second on the vanilla Ambient slider: a ship's hum while aboard (`Aboard.shipOf`, since a Sable ship's blocks sit in its plot), a wreck's failing electrics while the body's box (grown by 0.1) touches a block of the new tag `#void_reclaimer:wreck_electrics`, and the rock shuddering while the player mines a block of `#void_reclaimer:asteroid_blocks`. The pure choice of loops is `AmbienceContact` (config-free).
- Three new sound events, `ambience_ship_hum`, `ambience_wreck_electrics` and `ambience_cutting`, each subtitled, with quiet vanilla stand-ins (a beacon's hum at pitch 0.5, a respawn anchor's crackle at 1.4, a grindstone at 0.6) until real audio exists.
- A volume of its own: `sound.ambienceVolume` in the client config (0 to 2, 1 by default; 0 turns the loops off).
- The plan's fourth loop, a launch's rumble through the pad, is not built: the client has no launch state to hear it by. It waits for a launch-state sync.
- The new client tick is timed by `FrameCost` (`sound/AmbienceSounds tick`).
- Tests: `AmbienceContactTest` (unit): open space is silent, each contact plays its own loop alone, what the body touches says what it hears, and the loops layer. `AmbienceGameTests.aPackCanAddABlockThatCrackles` (the relic hull is in the tag, the test pack's sponge too, plain stone not).
- Seen to fail: 6/6. Unit 4/4 (the wreck predicate ignored, the rock predicate dropped, aboard dropped, the wreck electrics read as aboard); GameTest 2/2 on the tags (relic hull out of our `wreck_electrics`, caught as "A relic hull should crackle"; the test pack's sponge out of its tag, caught as "The test pack's sponge should crackle").
- Docs: `docs/design/ui.md` ("Ambience"), `docs/design/extension-points.md` (the tag's row).
- Not seen in a client: the three loops and their subtitles, for the stretch's batch client check after the merge (board a ship, hold to a wreck's hull, drill a rock).
- Known issues: none.

## Decisions pending (for the owner)

- (n1208k-ambience-tag) Tag: a new `#void_reclaimer:wreck_electrics` (the relic hull, seat, casing, array, locker and core) says which blocks crackle, rather than `#void_reclaimer:salvageable`, which also holds machines. Default: the new tag.
- (n1208k-ambience-config) Config id and numbers: `sound.ambienceVolume`, 0 to 2, 1 by default, as the thruster volume is. Default: this id and range.
- (n1208k-ambience-standins) Sounds: the vanilla stand-ins (beacon hum at pitch 0.5 aboard, respawn anchor crackle at 1.4 on a wreck, grindstone at 0.6 cutting rock) until real audio. Default: these until the audio pass.
- (n1208k-ambience-launch-later) Gameplay rule: the launch rumble is left out of this PR until the client knows when a launch is under way. Default: a later PR with a launch-state sync.
- Decided alone, yours to undo (n1208k-ambience-subtitles): the subtitles "Vessel hums", "Wreck's electrics crackle" and "Rock shudders" (wording; short, in the vanilla subtitle style).
