## progress_fold.py: `--help` prints how it works instead of folding
- `python3 tools/progress_fold.py --help` ran the real fold: it ignored its arguments, rewrote `PROGRESS.md` and deleted the notes. On 2026-11-07 it did that in the primary checkout, which then held up a landing's move of that checkout until the change was put back. Now `-h`/`--help` prints the docstring, and any other argument is refused with exit 2 before a file is touched. `main(argv, root)` takes a root, so tests run it on a scratch repository.
- Docs: `docs/debug-commands.md` (the fold's line).
- Tests: `tools/test_progress_fold.py` (+3: help folds nothing; an argument is refused untouched; no arguments folds). Fault caught by hand: with the refusal removed, the argument test fails.
