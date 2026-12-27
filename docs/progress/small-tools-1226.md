## Tools: a named crash counts as a caught fault, and a ship's notes are read before it queues (small-tools-1226, 2026-12-26)
Two ideas the owner said yes to.
- Closes: n1226x-i-fault-named-crash, n1226z-i-fold-check-first
- **`tools/fault.py` takes a named crash.** `"aero aTest crash: Sub-level assembly attempted"` is caught when the server ended in a crash whose exception, a cause of it or their stack frames hold that text (read from this run's `build/gametest-SUITE.log`). It works for `main`, `aero` and `restart` tests. A crash nobody named, or another one than was named, proves nothing, as before. The crash report's lists of mods and system facts are not searched, since they hold words of any kind.
- **Limits:** such a fault runs alone under `--group`, and `--warm` refuses it.
- **`tools/heavy.sh` reads a ship's notes before it takes a ticket.** It runs `tools/progress_fold.py --check` on the notes the branch adds or changes, committed or not, for `tools/ship.sh` and for a landing script that calls it. A note the fold would refuse queues nothing. `tools/ship.sh` still checks as before, once it runs.
- `progress_fold.py --check` now counts a note that is not committed yet as one the branch adds. It only warned of such a note's missing ids before.

Tests: `tools/test_fault.py`, `tools/test_heavy.sh`. The crash reader was also tried on the seven logs kept from the docking crash of today: it finds the crash in the five that have one.

Seen to fail (`tools/fault.py`, 8 of 8 tool faults): any crash taken for the named one, the whole log read as the crash, an older run's log, a crash counted though the tests passed, a named crash in a shared run, no note check before the queue, uncommitted notes left out of it or only warned of. The ninth is the real thing: with the line that drops emptied ships taken out of `ShipSaveGuard`, `aStationIsSetDownInTheTickItWasAssembled` crashes the server, and the fault is caught by that crash's name. This branch's own ship ran it.

Known issues: none.

Not seen in a client: tools, nothing in the game.
