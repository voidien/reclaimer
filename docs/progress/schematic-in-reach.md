## 2026-11-16: the Swarm prints the deployed schematic in reach, not the first carried
Blueprints polish (build order step 6). Fixes swarm-schematic-click's known issue "The first deployed schematic carried is the one printed": with two deployed schematics carried, the one earlier in the offhand-then-pack order hid the other, even out of reach or with its file gone, so a click beside the second printed nothing.

- **`SchematicPrint.deployed(player)`** now returns every deployed schematic carried, the offhand's first, then the pack's in slot order. It has no callers outside `SchematicPrint` (the Blueprint Printer and `SchematicClicks` use only `isDeployed`).
- **`SchematicPrint.inReach(player)`** (the client's click routing): true when any of them has a box (`box`, from the stack's components) outside the ships' plots and within `nanite.printReach` of the eyes.
- **`SchematicPrint.use(player)`:** walks them in that order and prints the first that is in reach, readable, in open space and not finished. One whose box (from its components) is out of reach is skipped before its file is read; one whose file is gone, deployed in a plot or finished gives way to the next. With none, `NO_GHOST`, as before; the rest of a use is unchanged.
- **Test:** `SchematicPrintGameTests.theSchematicInReachIsPrintedNotTheFirstCarried` (main suite, X 546,000), on the box test's L (7 iron blocks, 4 x 3 x 2), now saved by a shared `saveL`: a schematic deployed out of reach in pack slot 9 and one beside the body in slot 10; `inReach` is true and a use prints in the near one's box. Then one whose file is gone, deployed beside the body, goes in the offhand, and a use still prints the near one. Once that is finished, a third (slot 11) beside the body is printed next.
- **Faults seen to fail** (`tools/fault.py`, one cold run, 4 of 4 caught): `use` taking only the first carried failed on "the schematic in reach was not printed"; `inReach` taking only the first on "a click went nowhere: the schematic out of reach, carried first, hid the one in reach"; `use` stopping at a finished one on "a finished schematic hid the next one in reach"; `use` stopping at an unreadable one on "a schematic whose file is gone, in the offhand, hid the one in reach".
- No client check: the client side is `inReach`, which the GameTest calls directly, and the click routing it feeds is the one swarm-schematic-click checked in the game.

## Known issues
- ~~A deployed schematic whose file is gone, carried with its box in reach, is read again on every use, and Create logs "Failed to read schematic" each time (Create caches only schematics it could read).~~ Fixed by `schematic-gone-file` (2026-11-16): `SchematicPrint.plan` does not ask Create for a file that is not there, nor again for one it could not read until it changes; the printer had the same trouble every interval.
- The plot case of `inReach` and `use` is still untested. (The Swarm's plot check is a guard only: a body's eyes are never near plot coordinates. The printer's plot checks, the ones a player can reach, are tested by printer-on-vessel.)

## Decisions pending (for the owner)
- None new.
