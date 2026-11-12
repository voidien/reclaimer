## Station Anchor: it holds any station (2026-11-12)
The owner's second answers of 2026-11-12: "An Anchor also holds a Station Core's station" (`n1112i-anchor-second`) and "Any Anchor aboard an Anchor's station holds it" (`n1112i-anchor-lost-heart`).
- `AnchorHold.anchored(ship)` is now `StationAssembly.isStation(ship)`: any ship a station heart assembled, an Anchor or a Station Core, whether or not that heart is still aboard. Every Anchor aboard holds and shares the upkeep. A ship that is no station (a Helm ship) is still not held.
- Test: `AnchorHoldGameTests.anAnchorHoldsOnlyItsOwnStation` now makes the deck a station of a Station Core that is not aboard, and the Anchor holds it.
