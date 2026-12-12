## Tools: `tools/test_ship.sh`'s fixed note gives its idea a short id (2026-12-11, test-ship-idea-id)

- Since f9ddddbbe the progress check refuses a new idea with no short id, and `tools/test_ship.sh`'s "a ship with the note fixed" still wrote `- An idea.`, so the check failed on main and every `tools/verify.sh all` failed `verified` (found by the Lever A builder). The fixture's idea is now `- (n1211w-fixture-idea) An idea.`.
- Tests: `bash tools/test_ship.sh` passes ("ok ship.sh"); it failed on main before.
- Left: nothing.
- Ref: `test-ship-idea-id`.
