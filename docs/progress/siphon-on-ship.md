## Fix: a Cloud Siphon aboard a ship samples where the ship is
- The full mod review (2026-11-06) found `CloudSiphonBlockEntity.sample` reading the dust at its block position. Aboard a ship that is the ship's plot, far from every cloud, so a siphon on a ship flown into a dense cloud found no dust and made nothing. It now samples at `Ships.worldCentre`, where the block is in the world (and nothing in a plot with no ship).
- Test: `CloudSiphonGameTests.aSiphonAboardAShipSamplesWhereTheShipIs` assembles a deck with a siphon on it, 8 above and 12 beside a dense cloud's heart, turns it 400 ticks at 64 RPM, and needs the cloud's density and raw items.
- `docs/design/world-and-dust.md` says where it samples.
