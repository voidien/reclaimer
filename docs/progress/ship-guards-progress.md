## `tools/ship.sh` stops a hand edit of PROGRESS.md (2026-11-23, `ship-guards-progress`)
Built from the owner's answer of 2026-11-23 on the Running page: idea `t1122d-ship-guards-progress`, "Build it (recommended)".

The rule is that only `python3 tools/progress_fold.py` writes `PROGRESS.md` and a PR carries its news in a `docs/progress/<slug>.md` note (`HANDOFF.md`, "Docs"). Nothing in `tools/` checked it: on 2026-11-22 a docs PR hand-edited the folded `ring-turns` entry (`089a73f76`), passed `verify`, `ship.sh` and the merge, and was flagged only afterwards by a session-side hook, and a second PR (`c35261316`) put the file back.

- **The check** (`tools/ship.sh`, after the notes are read and before main is merged in): a branch whose diff against `origin/main` touches `PROGRESS.md` is stopped, with the way out said, unless it is a fold. A branch counts as a fold when any of these holds: it removes a `docs/progress` note (the fold deletes the notes it folds; `README.md` does not count); its `PROGRESS.md` diff adds an entry heading `## ... (YYYY-MM-DD, \`slug\`)` (a note copied in and folded in the same branch leaves no removed file, so the entry is what shows); `SHIP_FOLD=1` is set (the fold then runs inside the ship, after the check). `SHIP_PROGRESS_MEANT=1` says a hand edit is meant, as `SHIP_DELETIONS_MEANT=1` does for removals. The message names the rule, the note as the place for the news (a late client look too) and the override, and says the commit was made and nothing was merged.
- **What it would have stopped, and what it lets through.** Since 2026-11-12 four PRs changed `PROGRESS.md` without removing a note: `ring-client-look` and its put-right `ring-look-note`, `early-components-docs` and `prune-owner-lists` (a prune of the owner's lists, the case for `SHIP_PROGRESS_MEANT=1`). Every fold PR in that time removed notes, so none is stopped. Known gap: a hand edit that also adds an entry heading passes, since the check cannot tell that from a fold.
- **Tests.** `tools/test_ship.sh` (the stand-ins for Gradle, verify and land) gains: a hand edit is refused, with the reason and the override in the message, and does not land; the same with `SHIP_PROGRESS_MEANT=1` lands; a hand edit with a new note beside it is still refused (only a removed note counts); a note edit that leaves `PROGRESS.md` alone lands; a fold that removes its note lands; a branch that adds an entry lands. `docs/debug-commands.md` says it in the `tools/ship.sh` row.

- Closes: t1122d-ship-guards-progress

Seen to fail (`tools/fault.py "tool bash tools/test_ship.sh"`, 2026-11-23): 5 of 5 caught, the baseline run green first.
- The check's condition made never true: "a hand edit of PROGRESS.md went on: landed hand with body".
- The override ignored: "a meant edit of PROGRESS.md" fails (3 checks).
- The removed-note allowance dropped: "a fold that removes its note" fails (3 checks).
- The entry allowance dropped: "a branch that adds an entry" fails (3 checks).
- A note added, not only removed, counted as a fold: "a hand edit with a new note beside it went on (only a removed note says fold): landed hand-note with body".

Client look: not applicable, a shell tool with no player text.

## Decisions pending (for the owner)
- `t1123a-progress-guard-choices` (default taken: **a hand edit of `PROGRESS.md` is stopped, `SHIP_PROGRESS_MEANT=1` lets it through, and a hand edit that adds an entry heading counts as a fold**). The idea asked for the stop and a way to say "this is the fold"; the notes a fold removes are that way, and the override is for the cases that are not folds (pruning the owner's lists, which the Omen does by hand). The two ways it could go wrong: a prune or an answered-row move now needs the override said, once; a hand edit dressed as a fold (an entry heading added by hand) is not stopped. A stricter check would run the fold on `origin/main` and compare, at the cost of a slower ship; not built.
