## The top-centre stack keeps left of the map, and its lines wrap (2026-11-11)

The owner's answer on the running decisions page (`i1111-top-centre-map`): wrap the line.

- `HudSlots.topCentreBand` takes where the top right corner starts (the signal bars, the Signal Mapper's map; `width(mc)` on each
  layer, at the corner's HUD scale): the band moves left just enough to clear it, and sits between the meter and the map when it
  can clear only one.
- `HudPiece.centredIn`: a weather or Ore Prospector line wider than the band wraps onto up to three centred rows; past that it is
  cut as before. The pieces are still made once a tick, now also keyed by the band's room.
- Unit test `HudSlotsTest.theTopCentreKeepsLeftOfTheTopRightCorner`. Seen in the test client at all eight GUI sizes, with a
  pretend 70 px map to force the wrap at 320 x 240: two centred rows, Jade's box moved under them.
- **`hud NAME marks`**: a new state in `tools/client-test/hud_setup.txt`: the station scene, a full Mech, a Mech shell, `debug still`
  and a fixed place, so marks and labels stay put across the sweep's eight sizes (`docs/debug-commands.md`).

## Decisions pending (for the owner)

- **How a line wraps.** Default taken: up to three rows, and the Dust Sensor's title is still cut. Other choices: two rows at most;
  wrap the title too.

## Known issues

- **A mark's label can sit on the goggles readout.** The `marks` sweep shows "WRECK 97269 b" drawn over the goggles' box at the
  small GUI sizes: labels move out from under Jade's box, not from under the goggles readout. Open since 11-07 (marker-label overlaps).
- A real map beside a long storm line was not seen together in the client: the Signal Mapper and the Storm Scanner share the Mech's
  one sensor mount, so `body fit` puts on one or the other.
