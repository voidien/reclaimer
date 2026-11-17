## 2026-11-17: the full CI on `fa8c5637c` is green (the record, and the count set back)
The full set (`tools/ci-local.sh`, a clean checkout with real saves) ran on the T14 on `fa8c5637c`, the merge of the owner's answers after far screens PR 1 (which saves a player's list of machine places): **green in 2750 s**, its 44 restart tests in one lane in 1760 s.

- `HANDOFF.md` and `docs/testing.md` ("CI") name the run, and the merge count is set back to the merges since it: 1 (`cable-64`, the only game-code merge after `fa8c5637c`). Whoever runs the full CI sets the count back in a docs-only PR (`docs/testing.md`); the count moves by itself after that (`tools/ci_due.py`).

### Decisions pending (for the owner)
- None.

### Ideas for the owner
- None.
