## Tools: `heavy.sh --queue` says when the holder still waits for the Android build (2026-12-18, queue-android-wait)

From the debug-tools backlog (n1201d-queue-android-wait, approved Later; built under the standing yes for read-only debug tools at a stretch's end, with no approved work left).

- `tools/heavy.sh --queue`: under the `lock:   HELD …` line, a holder whose job shell is still in the wait for the Android build (an Android build runs and the shell's child is that loop's `sleep 15`) gets `waiting for the Android build in the other session: its command has not started`, so a long hold there is not taken for a slow job. Read only, as before. Listed in `docs/debug-commands.md`.
Tests: `tools/test_heavy.sh` starts a stand-in Android build, checks a holder in the wait says so and runs once the build ends, and checks a holder running its own command, with a stand-in build up, does not. Two faults, 2 of 2 caught, each by its own check: the child never taken for the wait's sleep, and any child taken for it.

Closes: n1201d-queue-android-wait
Not seen in a client: a tool only.
Left: a job wrapped in more shells than the one heavy.sh starts is read the same way (only the job shell's direct child is looked at); `heavy.sh`'s own `pgrep -f` for the Android build still matches any process whose command line holds that text, a Claude shell included (an idea row).

## Decisions pending (for the owner)
- None.
