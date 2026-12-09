## Ambience: instrument interference near a black hole, static and crackle (2026-12-08, blackhole-interference)

- The ambience plan's `blackhole-interference` (IDEA-007, the owner's answer n1207a-black-hole-sound: "Instrument interference: HUD static and crackle"). `client/hud/BlackHoleInterference`: a strength from 0 to 1 that follows the hole's pull, (edge/d)² measured from its value at the reach (0) to the edge (1), config-free; 0 with no hole near, out of deep space, or past the reach.
- The static: a new GUI layer `void_reclaimer:black_hole_static`, over every instrument of the HUD and under the chat and the hint card: grey specks, a new scatter each game tick, one per 60 GUI pixels at full strength and at most 400, brighter as it grows, with a torn line across the screen past half strength (two past 0.85). Hidden like any layer with `hud.hiddenLayers`.
- The crackle: a new sound event `ambience_black_hole_crackle` (subtitle "Instruments crackle"; stand-in: vanilla fire crackle at pitch 1.8), a loop in `AmbienceSounds` as loud as the strength, under `sound.ambienceVolume`. `AmbienceLoop` now also takes a level from 0 to 1, not only on or off.
- Stacked on ambience-sounds (the ambience volume and loops).
- Tests: `BlackHoleInterferenceTest` (unit): nothing at or past the reach or with no hole near, full at and inside the edge, 0.2 at twice the edge of a hole reaching four, stronger at every block closer in, and the specks grow with it and stop at 400. No GameTest: client only (a HUD layer and a sound), with no server or data part.
- Seen to fail (`tools/fault.py`, 4 of 4 caught on the final code): the reach gate moved 50 blocks out ("just beyond it" expected 0), the pull taken as 1/d not 1/d² (0.47 for 0.2), the edge gate moved to half the edge (2.9 for 1.0), the speck cap made a floor (34,560 for 400). Two earlier faults on a clamp were equivalent (the gates already did its work), so the clamp went.
- Docs: `docs/design/ui.md` ("Ambience"), `docs/design/plans.md` (the ruined ring and interference line).
- Not seen in a client yet: the static and the crackle at a few distances (`/vrphoto blackhole OUT EDGE`), for the stretch's batch client check after the merge.
- Known issues: none.

## Decisions pending (for the owner)

- (n1208k-interference-curve) Numbers: the interference follows the pull, so it is faint through most of the reach (0.2 at twice the edge of a hole whose reach is four edges) and climbs near the edge. Default: this; the other choice is a straight line from the reach to the edge, felt sooner.
- (n1208k-interference-standin) Sound: the stand-in crackle is vanilla fire crackle at pitch 1.8, as loud as the strength, at most 0.6 of the ambience volume. Default: this until the audio pass.
- Decided alone, yours to undo (n1208k-da-interference-look): the static's look: grey specks re-scattered each game tick (not each frame, so it flickers at 20 a second, not the frame rate), at most 400, with one or two torn lines past half strength, drawn under the chat and the hint card (screen layout).
- Decided alone, yours to undo (n1208k-da-interference-subtitle): the subtitle "Instruments crackle" (wording).
