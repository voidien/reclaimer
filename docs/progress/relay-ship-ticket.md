## Test fix: the relay-on-a-ship batch no longer ends with Sable still holding a chunk (2026-11-30)
- **What was left:** the full main run of 2026-11-30 (batch-leftovers-log) printed `VR_LEFT_CHUNKS after batch relay_on_a_ship:0: 1 ... deep_space chunk at 177888 2992 (sable_sub_level_loaded)`. That chunk is the spot of `RelayGameTests.aLitRelayHoldsItsShip` (177 900, 3 000), the batch's only test whose ship is ever held.
- **Why:** Sable puts a `sable_sub_level_loaded` ticket (its `PhysicsChunkTicketManager`) on every chunk a ship that a force-load ticket keeps loaded is in, refreshes it each tick, and takes it away 20 ticks after it last saw such a ship there. The test's lit Relay holds its ship (`ShipTickets.hold`), so the chunk gets that ticket. The Relay lets go when it is broken, the test removes the ship and ended 5 ticks later, as the batch's last test, so the batch ended with the ticket still on. Nothing in game code keeps it: run alone with a probe, the ticket was there at the removal plus 5 ticks (game tick 146) and gone at tick 161, by itself. The Relay's release (`RelayBlockEntity.note`, `Relays.letGo`) works, and the test already checks it.
- **The fix (test only):** after the ship is removed, the test waits 25 more ticks and asserts that Sable no longer holds the chunk (`sableHolds`, which reads the chunk's tickets through `mixin/DistanceManagerAccessor`). So that this check cannot pass by seeing nothing, the test also asserts that Sable does hold the chunk while the lit Relay holds the ship, just before the Relay is broken. No `@AfterBatch` is needed: after a failure the ticket still goes by itself 20 ticks later.
- **Tests:**
  - The batch run alone (`tools/gametest.sh main aLitRelayHoldsItsShip,aShipThatUnloadsKeepsItsRelays,aRelayAboardAShipIsWhereTheShipIs`): all 3 required tests passed, and no `VR_LEFT_*` line was logged.
  - Before, the same batch with the wait cut to one tick (the second fault below) logged the line of the full run: `VR_LEFT_CHUNKS after batch relay_on_a_ship:0: 1 newly held by a ticket that never runs out (not forced, not a player's): void_reclaimer:deep_space chunk at 177888 2992 (sable_sub_level_loaded)`.
  - `tools/fault.py`, 2 of 2 caught, each failure read:
    - `sableHolds` never finding Sable's ticket: "Sable does not hold the chunk a held ship is in, so the check after its removal sees nothing";
    - the wait after the removal cut from 25 ticks to 1: "the chunk the held ship was in is still held by Sable 30 ticks after the ship was removed".
  - `./gradlew fastTest` passes.

## Decisions pending (for the owner)
- None.
