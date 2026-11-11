## `tools/fault.py --warm` (2026-11-11)

The owner's yes on the "Stretch Calls 11-11" page: a fault check on the warm GameTest server, for iterating only.

- `tools/fault.py --warm "main FILTER" FILE OLD NEW ...` sends `main` and `aero` faults to `tools/gametest-warm.sh run`; `unit` and `restart` faults in the same list run cold as before.
- It refuses, before anything runs, when no warm server is up or when a fault is not a class under `src/main/java` (a mixin, a data file, generated JSON): a running server takes only a changed method body. A fault the server then cannot swap in "proved nothing" (exit 3).
- After each fault the files are put back as always, and `tools/gametest-warm.sh swap` (new: compile and swap, run nothing) puts the good classes back into the server. If that fails it says to stop and start the server.
- It prints that the fault check before a ship is run cold. `tools/ship.sh` and `tools/verify.sh` are unchanged.
- `tools/test_fault.py` covers which faults go warm and which files are refused.
- Tried on a real warm server (2026-11-11): a doubled `MassRules.impulse` was caught by two `MassPull` tests in seconds, and the next warm run of the class passed again, so the swap back works.
