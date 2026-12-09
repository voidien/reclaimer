## Relics: the ore freighter sends an industrial signal (2026-12-09, freighter-signal)

- The follow-up named in relic-stories-ships (row n1208k-freighter-signal): once both relic-signal-kinds and relic-stories-ships have landed, the ore freighter sends **industrial**, as the cargo section does, rather than a ship's distress (`BuiltinRelics.signalOf`; the generated `ore_freighter.json` regenerated). The other story ships still send distress.
- Tests: `RelicGameTests` (the signal-per-design test now also wants the ore freighter industrial and the survey ship distress).
- Seen to fail (`tools/fault.py`, 1 of 1 caught, in the generated design JSON): the ore freighter's signal set back to distress ("the ore_freighter sends void_reclaimer:distress, not void_reclaimer:industrial").
- Docs: none changed (`docs/design/relics.md` already says freighters send industrial).
- Not seen in a client: a data change, seen as the arc's and mark's colour in the batch client check.
- Known issues: none.

## Decisions pending (for the owner)

- None.
