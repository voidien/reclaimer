## 2026-12-22: A small ready ship for the Starship milestone, as a draft (`first-ship-draft`)
- **It waits for the owner's look: the pictures come first, and this branch does not merge before a yes.** Nothing gives the ship to a player yet.
- The ship is a schematic, `data/void_reclaimer/structure/first_ship.nbt`: 104 blocks, 11 wide, 4 high, 10 long. An open cockpit behind a glass front three wide, a dark dart hull, two engine nacelles, twin tails with brass, Solar Panels set in the wings.
- It has two Ion Thrusters behind, RCS Thrusters for the other five ways, a Reaction Wheel Gyroscope, a Hull Battery and eight Solar Panels (80 FE a tick).
- Every block has a recipe open by Starship. All of it costs about 1,368 dust (415 Carbon, 166 Ice, 418 Metallic, 369 Silicate, from `tools/pace.py`, whole batches) besides ores: crimsite and andesite for the RCS Thrusters and the gyroscope, a little gold, copper and zinc, coal for the black dye, redstone and quartz.
- In the test it gains 1.03 blocks a second each second, flies straight, turns and pushes all six ways, and stops with the keys let go.
- Its Station Anchor joins all of it. The Anchor touches plain plating only, so it stays without charge and never holds the ship still.
- Three hulls were drawn before one was chosen: a dart, a twin boom and a beetle. Pictures: `~/Projects/reclaimer-audit/solo-1221q/first-ship/`.
- Tests: `FirstShipGameTests.everyBlockOfTheFirstShipCanBeMadeByStarship` and `theFirstShipFliesOnItsOwnSunlight` (aero). Seen to fail: 6 faults with `tools/fault.py`, all caught (a block Starship does not open, one with no item, a roof over the pilot, no downward jet, no gyroscope, one engine less). **Not run yet:** both tests passed on the ship as it is, but the check that nothing beside the Anchor carries power was added after that run. It has compiled only, so run `tools/gametest.sh aero FirstShipGameTests` and its fault (`faults-ship4.txt` in the pictures' folder) before a merge.
- Client look: placed in the arena, joined with its Anchor, sat in and flown with W. The first version had dark steel right before the pilot's eyes, so the windscreen became three viewports with nothing before them; from the seat the stars show ahead now. Pictures from the game: `game-four-sides.png` and `game-more.png` in the folder above.
- Known issues: none.
- Left: how the milestone gives it (a Create schematic in the pack is the plan), after the owner's look.

## Decisions pending (for the owner)
- (n1222y-q-first-ship-look) The first ship's shape and size, from the pictures. Default taken: the dart, on a branch that waits. Recommended: keep the dart.
- (n1222y-q-first-ship-gift) How a player gets it. Nothing is built. Recommended: Starship gives a deployed-ready Create schematic of it, so the player still makes every block; the Nanite Swarm or the Blueprint Printer prints it.
- (n1222y-q-first-ship-anchor) Its Station Anchor gets no charge, so the ship flies at once and drifts when left with speed. Recommended: keep it so.
