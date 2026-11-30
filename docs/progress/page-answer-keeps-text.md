## Tools: answering a row keeps the page's text-only sections (2026-11-29)
- **What changed:** `tools/decision-page/build.py answer` dropped every section left with no rows when it moved a row to "Answered already", so the Running page's "Last night" (a stretch's report and no rows) vanished each time a row was answered (seen in stretch 11-29c, when the wake's three rows were answered). Now only the section the answered row emptied goes.
- **Tests:** `test_build.py`, `test_answering_a_row_keeps_a_section_of_text_with_no_rows`.
- **Fault checks (`tools/fault.py`):** 1 of 1 caught: the old filter back (the new test fails).
- **Decided alone (a tool):** Running page row `n1129m-da-page-answer-text`.

## Decisions pending (for the owner)
- None.
