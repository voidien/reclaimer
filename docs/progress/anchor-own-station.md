## Station Anchor: it holds only its own station (2026-11-12)
The owner's answer to `n1112a-anchor-any-ship`: "Hold only the station the Anchor assembled".
- `AnchorHold.anchored(level, ship)`: a ship is held only when its user data names a heart (`station_core`, written by `StationAssembly.assemble`, now through `StationAssembly.mark`; read by `heartOf`) and an Anchor aboard has that id. `StationAnchorBlockEntity.station()` is the ship when so, and `holds()`, `state()`, the warnings and the hold events go by it in place of "is on a ship".
- Aboard any other ship (a Helm ship, a Station Core's station) a charged Anchor reads "Not a station yet", holds nothing, fires no `ShipAnchoredEvent`, warns of nothing and uses no upkeep. CC `isAssembled()` still says whether it is on a ship; `isHolding()` is false there.
- Test: `AnchorHoldGameTests.anAnchorHoldsOnlyItsOwnStation` at (6_200, 230, 0): a charged Anchor aboard a deck it did not assemble lets it drift, reads state 0 and keeps its full reserve; marked as its station, it stops the deck and says so once. The shared deck helper (`withAnchoredDeck`, used by the hold, screen and chest tests) now marks its deck as the Anchor's station.
- Fault check (the rule taken out of `station()`): caught, with "an Anchor held a ship it did not assemble: ... speed 0.000, holds true, state 1".

## Known issues: the Anchor's own station (2026-11-12)
- A station whose assembling Anchor is broken is no longer held by a second Anchor aboard, or by a new Anchor set in its place (a new block has a new id): set the station down and assemble it again from the Anchor that should hold it. Not seen in a played run.
- An Anchor aboard a ship that is not its station reads "Not a station yet" on its screen, and the hover tells how to assemble; nothing says "this ship is not mine to hold".
- Whether a piece that Sable splits off a station keeps the station's user data was not checked: if it does not, an Anchor on the piece stops holding.

## Decisions pending (for the owner)
- **A second Anchor on an Anchor's station (`n1112i-anchor-second`).** Your two answers of 11-12 read together: an Anchor holds only a station it assembled, and two Anchors share one upkeep. Built so: a ship is held when the Anchor that assembled it is aboard, and then every Anchor aboard holds and pays. Read to the letter, the first answer would stop a second Anchor ever holding. Also taken: an Anchor aboard a Station Core's station does not hold (the Core assembled it). Say if a Core's station should be an Anchor's to hold too.
- **A station that lost its assembling Anchor (`n1112i-anchor-lost-heart`).** It is no Anchor's to hold until it is set down and assembled again. Default: leave it. The other way: any Anchor aboard a ship marked as an Anchor's station holds it.

## Ideas for the owner
- A fifth Anchor state, "Not this Anchor's station", for an Anchor aboard a ship it did not assemble, with a hover that says to set the ship down and assemble from this Anchor. Today it reads "Not a station yet".
