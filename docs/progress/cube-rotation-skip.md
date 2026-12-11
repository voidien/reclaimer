## Performance: a body's unturned cubes skip GeckoLib's turn (2026-12-10, cube-rotation-skip)

- The owner's Build it on the idea row `n1210o-idea-cube-rotation-skip` (and the go to write our own `renderCube`, never copying GeckoLib's). GeckoLib turns every cube about its pivot on all three axes, three quaternions and six matrix products a cube, though 766 of the 843 cubes of our body, section and module models are not turned. `BodyRenderer.renderCube` now draws a cube as GeckoLib does but turns it only on the axes it is turned on (new `CubeTurn`): a turn by zero multiplies by exact ones and zeros, so every matrix, and so every vertex, comes out the same to the bit. The pivot's two moves stay, as their rounding is part of where the vertices fall.
- Numbers, one GPU client (RTX 3080), `perf-sweep.sh --scenes perf_parked` (7 bodies drawn), new, old, new hot-swapped in one session, 3 runs each: `render/body/BodyRenderer` 1,901 (the first, warming), 1,680, 1,628 µs a frame; then 1,949, 1,948, 1,947 µs; then 1,675, 1,694, 1,666 µs. About 270 µs a frame, 14% of the bodies' drawing.
- Tests: `CubeTurnTest` (400 cubes, turned on none, some or all axes, from poses moved, turned and scaled unevenly: the pose and normal matrices equal GeckoLib's `RenderUtil.rotateMatrixAroundCube`'s bit for bit). Faults, 2 of 2 real ones caught: an axis skipped when turned the wrong way; z and y turned in the other order. A third, `rotationZYX(z, 0, 0)` for `rotationXYZ(0, 0, z)`, was the same rotation (equivalent, not a fault). No GameTest: client rendering only.
- Measured here for the next idea, `n1210p-idea-body-gpu-plan` (throwaway, not committed): one small mesh kept on the card, drawn with its own model view (`setDefaultUniforms`, `apply`, `draw`) costs about 0.96 µs a draw on the CPU (500 draws a frame); a body part's bone drawn today costs about 3.6 µs (`BodyPartsLayer per bone` 1,393 µs for 383 bones a frame). So per-bone draws should win, and the plan's step 1 goes ahead.
- Also here, docs only: the `Closes:` lines the held-snap-drift and held-stagger-safety notes left out (ship.sh's warning), so their idea rows leave the approved list.

Closes: n1210o-idea-cube-rotation-skip, n1210p-idea-held-snap-drift, n1210p-idea-held-stagger-safety

## Decisions pending (for the owner)
- None.

Known issues: none.
Client look: `perf_parked` frozen (`/tick freeze`) in the GPU client, shot with the new turn, with GeckoLib's turn hot-swapped back, and with the new one again: old and new differ in 23 pixels of the bodies by one colour level (of 255), less than the two shots of the same new code differ (45 pixels, up to three levels): the same picture, within the frame's own noise.
