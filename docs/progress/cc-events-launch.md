## CC events, PR 3: the Probe Launcher and the Launch Controller (CC track, item 1)
- **`vr_probe_fired`** goes to the computers listening to a Probe Launcher: the target's x, y and z, then the payload as `{name, count}`. `ProbeFiredEvent` comes before the shot and can be cancelled, so the bridge hears it at the lowest priority, as it does the railgun's.
- **`vr_launch`** goes to the computers listening to a Launch Controller: the payload as `{name, count}`, then the satellites and the trusses it counted for. Heard at the lowest priority, so the counts are what the listeners left (`MassDriverLaunchEvent` lets them change). A cancelled launch still uses its payload and raises the controller's launches, so it is sent too (`receiveCanceled`), with both counts 0.
- `listen()` and `stopListening()` on `ProbeLauncherPeripheral` and, for the Launch Controller, on `DysonPeripheral`.
- `CCPeripheralGameTests.TestComputer` and `describe` are open to the package, so a test can stand with its block's rig.
- Docs: `docs/CC_PERIPHERALS.md` (both blocks' functions and events), `docs/design/ships-and-stations.md` (the "Done, PR 3" line).
- Tests: GameTests `CCPeripheralGameTests.aListeningComputerHearsAProbeFired` (a refused shot queues nothing; a real shot gives one event with the target and the drone shell) and `LaunchComplexGameTests.aListeningComputerHearsALaunch` (one truss launched gives one event reading 0 satellites, 1 truss).
- **Not tested:** the two zeros of a cancelled launch (the test listener cancels by the controller's x, which `cancelledLaunchStillUsesThePayload` owns).
- **In-game check still to do** (needs the client): a real computer on each block.
