## 2026-11-19: the death screen's own line after a black hole death
**What:** the Known Issue Calls page's row `n1118g-bh-death-line`, taken as recommended by the briefing of 2026-11-19 (https://claude.ai/artifact/Wr9yGgiGqx4TZduyFwVy5f). After crossing a black hole's edge nothing comes back, no wreck and no items, yet the death screen said "Restoring from the last backup" as after any death.
- Closes the known issue "The death screen's line says "Restoring from the last backup" after a black hole death too".

**Built:**
- `DeathShellsPayload`, sent just before the death screen, carries `nothingCameBack`: the death was by a damage type in `#void_reclaimer:leaves_no_wreck` (a black hole's edge; a pack can add more) and the body was lost for good. With the game rule that keeps inventories the body is kept, so it is false.
- The death screen (`DeathScreenCores`) then shows "Nothing came back from beyond the edge. Restoring from the last backup." (`screen.void_reclaimer.respawn.ai_line_gone`); every other death keeps "Signal lost. The body is gone; I am not. Restoring from the last backup." The words are a placeholder the owner may change.
- Docs: `docs/design/replicator-and-tools.md`, the death screen's line.

**Tests:**
- GameTest `BlackHoleEdgeGameTests.aBodyTheBlackHoleTakesIsMarkedAtTheBlackHole` now checks the screen is told nothing came back.
- GameTest `MainWreckGameTests.aDestroyedMainBodyLeavesAWreckWithAllItHad` checks a death that left a wreck is not.
- `DeathShellsPayloadTest`: the shells and the flag survive the wire.

Seen to fail (`tools/fault.py`, 3 of 3 caught):
- the flag never set ("a body the black hole took told the screen [... nothingCameBack=false]");
- the flag set for every death ("a death that left a wreck told the screen [... nothingCameBack=true]");
- the codec sending false whatever the flag (`DeathShellsPayloadTest`, "a black hole death").

Client look (2026-11-19, the stretch's client pass): after `/damage @s 1000 void_reclaimer:black_hole` the death screen reads "Dev crossed a black hole's edge" and, under the score, "Nothing came back from beyond the edge. Restoring from the last backup."; the cards and Respawn work as before (Core 2 picked, respawned on it, one charge used).
