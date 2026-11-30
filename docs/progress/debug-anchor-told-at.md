## Debug tools: `debug anchor` says where its away owner's line was written and whether the ledger holds it (2026-11-30)
- **What changed:** `debug anchor` has a new line before the chest's: where the Anchor last wrote its away owner's line (`told_at`, which goes along when Sable moves the Anchor) and whether the owner's ledger (`AnchorMissed`) holds a line there and where it stands now: "Away owner's line: told at void_reclaimer:deep_space 7700, 230, 0; the owner's ledger holds 1, one there, one here", "told at nowhere" with no line written, "no owner" for an Anchor nobody placed. It reads the ledger only if the world has one, so it writes nothing. Built from this stretch's idea n1130c-debug-anchor-told-at (L99's fix depends on both facts, and neither showed in game) under the briefing's third item, the debug tools we would actually use. `docs/debug-commands.md` says it.
- **Tests:** GameTest `AnchorScreenGameTests.anAnchorSableMovesKeepsItsAwayOwnersLine` (L99's) now reads the line four times: written where the Anchor stood; on the copy straight after Sable's move, still told at the old place, which the ledger holds, and none where the copy stands; gone along to where it stands; and taken back by a charge ("told at nowhere", 0 lines).
- **Fault checks (`tools/fault.py`, main suite):** baseline green; 3 of 3 caught, each "debug anchor does not say where the line was written and whether the ledger holds it": the line left out of `debugLines`; "there" read against where the Anchor stands instead of `told_at`; and `told_at`'s place shown as where the Anchor stands (each caught by the look straight after Sable's move, when the two differ, or by every look).
- Not seen in a client: a debug command's chat line, read by the test.
- Decided alone (debug aid): page row `n1130c-da-debug-anchor-told-at`.
- Closes: n1130c-debug-anchor-told-at

## Decisions pending (for the owner)
- None.
