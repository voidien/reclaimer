## Docs: three 12-10 standing-yes builds close their backlog rows (backlog-closes-1210)

2026-12-10, docs. `bench-time-warmup`, `blueprint-gone-give` and `config-tooltip-length` named their backlog row in their date line but had no `Closes:` line and left the row in `docs/debug-tools-backlog.md`, so `debug_lookup.py` still offered them as not built. Each note now carries its `Closes:` line (the fold strikes the idea in `docs/approved-ideas.md`), and the three rows are gone from the backlog, with the "later" line for `n1128o-debug-plot-entities`, built as `debug-plot-entities`.

## What was built
- `docs/debug-tools-backlog.md`: four lines deleted.
- `docs/progress/{bench-time-warmup,blueprint-gone-give,config-tooltip-length}.md`: a `Closes:` line each.

## Decisions pending (for the owner)
- None.

Not seen in a client: a docs change.
