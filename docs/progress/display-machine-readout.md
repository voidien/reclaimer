## CC track, item 18: a Display Link reads the Helm's state and a machine's progress (2026-11-15)
The third Create Display Link source for our blocks, "a machine's progress, the Helm's state" of item 18's own list (`docs/design/ships-and-stations.md`). `compat/create/MachineDisplaySource` (`create:display_source` entry `void_reclaimer:machine`, "Machine Readout") sends the lines of a machine's own Holo Projector readout, so a board of a player without CC says what the machine is doing: the Helm's speed, heading and attitude, thrusters, fuel and energy (or "Not aboard a ship"), a Chemical or Ion Thruster's throttle, force and supply, a Cloud Siphon's density and power, the cycle and speed of an Electrolyzer and a Spinner, a Launch Controller's wind-up, a Terraforming Spire's pulses and a Backup Core's charges. It refreshes once a second and needs no power and no computer.

The block tag `#void_reclaimer:display_machines` says which blocks offer it (datagen fills it with the nine blocks above; a pack may add others, and one no readout reads says "No reading"). The source tries the machine readout kinds (`helm`, `thruster`, `siphon`, `electrolyzer`, `spinner`, `launch_complex`, `spire`, `backup_core`) in turn with the block pinned (`ReadoutKinds.lines(kind, level, pos, pos)`, which is what the Device readout does), and a kind reads only its own block entity there, so the one that fits gives its lines. The kinds that need no block (clock, cloud, Dyson, player) stay out. A block can offer several sources (Create's `DisplaySource.BY_BLOCK` is a `Multi`): an Electrolyzer offers this one and the Device readout beside it.

Docs: `docs/design/extension-points.md` (the source and the tag), `docs/design/plans.md` ("Machine readout"), `docs/design/ships-and-stations.md` (item 18). Lang: `void_reclaimer.display_source.machine` and `.machine.none`.

Tests: `DisplaySourceGameTests.aMachineReadoutGoesToADisplayLink` (a Helm, a Chemical Thruster, a Spinner and an Electrolyzer each offer the source and send their own lines to a Holo Projector; the Electrolyzer still offers the Device readout; a Heater and a Sky Sensor do not offer it; a block no readout reads says "No reading"; it refreshes once a second).

Faults (`tools/fault.py`, 6 of 6 caught): a readout kind left out of the list (the Spinner reads "No reading"); a block no readout reads sending nothing; the block not pinned (the nearest machine in reach is read, the Helm's lines on a thruster); the readout not refreshing; the tag not wired to the source (the Helm offers nothing); a kind that needs no block first (the mission clock on the Helm).

Checks: `fastTest` (2417 tests), `DisplaySourceGameTests` and `HoloGameTests` (33 tests). No client run: what a Create display board draws from these lines is Create's own, and the test reads the lines at the Holo Projector target.

## Decisions pending (for the owner)
- **One Machine Readout source for all the machines, chosen by block, not one source for each.** A board's "pick a source" list shows one entry, "Machine Readout", and what it sends follows the block behind the link. The other way: one source for each machine (Helm Readout, Spinner Readout and so on), so the list names the machine; it is more entries and more code for the same lines.
- **It sends the Holo Projector's lines as they are,** so the first line is the machine's name in capitals ("HELM", "SPINNER"). The other way: drop that line, since a board usually has its own title.
- **The Station Core, the Fabricator's queue and the Dust Tank are not in it.** They have no Holo readout kind yet; each would need one first. The Device readout already shows their energy and tank.

## Ideas for the owner
- A Display Link source for the Fabricator: the job running, its percentage and what waits in the queue, for a board over a base's crafting. It needs a Holo `fabricator` readout first (a Holo Projector could show it too).
