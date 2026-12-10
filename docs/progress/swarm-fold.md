## Dyson Swarm expansion marked built (swarm-fold)

2026-12-10, docs, the Dyson Swarm plan's last PR (`~/Projects/reclaimer-audit/dyson-swarm-1206/swarm-plan.json`), after `swarm-derelicts` (2ef36264a).

## What was built
- `docs/design/machines-and-materials.md`: the "Dyson Swarm expansion" heading says all 20 PRs of the plan are built (2026-12-08 to 2026-12-10), and the plan line no longer says "planning only". The "Older ruins" part (IDEA-007) stays planned, not built: it is its own plan.
- The fold the plan named (`python3 tools/progress_fold.py`) does not run here: it would leave `PROGRESS.md`'s "Decisions pending (for the owner)" about 13.6k characters over its 45,000 cap until the Running page's answered rows move out (`--move-answered`). It is tried at the stretch's wrap-up (`SHIP_FOLD=1`), and the notes stay as files if it still refuses (row `n1210n-q-stale-pending-bullets`).

## Decisions pending (for the owner)
- None.

Not seen in a client: a docs change.
