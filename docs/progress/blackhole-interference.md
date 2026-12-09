## World: instrument interference near a black hole, static and crackle (2026-12-08, blackhole-interference)

- The ambience plan's `blackhole-interference` (IDEA-007, the owner's answer n1207a-black-hole-sound: "Instrument interference: HUD static and crackle"). `client/hud/BlackHoleInterference`: a strength from 0 to 1 that follows the hole's pull, (edge/d)² measured from its value at the reach (0) to the edge (1), config-free; 0 with no hole near, out of deep space, or past the reach.
- The static: the existing static across the view (`client/hud/StaticLayer`, a weak link's and an ion storm's) now also takes the interference, up to 0.5 of its most at the hole's edge (a storm's is 0.4), the strongest of the three shown. So it looks as the other static does and is still with `reduceFlashing`.
- The crackle: a new sound event `ambience_black_hole_crackle` (subtitle "Instruments crackle"; stand-in: vanilla fire crackle at pitch 1.8), a loop in `AmbienceSounds` as loud as the strength, under `sound.ambienceVolume`. `AmbienceLoop` now also takes a level from 0 to 1, not only on or off.
- Stacked on ambience-sounds (the ambience volume and loops).
- Tests: `BlackHoleInterferenceTest` (unit): nothing at or just past the reach or with no hole near, full at and inside the edge, 0.2 at twice the edge of a hole reaching four, stronger at every block closer in. No GameTest: client only (the static and a sound), with no server or data part.
- Seen to fail (`tools/fault.py`, 3 of 3 caught on the final code): the reach gate moved 50 blocks out ("just beyond it" expected 0), the pull taken as 1/d not 1/d² (0.47 for 0.2), the edge gate moved to half the edge (2.9 for 1.0). Two earlier faults on a clamp were equivalent (the gates already did its work), so the clamp went. A first draft drew its own static layer; it went for the existing one.
- Docs: `docs/design/ui.md` ("Ambience", the comfort options), `docs/design/plans.md` (the ruined ring and interference line).
- Client look (2026-12-09, `solo-1208b/blackhole-interference/look.sh`, `/vrphoto blackhole OUT 20` for OUT 120, 70, 40 and 25, and none): with no hole the view is clean; the black hole row reads "BLACK HOLE: EDGE 25 b, NO RETURN IN 2 b" and so on at each distance; at 25 blocks past a 20-block edge a few faint white dashes of static cross the view, as the pull's curve has it (about a seventh of full strength there), and further out next to none. Not seen: the static right at the edge (the strongest), and the crackle, which a headless client cannot be heard through.
- Known issues: none.

## Decisions pending (for the owner)

- (n1208k-interference-curve) Numbers: the interference follows the pull, so it is faint through most of the reach (0.2 at twice the edge of a hole whose reach is four edges) and climbs near the edge. Default: this; the other choice is a straight line from the reach to the edge, felt sooner.
- (n1208k-interference-static) Numbers: the static at the hole's edge is 0.5 of the static's most (a storm's is 0.4, a lost link's 1). Default: 0.5.
- (n1208k-interference-standin) Sound: the stand-in crackle is vanilla fire crackle at pitch 1.8, as loud as the strength, at most 0.6 of the ambience volume. Default: this until the audio pass.
- Decided alone, yours to undo (n1208k-da-interference-look): the interference shows as the existing link and storm static rather than a look of its own (one static look; `reduceFlashing` covers it).
- Decided alone, yours to undo (n1208k-da-interference-subtitle): the subtitle "Instruments crackle" (wording).
