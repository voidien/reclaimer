## Tools: mp.sh check-held-loop counts check-held's pull backs over many runs (2026-12-12, check-pullback)

- `tools/client-test/mp.sh check-held-loop N [--out DIR] [--min-free GB] [check-held's options]` (`check_held_loop.py`) runs `check-held` N times, keeps each run's output, the server's recording, the server log and both clients' recordings under `DIR/run-NN/`, and prints a line per run with each player's pull backs (vanilla's "moved too quickly" and "moved wrongly" from the server recording, the mod's speed check from its `ServerFlightHandler.pullBack` teleports, the server log as a cross-check), each of Dev's pull backs with Dev's last Sable track, hold, release and teleport ticks before it, and a total (also in `DIR/summary.txt`). It waits before a run while under 6 GB is available. Listed in `docs/debug-commands.md`.
- Run 10 times for known issue `mp-sable-carried-pullback`: Dev pulled back in 7 of 10 runs (14 pull backs), Tester2 in none; the known-issue file now says what carried Dev (the speed Sable's client left it with on leaving a moving deck, kept in zero gravity past the ship-leave grace's window). Recordings in `~/Projects/reclaimer-audit/solo-1212c/check-pullback/loop1/`. No gameplay code changed.
- Not seen in a client: no text a player reads.
- Tests: `tools/test_check_held_loop.py` (scoring per player, the log cross-check, what carried Dev, the run and total lines, reading check-held's output); `tools/fault.py`: 3 of 3 faults caught (the speed check left out of the count, Sable tracks left out of the carry line, any teleport counted as a speed check). Run by `tools/verify.sh` and the GitHub workflow.
- Ref: `check-pullback`.

## Decisions pending (for the owner)
- (n1212c-da-check-pullback) A debug tool, decided alone: `mp.sh check-held-loop N` reruns `check-held` N times and counts both players' pull backs per run from the server's recording, keeping every run's recordings. Options: Keep (recommended) / Undo it.
