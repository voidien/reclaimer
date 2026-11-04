## Ship blocks, PR 4: frames and trusses
- **Hull Frame**: a steel beam placed along any axis, mass 0.35 and hardness 2, lighter and harder than a Hull Plate. **Hull Truss**: an open see-through lattice, 0.15, hardness 1.
- Recipes: the Replicator makes 4 frames (4 Metallic, 1 Silicate) or 8 trusses (3 Metallic) at First Structure, 20 s each (placeholder prices). Crafting: three Hull Plates in a column give 6 frames; five frames in an X give 8 trusses. Create: a Mechanical Saw cuts a frame into 2 trusses (toggle `shipBlockRecipes`).
- No CC peripheral: no state.
- Tests: `HullGameTests.framesAreStrongAndTrussesLight`, more rows in `hullPlatingRecipesOpenAsPlanned`. Fault-checked on a heavy frame, a soft frame and a broken saw recipe. (A config condition with an unknown key still loads its recipe, on purpose, so turning a toggle's name into nonsense is no fault check.) Seen in the client.
- Placeholder textures: `hull_frame`, `hull_frame_end`, `hull_truss`.
