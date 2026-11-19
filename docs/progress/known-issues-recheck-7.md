## 2026-11-19: the Helm cap known issue rechecked from the code
The `docs/known-issues.md` line "Helm cap" (2026-11-10) was marked "not rechecked". On 2026-11-19 it was read against the code on main. Its first point is still true; its second was out of date and is gone. Docs only.

- **Still true: the turn is not held back at the cap.** `ThrustAllocator.capShare` finds the share of the move keys a ship at its cap keeps. It runs the turn through the allocator in full both with the keys and without them, and it scales only the keys. So a turn made with the main engines can still lengthen the drift.
- **Gone: "the dry-side-jets test asserts behaviour that may be a bug until a decision".** The decision was made: the owner's answer of 2026-11-10 is that at the cap the keys only turn the drift. The test, `AeronauticsGameTests.aShipThatCannotBrakeSidewaysKeepsItsCap`, now asserts that answer: the ship must stay at or under 1.1 against a cap of 1, where it once settled at 1.56.

Not seen in a client: docs only, nothing in the game changes.
