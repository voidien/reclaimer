## 2026-12-23: every screen of ours draws its frame in one go (`kit-frame-one-draw`)
- **Found in the two-player survival run:** with the Replicator open a frame took 27 ms (37 fps), 8.4 ms (119 fps) without. Timed in parts, 26.6 of the screen's 30 ms were `Kit.panel`: the thin frame's sprite is 12 x 12 with 4 px borders, and vanilla lays a nine-slice's middle as tiles, each a draw of its own, so about 6,000 draws of a see-through 4 x 4 a frame. Every kit 3 screen did it, vanilla's containers in our look too.
- `Kit.frame` draws the nine pieces in one draw, the edges and the middle stretched (`NineCells`); the frame's edges are the same all along, so it looks the same.
- Tests: `NineCellsTest` (the pieces cover the area once, nine at most; the panel is drawn by them).
