## Tests: bay-save-reload, a repaired vessel stays let go through a real reload (`bay-save-reload`)

- `BaySaveGameTests.aRepairedVesselStaysLetGoThroughARealReload`: a deck repaired by its bay and let go, then the deck and the bay's chunk unloaded and loaded again for real (`VesselReloads`, whose chunks the harness now saves, chunk-reload-keep): the bay loaded from its chunk is a new block entity, formed, reads `DONE` and holds nothing. The real case bay-save-done's Sable-only unload and hand tick stood in for, and the "Left:" line of chunk-reload-keep. Its own batch (`bay_save_real_reload`) with an `@AfterBatch` cleanup; spot 1,554,000 (`tools/gametest_spot.py`).
- Tests: the new GameTest passes; faults (the bay's load dropping its let-go set, its done set, and the harness not keeping the chunk) in the ship log.
- Not seen in a client: test only.
- Ref: bay-save-done (2232f37a3), chunk-reload-keep.
