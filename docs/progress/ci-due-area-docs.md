## Fix: an area's CLAUDE.md is not game code to the full-CI count (2026-12-02)
- **What was wrong:** `tools/ci_due.py` counts a merge as game code when it changes anything under `src/main` or `src/generated` but the GameTests and their pack, so the area files of invariants (`space/hold`, `ship/motion`, `link`, `railgun`, `helper`: each a `CLAUDE.md` beside its code) counted too. On 2026-12-02 `hold-claude-md-room` (88cc32fa2), a docs-only change of `space/hold/CLAUDE.md`, moved the count and took one of the five merges a due run waits for.
- **What changed:** the pattern of what is not game code (`TESTS`) also takes `src/main/java/**/CLAUDE.md`. The same pattern keeps the saved-data and chunk words of a changed file from making a run due, so a word such as `LevelChunk` in an area's invariants no longer does either.
- **Tests:** `tools/test_ci_due.py`, `tests_tools_and_docs_do_not_count` now also writes `space/hold/CLAUDE.md` and still reads "no game code changed".
- **Faults (`tools/fault.py`, 1 of 1 caught):** the `CLAUDE.md` alternative taken out of `TESTS`: "'not due: no game code changed (3 of 10' not found in 'Full CI: not due: 4 of 10 game-code merges, ...'".
- Not seen in a client: a tool's output only, no player text.

## Decisions pending (for the owner)
- None.
