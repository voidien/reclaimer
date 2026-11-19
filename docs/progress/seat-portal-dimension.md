## A seat's ship through the portal wakes you in its new level (2026-11-19)
Found by the Uplink reviewer (2026-11-19): an Uplink Seat aboard a ship keeps the link's `from` on the ship each tick (`UplinkSeatBlockEntity.keepShip`, through `Links.homeCarriedTo`), but only its position. A ship taken through the Atmospheric Portal comes out in ruined Earth with the seat aboard, and the seat went on writing Earth's coordinates under deep space's name: a wake put the player in deep space at the spot the ship stood on Earth.

- The carry now takes the level too (`LinkState.Link.carriedTo(dimension, position)`, `Links.homeCarriedTo(player, dimension, position)`), and the seat passes its own level's. The carry by position alone keeps the level as it was, which an Uplink's ride uses (its ship is looked up in that level).
- Tests: `StationGameTests.aSeatAboardAShipHoldsItAndWakesYouByIt` now puts the link's place in the wrong level as well as the wrong spot, and checks the seat put both right before the wake (and that the wake lands in the seat's level); `LinkStateTest.aCarryToAnotherLevelMovesTheBodyThere`.

Seen to fail: with the carry's level ignored (the new `carriedTo` writing the old level), the GameTest failed ("the seat left the body in the wrong level") and so did the unit test.

Not seen in a client: nothing a player sees changes; a real portal trip with a seat aboard was not run (the GameTest stands in the wrong level by hand).
