## Tooling: tools/land.sh moves the local main forward
- `tools/land.sh` moved the primary checkout to the new `main` but left the local `main` branch where it was: by 2026-11-06 it was 513 commits behind, a trap for anyone who branches from `main` instead of `origin/main`. Now, after the merge and the move, it runs `git branch -f main origin/main` when the local `main` is an ancestor of the forge's. It leaves it, with a note, when it has commits the forge lacks or a worktree has it checked out (git refuses that). Neither changes the exit status.
- `tools/test_land.sh` checks the local `main` equals the forge's after a land; with the move taken out, it fails ("FAIL the local main moved forward to the new main").
- `docs/debug-commands.md`'s row for `tools/land.sh` says so.
