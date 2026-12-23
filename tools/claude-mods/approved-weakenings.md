# Approved weakenings of the mods' refusals

A mod change that removes or weakens a refusal waits for the owner's Keep on the Running Decisions page (`CLAUDE.md`, workflow rule 11). After the Keep, one line here for each refusal `tools/mods_refusals.py` names, with the row's id:

    - ROW-ID: MOD/REFUSAL-ID

- n1209l-da-guard-gh-workflow-run: reclaimer-guard/github-gh-workflow-run
  (The owner asked for it in the session of 2026-12-09, moving the full CI to the GitHub mirror: `gh workflow run build.yml` on main, at most `-f seed=N`; no listed refusal was removed, and three new entries hold what stays refused.)

n1209m-guard-precheck (no line above: `tools/mods_refusals.py` named no refusal, so none is approved here, and a later change to one still waits for its own Keep): the owner's Keep of 2026-12-09 lets `tools/ship.sh --precheck` with its three arguments, and a running precheck with the fastTest it starts, pass the "one heavy job" rule. Four new entries in `refusals.ts` hold what stays refused: the flag after a chain, in a quoted title, as the subject of a three-argument ship, and the precheck in the primary checkout.

n1213c-idea-guard-worktree-q (no line above: `tools/mods_refusals.py` named no refusal): the owner's Build it of 2026-12-14 lets `git worktree add` with `-q` before or after `-b NAME` reach its real path, which the guard had read as NAME and refused as an add inside the primary checkout. An add whose path is inside it is still refused, `-q` or not (two new tests).

n1221j-idea-guard-lighter (no line above: `tools/mods_refusals.py` named no refusal): the owner's Build it of 2026-12-22 lets a shell's syntax check (`bash -n FILE`, `sh -n`, `-o noexec`) of a script that names a heavy job pass, since it runs none of it. Four new entries in `refusals.ts` hold what stays refused: the script run after its check, a check undone by `+n`, an interactive shell, which ignores `-n`, and a script saved, checked and run in one command. `tools/gametest.sh --help` and the like stay refused: those scripts have no help and would start their job.

n1222z-idea-guard-tool-tests (no line above: `tools/mods_refusals.py` named no refusal): the owner's "Yes, let that one through" of 2026-12-22 lets `tools/verify.sh tools`, which runs every tool's own test and no build, datagen or game, pass the "one heavy job" rule, and a running one is no clash for `tools/heavy.sh`. Four new entries in `refusals.ts` hold what stays refused: `tools all`, a second verify after it, a mode the guard can't read, and the primary checkout.

- n1222k-idea-guard-test-split: reclaimer-guard/the-test-that-holds-the-hidden-list
  (The owner's Build it of 2026-12-23: the one test that tried every hidden command in five seconds is four tests, each with every fourth entry. The list in `hidden.ts` is untouched, every entry is still tried, and each part checks how many it has.)
