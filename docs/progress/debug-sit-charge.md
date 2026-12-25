## 2026-12-25: debug sit takes the nearest ship, and debug charge fills a Jump Drive (`debug-sit-charge`)
The owner's "Build it" on the agent board (`q-bmkyk`): both commands misled the test flights of 2026-12-24.
- `debug sit` (and `debug sit station`) took the first chair of whichever ship Sable named first within 64 blocks. It now takes the nearest one, measured where the chair flies (`HelmSeats.sitNearest`).
- `debug charge` gave a Jump Drive one tick's charge rate, as every call in a tick counts together. It now fills it at once (`JumpDriveBlockEntity.fillForDebug`, called by nothing else).
- Tests: `DebugReadoutGameTests.debugSitTakesTheNearestHelm` and `debugChargeFillsAJumpDriveAtOnce`. Faults (`tools/fault.py`): 2 of 2 caught (the chairs in no order; the drive filled as any block is).
Not seen in a client: debug commands, checked by their tests.
