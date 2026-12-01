## Tools: the run console shows INFO with a -PdebugLog switch, and each heavy job prunes old Gradle daemon logs (2026-12-01)
Answers n1201a-k-debug-console (both boxes: "Console to INFO with a switch for DEBUG" and "Also prune daemon logs older than 7 days on each heavy job").
- **Why:** `build.gradle` set `logLevel = DEBUG` for every run (client, GameTest, data). 86% of a Gradle daemon log's lines were the game's DEBUG lines, and the daemon logs had filled 17 GB by 2026-11-30, when the old ones were cleared by hand; nothing removed them, so the folder would fill again.
- **What changed:**
  - `build.gradle`: the console level is INFO, or DEBUG with `-PdebugLog`. NeoForge's own log4j2 file appender still writes every DEBUG line to the run's `logs/debug.log` (its level is `forge.logging.debugFile.level`, default debug; checked in FML 4.0.45's `log4j2.xml`), so nothing is lost; only the console, and so `build/gametest-*.log` and the daemon's log, gets smaller.
  - `tools/gametest.sh`: `VR_DEBUG_LOG=1` passes `-PdebugLog`, for a run whose log should show the DEBUG lines again.
  - `tools/heavy.sh`: before each job takes its ticket, it deletes `daemon-*.out.log` files older than 7 days under the Gradle daemon folder (`$GRADLE_USER_HOME/daemon/<version>/`), and nothing else there. `VR_HEAVY_DAEMON_LOGS` moves the folder for a test, and an empty value skips the prune. It never fails the job.
  - The gametest skill says where the `[ships]` join and leave lines are now (`ship/ShipLog` logs them at debug level): in `run/logs/debug.log`, or on the console with `-PdebugLog`. `docs/debug-commands.md` lists the switch.
- **What reads the console:** every marker a tool greps for (`VR_LEFT_`, `VR_TEST_TIME`, `VR_WATCHDOG`, `VR_RESTART_`, `VR_WARM`, `VR_FILTER_NO_MATCH`, "failed in game tick") is logged at INFO or above, so the tools see the same lines as before.
- **Tests:** `tools/test_heavy.sh` gained four checks: an 8-day-old daemon log is pruned, a 2-day-old one stays, the daemon's `registry.bin` stays however old, and a missing folder does not fail the job. The test sets `VR_HEAVY_DAEMON_LOGS=""` for its other jobs so it never prunes the machine's own logs.
  - Faults (`tools/fault.py`, tool runs), 2 of 2 caught: `-mtime +7` made `+70` failed "a daemon log older than 7 days is pruned (expected no, got yes)"; dropping the `-name 'daemon-*.out.log'` filter failed "the daemon's registry stays, however old (expected yes, got no)".

## Decisions pending (for the owner)
- None.
