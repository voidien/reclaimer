## Tools: the lookup keeps its misses (2026-12-08, lookup-misses)

- `tools/debug_lookup.py` appends each question with no good match (best row under `GOOD_SCORE`) to `build/lookup-misses.txt`, one tab-separated line: date, best score, the question. A worktree writes to the main checkout's `build/`, so the misses of every worktree land in one file; `VR_LOOKUP_MISSES` or `--misses-file` names another. A log that cannot be written never stops a lookup.
- `--misses` prints them grouped by question (case aside), most asked first, with the last date and the best score seen, for a stretch's end to add synonyms (`tools/debug_lookup_words.txt`) and task rows.
- Tests: `tools/test_debug_lookup.py` gains three (a miss is logged and a hit is not, and `--misses` groups them; no log says so; a worktree's misses go to the main checkout). The test module sends its own misses to a throwaway file. Fault: with the log call taken out, the first test fails (by hand: `tools/fault.py` drives Gradle tests).
- Docs: `docs/debug-commands.md` (the lookup row), `docs/debug-tools-backlog.md` (its line gone). Feedback and reranking (`n1207a-lookup-feedback`) wait for the data.
- Closes: n1202j-lookup-misses

## Decisions pending (for the owner)

- (n1208a-lookup-misses-shared) The misses log sits in the main checkout's `build/`, not each worktree's, so one file holds every worktree's misses; tool detail, decided alone.
