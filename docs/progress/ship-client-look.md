## tools/ship.sh warns about player text with no client look (2026-11-16)
From the owner's answer `b1116-client-look` (the Next Stretch Calls page): text a player reads is looked at in the test client before the stretch ends, in one batch if need be, rather than before each merge. `tools/ship.sh` now warns, without stopping, when a branch adds lines to `en_us.json` or a lang provider and none of its progress notes has a `Client look:` or `Not seen in a client:` line, so the batch look is not forgotten.

- **Tests:** `tools/test_ship.sh`: a branch adding text with a plain note is warned about and still lands; one whose note has `Client look:` is not warned about. With the warning silenced, the first fails.
- `HANDOFF.md`'s "Tests" rule says so.
