## Ships: a Helm takes only a seat taken on its own vessel (2026-11-30)
- **What changed:** the fix of known issue `restored-seat-reused-plot`. A seat saved with its pilot names the vessel it was taken on, and its own tick already dropped it once another vessel had that plot (`HelmSeat.follow`); but `HelmSeats.of`, which a Helm asks for a seat restored from a save, matched by the Helm's place alone, so in the tick a returning pilot came back, a Helm of the vessel Sable had since given the plot took that seat and its rider as its own pilot. Now the lookup also asks the seat whether the vessel at the place is still its own (`HelmSeat.onItsVessel`, which the seat's own tick now uses too).
- **Tests:** GameTest `BlackHoleAwayGameTests.aSeatFromAVesselThatWentIsNotTheHelmsOfTheNextOne` (a seat at a vessel's Helm naming another vessel, a player in it: the Helm has no pilot, and seats its own beside it), in a batch of its own (`helm_seat_vessel`).
- **Known issue fixed:** `restored-seat-reused-plot` (file deleted).

Not seen in a client: no text, and a seat restored into a reused plot is hard to make in a game by hand.

## Decisions pending (for the owner)
- None.
