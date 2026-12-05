## Tools, the decisions page starts each "Decided alone" group folded and wraps long titles; 93 answered rows move to the archive (2026-12-04, running-page-fold)
- **Fold.** `tools/decision-page/template.html` draws each section whose heading starts "Decided alone" with its take-recommended button and Undo, then its rows inside a folded `<details>` ("Show its N rows"). A link to a row (`#r-ID`) opens its fold. On the Running page at 390 px this takes the page from about 198,000 px to 50,000 px tall, with no sideways overflow folded or open (`tools/mission/look.py` against a local copy on port 8798).
- **Wrap.** `.t` gets `overflow-wrap:anywhere`, as `.have` and the options already had, so a long unbroken title no longer runs off the side (it was only in a scratch copy of the template until now).
- **Archive.** The owner's 93 answered rows (46 kept as built, 47 ideas for later) moved from the Running page to `docs/history/running-decisions-answered.md` with `build.py trim ... all`. Open on the page: the forge row and the two "Build it" ideas, `n1204l-i-main-cost` and `n1204l-i-phone-width-look`, which get built next.
- **Tests.** `tools/decision-page/test_build.py`: a "Decided alone" section folds and its button stays outside the fold, a link opens a folded row, and titles wrap. `tools/fault.py`: 3 faults, all caught, each failure read.
- **Not seen in a client:** a decisions-page change; no game text changes.

## Decisions pending (for the owner)
- Decided alone, yours to undo: n1204v-da-page-fold: the Running page starts each "Decided alone" group folded, with its button still showing, and long titles wrap: those rows are kept unless the owner ticks one, so folding them keeps the open questions near the top on a phone.
