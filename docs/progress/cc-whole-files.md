## Tests: CC test files are written whole (cc-whole-files)

2026-12-10, the idea n1210-cc-test-whole-files built (standing yes: test helpers). After the towed-rock turtle test read its turtle's `held.txt` empty (red main, GitHub run 48571862247; fixed in turtle-tow-note-whole), every CC GameTest whose Java side waits on a file a computer writes and then reads it now gets that file whole.

## What was built
- `CCRealComputerGameTests.WRITE_WHOLE`: a Lua text block defining `local function writeWhole(path, text)`, which writes `path .. ".part"`, closes it, deletes any old `path` and moves the part in. CC's `fs.open(path, "w")` makes the file at once and the text lands at `close()`, so a test that waited for the file could read it half written.
- Used for `out.txt` (the shared `wrapped` of `CCRealComputerGameTests` and `CCRelayModemGameTests`, the data-disk test's own startup), `win.txt` (orbit keeper and formation tests), `rest.txt` (braking), `found.txt` (rednet test) and `held.txt`/`free.txt` (the towed-rock turtle test, now through the shared writer). `out.txt` keeps its exact text, `END` line included, so `printed` reads it as before.
- `CCRealComputerGameTests.forgetWhole(folder, names...)` deletes a file and its `.part`; used wherever these tests cleared their old files (`startComputerWith`, the turtle's and pocket's start, the data-disk test, braking's `rest.txt`, the tow test).
- Left alone: empty markers whose contents are never read (`up.txt`, `looked`, `asked`, `open.txt`, the desk test's `mark`); `open.txt` was rewritten to the one-line `fs.open("open.txt", "w").close()` form, the same file. Files written by the shipped programs themselves (`count.log` of the-count, `ledger.log` of ledger) are not test code; the tests read them only after `out.txt`, which the startup writes after the program has ended or been stopped at a yield.

## Tests
- `GameTestWholeFilesTest` (fastTest): every `fs.open(..., "w"|"wb")` in a GameTest source's Lua must be the shared writer's own (exactly one) or an empty marker `fs.open(name, "w").close()`; any other fails, naming the file and line. Chosen over matching written names against the Java side's `read(` calls: the data-disk test reads `out.txt` with its own channel code, so the name match would have missed it, and a new reader would have to be taught to the check. A floor of five markers keeps the scan from passing on nothing.
- Fault-checked with `tools/fault.py`: one old-style `out.txt` write put back in `CCRelayModemGameTests.wrapped`; the check failed naming it.
- The races themselves cannot be faulted on demand (they need CC's thread to be read between the open and the close); the touched CC GameTests were run green cold.

## Decisions pending (for the owner)
- (decided alone, tests) The source check is the allow-by-shape kind (shared writer or `.close()` marker) rather than the name match, for the reason above.
- (decided alone, tests) Shipped programs' own files (`count.log`, `ledger.log`) and append-mode writes are out of the check's scope: `boots.log` is read only by the Lua, and `done.log` of `AeronauticsGameTests.aRealComputerDockedHearsOfTheDockAfterItsRestart` is appended a line at a time and read as lines, so a half-written read only shows fewer lines and the wait goes on.

Not seen in a client: test code only.
