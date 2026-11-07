## The Replicator's queue: Delete or Backspace cancels a focused job, not Enter
- The owner's answer of 2026-11-07 on the decisions page (call "Enter cancels a job; Shift+Up/Down moves one", 4.4d): "Delete or Backspace cancels". `RecipeRows.cancels(key)` names the two keys; `JobRow.keyPressed` sends the cancel on them, and Enter and Space now do nothing on a job, so a stray Enter can't lose a running job's progress. Shift with Up or Down still moves a waiting job.
- The narrator reads a job as "Iron Axe: 40% made. Job 1 of 3", without the "Cancel" in front and without vanilla's "Press Enter to activate" usage line, which would now be wrong.
- Docs: `docs/design/ui.md` (the 4.4d line).
- Tests: `RecipeRowsTest` (+1, and the job lines without "Cancel"). Fault caught with `tools/fault.py`: with Enter cancelling instead, the new test fails. Not seen in the client.

## Decisions pending (for the owner)
- **A job's narration names no cancel key** (made without the owner): our text may not name a fixed key (`BoundKeysInTextTest`), so a narrator user is not told that Delete cancels; `docs/design/ui.md` says so. The other choice is an exception in that test for Delete.
- **JEI's Fabricator dust fix waits for your go:** branch `jei-fabricator-dust` (7969eb98, in `reclaimer-w3`) fixes the known issue that the Fabricator's JEI category draws its costs as plain squares with no tooltip. Its landing was stopped by Claude Code when the machine ran low on memory, and Claude Code said not to start it again unasked. Default: it waits; say go and it lands with `tools/ship.sh`.
