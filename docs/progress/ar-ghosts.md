## Holo displays: ghost blocks and items on the world display (2026-12-17, ar-ghosts)

The Mk II AR plan's `ar-ghosts` PR (`docs/design/ui.md`, "HUD Link Mk II and AR", "Built (`ar-ghosts`)").

- The world display draws a `block` shape as its block state's model (default state, the named properties set where the block has them) and an `item` shape as its item's model as in an inventory, `size` blocks across and facing the viewer as text does. Both on the block atlas, in the shape's colour times the model's tint, at its alpha (0.5 by default), writing no depth, `through` over blocks, in every frame and with the distance cut as the other kinds (`client/render/ar/ArGhosts`, `ArRenderTypes.GHOSTS`, `GHOSTS_THROUGH`, `ArRenderer`).
- They are drawn each frame, like text, and kept in no mesh on the graphics card (a kept layer's `perFrame` flag, was `text`); each id is looked up once and kept. The triangle count is unchanged (block 12, item 2). An unknown id, air, or an item with no model of its own (drawn by its own renderer: a chest, a shield) draws nothing; the shape is kept as sent.
- No server, payload, saved-data or CC change; the Holo Projector still refuses both kinds.
- Tests: `ArGhostsTest` (boots the registries, so it is on `fastTest`'s exclude list and runs in `test`), and `ArLayerCacheTest.textAndGhostsAreDrawnEachFrameAndTheRestKept`. Faults: the per-frame split (caught), the named properties not set, and air drawn.

Client look: in the test client (deep space, a pocket computer with the Mk II fitted, a stone wall 8 blocks south), `/vrclient ar` held "14 objects (block 8, box 1, item 5)"; stone, oak stairs (`facing=east, half=top`, drawn upside down and turned), red stained glass, a grass block (tinted) and Armored Plating tinted by `colour` stood half see-through in a row; the diamond, iron pickaxe, oak log (turned three-quarters) and oak leaves (tinted) faced the camera above them; the chest item and `gone_mod:thing` drew nothing; of two gold blocks behind the wall only the `through` one showed. 256 ghosts (stairs and diamonds) drew whole and hid behind the wall.

Frame cost (`/vrclient framecost 300`, 256 ghosts, the `cc.arShapes` limit, 128 stairs and 128 diamonds, all in view): the AR stage 1.18 ms a frame mean, 2.07 ms worst; the whole frame 8.45 ms against 8.42 ms with nothing drawn (held at the 120 limit), the game's drawing 5.86 ms against 4.94 ms.

Known issues: the ghosts' cost (about 4.6 µs a ghost, each frame) is twice the instanced shapes' at their triangle limit (0.5 ms); a kept quad buffer a layer, as the instanced cache keeps, would take it off the frame if it matters.
Left: the Holo Projector's ghosts (it refuses `block` and `item` today).

## Decisions pending (for the owner)
- (n1217r-da-ar-ghost-depth) Decided alone: ghosts write no depth, as the other AR shapes, so a ghost never hides a shape or text drawn after it; a ghost's own faces may show through each other at low alpha.
- (n1217r-da-ar-ghost-light) Decided alone: ghosts are lit full (no world light), as AR is a projection, and shaded by the entity shader's light.
- (n1217r-da-ar-ghost-perframe) Decided alone: ghosts are drawn each frame through the block atlas like text, not baked into the instanced mesh cache (models vary per id; a kept quad cache can follow if the frame cost asks for it).
- (n1217r-ar-ghost-item-facing) Pending, default taken: a ghost item faces the viewer as text does (the plan counts it as 2 triangles, a flat sprite), with the inventory's three-quarter turn for a block item. The other choice: fixed in its layer's turn, like a block.
- (n1217r-ar-ghost-no-model) Pending, default taken: a block or item drawn only by its own renderer (a chest, a shield, a banner) draws nothing as a ghost. The other choices: drawn opaque through its renderer, or a small box in its place.
