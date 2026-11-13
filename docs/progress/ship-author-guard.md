## tools/ship.sh refuses a branch with a commit by any address but the owner's noreply one (owner, 2026-11-13)
- One commit on main (d9025fec, 2026-11-12) carries the owner's personal address, and 113 commits since 2026-11-12 carry a second address: the Omen's global git identity, used by quick commits made outside `tools/ship.sh` (such as the merge counter's). The owner chose the noreply address only.
- `tools/ship.sh` now lists the branch's commits (`origin/main..HEAD`) after fetching and stops when any author or committer address differs from `99926166+voidien@users.noreply.github.com`, naming the commits and printing the rewrite that fixes them (`git rebase --exec 'git commit --amend --no-edit --reset-author'`). Its own commits and merges use the same address from one variable.
- `tools/test_ship.sh` ships a branch with a commit by another address: it stops, names the address and lands nothing; after the printed rewrite it lands. Checked that the test fails with the check taken out.
- Every Omen checkout now has the noreply address as its repository-local identity (`git config --local`, shared by the worktrees; the workshop repository too). The T14 was asked to do the same before its next commit. Commits already on main stay as they are: rewriting main's history was not asked for.

## Decisions pending (for the owner)
- None.
