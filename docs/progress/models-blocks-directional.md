## 2026-12-22: 3D models for nine plain and directional blocks (`models-blocks-directional`)
- Nine blocks draw their own 3D model in place of a painted cube: Chemical Thruster, Ion Thruster, RCS Thruster, Mag Clamp, Fabricator, Tether Anchor, Relay (dark, and with its beacon lit), Holo Projector and Greenhouse (see-through glass). Outline, collision, light level, states, names and recipes are as they were. The item in the hand is the same model; the RCS Thruster's item keeps its flat icon.
- Each comes with its spec (`tools/art/models/specs/block/`), made with the model kit; the owner's answer of 2026-12-22 was "All the good ones in", and a separate look graded these ready. One commit a block. Row n1221q-q-models-in: a box to take any of them out again.
- The seven of them that hid their neighbours' faces no longer do (`noOcclusion`), or there would be holes round the new shapes; the Chemical Thruster and the Greenhouse already had it. With it they let light past: sky light passes through them, and one built into a ship no longer shades what is under it from the sun.
- The Holo Projector's beam starts at the lens, 13 pixels up, not at the top of the block (`HoloProjectorRenderer.BEAM_FOOT`). The picture stands where it did.
- The Ion Thruster's mouth sits 3.5 pixels inside its block. Nothing starts with a gap there: the ship thrusters draw no exhaust at all, neither particles nor a renderer (`ThrusterExhaust` is the player's body only).
- `asset_list.py` lists every block that has a spec by itself, its sheet and its break dust; 20 face textures nothing uses any more are gone.
- Tests: `test_models.js` compares each with its spec; `TexturesListedTest`; `fastTest`.
- Client look: the directional blocks from the front, above and behind, on a floor, a wall and a ceiling; nothing missing, all sit and face right (pictures of 2026-12-22, one run for the whole stack).
- Known issues: none.

## Decisions pending (for the owner)
- (n1221q-q-models-in) These nine block models went in as graded ready; tick any that should come out or change.
