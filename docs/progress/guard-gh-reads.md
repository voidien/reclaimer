## Tooling: the guard lets gh read GitHub, the forge's mirror (2026-12-09, guard-gh-reads)

- The owner set a Forgejo push mirror of the forge to `github.com/voidien/reclaimer` on 2026-12-09 (GitHub's pull-request rule on `main` taken off for it), so GitHub Actions runs `.github/workflows/build.yml` on every push, and logged `gh` in. On the owner's Keep in the session ("yes narrow it", row n1209a-github-guard), `reclaimer-guard`'s rule `github` now lets through only the `gh` reads: `gh run list|view|watch|download`, `gh workflow list|view`, `gh auth status`, and `gh api` with GET (a field or `--input` without `-X GET` is a POST, so it stays refused). Every other `gh` call (`gh pr list` included), and every git push, fetch, pull, clone or remote change naming GitHub, is still refused; the refusal's reason says GitHub is a mirror now.
- Tests: `guard.test.ts` gains "gh may read GitHub ..." (8 reads pass, 9 other calls refused); `refusals.ts` gains five entries that must stay refused (`gh api -X POST`, `gh api -f`, `gh run rerun`, `gh pr create`, `git fetch` from GitHub). `claude plugin test tools/claude-mods/reclaimer-guard/`: 38 pass. `python3 tools/mods_refusals.py`: ok, 82 refusals held, none taken out or changed.
- Docs: `docs/machine.md` (the mirror, `gh`, the narrowed rule). The guard is 0.8.0.
Mods row: n1209b-da-guard-gh-reads (the owner's Keep of n1209a-github-guard: narrow it)
- Known issues: the guard's hidden-forms test runs close to its 5 s limit under load (timed out once of four runs here); a file in `docs/known-issues/`.
- Not seen in a client: a tool change.
- After landing: `tools/install-mods.sh` so the running guard takes it.

## Decisions pending (for the owner)

- None.
