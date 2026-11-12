## Tests: the Backup Core waiting line aboard ships (approved idea i138, 2026-11-12)

The reviewer asked for four tests of the waiting line (`BackupCores.admit`). Two were already there (`BackupCoreGameTests.theLineJoinsInOrderAndAGoneCoreLeavesIt`: a gone waiting core leaves the line, two waiting cores are taken in order). This adds the two that need a ship. Tests only (`StationGameTests`, the aero suite).

- **`aWaitingBackupCoreKeepsItsPlaceWhileItsShipIsUnloaded`**: a core aboard a ship is put in line with room on the list while its ship is unloaded; offered the slot, it neither joins (nothing can be read there) nor leaves the line; once the ship is back it joins.
- **`aWaitingCoreDoesNotTakeTheSlotOfACoreBuiltIntoAStation`**: a full list, one of its cores on a station's hull, and a fourth core waiting. The station is assembled (a real Sable assembly) and set down again (`StationAssembly.disassemble`); 50 ticks after each, the moved core has its slot (aboard, then in the world) and the fourth still waits: `ADMIT_DELAY_TICKS` (40) covers both moves. Then a listed core is broken and the fourth joins.
- The idea's line is gone from `docs/approved-ideas.md`.

**Seen to fail:** 3 of 3 faults caught (`tools/fault.py`, each in `BackupCores`): `admit` not skipping a core aboard an unloaded ship ("the waiting core left the line while its ship was unloaded"); `ADMIT_DELAY_TICKS` at 0 ("built into the station: the core lost its slot; the fourth core is not waiting", so the wait is what keeps a moved core's slot); `admit` not stopping at a full list.
