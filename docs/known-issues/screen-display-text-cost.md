area: CC: Tweaked

A Video Screen's texts have no per-frame cost limit: every text goes through `Font.drawInBatch` each frame (and `plainSubstrByWidth` twice when it has a background), so at the default limits one joined screen can hold 16 by 256 texts of 64 characters, about 262,000 glyphs and a million vertices a frame, again in every camera pass that sees the screen; a projector is held by `cc.arTriangles`, a screen by nothing like it. A glyph budget, or the built quads kept between scene changes, would hold it. (cam-screen-display's review, 2026-12-18)
