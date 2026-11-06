## Fix: a Station Core's id is kept through a save
- **Found** while fixing the Backup Core's id (`docs/progress/backup-core-ships.md`): `StationCoreBlockEntity` saved its id under "id", the key a chunk's save (`saveWithFullMetadata`) writes the block entity's type to, so the type overwrote it and every load made a new id. The id is meant to be stable for the station list and the HUD, and the Station Anchor builds on it.
- **Fix:** saved as `station_id`; an "id" that is a UUID (where one ever survived) is still read.
- **Test:** `StationCoreGameTests.aCoreKeepsItsStationIdThroughASave`: a core saved as a chunk saves it and loaded again has the same id.
- **Fault checked:** the id saved under "id" again: caught (the type came back in its place).
