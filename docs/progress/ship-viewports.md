## Ship blocks, PR 2: viewports and deck grating
- **Viewport** (steel-framed glass, mass 0.4, hardness 1: sturdier than glass), **Viewport Pane** (joins like a glass pane, 0.15), **Deck Grating** (an open floor, 0.2) and **Deck Grating Slab** (a catwalk, 0.1, double 0.2). See-through, cut out, nothing spawns on them.
- Recipes: the Replicator makes 4 viewports (2 Metallic, 4 Silicate) or 8 gratings (4 Metallic) at First Structure, 20 s each (placeholder prices). Crafting: a Hull Plate and four glass give 4 viewports, 6 viewports give 16 panes, 3 gratings give 6 slabs (or the stonecutter, 1 for 2). Create: a Mechanical Saw cuts a Hull Plate into 2 gratings (toggle `shipBlockRecipes`).
- The plating blocks are now named Plate (Light Alloy Plate, Hull Plate, Armored Plate, their slabs and stairs), so they don't read like the body's Hull Plating Mk I to III modules; ids unchanged.
- No CC peripheral: no state or actions.
- Tests: `HullGameTests.viewportsAndGratingAreLightAndSeeThrough` and more rows in `hullPlatingRecipesOpenAsPlanned`. Fault-checked on an occluding block, a double slab at half weight and a viewport heavier than a plate. Seen in the client.
- Placeholder textures: `viewport`, `viewport_pane_top`, `deck_grating`.
