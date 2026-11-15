## A script's call under a new pilot tells `pilot` once (2026-11-15, tests only)
- Closes one item of the reviewer's list under "n1112l: every end is told" (2026-11-12, "Known issues"): "`pilot` told from a script's own call while a pilot sits".
- `AeronauticsGameTests.aScriptsCallUnderANewPilotTellsThePilotEndOnce` (aero suite, X 377,000): the script gives `faceDirection`; a player takes the chair and, in the same tick, before the Helm has ticked, the script gives `faceVelocity`. The call answers false and it is the call that tells `faceDirection pilot`; five ticks of the Helm's own tick later that is still the only end, on the game bus and to the listening computer, and the script still has the Helm with no command.
- **Seen to fail:** 2 of 2 faults caught (`tools/fault.py`): the call telling `docked` in place of `pilot` ("false [faceDirection docked]"), and the call telling nothing when its command is not kept ("false []": the tick has nothing left to tell either).
- Docs: `docs/design/extension-points.md`, the `HelmAutopilotEndedEvent` row, names it.
- No game code changed. Still not covered from that list: a ship with two Helms taken by a clamp; a Helm on no ship; a gone Helm telling nothing.

## Decisions pending (for the owner)
- None.

## Ideas for the owner
- None.
