## 2026-12-23: the last four plain modules get models and icons in andesite and brass (`plain-modules`)
- The Thruster Mk I and Mk II, the Running Lights and the Cogwheel Crown were plain boxes from the first art drop. The owner's answer of 2026-12-23: redraw them. Their specs are in `tools/art/models/specs/module/`, their icons in `make_icons.py`.
- Mk I is a patched copper bell of six plates; Mk II a wide brass bell of eight with two steering flaps. The Running Lights are a bar of three lamps, all lit in the player's colour. The Crown has a cogwheel at each side, and a slow idle that turns them.
- The Crown stands on every body where the old one did; no rig changed.
- Tests: `test_models.js` (the files are what the specs make) and `make_icons.py --check`.
- Client look: 2026-12-23, each part read back as fitted. The Mk I, the Running Lights and the four icons on a Mech, a Diver and a Drone; the Crown on a Mech and a Diver, clear of the helmet and the Dust Sensor; the Mk II on a Mech's back. The Mk II is too big for a Diver or a Drone, and a Drone has no place for the Crown.
- Known issues: none.
