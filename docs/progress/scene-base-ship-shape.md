## Debug tools: the base scene's vessel is shaped as a ship (2026-12-13, scene-base-ship-shape)
The owner's undo of `n1213a-da-scene-base-vessel` (2026-12-13): "Make it less just a box and more of a ship."
- `debug/BaseScene.shape`: the 9 x 7 x 5 light-alloy hull keeps every room, hatch, seat and machine where the scene's tests and programs look for them, and gains lines: its long edges and its bow and stern edges sloped with Light Alloy stairs and the eight corners cut away (an eight-sided section), a glass canopy over the cockpit (four roof viewports either side of the middle line, which keeps the ceiling light and a jet's battery), a dorsal fin rising toward the stern (Light Alloy, its top in Cyan Hull Plate), the stub wings swept back in Cyan Hull Plate, and a Light Alloy cowling round the engine's motor. The hold's side viewports sit a row higher, above the wings.
- About 5 heavier in all, a stone block being 1 (the cyan plates weigh 0.6, light alloy 0.3; the eight corners go): the same jets.
- Tests: the scene's own GameTests (`BaseSceneGameTests`) build it as before; no new rule, so no new test.
- Not seen in a client yet: shots of the vessel from outside go to the owner with the stretch's look.

## Decisions pending (for the owner)
- (n1213a-da-scene-base-ship-shape) The vessel's ship lines: sloped edges, a cockpit canopy, a dorsal fin, cyan swept wings and an engine cowling, every room and machine where it was. Undo: another look (say which).
