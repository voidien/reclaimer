## CC: 310 more functions belong to no computer mod (shared-functions-2, 2026-12-26)
Step 3 of the computers and servers plan, second part: the peripherals that need CC: Tweaked for only some of their functions.
- **What moved:** 310 functions of 33 peripherals, by a script that reads each function and leaves behind every one that names something of CC's, or a helper that does. With part 1, 446 of our 678 functions need no computer mod.
- **What stays in `compat/cc` for now:** functions that throw CC's error, take the calling computer, or answer several values; `listen` and the events; the plain blocks with no block entity (doors, sensors); the turtle and pocket upgrades. They follow when CogScript needs them.
- Names, arguments and answers are the same, and so is the bundled help.

Tests: `SharedFunctionsTest` (part 1) covers the new classes; `CCPeripheralGameTests` and the other CC GameTests call them as before.

Seen to fail: part 1's four faults, planted with these classes in place.

Not seen in a client: nothing a player sees changed.
