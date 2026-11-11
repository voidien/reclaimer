## Tools: a restart test deletes its world when it ends
- `tools/restart-test.sh` deleted the suite's world only before a run. A restart test saves its chunks for real, so one whose second half failed before its cleanup left what it built on disk for the next plain run.
- Seen on 2026-11-11 (T14): the fault check on `aPulseHoldsItsSectorOverARestart` made the second half fail, as it should; the pulsing Spire it left at (20, 200, 300) claimed sector 14 when its chunk loaded, and five `SpireCostGameTests` failed in the next `tools/verify.sh` ("did not start", `SECTOR_BUSY`). Deleting `run/world` made them pass.
- Now the world is deleted when the run ends too, pass or fail, and the script exits with the second half's result. `VR_KEEP_RESTART_WORLD=1` keeps the world, to look at what a failed run left.
- The `gametest` skill said the next plain run "starts on a fresh world too"; that is now true. `docs/debug-commands.md` says the same.
- Tests: `bash -n`; a restart test run by hand leaves no `run/world` and exits 0.
