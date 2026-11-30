## Tools: the placeholder check knows the result and pending forms too (2026-11-30)
- **What changed:** `tools/progress_fold.py` (and so `tools/ship.sh`'s `--check`) refused only the three `_LINE` placeholders and a fault line still to be run before shipping; the notes of the stretch of 2026-11-29 to 30 were written with the faults and review `_RESULT` forms and the client `_PENDING` form instead, which slipped past the check and were grepped for by hand before each landing. The pattern now holds those three as well, and `docs/progress/README.md` names them. Decided alone (a tool fix, the trial of 2026-11-27), row `n1130n-fold-result-placeholders` on the Running Decisions page; it was the stretch's idea `n1130m-fold-result-placeholders`, built here instead of left as an idea.
- **Tests:** `tools/test_progress_fold.py` `test_a_note_still_holding_a_placeholder_is_refused_by_the_check_and_the_fold` gains the three new forms (48 tool tests green).
- **Fault checks (by hand, a Python tool):** the pattern without the three new forms: caught, that test failed on the faults form.
- Not seen in a client: no player text.

## Decisions pending (for the owner)
- Decided alone, yours to undo: the fold's placeholder check also refuses the faults and review `_RESULT` and the client `_PENDING` forms (row `n1130n-fold-result-placeholders`).
