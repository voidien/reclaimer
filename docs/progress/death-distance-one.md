## 2026-11-19: the death screen says "1 block from here"
**What:** seen in the death-charges client look (2026-11-19): a core one block away read "1 blocks from here".
- Closes the known issue "The death screen's distance has no singular".

**Built:** `RespawnCards.distanceKey` picks `screen.void_reclaimer.respawn.distance_one` ("%s block from here") for one block and the old key otherwise; `DeathScreenCores` uses it for core and shell cards alike.

**Tests:** `RespawnCardsTest.oneBlockAwayReadsInTheSingular`.
Seen to fail: `tools/fault.py`, 1 of 1 caught: `distanceKey` always the plural key: "expected: <screen.void_reclaimer.respawn.distance_one> but was: <screen.void_reclaimer.respawn.distance>".

Not seen in a client: a lang key chosen by a tested pure function; the card line itself was seen in the death-charges look.
