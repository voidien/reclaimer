## Tooling: the fold moves a pending bullet that says it was answered (2026-12-09, fold-self-answered)

- `tools/progress_fold.py`: `move_answered` (run by `--move-answered` and after every fold) also moves a "Decisions pending" bullet that starts by saying it was answered, "- Answered ..." or "- (ROW) Answered ...", with or without a row id (`SELF_ANSWERED`). Notes wrote answers given in chat that way, and with no answered row id in the archive those bullets stayed: nine of them (2026-12-03 and 2026-12-06), about 2,400 characters of the list's 45,000 cap, which the night stretch's fold needs. A bold title such as "**Answered too.**" or "Answered" later in the line still stays.
- Tests: `tools/test_progress_fold.py` (`MoveAnswered`): three such bullets go, with and without a row id; a bold "**Answered too.**" and a bullet naming Answered mid-line stay. 120 tests pass.
- Seen to fail: the new check taken out ("3 != 0").
- Not seen in a client: a tool change.
- Known issues: none.

## Decisions pending (for the owner)

- (n1209g-da-fold-self-answered) Decided alone (a tool): a pending bullet that starts "Answered" is taken as answered and moved to `docs/history/decisions-pending-answered.md` word for word, as an answered row's bullet is; a bullet only naming an answer elsewhere stays.
