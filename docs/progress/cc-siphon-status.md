## A Cloud Siphon says what it makes to a computer and a wall display (2026-11-22, `cc-siphon-status`)
The goggles say what a Cloud Siphon makes, at what rate and why it stands (`siphon-readout`, 2026-11-21), but a computer and a wall display were given only the inputs (density, power, speed, items held) and had to work the state out from them. Now they are told it, from the same word the goggles go by (`CloudSiphonMath.state`).
- Closes: t1121a-siphon-status-elsewhere

- **CC.** `getStatus()` on the Cloud Siphon (`MachinePeripheral`) returns the siphon's state as of its last tick: `"making"`, or why it makes nothing: `"no_cloud"`, `"thin"`, `"full"` or `"no_power"`. `CloudSiphonBlockEntity.state()` and `cloudItem()` give the readouts what the siphon already kept for the goggles. `docs/CC_PERIPHERALS.md` has the row.
- **Wall display.** The Holo Projector's Cloud Siphon readout (`Readouts.siphon`, also the Display Link's machine source) gains a line under its title: `Making Silicon Grit`, or, in the goggles' own words for it, `Idle: no cloud`, `Idle: dust too thin`, `Idle: no power`, `Waiting: output full`. A word it does not know (a later version's) reads `Idle`. The readout is 6 lines of at most 48 characters, within the projector's 8 and 48.
- **Tests.**
  - `ReadoutsTest.aSiphonReadoutSaysWhatItMakesOrWhyItStands`: every state's line, the name left out when there is none, an unknown word; `everyReadoutFitsTheCaps` now covers every state with the longest numbers.
  - `CloudSiphonGameTests.aSiphonTellsAComputerAndAWallDisplayWhatItMakesAndWhyItStands`: a siphon in a real dust cloud is read through CC's `getStatus()` and the projector's readout as it works (`making`, "Making" and the cloud's item), loses its shaft (`no_power`) and has a full output (`full`).
  - `CCPeripheralGameTests.theFactoryMachinesArePeripherals` now requires `getStatus` among the Cloud Siphon's functions.

Seen to fail (`tools/fault.py`, 2026-11-22): 13 of 13 caught, each by its own message (the three phases of the GameTest, making, no power and a full output, each failed in its own fault, so the test ran to its end).
- `getStatus()` always `"making"` (in the peripheral, `return siphon.state();` made `return "making";`, and in the block entity, `return state;` made `return CloudSiphonMath.MAKING;`): caught by `CloudSiphonGameTests.aSiphonTellsAComputerAndAWallDisplayWhatItMakesAndWhyItStands` ("a siphon with no shaft told a computer making"), both ways.
- `getStatus` left off the Lua functions (`@LuaFunction` removed): caught by `CCPeripheralGameTests.theFactoryMachinesArePeripherals` ("the Cloud Siphon peripheral lacks getStatus").
- The wall display's making line without the item (`Making`, not `Making Silicon Grit`): caught by `ReadoutsTest` and by the GameTest.
- The thin line made `Stopped`, the no-cloud line made `Idle: no power`: caught by `ReadoutsTest`.
- The full line made `Waiting: full`: caught by `ReadoutsTest` and by the GameTest (a wall display said `Waiting: full` on a full output).
- An unknown state word said as itself, not `Idle`: caught by `ReadoutsTest`.
- The second line left out of the readout (`siphonWork(siphon)` made `"Stopped"`): caught by `ReadoutsTest`.
- The readout kind given a fixed state (`"making"`, in `ReadoutKinds`): caught by the GameTest (a display of a siphon with no power said `Making Silicon Grit`).
- The readout kind given no item name (`""`): caught by the GameTest (a display said `Making`).

Not seen in a client: the line on a wall display. The readout's lines are read in the GameTest and by the unit test, not on a Holo Projector in a game. The words are the goggles' own, shortened for a 48-character line.
