## Tests: the Vessel Sensor and Uplink Seat tests remove their held decks (2026-11-30)
- **What changed:** two batches left ships named "Held deck" loaded for the rest of the run, as the new after-batch lines showed.
  - **The Vessel Sensor tests** (`CCVesselSensorGameTests`, batch `cc_vessel_sensor`): `aVesselSensorListsTheVesselsAroundItNearestFirst` built three decks around its sensor (at x 521394, 521412 and 521400) and never removed them. It now removes all three when it ends and checks that no ship is left within 40 blocks of its sensor. `aListeningVesselSensorTellsOfVesselsComingAndGoing` already removed its two decks as part of the test, and now runs the same check at its end. A new `@AfterBatch` for `cc_vessel_sensor` removes any ship left near either test's sensor, so a failed test's decks do not stay loaded either.
  - **The Uplink Seat test** (`UplinkSeatGameTests.aSeatOnAShipThatTurnsTurnsTheBodyLinkedFromIt`, default batch, x 153300) never removed its deck. It now removes it at the end and checks that no ship is left within 40 blocks. The test also moves its deck 20 blocks, and a moving ship makes Sable put its own `sable_sub_level_loaded` ticket on the chunks it passes through. Sable takes that ticket away 20 ticks after the ship last held the chunk, counting the ticks itself, so the game's ticket type has no timeout. A test that ended on the tick it removed the deck therefore left those 6 chunks held when its batch ended (the batch's `VR_LEFT_CHUNKS` line). The test now waits 25 ticks after the removal and checks that Sable holds none of those chunks any more. This is not a game bug: the ticket ends by itself.
  - `HeldDecks` gets three small helpers for this: `shipsNear` and `removeShipsNear` (ships within a reach of a spot), and `shipHeldChunksNear` (chunks Sable still holds for a ship near a spot).
  - The default batch gets no `@AfterBatch`: there can be only one per batch name, and the default batch is shared by every class. If the Uplink Seat test fails, its deck stays loaded until the run ends. A failed run is red anyway, and `tools/gametest.sh` removes saved ships when the next run starts.
- **Tests:** test only.
  - `tools/gametest.sh main CCVesselSensor,aSeatOnAShipThatTurns`, before the fix: 4 passed, with these lines:
    - `VR_LEFT_SHIPS after batch cc_vessel_sensor:0: 3 new still loaded (3 in all): Held deck 521394 ...; Held deck 521412 ...; Held deck 521400 ...`
    - `VR_LEFT_CHUNKS after batch defaultBatch:0: 6 newly held by a ticket that never runs out ...: void_reclaimer:deep_space chunk at 153280 1984 (sable_sub_level_loaded); ...`
    - `VR_LEFT_SHIPS after batch defaultBatch:0: 1 new still loaded (1 in all): Held deck 153300 ... at 153321 301 2001`
  - The same run after the fix: 4 passed, and no `VR_LEFT_*` line at all.
  - `tools/fault.py`, four faults, each caught:
    - The Uplink Seat test without `deck.remove(space)` fails with "the test left 1 ships by its deck: [Held deck 153300]".
    - The Uplink Seat test without the 25-tick wait fails with "Sable still holds 6 chunks by the removed deck".
    - The listening test without the removal of its second deck fails with "the test left 1 ships by its sensor: [Held deck 526012]".
    - The listing test without its three removals fails with "the test left 3 ships by its sensor: [Held deck 521394, Held deck 521412, Held deck 521400]". That run's log has no `VR_LEFT_SHIPS` line, so the batch's `@AfterBatch` removed the decks the failed test left.

## Decisions pending (for the owner)
- None.
