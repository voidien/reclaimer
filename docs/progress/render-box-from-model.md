## Tests: the Launch Complex's and the Spire's render boxes are tied to their models (2026-12-09, render-box-from-model)

Built under the owner's standing yes for test helpers (2026-11-16), from the debug-tools backlog, when the stretch's approved work was used up.
- `src/test/java/com/voidreclaimer/client/render/RenderBoxFitTest.java`: reads `mass_driver.geo.json` and `spire_tower.geo.json`, places every cube as GeckoLib draws it (X flipped, a cube's turn about its pivot, as `BodyBoxFitTest` does), and checks each model stays inside its renderer's render box: not below the floor, no taller than `MODEL_HEIGHT`, and no wider than the box's grow across (`LaunchPad.HALF + 1` and `SpireTower.HALF`, on both axes, since the facing turns the model). Today the mass driver stands 13.63 blocks tall (its box: 14) and reaches 7.75 across; the Spire's placeholder stands 24.0 (its box: 24) and reaches 1.5. A model that gains a turned bone or an animation that moves a bone (both idle animations move none) fails the test with a message to teach it those first, rather than passing wrongly.
- `LaunchComplexRenderer.MODEL_HEIGHT` and `SpireTowerRenderer.MODEL_HEIGHT` are package-private (were private) so the test reads them; as compile-time constants the test does not load the renderer classes.
- Closes: n1201c-render-box-from-model
- Tests: the two new unit tests pass (`fastTest` had no other failure). Seen to fail: `tools/fault.py` set `SpireTowerRenderer.MODEL_HEIGHT` to 23: "spire_tower stands 24.0 blocks tall, above its render box's MODEL_HEIGHT 23", 1 of 1 caught. A first run failed on both models' idle animation files, which move no bone; the test now fails only on an animation that moves one.
- Not seen in a client: a unit test; no rendering changed.
- Known issues: none.
