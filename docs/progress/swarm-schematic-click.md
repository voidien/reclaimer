## 2026-11-16: a right-click on a block near a deployed schematic prints it
Blueprints polish (build order step 6). Fixes the known issue "Only a click in empty space prints" (the Swarm-printing PR's): the client routed a click to the Swarm only near a Monolith ghost, so a plain right-click on a block beside a deployed blueprint used the block and printed nothing.

- **`SchematicPrint.box(stack)`:** the world box a deployed schematic fills, from its components alone (`SCHEMATIC_ANCHOR`, `SCHEMATIC_BOUNDS`, `SCHEMATIC_ROTATION`, `SCHEMATIC_MIRROR`), as Create places it (about the anchor, no pivot), so the client knows it without the file. It never calls `SchematicInstances.get`, whose `getHash` writes a `SCHEMATIC_HASH` component onto the stack: on the client that would change the inventory's own stack.
- **`SchematicPrint.inReach(player)`:** the first deployed schematic (offhand, then pack) has a box, lies outside the ships' plots, and its box is within `nanite.printReach` of the eyes. The server's `near` shares the same box test.
- **`ClientNaniteController.printing`:** with the Swarm active, a click goes to the Swarm near a ghost or when `inReach`; on a block, as before, only when `GhostPrint.clickPrints` says the block is not one to use. A schematic has no cells on the client (`ghost` is null), so the cells exemption is skipped. The outline (`ghostTarget`) is unchanged.
- **Test:** `SchematicPrintGameTests.aDeployedSchematicsBoxIsReadFromItsComponents` (main suite, X 545,000): an iron L of 7 blocks saved as a 4 x 3 x 2 schematic; for every turn and mirror, `box` equals Create's own `SchematicInstances.get(...).getBounds()` moved to the anchor; `inReach` is true beside it from pack slot 9, false at the reach plus 6, true from the offhand, and false once the schematic is not deployed.
- **Seen in the game** (headless client): the Swarm the Drone's only tool, an empty hand, a deployed 3 x 4 x 7 `test_ship.nbt` in pack slot 9, and a stone wall between the body and the box, 6.5 blocks off. A plain right-click on the stone printed 2 cells (`printCells`). With the old `printing()` swapped back in, the same click printed nothing; with the new one back, it printed again.
- **Faults seen to fail** (`tools/fault.py`, one cold run, 3 of 3 caught): `box` ignoring the mirror failed on "NONE and LEFT_RIGHT: the box read was ..."; `box` ignoring the turn on "CLOCKWISE_90 and NONE: the box read was ..."; `inReach` without the reach check on "a click 22.0 blocks off went to the schematic".

## Known issues
- ~~**The first deployed schematic carried is the one printed,** in reach or not and whether its file reads or not: with two deployed, the one earlier in the offhand-then-pack order hides the other, on the client and the server alike. Seen in the client check: a leftover deployed schematic in hotbar slot 5, whose file was gone, came before the one in slot 9, and the click printed nothing (the server logged "Failed to read schematic").~~ Fixed by `schematic-in-reach` (2026-11-16): the Swarm prints the first one in reach, readable and not finished.
- The Swarm's one-block outline still shows in empty space near an unfinished schematic, where a click prints it: the client can't cheaply tell whether a schematic is finished, and hiding the outline near any deployed one would hide it for good beside a finished one still deployed.
- A lever or door that a schematic printed is used by a click, not printed on: the client has no cells for a schematic.
- The ships'-plot part of `inReach` is untested: it mirrors the server's own `Ships.inPlots` rule.
- Next to a finished schematic, a click on a block with no use goes to the Swarm and does nothing but swing, as an empty hand on such a block does.

## Decisions pending (for the owner)
- None new.
