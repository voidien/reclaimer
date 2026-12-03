## Debug: a crash report names the build's commit (2026-12-03, crash-report-commit)
- From row(s): n1201c-debug-commit (answered Later; built under the standing yes for read-only debug aids when a stretch runs out of approved work, owner 2026-11-16: the UI redo's next step, the Control Panel, waits on its calls `n1203d-cp-*`)
- Closes: n1201c-debug-commit
- **Why:** the shown version stays 0.1.0 for a long time, and only the startup log line named the commit (`BuildStamp`, 2026-12-01), so a crash report sent on its own did not say which build crashed.
- **What changed:** `VoidReclaimer`'s constructor registers one line with FML's `CrashReportCallables`, which the crash report's system details read: `Void Reclaimer build: 0.1.0 (commit 0e214ce62)` (`BuildStamp.CRASH_LABEL`, `BuildStamp.crashLine`); a dev run says `(commit dev)`. `docs/toolchain.md`'s build stamp paragraph says so. The idea's "a debug readout too" is the startup log line, already there; no new command.
- **Tests:** `BuildStampTest.theCrashReportsLineNamesVersionAndCommit`; `DebugReadoutGameTests.aCrashReportNamesTheBuild` finds exactly one crash callable under the label, active, saying the mod's version and "dev".
- **Seen to fail:** 2 of 2 faults caught, each failure read (`tools/fault.py`): the line's commit always "dev" (the unit test), and the registration taken out (the GameTest: "a crash report has 0 lines labelled Void Reclaimer build").
- Not seen in a client: a crash report's text, read through the GameTest.

## Decisions pending (for the owner)
- (n1203e-da-crash-report-commit) Decided alone (a debug aid): a crash report's system details carry "Void Reclaimer build: VERSION (commit HASH)", built from an idea answered Later under the standing yes for read-only debug aids. Why: a crash report sent alone then names its build; it reads only the jar's manifest, already read at startup.
