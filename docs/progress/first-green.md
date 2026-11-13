## First Green: the Bio Engine opens with the first healed sector (2026-11-12, i043, the owner's answer)
- Nothing came after Earthfall for the Bio Engine, so only its price (120 carbon, 80 ice, 160 metallic, 120 silicate) held it back. A new milestone, First Green (`Milestones.FIRST_GREEN`, order 65), is reached when the first sector of ruined Earth is restored, by anyone (`SectorsRestored(1)`, the same criterion Restoration uses for all of them), and the Bio Engine's Replicator recipe waits on it instead of on Earthfall. Order 65 puts it after Dyson tier 3 (61) and before Restoration (70).
- The entry goes last in `Milestones`' table, after the schematics and relic logs, because those work their orders out from the table's size: put earlier, it moved every one of them up by one (all their generated files changed) for no reason.
- Data and text: the milestone's entry in `Milestones`, an advancement under Earthfall with the Bio Engine as its icon (`ModAdvancementProvider`), the recipe's milestone (`ModRecipeProvider`), and a title and a hint in `ModLangProvider` ("First Green", "Restore your first sector of ruined Earth"). No log text: nobody asked for story words for it.
- A world that has reached Earthfall but healed no sector loses the Bio Engine's recipe until its first sector is healed; a world that has healed one is unaffected (its milestone is reached on the next check).
- `SectorGameTests.theFirstSectorRestoredIsFirstGreenAndOpensTheBioEngine` (own batch): not reached with no sector, reached with one, Restoration not reached with one, and the Bio Engine's recipe names First Green. `docs/progression.md` has the row (7c), `tools/progression.py`'s order of play has it, and `docs/recipes.md` and the reachability list are regenerated.
- Fault-checked: 2 of 2 faults caught by the assertion meant for each, in the generated data the game reads (a milestone is read from its JSON at runtime, so a fault in `Milestones.java` would change nothing): First Green needing two sectors instead of one ("not reached with a sector restored"), and the Bio Engine's recipe put back on Earthfall ("the Bio Engine's recipe should wait on First Green").

## Decisions pending (for the owner)
- None: the owner chose First Green on the Running Decisions page. The wording of its hint is mine.

## Known issues
- The Bio Engine's other uses (a body part, the ship tests that place one) read the block, not the recipe, so only making it in the Replicator is gated.
