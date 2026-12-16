area: CC: Tweaked

A Holo Projector's scene shapes go into the level's shared buffer source with the font (`ArRenderer.drawLayer`), so each switch between a shape and a text flushes a draw call: a box with a label over 128 objects is about 256 draw calls a projector a frame. The fix is fixed buffers, as the world display's path has. (display-holo, 2026-12-15)
