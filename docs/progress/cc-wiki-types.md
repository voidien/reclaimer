## CC docs: a script finds our blocks by the right names (cc-wiki-types, 2026-12-25)
- **The bug:** the ships guide, the in-game `help vr` index and the CC wiki gave some peripherals the name of their block. CC names a generic peripheral after its block entity's type, so `peripheral.find` with such a name found nothing. The right ones: `void_reclaimer:gyroscope` (was `reaction_wheel_gyroscope`), `ship_light` (`hull_lamp`, `light_strip`, `nav_light`), `wired_plate` (`wired_hull_plate`, `wired_conduit`), `cover_frame` (`cover_frames`). No name a script can use has changed: only what the pages say.
- `tools/cc_wiki.py` takes the type from `ModBlockEntities`; `--check` reads the guide's table of types too, which it had not.
- `tools/test_cc_wiki.py` no longer holds the whole list of blocks with no peripheral: a new one needs its reason on `docs/CC_PERIPHERALS.md` alone (`EveryBlockEntityHasAPeripheralOrAReasonTest`).
- Found by the review of `hull-stencil`. How CC names them was read in its class files (`GenericPeripheralBuilder`), not tried in the game.
- Known issues: none new.
