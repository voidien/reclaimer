## Tooling: heavy.sh --queue guesses start times for two slots (2026-12-09, heavy-queue-two-slots)

From n1209e-idea-queue-two-slot-guess (the owner, 2026-12-09: Build it).

- With two slots, `tools/heavy.sh --queue` models both: slot 1 is free at its holder's guessed end, slot 2 at its own holder's (or now when free; a whole-machine job's is slot 1's), and each waiting job starts when the first slot is free and keeps it for its kind's median. A whole-machine job (the full CI, a restart test, the client) starts when both are free and its guess line says `, in both slots`. The guesses assume the memory gate lets a job go beside another, so they can be early when memory is short (said in the header). With one slot nothing changes.
- Tests: `tools/test_heavy.sh`, four new checks (slot 2's shorter holder frees first: the next jobs start at about 30 s and 90 s, not 100 and 160; a whole-machine job at about 150 s; its line says both slots).
- Seen to fail: `tools/fault.py`, 2 of 2 caught (slots never swapped: all three checks fail with 99 159 219; the whole-machine test dropped: the last two fail).
- Docs: `docs/debug-commands.md` (the job-log row's guesses), the script's header.
- Not seen in a client: a tool change.

## Decisions pending (for the owner)

- n1209m-da-queue-guess-memory (decided alone): the guesses assume the memory gate lets a job run beside another; why: MemAvailable later cannot be known, and a late guess was the problem the row named.
