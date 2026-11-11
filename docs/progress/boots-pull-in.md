## Mag Boots: the pull-in (2026-11-10)
The owner's answer on "Stretch Calls 11-10c" (boots-draw): a gentle pull from about 1.25 blocks for the Drone, scaled up for the Mech and bigger.

- **Reach:** `Holds.bootsDraw`: config `gravity.bootsDrawReach` (1.25, 0 to 16; 0 turns the pull-in off) times the body's scale over the Drone's (0.4), never under the old 0.35 and at most 16. A Mech (scale 1.2) reaches 3.75 blocks. The pure rule is `HoldRule.bootsDraw`.
- **The pull:** a free body with a magnetic block within that reach under its feet is taken into the frame at once and drawn down at 0.3 of the normal pull (`Holds.BOOTS_DRAW_SHARE`); once it stands the pull is whole. An airborne booted hold lasts while the block is within the draw reach. `magneticUnder` now looks at every block of the way down (`HoldRule.depths`), not only the two ends.
- **The client:** the body's own client moves it, so a change of a booted hold's pull is sent in the marks-only word (`HeldStatePayload.onlyMark`), which now sets the pull too.
- Files: `Config.java`, `space/hold/Holds.java`, `space/hold/HoldRule.java`, `network/HeldStatePayload.java` (comment), `MagBootsGameTests.bootsDrawABodyInFromAsFarAsItsSizeReaches`, `HoldRuleTest`, `docs/design/ships-and-stations.md`, the generated config names.

## Decisions pending (for the owner)
- **Boots pull-in, two numbers of mine.** The gentle pull is 0.3 of normal gravity, and the reach grows straight with the body's scale (Drone 1.25 blocks, Mech 3.75, capped at 16). Default: as built; `gravity.bootsDrawReach` sets the Drone's reach.
