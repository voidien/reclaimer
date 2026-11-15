## The relay map on a ship points the right way (2026-11-14)
- A bug found while building the contact map (its note's Known issues): a Holo Projector's relay map (`network`) aboard a ship was drawn in world axes, but the hologram turns with the ship, so on a turned ship every relay was drawn the wrong way round.
- `HoloProjectorBlockEntity.networkPicture()` now does what `contactPicture()` does: on a ship each relay's place is turned into the ship's plot (`transformPositionInverse`) and measured from the projector's own block, so the picture points where each relay really is, heading up. Off a ship nothing changes. `worldSpot()` is gone (only the relay map used it). `docs/design/plans.md` (the Relay block, part 5) says so.
- GameTest `theRelayMapAboardATurnedDeckIsInTheDecksAxes` (its own batch, `network_map_aboard`, since the plain relay map's test empties the level's relays): a deck turned a quarter, a lit relay 4,000 blocks east of it; the relay is marked where it lies in the deck's axes and not where it lies in the world's. Faults: the old code (world places, world centre) caught at radius 4400; world places with the plot's centre caught.
- The contact map's fault 4 (vessels drawn when unpowered), not caught by its GameTest because the block entity asks for no vessels when unpowered, is caught by `HoloContactMapTest.anUnpoweredSensorsReachIsDarkAndShowsNoVessel` (run again here): all six of that PR's faults are caught.

## Known issues
- Off a ship, the client still draws every ship it knows as a gold dot on top of a contact map, whether the sensor has energy or reaches it, in the contacts' own gold. The relay map keeps the client's moving things by design ("as on any map"); for the contact map they undo the sensor's reach and energy. A client-only PR comes next.

## Decisions pending (for the owner)
- None.
