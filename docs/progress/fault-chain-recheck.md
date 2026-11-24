## A chain of four GameTest faults on one file was tried again (2026-11-24, `fault-chain-recheck`)
The T14's lane of the 2026-11-24 stretch ("CI plus known issues"). The known-issues line about `tools/fault.py` ("in a chain of six faults the last passed as if the code were good, and was caught when run alone; cause not found") named the GameTest path as the likely place, a GameTest fault following another on its file. Tried: four GameTest faults in one run on `ship/MagClampBlockEntity.java` (`STALL_GAIN` 0.05 to 2.0, `STALL_LOOKS` 20 to 2000, the energy check, the reach), each against its own test of `MagClampGameTests`, after a baseline run of each: all four were caught, each with its own failure message, and the file was put back.
- `docs/known-issues.md`: the line says so. It stays open: a chain of six, and two faults on one test, were not tried.
- No code change.

Seen to fail: not a test; the four faults in the run are the evidence (the line is a record of a try that did not fail).

Not seen in a client: a tool; nothing a player sees.
