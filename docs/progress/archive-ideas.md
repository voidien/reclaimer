## Tools: `progress_fold.py --archive-ideas` moves the oldest ideas to docs/history/ word for word (2026-12-10, archive-ideas)

- The owner's answer on `n1210s-q-ideas-cap`: move ideas older than about three weeks, word for word, to `docs/history/`. "Ideas for the owner" was at 133,924 of its 140,000 characters, and 377 of its 507 ideas name no row an answer could prune them by.
- `python3 tools/progress_fold.py --archive-ideas [YYYY-MM-DD]` (three weeks before today without a day) moves the ideas at the top of the list dated before that day, with the lines between them, to `docs/history/ideas-FIRST-to-LAST.md`, and leaves a line under the list's intro naming the file. An idea's day is its row id's (`n1118g-x` is 11-18, last year's where that would be after today), else the earliest day written in it. The list is in the order folded, so an idea with no day goes with those above it, and the move stops at the first idea dated on or after the day; an older idea folded below a newer one stays. A dry run on today's list: 347 ideas, 2026-11-07 to 2026-11-17, about 87,000 characters, and every line in one place or the other. The fold's refusal at the ideas cap names it too. It runs only when asked: the fold does not run it by itself.
- Tests: 6 in `tools/test_progress_fold.py` (a day from the row id, last year's, the earliest written, none; the run at the top with the lines between, the intro kept, the move stopping at a newer idea; an undated top idea moves nothing; the default of three weeks, the file's head and the line naming it, every line kept; a day given, then nothing left to move; a bad day refused before anything is written); 132 pass. Faults, 5 of 5 caught: no last year for an id after today, an undated idea not going with those above, the intro moved too, no line naming the file, no stop at the day.

## Decisions pending (for the owner)
- None.

Known issues: none.
Not seen in a client: a tool, no player text.
