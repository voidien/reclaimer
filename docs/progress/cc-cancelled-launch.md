## A cancelled launch is told as counting for nothing (2026-11-15, tests only)
- Closes the known issue of "CC events, PR 3: the Probe Launcher and the Launch Controller": "Not tested: the two zeros of a cancelled launch (the test listener cancels by the controller's x, which `cancelledLaunchStillUsesThePayload` owns)."
- `LaunchComplexGameTests.cancelledLaunchStillUsesThePayload` (main suite) now has a computer listening to the controller too: the launch the test listener cancels gives it one `vr_launch` with the truss module as the payload, 0 satellites and 0 trusses. What the test checked before (the payload used, the launch counted, nothing added to the swarm) is unchanged.
- **Seen to fail:** 2 of 2 faults caught (`tools/fault.py`, cold, both in `compat/cc/CCEventBridge.java`): the trusses sent as the event has them, cancelled or not (the computer heard 1 truss); the handler without `receiveCanceled` (the computer heard nothing).
- Docs: `docs/design/ships-and-stations.md`, CC events "Done, PR 3", names it.
- No game code changed.

## Decisions pending (for the owner)
- None.

## Ideas for the owner
- None.
