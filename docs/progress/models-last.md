## 2026-12-22: The last eight module models (`models-last`)
- The last eight modules have their own 3D model, each made twice (the first go was marked usable or weak): Relic Scanner, Swarm Uplink, Ion Drive, Runaway Thruster, Dust Compressor Mk III, Hull Plating Mk III, Landing Module and Ion Shielding. Every module and tool of ours has a model now. Each draws on a body in place of the plain box in its icon's colour, with the player's casing and accent colour on it. No code changed: a module draws the model named after it.
- Each comes with its spec (`tools/art/models/specs/module/`), made with the model kit; the owner's answer of 2026-12-22 was "All the good ones in", and a separate look graded these ready. Row n1221q-q-models-in: a box to take any of them out again.
- Their idle animations are in the files and are not played yet: no module plays its own animation today.
- Tests: `ModuleModelsListedTest` (its list of modules without a model is empty), `GeoModelLoadTest` loads each, `test_models.js` compares each with its spec; the kit's `truth.js` loaded each with GeckoLib's own reader, every face where the still draws it.
- Client look: each remaining module on the Mech, front and back; nothing missing, all sit and face right (pictures of 2026-12-22, one run for the whole stack).
- Known issues: none.

## Decisions pending (for the owner)
- (n1221q-q-models-in) These models went in as graded ready; tick any that should come out or change.
