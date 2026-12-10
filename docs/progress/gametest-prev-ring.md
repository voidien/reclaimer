## Tools: tools/gametest.sh keeps three logs back (2026-12-10, `gametest-prev-ring`)
- `tools/gametest.sh` now moves the run before's log to `build/gametest-<suite>.log.prev`, the one in `.prev` down to `.prev2` and that one to `.prev3`, so a bench's log outlives a restart test's two halves or a verify after it. A scratch run (`VR_GAMETEST_SCRATCH`, every `tools/fault.py` run) still moves nothing, so the ring keeps the logs from before a fault chain. `docs/debug-commands.md`'s rows for the script and its test say so.
- `tools/test_gametest.sh` follows a bench log down the ring to `.prev3` and off it, with no `.prev4`.
- Fault check (`tools/fault.py "tool bash tools/test_gametest.sh"`, in the ship's hold with `--faults`), 2 of 2 caught: the `.prev2` to `.prev3` move dropped, the `.prev` to `.prev2` move dropped.
- Closes: n1201g-gametest-prev-ring
- Not seen in a client: a tool change.

## Decisions pending (for the owner)
- (Decided alone: tools.) Three copies back, as the idea named; nothing reads `.prev2` or `.prev3` yet but a person (`python3 tools/bench_report.py build/gametest-main.log.prev2`).
