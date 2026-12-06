## Tests: a readout kind is titled exactly when its formatter starts with a title (2026-12-06, titled-kind-check)
- The owner's Build it on row n1205d-idea-titled-kind-check (answered 2026-12-06).
- Closes: n1205d-idea-titled-kind-check
- **What changed:** `display/TitledKindsTest` (unit, fastTest). The registered kinds cannot be reached in a unit test (`DeferredRegister`), so it reads each kind's formatter and `titled` flag from `ReadoutKinds.java`'s source, calls the formatter by reflection with a state of zeros, empty text and first enum constants, and fails when a kind's flag and its first line disagree: a titled kind whose first line is no title (a Control row would drop a line of state), or an untitled one that starts with a title (shown twice). A title starts with a letter and has no small letters ("100000 FE" is not one). `BlockReadoutGameTests.ourKindsWithATitleSayTheyHaveOne` stays: it holds the flag against a list of names in the running game.
- **Tests:** the test itself, 2 cases: the source reader on a sample (a titled kind and a multi-line untitled one) and the title rule; then all 21 kinds of `ReadoutKinds.java` (a floor of 21, so a change in how kinds are written fails loudly).
- **Seen to fail:** `tools/fault.py`, 3 of 3 caught (light lane): `wear` made untitled ("wear=is not titled, but its first line is"), `device` made titled ("device=is titled, but its first line is not a title"), and the title rule taking a number line as a title.
- Check: none (under 100 lines of logic).
- Not seen in a client: a unit test only.

## Decisions pending (for the owner)
- n1206b-da-titled-kind-source: decided alone, yours to undo: the test reads each kind's flag from `ReadoutKinds.java`'s text rather than from the registry. Why: the registry is not reachable in a unit test, the GameTest that reads the registry already exists, and calling the formatters is what the idea asked for.
