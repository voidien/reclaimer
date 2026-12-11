## Docs: the Running page's two answered perf rows move to the archive; the ideas cap becomes a question (2026-12-10, page-answers-1210s)

- The owner answered both open rows: `n1210r-da-body-gpu-switch` Keep, and `n1210r-idea-held-client-worst` Build it (being built next in this stretch). Their lines moved word for word to `docs/history/running-decisions-answered.md`; the page (version 1796959036-e213) keeps only its open rows.
- The question left open at the end of the last report, what to do about "Ideas for the owner" nearing its cap (133,924 of 140,000 characters), is now the page's row `n1210s-q-ideas-cap`, since the owner is away.

## Decisions pending (for the owner)
- (n1210s-q-ideas-cap) "Ideas for the owner" is at 133,924 of its 140,000 characters, and none of its ideas can be pruned by an answer (377 of 507 name no row; the other 130 match no saved row). Recommended: move ideas older than about three weeks word for word to `docs/history/` (about 90,000 freed), as a `progress_fold.py` option with a test. Default taken meanwhile: leave the list and its cap as they are, since either change is a rule change.

Known issues: none.
Not seen in a client: docs only, no player text.
