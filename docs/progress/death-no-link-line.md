## Respawn: death-no-link-line, the death screen says no marker will lead back without the HUD Link (2026-12-20)
- The 12-20 survival playthrough (item 21): I died before building the HUD Link; the wreck lay ~1,960 blocks from the spawn in open void, and no death marker showed (it waits for the Link, `HudGate.WAITS` has `death_marker`, by design), with no word of it on the death screen. The owner chose a death-screen line over showing the marker before the Link (stretch briefing, 2026-12-20).
- The death screen now draws, under the wreck line, an amber "No HUD Link: no marker will lead back to the wreck" when the death left a wreck and the HUD is not complete (`RespawnCards.noLinkLineKey(wreckStacks, hudComplete)`, pure; drawn by `DeathScreenCores` with `HudGate.complete()`; lang `screen.void_reclaimer.respawn.no_link`, `en_us.json` edited by hand in key order). `docs/design/replicator-and-tools.md` says it.
- Tests: unit `RespawnCardsTest.theNoLinkLineShowsOnlyForAWreckWithoutTheHudLink`. Faults (`tools/fault.py`, unit): 2 of 2 caught (the line with no wreck; the line with the Link).
- Not seen in a client: to be looked at in this stretch's client pass with the other wording fixes.

## Decisions pending (for the owner)
- (n1220d-da-death-no-link-line) Decided alone (wording, the owner chose the line itself): its words, "No HUD Link: no marker will lead back to the wreck", in amber under the wreck line. Undo it: other words or colour.
