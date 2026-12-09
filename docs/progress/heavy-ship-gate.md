## Tooling: a heavy batch holds the lock across a look, its faults and the ship, behind a go file (2026-12-09, heavy-ship-gate)

From n1209i-hud-ship-gate (the owner, 2026-12-09: Build it). Builds on `heavy-batch` (0c7674f65), which covered the one hold; this adds the wait between the look and the landing.

- A batch step `go GOFILE [MINUTES]` (in `tools/heavy.sh --batch FILE`) holds the batch until GOFILE exists: the agent reads the look the step before took, then touches GOFILE to go on to the faults and the ship, or writes `stop` in it to end the batch there (status 1, naming the steps not run). GOFILE is read from heavy.sh's folder, polled every 2 s and removed once read, so the next gate starts shut. The wait is capped: MINUTES defaults to 10 and may be 1 to 10; with no go by then the batch stops with status 4 and says to queue the rest again, so an idle lock never blocks the other lanes long. A malformed go step is refused before a ticket, as other bad files are. A step starting with the word `go` is always the gate.
- Tests: `tools/test_heavy.sh`: the gate holds the batch until the file is there, says what it waits for, then goes on and uses the file up; `stop` ends the batch; no go in time stops it with status 4; five malformed go steps are refused.
- Seen to fail: `tools/fault.py`, 4 of 4 caught (the go file kept; no stop at the time limit; `stop` ignored; an 11-minute wait let through). The last one first hung the check for its 11 minutes; the malformed-step checks now wait one second, so a fault fails them at once.
- Docs: `docs/debug-commands.md` (the `--batch` row), the runner's header.
- Not seen in a client: a tool change.

## Decisions pending (for the owner)

- n1209m-da-batch-go-gate (decided alone): the gate is a `go GOFILE [MINUTES]` step, default and cap 10 minutes, `stop` in the file ends the batch, the file is removed once read; why: the row asked for a go file with about a 10-minute cap, and a used-up file cannot open the next batch's gate by mistake.
