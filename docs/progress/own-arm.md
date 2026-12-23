## 2026-12-22: your body's own arm in first person (`own-arm`)
- With an empty hand you see the arm of the body you wear, not a bare arm in your player's skin: the knight's gauntlet (its shield arm on the left), the Diver's claw, the Drone's gripper, the Colossus's gun arm. Both hands on a map are the body's too (the owner's answer to n1222z-q-knight-first-person-arm: "Show the body's own arm").
- It wears the body's paint, and swings as the old arm did. Take the arm off, and there is none.
- A resource pack or an addon names its own body's arms with `first_person` in the rig file (`docs/design/extension-points.md`).
- Tests: `FirstPersonArmTest` (where it hangs, which way round, only with its section), `BodyRigSpecTest.everyRigHasItsOwnArmsInFirstPerson`.
- Faults: 9 planted, all caught.
- Client look: the empty hand in the Drone, Diver, Mech and Colossus is that body's own arm. With a map held, looking straight ahead, the map covers the hands in each.
- Known issues: none.
- Left: a module on the arm, such as a drill, is not drawn in first person. The two old first-person models of art drop 1 (`geo/first_person/`) are still unused.
