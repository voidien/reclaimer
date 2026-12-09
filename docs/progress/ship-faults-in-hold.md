## Tooling: tools/ship.sh --faults FILE runs the fault checks in the ship's own hold (2026-12-09, ship-faults-in-hold)

From n1209e-idea-ship-faults-in-hold (the owner, 2026-12-09: Build it).

- `tools/heavy.sh tools/ship.sh --faults FILE "subject" "title" body.md` runs `tools/fault.py` on the faults FILE lists, after `fastTest` and before the verify, inside the one heavy hold, so a lane PR queues once instead of twice (faults, then ship). FILE holds fault.py's arguments quoted as in a shell, over any number of lines, faults joined with `--`, `#` starting a comment. A fault not caught or that proves nothing stops the ship with fault.py's last lines (whole log in `build/ship-faults.log`); a file that cannot be read, has a quote left open or lists nothing stops it before the commit. Main's newer `ship.sh` taking over keeps the option. Without `--faults` nothing changes.
- Tests: `tools/test_ship.sh`, with a stand-in `fault.py`: the words reach it as a shell splits them (comment dropped, an empty `''` kept) and before the verify; a fault not caught stops the ship before the verify; a quote left open, an empty list and a missing file each stop it uncommitted; a ship with no `--faults` runs no fault.
- Seen to fail: `tools/fault.py`, 3 of 3 caught (a failed fault ignored; the empty-list check dropped; comments kept as words).
- Docs: `docs/debug-commands.md` (the `ship.sh` row), the script's header.
- Not seen in a client: a tool change.

## Decisions pending (for the owner)

- n1209m-da-ship-faults-file (decided alone): the faults file holds fault.py's own arguments in shell quoting with `--` between faults, run as one fault.py call; why: lanes already write fault.py chains in that form, so a command copies into a file unchanged.
