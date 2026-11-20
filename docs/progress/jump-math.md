## Jump drive PR 2a: `JumpMath`, how far and what it costs (2026-11-20)

Build order step 8, the jump drive (the Jump Drive page, rows `n1119l-jump-range` and `n1119l-jump-charge`, answered 2026-11-19 as recommended). Pure numbers, nothing in the game uses them yet; the drive block (PR 3) reads them.

- `ship/jump/JumpMath` (a new package, `docs/design/structure.md`): a jump reaches as far as a Relay does at the Dyson tier reached (`SignalMath`'s relay range plus the tiers' bonus), never under `jump.leastRange`; it costs `jump.fePerMassBlock` FE for each unit of the vessel's Sable mass carried a block, rounded up; each drive takes at most `jump.chargeRate` FE a tick and holds `jump.buffer`, and the drives on one vessel pool both (`pooledBuffer`, `pooledRate`, `ticksToCharge`).
- Config, a new `jump` section: `leastRange` 1,000 blocks, `fePerMassBlock` 1.0, `chargeRate` 200 FE a tick, `buffer` 2,000,000 FE.
- Tests: `JumpMathTest` (four cases).
- Docs: `docs/design/ships-and-stations.md` ("The jump drive", the plan), `docs/design/structure.md`.

## Decisions pending (for the owner)
- (n1120i-jump-numbers) **The jump drive's numbers.** Placeholders: at least 1,000 blocks, else a Relay's reach at the Dyson tier (at tier 3 about 285,000 blocks); 1 FE for each unit of mass carried a block (a hull block is 0.3 to 1.2, so a 176-block shuttle of about 100 mass jumping 10,000 blocks costs 1,000,000 FE); 200 FE a tick a drive, so that jump charges in about four minutes on one drive; a drive holds 2,000,000 FE. My default: keep them until a jump in the game says otherwise. On the Running page.

Seen to fail (`tools/fault.py`): with no least range, with the cost not rounded up (and not held at the most a long holds), and with the ticks to charge rounded down, the test fails all three times.
