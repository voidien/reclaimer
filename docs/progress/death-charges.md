## 2026-11-19: the death screen shows a core's charges as they change
**What:** the Known Issue Calls page's row `n1118g-death-charges`, taken as recommended by the briefing of 2026-11-19 (https://claude.ai/artifact/Wr9yGgiGqx4TZduyFwVy5f): the death screen listed core charges as of death, so a core charged while the screen was open showed only after respawn.
- Closes the known issue "The death screen lists core charges as of death" (its line keeps the respawn spot's half).

**Built:**
- `DeathScreenCores.onClientTick`: while the death screen is open, when the player's charged cores differ from the ones the cards were built from, the screen's widgets are built again (`ScreenRebuildInvoker`, not `Screen.init`, which would narrate the whole screen again).
- `network/DeathCoresPayload`: the server sends a dead player their core list on every change (`BackupCores.store`, beside the attachment's sync), and the client sets it on its own player (`DeathScreenCores.onCores`). The client look found that the sync alone never lands while the player lies dead: the client takes a dead player out of its level, where the sync looks for the entity, so the client kept 0 charges and the cards never changed. Alive, the sync carries it as before.
- A rebuild keeps the chosen card while it can still be chosen (`RespawnCards.kept`), and otherwise falls back to the spawn and tells the server; it keeps the page the list was scrolled to (`RespawnCards.scrolled`), and gives the screen back its tick count (`DeathScreenAccessor`), so buttons already lit are lit again the next tick rather than greyed for a second.
- Docs: `docs/design/replicator-and-tools.md`, the death screen's cards.

**Tests:** `RespawnCardsTest.aRebuildKeepsTheChoiceWhileItsCardCanStillBeChosen`; `DeathCoresPayloadTest`; GameTest `BackupCoreGameTests.aDeadOwnerIsSentTheirCoresAsOneCharges` (alive, a charge sends no payload; dead, one change sends one list with the new charges). The rebuild itself is client screen code with no GameTest.

**Seen to fail (`tools/fault.py`, 4 of 4):** `RespawnCards.kept` always the fallback: "expected: <core b> but was: <spawn>"; `kept` keeping a choice whose card is gone: "a core that lost its last charge ==> expected: <spawn> but was: <core b>"; the dead owner's send dropped (`if (false)`): "dead, the owner was sent 0 lists for one core's change: []"; the send made unconditional (`if (true)`): "alive, the owner was sent the list besides the sync: [DeathCoresPayload[...]]".

**Client look (2026-11-19, `quick.sh` in this worktree):** a Backup Core placed with 0 charges, `/kill`, `core charge @s` with the death screen open. Before the payload, the cards stayed as at death; a print swapped into the game showed the client's player removed and its list still at 0 charges. With it, a second core placed empty and charged on the open screen showed its card at once ("Core 2, ••• 1 blocks from here") under Core 1, the spawn card still chosen, Respawn and Title Screen lit. No mixin errors for `DeathScreenAccessor` or `ScreenRebuildInvoker` in the log.

**Known issues:** the death screen's distance has no singular, "1 blocks from here" (seen in the client look; a line in `docs/known-issues.md`).
