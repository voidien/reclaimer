## ci-overdue: a full CI that is due and not run for an hour, or five merges, is overdue, and the shipping machine runs it (2026-11-28)

The owner's answer of 2026-11-28 to the row `n1128a-omen-waits-with-t14-offline`: keep "never while shipping", with a ceiling.

- `tools/ci_due.py`: a run that is due (the tenth game-code merge, or a saved-data, chunk or restart-test merge that has waited its five merges or its hour) and has been due for an hour, or has five more game-code merges on top of it, reads "Full CI: overdue: ... Due since HH:MM ...: finish the ship in hand, stop shipping and run it on this machine now, unless the other machine has said it is running it". A "due now" line names the ceiling.
- `CLAUDE.md` rule 8, `docs/testing.md` and `docs/debug-commands.md` say it.
- **The timer the first version left out** (the owner undid the row `n1128a-da-due-soon-no-timer`): the `reclaimer-guard` mod (0.3.0, outside this repository) asks `tools/ci_due.py --status` every ten minutes and tells the session once when a run becomes due, and once when it becomes overdue.
- Tests: two new in `tools/test_ci_due.py` (39 in all): the count's run overdue after an hour and after five more merges, and a saved-data merge's run overdue an hour after it became due.

Faults caught: 2 of 2 (the merges on top ignored, and the hour ignored: `test_a_due_run_is_overdue_after_an_hour_or_five_more_game_code_merges` each time; the hour also `test_a_saved_data_merge_is_overdue_two_hours_on_or_ten_merges_on`).

Known issues: none.
