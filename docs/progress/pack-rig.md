## 2026-12-22: A body's socket can take a section with a model of its own, and a hatch shows while it is empty (`pack-rig`)
- The rig half of the Diver's back socket (the overhaul's packs). A rig file (`body_rigs`) has two new optional fields: `when_empty` (socket -> bones shown only while it has no section) and `section_places` (socket -> bone, offset, turn and size where a section's own model, `geo/section`, is plugged in). Without them nothing changes for a body.
- So a pack is a section with its own model file, and not four sets of bones inside the Diver's: the Diver stays at 34 bones, and an addon's pack needs no change to our rig.
- The Diver uses both: the wheel and the cut air line show while no pack is on (the owner's answer), and a pack's model hangs on the bone `pack`. A pack's model has its origin in the middle of its back plate, on the hatch's face, stands out to its own +Z and is made at the size of the shells page.
- The camera's bounds count a plugged-in section. The model kit and `tools/art/rig_check.py` check the new fields' bones.
- Tests: `BodyRigSpecTest`, `BodyRigBonesTest` (`aPackTakesTheHatchsPlace`), `BodyBoundsTest`, the kit's self-test, `test_rig_check.py`. Each seen to fail (`tools/fault.py`, 5 of 5): `when_empty` lost in reading, the offset's x the wrong way round, the turn left out, a pack hung on the hatch's wheel, a piece of the cut air line nothing hides.
- Not seen in a client: there is no pack and no Diver in the game yet; `pack-socket` looks at it.
- Known issues: none. A section's model is looked up by the item's path in our namespace, as a module's is, so an addon's pack has to put its model file under `void_reclaimer`.
- Left: the Runner's model; the kit writes modules, blocks and entities, but no sections yet.
