## Tools: heavy-wait-eta, --wait says when a queued job starts (2026-12-19, heavy-wait-eta)

The owner's Build it on `n1218k-idea-heavy-eta`: `tools/heavy.sh --wait` on a queued job now says when it starts.
- `wait_state()`'s queued line ends with `--queue`'s own guess for that ticket (`; starts about HH:MM (in Ns), runs about ...` or `; starts no sooner than ...`), read from `show_queue`'s output in a subshell, so `--wait` and `--queue` never disagree and neither's variables touch the other's. An agent had waited 25 minutes at place 2 with no idea when its turn came.
- `docs/debug-commands.md`: the `--wait` row says so.

Tests: `tools/test_heavy.sh` checks the queued line carries the guess; the "by process id it says the same" check now compares the two calls without the guess, since it is a clock reading ("in 2s", then "now"; it failed that way on the first run). Faults: the guess left off the line, caught by the new check.

Known issues: none.

## Decisions pending (for the owner)
- None.
