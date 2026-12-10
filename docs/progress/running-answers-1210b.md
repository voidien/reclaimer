## Docs: the late 12-10 Running page answers archived (2026-12-10, running-answers-1210b)

- Closes: n1210n-q-drone-ships-field
- Closes: n1210n-da-dev-sodium-client-only
- Closes: n1210n-idea-pending-bullet-ids
- Closes: n1210n-idea-record-field-faults
- Closes: n1210n-idea-codec-roundtrip-guard
- Closes: n1210n-idea-sodium-ship-sweep
- Closes: n1210n-idea-ring-lit-arrays

- The owner answered 7 of the 8 open rows of the Running Decisions page on 2026-12-10, all as recommended: `n1210n-q-drone-ships-field` Keep as built (the entity keeps `link_ships`, the item carries `ships`; no migration), `n1210n-da-dev-sodium-client-only` Keep, and the five ideas Later. Nothing to build. Every answered line moved word for word to `docs/history/running-decisions-answered.md` (`build.py trim ... all`); the page (version 1796936205-0cc2) keeps one open row, `n1210n-idea-blackhole-far-sodium`.
- `progress_fold.py --move-answered` and `--prune-ideas` with the answers found nothing to move: the bullets and ideas of these rows are still in waiting notes, which the fold files when it runs.
- With `n1210n-idea-pending-bullet-ids` on Later, the fold stays blocked by the 142 id-less "Decisions pending" bullets in the waiting notes until they are mapped to their rows by hand.
- Tests: none, docs only.

## Decisions pending (for the owner)
- None.

Known issues: none.
Not seen in a client: docs only.
