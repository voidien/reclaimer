## 2026-12-22: Models for tools and drives (`models-tools`)
- Ten modules have their own 3D model: Repair Arm, Mining Laser, Tractor Beam, Heavy Salvage Tool, Cutting Torch, Cloud Collector, RCS Jets, Afterburner, Mag Boots and Deflector. Each draws on a body in place of the plain box in its icon's colour, with the player's casing and accent colour on it. No code changed: a module draws the model named after it.
- Each comes with its spec (`tools/art/models/specs/module/`), made with the model kit; the owner's answer of 2026-12-22 was "All the good ones in", and a separate look graded these ready. Row n1221q-q-models-in: a box to take any of them out again.
- Their idle animations are in the files and are not played yet: no module plays its own animation today.
- Tests: `ModuleModelsListedTest` (8 modules still wait for a model), `GeoModelLoadTest` loads each, `test_models.js` compares each with its spec; the kit's `truth.js` loaded each with GeckoLib's own reader, every face where the still draws it.
- Client look: each tool in the Mech's hand, front and back; nothing missing, all sit and face right (pictures of 2026-12-22, one run for the whole stack).
- Known issues: none.

## Decisions pending (for the owner)
- (n1221q-q-models-in) These models went in as graded ready; tick any that should come out or change.
