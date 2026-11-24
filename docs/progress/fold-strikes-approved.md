## The fold strikes an approved idea when its build lands (2026-11-23, fold-strikes-approved)
**Asked by:** the owner's answer on the Running page, 2026-11-23, row `n1123n-fold-strikes-approved`: "Build it: the fold strikes the approved line a build closes and adds "Built", the date and the note's name" (as recommended).

**Why:** twelve ideas approved on 2026-11-22 were built that day and their lines in `docs/approved-ideas.md` still read as work to do (struck by hand in `approved-ideas-struck`). A session looking for what is left would have started one again.

**Built:** `tools/progress_fold.py`. After the notes are folded into `PROGRESS.md`, each id on a note's `Closes:` line (outside the two lists) is looked for in `docs/approved-ideas.md`. An open line whose leading bracket carries it, as `- (n1123l-bucket-no-room) ...` or `- (i113, i150) ...` or `- (n1116z-ap, Later; ...) ...`, becomes `- ~~(id) ...~~ **Built (<date>, `<slug>`).**`: the date from the note's heading, else today's, and the note's file name less ".md". The fold prints what it struck. `SHIP_FOLD=1 tools/ship.sh` commits the list with the fold, as it adds everything the fold changed.

**What it leaves alone:**
- A line already struck.
- A line that only names the id further on in its text.
- An id with no line in the list: most `Closes:` ids close an idea in `PROGRESS.md`, not an approved line, so nothing is said.
- `--check` reads notes and strikes nothing.

**Defaults taken alone:** a line with two ids in its bracket, `(i113, i150)`, is struck when a note closes either. The fold prints each id it struck, and the list's diff is in the fold's commit, so a line struck too soon is seen there.

**Tests:** `tools/test_progress_fold.py`, ten new (47 in all): the strike itself, a line that only names the id, a struck line, an unknown id, a shared bracket, an id that only starts like another, a note's closings and date, and two folds through `main` (one that strikes, one that leaves the list byte for byte).

**Docs:** the tool's own help, `docs/progress/README.md` and the head of `docs/approved-ideas.md`.

**Known issues:** none.

- Closes: n1123n-fold-strikes-approved

Seen to fail: five faults, five caught (the lead bracket no longer asked for: four tests; the id matched by its start alone; the note's date dropped for today's; a list's Closes read as an entry's; the list not written back).
