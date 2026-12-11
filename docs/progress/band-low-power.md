## UI: LOW POWER and THRUSTERS OFF in the warning band (2026-12-11, band-low-power)

- UI plan, the other HUD clusters: the warning band's fourth row. The flight's standing word, "LOW POWER" (out of power) or "THRUSTERS OFF" (the switch off), moves from the body's cluster at the bottom left, where it stood in the speed line's place while the thrusters were off, into the warning band over it, its lowest row: then the tether, the black hole row and the G-force meter. It stays until the body acts, so it is the most lasting of the band's rows. Its words, colours and short forms are unchanged; the readout's "THRUSTERS OFFLINE" (flying with no power) stays the cluster's status line.
- `FlightHudLayer.bandWordKey` (pure) says which word shows, `FlightHudLayer.bandPieces` draws it for the band (`BodyClusterLayer`); `FlightHudLayer.pieces` now gives nothing while the thrusters are off.
- No ▲ or ■ before it: "■ LOW POWER" is 65 px, wider than the 62 px left of the hotbar on GUI 320.
- Docs: `docs/design/ui.md` (the warning band bullet, the plan's "other HUD clusters" step, the low power and thrusters off bullets).
- Tests: `LowPowerWordTest.theBandShowsLowPowerFirstAndNothingWhileFlying` (new: every case of the six inputs); `LowPowerWordTest` and `ThrustersOffWordTest` measure their forms in the room left of the hotbar, where the band is, not right of it; `HudSlotsTest`'s `WARNING_BAND` has the word's row, lowest, for the bottom check at every size.
- Seen to fail: `tools/fault.py`, 3 of 3 caught: the word shown while flying, a rider's THRUSTERS OFF, the room left of the hotbar 12 px narrower.
- Client look: the test client, flying held still (`debug still on`) beside a clipped Tether Anchor, with `/vrphoto blackhole 150 100` and `gforce 12 11`, three boss bars and the ion storm. At 1280 x 720 at 3 with energy set to 0: four rows lowest first, "LOW POWER: no thrust. Find sunlight" red, "TETHER 4/16 b", "■ PAST NO RETURN: EDGE 150 b", "G-FORCE 12.0 g" (`blp-c`). Once recharged, on Mag Boots, the `quick.sh hud` sheet (`hud-blp`): "THR OFF: X" dim under the tether at every size; at GUI 320 x 240 "■ HOLE 150", "4/16 b", "THR OFF: X", nothing cut, the cluster's toggles and meter under it (`blp-320-crop`), and at GUI 427 x 240 "TETHER 4/16 b" whole (`blp-427-crop`).
- Known issues: none new.
- Ref: `band-low-power`, after `warning-band-tether` (e1a1b656c).

## Decisions pending (for the owner)
- n1211v-da-low-power-band: LOW POWER and THRUSTERS OFF move into the warning band, its lowest row, under the tether. (Decided alone: it lasts until the body acts, the most lasting of the band's rows, and the band's rule puts the lasting warnings lowest.)
- n1211v-da-low-power-no-mark: the word keeps no ▲ or ■ in the band, unlike its other rows. (Decided alone: "■ LOW POWER" would not fit on GUI 320, and its red word already says it.)
