## The fold adds every note's ideas before it reads a Closes line (2026-11-23, fold-ideas-before-closes)

The owner's answer on the Running page (row `n1123c-fold-ideas-before-closes`, "Build it"). A `Closes:` line for an idea that came in the same fold stayed open: the fold read each note in name order, entry and lists together, so the idea was not in `PROGRESS.md` yet when its Closes was read (or, inside one note, the entry comes before its own Ideas list). The fold then had to be run in two passes.

**Built:** `tools/progress_fold.py` `fold` now goes over the notes twice in one run: first every note's two lists are added, then every entry goes in and its Closes lines are read. The order of entries and of list bullets is as before. Said in the tool's help and in `docs/progress/README.md`.

**Tests:** `tools/test_progress_fold.py`: `test_a_closes_line_finds_an_idea_a_later_note_of_the_same_fold_brings` and `test_a_closes_line_finds_an_idea_of_its_own_note`.

Faults caught, one of one after a green baseline: the entry folded as it is met again (the old single pass): both new tests failed with "no idea carries (n1123c-late)" and "no idea carries (n1123c-own)", and the 35 older tests passed.

- Closes: n1123c-fold-ideas-before-closes
