## 2026-12-22: The tool tests run without waiting in line (`guard-tool-tests`)
- `reclaimer-guard` 0.9.5 lets `tools/verify.sh tools` run beside a heavy job (the owner's "Yes, let that one through" on row n1222z-idea-guard-tool-tests): it runs every tool's own test and no build, datagen or game. A running one is no clash for `tools/heavy.sh` either.
- Refused as before: any other verify, `tools` with a second word after it, a mode the guard can't read (`$MODE`, a glob, a substitution), and any verify in the primary checkout.
- Tests: two in `guard.test.ts`, four new entries in `refusals.ts`; `tools/mods_refusals.py` names no refusal weakened.
- Seen to fail: four faults, all caught: the exception gone, a second word let through, a running tool-tests job read as heavy (the guard test each), and a word the guard cannot read let through (the precheck test beside it, which shares that code).
- Known issues: none.
- Not seen in a client: nothing in the game changes.
- Mods row: n1222z-idea-guard-tool-tests
