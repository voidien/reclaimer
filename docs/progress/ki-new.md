## Tools: known_issues.py --new writes a new known issue's file (2026-11-30)
- **What changed:** `python3 tools/known_issues.py --new SLUG "AREA" "TEXT"` writes `docs/known-issues/SLUG.md` (or the next free `SLUG-2.md` and on) in the form the list is built from: the area line, a blank line, and the issue as one line ending with (`SLUG`, today's date); then it builds `docs/known-issues.md` and prints the file's path. An area that is not an open heading of `_layout.md` (one with an issues line, not under "Fixed since") is refused with the list of open ones, as are a slug that is not one, no text and a text starting with "- " (the owner's idea n1128f-ki-new, kept for later on 2026-11-28 and built now on the briefing's "the Later debug tools we would use"). `docs/progress/README.md` says so.
- Closes: n1128f-ki-new
- **Tests:** `tools/test_known_issues.py` (`test_new_writes_the_file_then_a_second_for_the_same_slug_and_builds_the_list`, `test_new_refuses_a_closed_or_unknown_area_a_bad_slug_or_no_text_and_writes_nothing`).
- **Fault checks (`tools/fault.py`):** 2 of 2 caught: the area never checked (the refusal test failed); a second file for a slug written over the first (the numbering test failed).

## Decisions pending (for the owner)
- None.
