## Tooling: the fold strikes approved lines that start with the bare id (2026-12-13, wrap-1213a-late)
- `tools/progress_fold.py`'s `strike` (a note's Closes ids strike `docs/approved-ideas.md`) also strikes an open line that starts with the bare id, `- n1205f-idea-x: ...` or `` - `n1130c-x` ... ``, the form of ideas moved word for word; until now only a leading bracket, `- (id) ...`, was matched, so `n1205f-idea-monolith-raise-debug`, closed by `closes-1206c` on 2026-12-06, still read as work to do. Four open lines have that form.
- `docs/approved-ideas.md`: `n1205f-idea-monolith-raise-debug` struck by hand as built (`monolith-raised-readout`, 2026-12-06: `debug village raise` was there already; it added the test).
- Tests: `test_the_fold_strikes_an_approved_line_that_starts_with_the_bare_id` (a bare id and a backticked one struck; a line naming the id further on and a longer id left), seen to fail with the bare form taken out of the pattern; 133 tests pass.
- Left: nothing.

## Decisions pending (for the owner)
- None.
