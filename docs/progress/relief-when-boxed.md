## Body: relief no longer sets a body where its only way out is a vessel's hull (2026-12-12, relief-when-boxed)

- `BodyHarm.canLeave` swept a candidate spot's box with vanilla's `Entity.collideBoundingBox(..., List.of())`, against the world's blocks and border only, so a pocket whose only way out ran into a docked or passing vessel counted as one the body could leave, and relief took it over a spot it really could leave. Now each spot's sweep is clipped again against the blocks of the vessels near it (`BoxCollision.shipsNear` out to `LEAVE`, swept through `BodyBoxes.move` as the flight rules do; `BodyHarm.sweep`). The vessel look is paid only for a stuck body's clear candidate spots, on the tick relief looks. `debug relief`'s "can move N blocks at most" line reads the same sweep.
- Closes known issue `relief-when-boxed` (its file deleted, the list rebuilt). `relief-when-boxed-2` is left as it was.
- Design doc: `docs/design/plans.md`, the shells' relief line.
- Tests: `BoxedReliefGameTests.aPocketWhoseWayOutIsAHullIsNotWhereReliefPutsABody` (main suite): a Mech buried in rock beside a three-block pocket whose open face is a column of iron assembled as a ship; relief must not set it in the pocket, and must set it clear elsewhere. No unit test: the change is a sweep against live vessels, with no pure part to split out.

Seen to fail: `tools/fault.py` with the vessel sweep removed (`sweep` returning vanilla's move alone): baseline green, caught ("relief set the Mech in the pocket whose way out is the hull").

Not seen in a client: no text a player reads changed.

## Decisions pending (for the owner)

- (n1212c-da-relief-when-boxed) `debug relief`'s farthest-move line sweeps vessels too, as relief now does, so the debug line and relief agree (decided alone: a debug aid).
