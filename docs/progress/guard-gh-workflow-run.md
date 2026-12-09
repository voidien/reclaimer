## Tooling: the guard lets a session start the full CI on the GitHub mirror (2026-12-09, guard-gh-workflow-run)

- The owner moved the full CI to the GitHub mirror's Actions in the session of 2026-12-09 ("I want to move the full ci to GitHub ... Narrow the guard down so you can use gh run workflow"). `reclaimer-guard`'s rule `github` now lets one write through besides the reads: `gh workflow run build.yml` (or `Build`) with, at most, `-R`/`--repo voidien/reclaimer`, `-r`/`--ref main` and one or more `-f`/`-F`/`--field`/`--raw-field seed=DIGITS`. Any other workflow, ref, field, flag or extra word is refused, as are `gh run rerun`, `gh run cancel` and `gh workflow enable`.
- Tests: "gh may read GitHub ..." in `guard.test.ts` moves `gh workflow run build.yml` from the refused calls to the allowed ones, with 3 more allowed shapes, and gains 10 refused ones (another branch, another workflow, another field, a `$(...)` seed, `--json`, two workflows, another repo, no workflow, `gh workflow enable`). `refusals.ts` gains three entries that must stay refused: another branch, another workflow, another field. `claude plugin test tools/claude-mods/reclaimer-guard/`: 39 pass. `python3 tools/mods_refusals.py`: ok, 85 refusals held, none taken out or changed. Fault (any ref allowed) caught by both tests.
- `tools/claude-mods/approved-weakenings.md` names the owner's yes (n1209l-da-guard-gh-workflow-run), though no listed refusal was removed.
- Docs: `docs/machine.md` (the one write). The guard is 0.9.0.
Mods row: n1209l-da-guard-gh-workflow-run (the owner's ask of 2026-12-09)
- Not seen in a client: a tool change.
- After landing: `tools/install-mods.sh` so the running guard takes it.

## Decisions pending (for the owner)

- None.
