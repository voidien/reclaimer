## Landing and CI without GitHub
- GitHub suspended the owner's account on 2026-11-03, so the code moved to the owner's Forgejo (`origin`, https://forge.van-buri.ts.net/voidien/reclaimer). All 1,420 commits and 303 branches were pushed and compared one by one; `main` was #500.
- `tools/land.sh BRANCH ["title" [body.md]]` replaces the GitHub PR merge. It makes the merge commit without a checkout (`git merge-tree`), pushes it to `main` with no force, deletes the pushed branch and moves the primary checkout. It still refuses a branch that hasn't passed `tools/verify.sh`. Every fetch and push is checked: the old one printed success when its last fetch failed. The title and body go in the merge commit, the record a PR used to keep. `tools/test_land.sh` tests it against a local bare repository (code not checked, docs only, a checked branch, a conflict, a refused push, no origin) and was mutation-checked; `tools/verify.sh` runs it when the landing tools change.
- `tools/ship.sh` lands through it and opens no PR. `tools/pr.sh`, which only wrapped `gh pr create`, is gone.
- `tools/ci-local.sh [--no-restart] [COMMIT]` runs what CI ran on `main`, in the `reclaimer-ci` worktree with no run folders: build, tool tests, both suites with real chunk saves, datagen up to date, the Aeronautics restart test and every restart test listed in `.github/workflows/build.yml`.
- `CLAUDE.md` rule 8 and the CI note, `HANDOFF.md` and `docs/debug-commands.md` say so. `HANDOFF.md` also no longer says Xvfb is missing.

## Decisions pending (for the owner)
- The repository has three remotes: `origin` (the forge over SSH, set up outside the sessions), `forge` (the same repository over HTTPS, from the upload) and `github` (the old home). Remove `forge` and `github`, or keep them? Nothing fetches either.
- The forge holds about 300 branches, old merged ones included, because every local branch was pushed. Prune the merged ones (as GitHub's were on 2026-10-31), or keep them as a record?

## Ideas for the owner
- A Forgejo Actions runner (`forgejo-runner`, on the Omen or the T14) would run `.github/workflows/build.yml` almost as it is: Forgejo reads `.github/workflows`. Then `tools/ci-local.sh` goes back to being a by-hand tool and CI runs on its own again.
