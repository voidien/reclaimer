## 2026-12-23: a wreck's heavy part no longer takes the place of its hidden cache (`heavy-part-spares-cache`)
- A great ark's heavy machine part could stand on the very spot of its crawlspace's locker, and the hidden loot was never there (about 1 of 240 great arks with a crawlspace). Now such a part goes to another place on the floor (`HeavyParts.spots`).
- Only wrecks where the two met change; every other wreck is block for block what it was (`WreckAsBeforeGameTests`, unchanged). In a world that has such a wreck, chunks already made stay as they are: a locker that was missing there does not come back.
- Tests: `HeavyPartsTest.aPartNeverTakesTheCachesSpotAndTheOthersStayWhereTheyWere`.
- Seen to fail: 2 of 2 faults (a part may take the cache's spot; the spot left out before the draw, which moves the parts of wrecks that never met it).
- Not seen in a client: worldgen data, no new look.
- Known issues: `wreck-locked-room` is fixed.
