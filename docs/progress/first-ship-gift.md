## 2026-12-22: Starship gives the first ship as a Create schematic (`first-ship-gift`)
- Reaching Starship gives the player a Create schematic named First Vessel, once. It is only the plan: every block is still made. A chat line says so, and with a full inventory it waits in the Replicator's output and the line says to press Collect output.
- **Data first:** a milestone can name a loot table as its `reward`, and the loot function `void_reclaimer:pack_schematic` turns a Create schematic into one of a structure a datapack ships. A pack changes the gift by replacing `void_reclaimer:reward/starship`, the milestone, or the structure itself.
- **No file is written.** Create reads a schematic from the server's `schematics/uploaded/<player>/` folder. This one names an owner no player can have, and Create's reader, the Nanite Swarm and the Blueprint Printer get the structure from the loaded datapacks instead. So no file of a player's can be overwritten, and a copied world, a server or a cleared folder changes nothing. The player's own game is sent the plan by the server, as for a blueprint it has no file of.
- A player who reached Starship before this gets it at the next log-in. What was given is saved a player (`milestone_rewards`), kept on death, so a milestone taken away and reached again gives nothing more.
- The Codex's "First vessel" page has a last paragraph on it, and the schematic's own tooltip says what it is, how to place it and what prints it.
- `MilestoneRewardGameTests` (main, 5: given once, caught up at log-in, kept in the Replicator with no room, Starship's own gift, the plan sent to who carries it), `FirstShipGameTests.theSchematicStarshipGivesPrintsAShipThatFlies` (aero: the Blueprint Printer prints all 112 blocks from the gift, the ship's own Anchor joins them, and it flies), `PackSchematicsTest`, `CodexEntryTest`. The Nanite Swarm reads a schematic through the same code (`SchematicPrint`), but no test prints this ship with it. Seen to fail: 11 of 11 (`tools/fault.py`). Both full suites passed on this branch with the first ship in it: main 2,770, aero 374.
- seen on an earlier layout of the same ship: the chat line at log-in, the tooltip, the outline of the whole ship set down in open space, and the Codex page's last paragraph, which fits. Taking Starship away and granting it again gave nothing more. The printing itself was not watched in a client.
- Known issues: none.
- Left: nothing gives a lost schematic back; `/loot give @s loot void_reclaimer:reward/starship` does.

## Decisions pending (for the owner)
- (n1222z-q-first-ship-name) The ship's name. Default taken: "First Vessel". Recommended: keep it, or write another.
- (n1222z-q-first-ship-old-saves) A save already past Starship gets the schematic at its next log-in. Recommended: keep it.
- (n1222z-q-first-ship-lost) A lost schematic is not given again. Recommended: keep it; a Replicator recipe for a copy could come later.
- (n1222z-da-first-ship-words) The words of the Codex paragraph, the tooltip and the two chat lines.
