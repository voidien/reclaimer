## A Helm on no ship tells its ends, a gone one none (2026-11-15, tests only)
- Closes two items of the reviewer's list under "n1112l: every end is told" (2026-11-12, "Known issues"): "a Helm on no ship (an end with no ship); a gone Helm telling nothing". Neither had a test because the test listener recorded only ends of Helms on ships named `vr_test_`.
- `TestEventListeners.WATCHED_HELMS`: block positions of Helms on no ship whose ends a test records too. Test code only.
- `CCPeripheralGameTests.aHelmOnNoShipTellsItsEndsAndAGoneOneNone` (main suite, at 60,600 80 600): a script gives a Helm in the world `faceDirection` (kept, and the script does not fly), then `clearAutopilot()`: `faceDirection cleared` is told once, naming no vessel, in deep space. It gives `faceVelocity` and the Helm's block is broken: nothing is told, and a `clearAutopilot()` that still reaches the old block entity tells nothing either.
- **Seen to fail:** 2 of 2 faults caught (`tools/fault.py`): `tellEnded` without its `isRemoved()` check ("the game bus was told [faceDirection cleared, faceVelocity cleared]"), and `tellEnded` only for a Helm on a ship ("told []").
- Docs: `docs/design/extension-points.md`, the `HelmAutopilotEndedEvent` row, names the test and the watched set.
- No game code changed. Still not covered from that list: a ship with two Helms taken by a clamp.

## Decisions pending (for the owner)
- None.

## Ideas for the owner
- None.
