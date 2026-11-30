## Tools: a progress note still holding a placeholder is refused at the ship and the fold (2026-11-30)
- **What changed:** `tools/progress_fold.py` refuses a note that still holds a fill-in-later placeholder (the results, faults and client `_LINE` tokens, or a fault-checks line still saying they are yet to be run before shipping, as this stretch's catch-up notes are written before their fault runs), naming the line; `tools/ship.sh` reads a branch's notes with `--check`, so such a note stops the ship, and none is copied into `PROGRESS.md` (the owner's idea n1129j-ship-refuses-placeholders, kept for later on 2026-11-29 and built now on the briefing's "the Later debug tools we would use"). `docs/progress/README.md` says so.
- Closes: n1129j-ship-refuses-placeholders
- **Tests:** `tools/test_progress_fold.py` `test_a_note_still_holding_a_placeholder_is_refused_by_the_check_and_the_fold` (each of the four placeholders refused by `--check` and by the fold, the note kept; filled in, it passes).
- **Fault checks (`tools/fault.py`):** the placeholder never looked for: caught, that test failed.

## Decisions pending (for the owner)
- None.
