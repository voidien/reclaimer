## 2026-11-19: the death screen says "1 block from here"
**What:** seen in the death-charges client look (2026-11-19): a core one block away read "1 blocks from here".
- Closes the known issue "The death screen's distance has no singular".

**Built:** `RespawnCards.distanceKey` picks `screen.void_reclaimer.respawn.distance_one` ("%s block from here") for one block and the old key otherwise; `DeathScreenCores` uses it for core and shell cards alike.

**Tests:** `RespawnCardsTest.oneBlockAwayReadsInTheSingular`.
Seen to fail: `tools/fault.py`, 1 of 1 caught: `distanceKey` always the plural key: "expected: <screen.void_reclaimer.respawn.distance_one> but was: <screen.void_reclaimer.respawn.distance>".

Client look (2026-11-19, the stretch's client pass): dying 1 block above a Backup Core (at 1.5 65.5 0.5, the core at 1 64 0), its card read "1 block from here"; at 1.67 blocks it read "2 blocks from here".
