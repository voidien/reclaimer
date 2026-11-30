## Tools: the guard warns Claude after it reads a file tools/fault.py has broken on purpose (2026-11-30)
- **What changed:** the owner's "Build it" on row `n1129o-guard-fault-read-warning` (2026-11-30). `reclaimer-guard` 0.6.0 (`tools/claude-mods/reclaimer-guard`): a Read of a file `tools/fault.py` has broken on purpose for a check, or a shell command naming one (each word of each part of the command, resolved where that part runs), runs as before and is followed by a warning only Claude sees: the file is broken on purpose right now, what was read is the fault and not the code, read it again once the check has put it back. A fault in place is found by the worktree's `.fault-backup.json` (the list `tools/fault.py` writes before it breaks anything, and removes once it has put it back); a path in it may be absolute or the worktree's own. Up to four worktrees are looked in for one call. No refusal changed. `/guard` lists the new warning; `docs/machine.md` says so.
- **Test:** `guard.test.ts`, "reading a file tools/fault.py has broken on purpose warns Claude after the read, and reading any other does not": a Read, `sed -n`, `grep` and `cat` of the broken file warn (two at once named together); the same path in another worktree, another file in the same one, a file outside the project, and the file once put back (or with a backup that is not JSON) say nothing. `claude plugin test`: 31 pass.
- **Fault check (by hand, `claude plugin test` is not a `tools/fault.py` target):** the match in `faultedOf` made never true: the new test failed ("Received: \"\""), 30 pass; put back, 31 pass.
- **The T14:** offline. Once it pulls main, `tools/install-mods.sh` installs 0.6.0 there; its session reports its `claude plugin test` count back (memory t14-mod-sync).

Mods row: n1130w-da-mods-guard-fault-read: the guard warns Claude after it reads a file tools/fault.py has broken on purpose (0.6.0).

Not seen in a client: a tool, not the game.

## Decisions pending (for the owner)
- None.
