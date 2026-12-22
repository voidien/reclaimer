## 2026-12-22: The guard lets a syntax check of a heavy script pass (`guard-lighter`)
- The owner's Build it (`n1221j-idea-guard-lighter`). The guard read `bash -n FILE` as running FILE, so checking a batch script that names `tools/verify.sh`, or saving one and checking it in the same command, was refused as a second heavy job. All the refusals of this kind in the last three days came from that one reading. A shell whose options make it only parse its script (`-n`, `-o noexec`) now counts as running nothing (`onlyChecksSyntax`, `reclaimer-guard` 0.9.4).
- Still refused: the script itself, a check undone by a later `+n`, `bash -i -n` (an interactive shell ignores `-n`), and a script saved, checked and then run. `tools/gametest.sh --help` also stays refused: the script has no help and would start the tests.
- The owner's row: `n1221j-idea-guard-lighter` (Build it).
- Tests: a new guard test, four new refusals; the guard's 42 tests pass, its 1,592 hidden forms among them.
- Seen to fail: the new rule taken out, `+n` ignored, and `-i` ignored, each caught by the new test.
- Not seen in a client: a Claude Code mod only. Each machine needs `tools/install-mods.sh` and a restart of Claude Code for it.
- Known issues: none.

Mods row: n1222y-da-guard-lighter
