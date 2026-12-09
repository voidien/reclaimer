## CC: the Artificial Mass's setMass sets twentieths, as the screen does (2026-12-08, cc-setmass-twentieths)

- The owner's Build it of 2026-12-08 on idea n1208d-cc-setmass-twentieths (from the Control Panel PR 40 reviewer). CC's `setMass(share)` took any value from 0 to 1 (0.333), which neither the Artificial Mass's screen (steps of a twentieth) nor the Control Panel's Mass row (the same steps) can set. It now goes through `ArtificialMassMenu.massAfter(asked, 0)`, as the row does: kept to 0 up to 1, then to the nearest twentieth (0.333 sets 0.35, 0.32 sets 0.3), and returns what it set. One rule for all three writers. A script that set a value between the twentieths now gets the nearest one, and the return value says which.
- Tests: `CCPeripheralGameTests.theArtificialMassIsAPeripheral` checks 0.333 sets and reads back 0.35, 0.32 sets 0.3, and 0.5 stays 0.5, beside the range checks it had.
- Seen to fail (`tools/fault.py`, 1 of 1 caught): `setMass` passing the asked value through fails the GameTest ("setMass between the twentieths gave 0.333").
- Docs: `docs/CC_PERIPHERALS.md`, the Artificial Mass's row.
- Not seen in a client: a CC function's return value, checked by the GameTest.
- Known issues: none.

## Decisions pending (for the owner)

- None.
