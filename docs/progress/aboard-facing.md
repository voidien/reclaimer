## aboard-facing: a body left on a parked ship turns with it (2026-11-28)

The known-issues sweep (the owner, 2026-11-28: worst for a player first, one branch per issue). A body left on a parked ship through its own Uplink rode the ship's moves, but kept the facing it had in the world: after the ship turned it woke facing another way along the deck, and its mirror stood turned against the deck meanwhile.

- **`LinkState.Aboard` keeps the facing in the ship's frame** (`facing`, a unit vector, saved with the link as `facing`). It is read leniently, so a facing that can't be read costs only the facing, and a link saved before the field has none and keeps the facing it had in the world, as before.
- **`link/AboardFacing`** (new, pure math): the game's yaw and pitch as a look, into a ship's frame and back out by its pose this tick. Its pitch is held within 89.5 degrees, since a look straight up or down names no yaw and a body left so would never turn (the review).
- **`BodyUplink`.** `leftOn` keeps the facing when the body is left aboard. `ride` turns the link's place to the facing by the ship's pose each tick, and the mirror with it, whenever the ship turned by more than half a degree or moved (`Links.homeCarriedTo` now takes the yaw and pitch). Waking already uses the place's yaw and pitch.
- **Left as it was, and narrowed in `docs/known-issues.md`:** after a roll or pitch the body still wakes standing up as the world is, not as the deck is (holding it to the deck on waking would fix it), and it wakes at rest.
- **Tests.**
  - `AboardFacingTest` (unit, in `fastTest`): the look is the game's own; a ship that doesn't turn leaves the facing; a quarter turn takes 90 off the yaw, and a pitch over changes the pitch; a body left looking straight down or up still turns with the ship; a turn is counted the short way round.
  - `LinkStateTest` (unit): the facing goes through a save, one from before the field reads empty, one that can't be read costs only the facing, and a turning carry keeps the rest of the link.
  - `UplinkModuleGameTests.aBodyLeftOnAParkedShipRidesItWhenItMoves` also checks the facing after the deck's quarter turn: the link's, the mirror's and the woken player's. While the deck stands still the link is not written again (the same record over five ticks).
  - The new restart pair `aBodyLeftOnAParkedShipKeepsItsFacingThroughARestart` (in `tools/restart-batch.txt` and the CI restart list): the facing outlives a restart, and the deck turned after it turns the body. Its second half lets go of the hold and unforces the 3 x 3 of chunks the first half forced (forced chunks are saved with the level).

Faults caught: 10 of 10. In the ride: the facing not kept, the ride not turning the place, the mirror not turned (the GameTest failed each time). In the math: the yaw's sign, the short-way-round turn. In the save: a strict field for the facing (the unit test), and the facing not written (the restart pair: "the player file came back without the facing on the ship"). After the review: the pitch not held off straight down (the unit test: "the yaw of a body left at pitch 90.0: 30.0, not -60.0"), and the link written every tick while parked ("the link was written again while the deck stood still").

Riding along (docs):
- The known-issues line on vanilla's "Experimental Settings" warning is corrected from the 1.21.1 sources. It shows once, when a world is created, since NeoForge marks the world as confirmed in its `level.dat`. Every non-vanilla datapack registry entry triggers it, not only our dimensions. Hiding it is a row on the Running page.
- `HANDOFF.md` drops the T14's first-start sentence: the T14 reported its install check passed on 2026-11-28 (guard 0.5.0, solo 0.3.0, 30 and 26 tests, 62 refusals and 1,592 hidden forms held).

A new known-issues line (Remote control): an Uplink Seat on a ship carries its body's spot but not its facing (`UplinkSeatBlockEntity.keepShip`); `AboardFacing` would fix it the same way.

Not seen in a client: no text changed; the facing is checked through the link, the mirror and the woken player in the GameTests.

Reviewed by the reviewer agent (saved data, the owner's answer of 2026-11-28).

## Ideas for the owner
- (n1128o-link-status-facing) **`link status` names the facing kept on the ship**, beside "Rides vessel": a read-only line that shows whether a link has a facing and which way it points in the ship's frame, for checking the ride by hand. From the review of aboard-facing.
- (n1128o-aboard-orientation) **Keep the body's whole turn in the ship's frame** (a quaternion, not only a look), so a body left on a deck that rolls or pitches wakes standing as the deck is, not upright to the world: the rest of the known-issues line on riding a parked ship. A saved-format change, so the owner's call. From the review of aboard-facing.

## Decisions pending (for the owner)
- None.
