## 2026-12-22: The Drone is a small gyroscope (`drone-swap`)
- The new bodies' step 3, on `rig-looks` and `rig-paint`. The Drone is drawn as the owner's gyroscope in place of the mining probe: salvaged (rust, scrap, primer) with a Core Mk I or none, clean (andesite, iron, brass, copper) from a Core Mk II.
- About 0.8 of a block wide in the world (`scale` 0.75 on both rigs), its middle at its box's. The box is unchanged.
- **Paint:** a layer for each mark over the outer ring's bars, the four pods and the yoke's bars: 30% of what is seen on the salvaged one, 28% on the clean one. The flywheel, the lens, the lamps, the joints and the salvaged one's bare rust are never painted. The textures were laid out again so that a painted plate shares its patch with nothing else.
- Helper drones and the holo-displays' example keep the mining probe.
- The model's specs are in `tools/art/models/specs/entity/`. Exporting them needs the model kit of `models-entities` and `knight-rig` (its `coat` option), which land on their own branches.
- Tests: `BodyPaintLayersTest` (every rig's layer: its texture's size, neutral grey, a few plates, never on a light; which core wears which look; the width and the middle in blocks), and the rig tests' lists. FAULTS
- Client look: LOOK
