## Fix: the mined-rock gravity is back on main (2026-11-10)
- **What happened:** the merge of `helm-cap-dry` (`035bb364`) took 3.4 part 2b off `main` again, 32 minutes after it landed (`3432024f`): `RockWear`, the wear in `NaturalFields` and `NaturalGravity`, the `rock_wear` attachment, their tests, the design doc's line and the note `docs/progress/gravity-mined.md`. The branch's commit (`11d770f1`) sat on `3432024f` but held the tree of an older `main` plus the Helm test, most likely from a `git reset --soft` onto a newer commit than the one the branch was cut from; the checks passed because the code without 2b is whole.
- **Fixed:** the eight files are back exactly as in `3432024f` (the tree the last full CI ran on); nothing else on `main` differed. `main` lacked the feature from 13:52 to this merge; no save was made on it meanwhile.
- **Found by:** the fold, where a grep for the note's ideas in `PROGRESS.md` came back empty.
- **Known issues:** none new; the note `gravity-mined.md` rides with this PR and folds next time.

## Ideas for the owner
- **`tools/ship.sh` could refuse a squash that undoes main:** before it commits, compare the branch's change with `git merge-base`'s tree and stop when it deletes or reverts files that a merge on `origin/main` newer than the branch's first commit added (or simply print the `--stat` of deletions and ask for a `--deletes-ok` flag when more than 50 lines of `src/main` go). A `git reset --soft` onto the wrong commit took a landed feature off `main` on 2026-11-10 and every check passed.
