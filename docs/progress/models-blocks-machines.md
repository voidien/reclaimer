## 2026-12-22: Models for the turning machines and the blocks of several files (`models-blocks-machines`)
- Nine blocks have their own 3D model in place of a cube with painted faces: Steam Turbine, Solar Tracker, Solar Tracker Mk II, Quantum Receiver, Electrolyzer, Cloud Siphon, Docking Clamp, Reaction Wheel Gyroscope and Uplink Seat. Art only: the box a player bumps into and clicks is still the full block, and some of the art stands out of it (the receiver's dish reaches most of a block to each side, the seat's back and halo 12 pixels over it).
- The machines with a shaft go through `ModBlockStateProvider.kineticModel`: drawn with the shaft north to south, turned a quarter for east to west. The Steam Turbine, both trackers and the receiver have a twin for a shaft that stands; the Electrolyzer and the Cloud Siphon are tipped over instead, as they were. The turning shaft of `MachineRotorRenderer` is untouched and shows over the dark well at each end.
- The parts a renderer may turn one day (the turbine's embers, the trackers' petals, the receiver's mount, dish and focus, the clamp's jaws, the gyroscope's wheel and ring) are files of their own, baked in with `neoforge:composite` as one model, `ID_whole` (`ModBlockStateProvider.kitWhole`). Nothing moves them yet, and the turbine's embers show whether it burns or not.
- The Docking Clamp and the Gyroscope got `noOcclusion()`, as the other seven had, so the faces of their neighbours are drawn behind them. The Gyroscope's item keeps its flat icon, and the Uplink Seat always faces north, as before.
- Seventeen face textures are gone; the new sheets list themselves in the art list from the specs in `tools/art/models/specs/block/`.
- Tests: `KitBlockPartsTest` (a part no generated model names would not be drawn; seen to fail on every part before `runData`, and to pass on models made as `kitWhole` writes them), `test_models.js` compares each file with its spec, `TexturesListedTest`; the kit's `truth.js` loaded each file with Minecraft's own reader.
- Client look: the machines upright and on their sides, from four sides, one on a shaft; nothing missing, all sit and face right (pictures of 2026-12-22, one run for the whole stack).
- Known issues: none.

## Decisions pending (for the owner)
- (n1221q-q-models-in) These models went in as graded ready; tick any that should come out or change.
