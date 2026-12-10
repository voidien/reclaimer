## tools/ship.sh gives verify 900 s (ship-verify-limit)

2026-12-10, tools. Raised by the `marked-ships-check` lane: its first ship stopped when `tools/verify.sh` ran past `tools/ship.sh`'s 400 s with nothing failed, and the whole run was lost (it merged on a rerun with `SHIP_VERIFY_TIMEOUT=2400`).

## What was built
- `tools/ship.sh`: the verify's limit is 900 s by default (it was 400 s). Of the 54 verifies in the Omen's heavy-jobs log, 4 ran past 400 s, the longest 752 s; 900 s still stops a hung verify within a quarter of an hour. `SHIP_VERIFY_TIMEOUT` still sets it.
- `docs/debug-commands.md`, the `tools/ship.sh` row, says so.
- No new test: the limit's handling is tested in `tools/test_ship.sh` with small limits; only the default number changed.

## Decisions pending (for the owner)
- (Decided alone: tools.) 900 s for every branch, rather than a longer limit only for branches that touch the GameTest harness (the lane's suggestion): the slow verifies were not all harness branches, and one number is simpler to read.

Not seen in a client: a tool change.
