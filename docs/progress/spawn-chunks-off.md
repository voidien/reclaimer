## World: a new world starts with no Overworld spawn chunks (2026-12-16, spawn-chunks-off)
- **Why:** the pack profile of 2026-12-16 (`~/Projects/reclaimer-audit/pack-profile-1216/RESULTS.md`, "Server tick per dimension") found the Overworld, which no player ever spawns in, ticking its spawn chunks: 0.19 to 0.21 ms a tick, 0.08 to 0.11 with `spawnChunkRadius 0`. The owner's answer the same day: yes, for new worlds.
- **What changed:** `space/SpawnChunks` sets the game rule `spawnChunkRadius` to 0 when a world is created (NeoForge's `LevelEvent.CreateSpawnPosition`), only where it still has vanilla's default 2: a value set on the create-world screen stays, and an existing world is never changed. `/gamerule spawnChunkRadius 2` puts the spawn chunks back. The GameTest server keeps vanilla's, as its tests are laid out near the Overworld's spawn.
- **Tests:** `SpawnChunksGameTests.aNewWorldDropsItsSpawnChunksButKeepsAChosenRadius`, on copies of the rules: the default goes to 0, a chosen 5 stays.
- Not seen in a client: no text a player reads; `SpawnChunksGameTests` checks the rule on fresh game rules, and only a newly made world is touched.

## Decisions pending (for the owner)
- (n1216e-da-spawnchunks-keep-chosen) Decided alone: a `spawnChunkRadius` changed on the create-world screen is kept (only vanilla's default 2 goes to 0), and the GameTest server keeps vanilla's: a player who asked for spawn chunks gets them, and the tests near spawn keep loading as before.
