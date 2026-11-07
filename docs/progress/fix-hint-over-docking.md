## Fix: the hint card no longer covers the docking readout on a short screen (2026-11-07)
The T14 saw the "Helm linked" hint over the docking readout at GUI 640 x 360. The card's bottom sits 76 px up from the bottom of the screen, and the readout's five rows end 62 px under the middle, so on a screen under about 360 GUI px tall the two cross (for a three-line hint at 360; any hint at 240).
- `HintCardLayout.reaches(guiHeight, height, blockBottom)` says when a card would reach into a block over it. `DockingLayer.shows(mc)` and `DockingLayer.bottom(height)` give the readout's state and bottom edge; the readout's own render uses `shows` too.
- While the readout is up and the card would reach it, `HintCardLayer` doesn't draw the card and holds its time, so it shows in full once the readout goes. On a tall screen nothing changes.
- `HintCardLayoutTest.theCardWaitsWhereItWouldCoverTheDockingReadout`: the T14's case, the smallest GUI, 480 and 540 tall never wait, and the touching edge. Fault (`reaches` always false) caught.
- `docs/design/ui.md`, "Hints", says so.
- **Not seen in a client with a docking approach:** no scene puts an empty clamp on another ship within 64 blocks. The normal card was checked with the HUD sweep (`quick.sh hud hint-wait first`).

## Decisions pending (for the owner)
- **The card waits rather than moving.** Only the Helm hint (30 s, at a Helm) can meet the readout. If you sit at a Helm near an empty clamp on a short screen, the controls hint waits until you fly out of the clamp's 64 blocks. The other choice is moving the card above the crosshair while docking; there it may meet Jade's box at the top centre. Say if you'd rather have that.
