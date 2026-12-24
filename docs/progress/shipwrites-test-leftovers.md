## 2026-12-24: the test of `debug shipwrites` allows for what other tests left waiting (`shipwrites-test-leftovers`)
- `aNewShipIsListedAsWaitingAndThenAsWritten` failed in one full run: a write takes everything that waits, a chunk an earlier test left could not be written yet, so the write that put the ship on the disk was marked "NOT all written" and the whole one five seconds later no longer named the ship, which was all the test looked for. It now takes the first whole write since the one that names the ship, and has 1200 ticks for it. The game's code is as it was.
- Tests: both old faults still caught; with the first write made to end short, as in the red run, the test passes.
Not seen in a client: a test only.
