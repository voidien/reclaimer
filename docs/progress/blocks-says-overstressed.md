## blocks-says-overstressed: debug blocks says when a kinetic block is stopped by overstress (2026-11-27)

The owner's answer on row `n1127f-blocks-says-overstressed` of the Running Decisions page ("Build it: the line says overstressed, with stress of capacity"). In the replay a Mixer added to the plate line took its network to 352 of 230.4 SU and everything stopped, but `debug blocks` still printed "speed 32.0" for it: Create keeps the speed a block would turn at in its save while the network is overstressed.

- `debug/BlocksReadout`: a line of a kinetic block whose network is overstressed (`KineticBlockEntity.isOverStressed`) ends "overstressed, 352 of 230.4 SU" in place of the speed, the two numbers read from the block's saved `Network` (`Stress`, `Capacity`). Every other line is as before.
- Tests: `BlocksReadoutTest.anOverstressedBlockSaysSoWithItsStressOfItsCapacityInPlaceOfTheSpeedItSaved`; `PayloadLineGameTests.twoTrackersAreTooFewForTheHead` now reads the stopped machine's line too.
- Docs: `docs/debug-commands.md`.

Faults caught: 2 of 2 (the overstress check turned round: "debug blocks on the stopped machine: 238203 83 2 create:deployer [axis_along_first=true,facing=down] speed 16.0"; stress and capacity swapped in the line: "expected: <... overstressed, 352 of 230.4 SU>" in the unit test).

Not seen in a client: a debug line. The GameTest reads it from a real stalled rig (two Solar Trackers under the payload line's head): "overstressed, 640 of 512 SU".

Known issues: none new.
