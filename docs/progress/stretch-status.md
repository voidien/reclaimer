## tools/stretch-status.sh: where things stand in one command (2026-11-16)
From the owner's answer `b1116-tools` (the Next Stretch Calls page): a fresh conversation's first command, in place of the `date; git fetch; git log; git status` chain each one built by hand. It prints the time, main's head, the full-CI line and count from main's `HANDOFF.md`, this worktree and any other with changes or commits not on main (the rest counted: 27 of 28 today), the heavy jobs running (Gradle, the test client, the heavy scripts) with their folders, and whether `tools/heavy.sh`'s lock is held. Read only; it fetches origin first.

- **Tests:** `tools/test_stretch_status.py` (2): main, the count and this worktree are named and a free lock says so; a held lock says HELD. With the lock check broken, the second fails.
- `docs/debug-commands.md` lists it; `HANDOFF.md` says a fresh conversation starts with it.
