## Tool: the debug lookup keeps a paragraph's long command whole (2026-12-12, lookup-lead-whole-code)

- `tools/debug_lookup.py`'s `lead_of` cuts a paragraph with no early colon at 120 characters. When the cut fell inside its first command (a long `mp.sh check-held [...]`), the command was lost: the paragraph named no command, and the task index's row for it failed `test_the_real_list_reads_whole_and_every_index_command_names_a_row` (check-held-spin's first ship, after adding `[--spin DEG]`). A cut inside a command now runs on to the command's end.
- Test: `ParseTest.test_a_paragraph_whose_command_runs_past_the_cut_keeps_the_command_whole`; seen to fail with the fix taken out (`tools/fault.py`, caught).
- Decisions pending (for the owner): none (a bug fix in a tool).
- Not seen in a client: a tool's parsing.
- Ref: `lookup-lead-whole-code`.
