## Black holes Phase 6 PR 4: the Matter Extractor's rules, pure (2026-11-30)
- **What changed:** `blackhole/ExtractorRules`, config-free so it is unit tested, holds how much of its kind's yield an extractor earns: by depth nothing at or past the working band, rising on a 1.5 power to all of it at the inner band's edge and no more inside it (row `n1130a-bh6-depth`); by standing an orbit's share and a held station's (2 and 1 when the server pass reads them from config, row `n1130a-bh6-orbit-bonus`), nothing otherwise; by power the share of what it wants that it has, unpowered nothing (row `n1130a-bh6-power`); its own divided among the extractors working the same black hole (row `n1130a-bh6-share`). A pass earns whole rolls of the kind's loot table, carrying the fraction to the next pass, and dust by its share. Nothing calls it yet: the server pass is PR 6 (`docs/design/plans.md`, "Phase 6 plan").
- **Tests:** `ExtractorRulesTest` (8: the depth curve and its ends, a band of no width; the standings; power shares; sharing; four rolls in sixty one-second passes, an orbit's double; dust by share; a stopped pass keeps what it carried).
- **Fault checks (`tools/fault.py`):** FAULTS_RESULT
- Not seen in a client: no text a player reads.

## Decisions pending (for the owner)
- None: the rows named above already hold this PR's defaults.
