## Fix: the Station Anchor's goggles and Jade lines fit a small screen (2026-11-07)
The T14 saw Jade's box for an unassembled Station Anchor run off the right edge of a 640-wide GUI; here it ran off at 427 x 240. The line "Not a station yet: Left Shift + Right Button shows what it would gather, up to 2000 blocks" was about 90 characters, and Jade sizes its box to its longest line.
- `goggles.void_reclaimer.station.not_assembled` is now "Not a station yet: up to %s blocks", and a new `station.preview` line says "%s + %s shows what it would gather" (`station/StationGoggles`). The Core and the Anchor both use them.
- `StationGogglesTest` expects the two lines; fault (no preview line) caught.
- Seen in the client: the HUD sweep (`quick.sh hud jade-after`, looking at an Anchor) shows the whole box on screen at all 8 GUI sizes, 320 x 240 included.
- `docs/design/ships-and-stations.md` quotes the new lines.
- Still there, not from this change: at GUI 427 and 320 wide, Jade's box moves under the top pieces and sits over the crosshair; in deep space the left-edge marker labels draw over it.
