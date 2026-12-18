## Holo displays: ghost blocks and items on the world display (2026-12-17, ar-ghosts)

The Mk II AR plan's `ar-ghosts` PR (`docs/design/ui.md`, "HUD Link Mk II and AR", "Built (`ar-ghosts`)").

- The world display draws a `block` shape as its block state's model (default state, the named properties set where the block has them) and an `item` shape as its item's model as in an inventory, `size` blocks across and facing the viewer as text does. Both on the block atlas, in the shape's colour times the model's tint, at its alpha (0.5 by default), writing no depth, `through` over blocks, in every frame and with the distance cut as the other kinds (`client/render/ar/ArGhosts`, `ArRenderTypes.GHOSTS`, `GHOSTS_THROUGH`, `ArRenderer`).
- They are drawn each frame, like text, and kept in no mesh on the graphics card (a kept layer's `perFrame` flag, was `text`); each id is looked up once and kept. The triangle count is unchanged (block 12, item 2). An unknown id, air, or an item with no model of its own (drawn by its own renderer: a chest, a shield) draws nothing; the shape is kept as sent.
- No server, payload, saved-data or CC change; the Holo Projector still refuses both kinds.
- Tests: `ArGhostsTest` (boots the registries, so it is on `fastTest`'s exclude list and runs in `test`), and `ArLayerCacheTest.textAndGhostsAreDrawnEachFrameAndTheRestKept`. Faults: the per-frame split (caught), the named properties not set, and air drawn.

CLIENT_LOOK_LINE

## Decisions pending (for the owner)
- (n1217r-da-ar-ghost-depth) Decided alone: ghosts write no depth, as the other AR shapes, so a ghost never hides a shape or text drawn after it; a ghost's own faces may show through each other at low alpha.
- (n1217r-da-ar-ghost-light) Decided alone: ghosts are lit full (no world light), as AR is a projection, and shaded by the entity shader's light.
- (n1217r-da-ar-ghost-perframe) Decided alone: ghosts are drawn each frame through the block atlas like text, not baked into the instanced mesh cache (models vary per id; a kept quad cache can follow if the frame cost asks for it).
- (n1217r-ar-ghost-item-facing) Pending, default taken: a ghost item faces the viewer as text does (the plan counts it as 2 triangles, a flat sprite), with the inventory's three-quarter turn for a block item. The other choice: fixed in its layer's turn, like a block.
- (n1217r-ar-ghost-no-model) Pending, default taken: a block or item drawn only by its own renderer (a chest, a shield, a banner) draws nothing as a ghost. The other choices: drawn opaque through its renderer, or a small box in its place.
