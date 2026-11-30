## Tools: tools/stretch-status.sh says when a fault is in (2026-11-30)
- **What changed:** a worktree where `tools/fault.py` has broken code on purpose (its `.fault-backup.json` is there) is now always listed by `tools/stretch-status.sh`, marked `FAULT IN PLACE`, and a line after the list names the files it broke, so nobody reads them as the code mid-run (the owner's idea n1129d-fault-marker, kept for later on 2026-11-29 and built now on the briefing's "the Later debug tools we would use"). The guard warning on a Read of such a file, the idea's second half, is not built: it is a change to `tools/claude-mods/`, for a PR of its own with a mods row. The status test's CI line also accepts `overdue`, which `tools/ci_due.py` says once a run is an hour late: it failed on every run while one was.
- Closes: n1129d-fault-marker
- **Tests:** `tools/test_stretch_status.py` `FaultInPlace` (a backup naming two files marks this worktree and names both; none, no banner), with the backup under a name of its own (`VR_FAULT_FILE`), so a real run's file is never touched.
- **Fault checks (`tools/fault.py`):** the mark never set (`if false`): caught, the marked-worktree test failed.

## Ideas for the owner
- (n1129o-guard-fault-read-warning) **The guard warns on a Read of a file `tools/fault.py` has broken:** the other half of n1129d-fault-marker, left out of the status PR because it is a change to `tools/claude-mods/` (a mods row, and the patch to the T14). Why: the status banner is seen only by whoever runs the status; a reviewer or agent reading the file mid-run would be told at the read.

## Decisions pending (for the owner)
- None.
