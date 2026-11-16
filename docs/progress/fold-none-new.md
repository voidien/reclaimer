## The fold leaves out "None new." (2026-11-16)
From the owner's answer `b1116-prune-lists` (the Next Stretch Calls page): `tools/progress_fold.py` now treats a bare "- None new." (or "None new.", with or without the dash or the stop) as it treats a bare "- None.": a note's line saying it is left out of "Ideas for the owner" and "Decisions pending", and a fold drops any already in those lists. 23 such lines sit in "Ideas for the owner" today; the next fold takes them out. A "None new." followed by words ("- None new. The row ... stays open") stays, as "- None: the owner chose 512." does.

- **Tests:** `tools/test_progress_fold.py`, three new: a bare one is left out, one already in a list is dropped, one with words stays. With the old `NONE` the first two fail.
- `docs/progress/README.md` says so.
