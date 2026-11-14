## Black holes: the Dust Sensor's EDGE distance follows the bend (2026-11-14)
A fix of the dust bend's known issue (`bh3-dust-bend`), for the HUD's EDGE marker only.
- New `DustField.edgeAhead(cloud, from, way)`: how far the cloud's edge lies from a point inside it the way a unit vector goes, as the dust is seen. Away from black holes (a field with no bend) it is the field's own `radius − distance`, exactly as before; near one it doubles out from that distance until the point reads outside the cloud's sphere through the bend, then halves the gap to a hundredth of a block, and never looks past 8 times the field's own distance (the bend stretches a cloud along the way in by about 3.3 times at the most).
- `client/hud/DustSensorLayer`: the EDGE marker's distance is measured the way it points, straight away from the core as it is seen. Near a black hole it was the field's own distance, up to about three times short right by the middle.
- Tests: `DustBendTest.theEdgeIsMeasuredTheWayOutAsTheDustIsSeen` (the plain field's exact distance and 0 outside; straight out from the hole and straight in, the shown radii of the cloud's field radii; 200 random ways from near the core, just short of the distance in and just past it out). `DustBendTest` 10 of 10.
- Faults 3 of 3 caught, each by that test: the field's own distance kept near a hole (80 for 104.5), a search to 5 blocks (102.5), the edge read without the bend (113.1).
- Not seen in a client: the marker's label is the only change, and the made-up debug black hole bends nothing, so a check needs a real black hole with a cloud inside its reach (`debug blackhole find`).
- Docs: `docs/design/world-and-dust.md` (the bend bullet).

## Known issues
- The sensor's hum and pulse strengths and `debug cloud`'s distance near a black hole are still the field's own (from `bh3-dust-bend`): they could use `edgeAhead`'s search the way to the cloud as it is seen.
