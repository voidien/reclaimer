## Tools, the Mission Control page matches older problems by lane key too (2026-12-04, mission-page-problem-key)
- **The bug.** mission-problem-key fixed the server, but the page still merged the slim and whole problem lists by lane name, PR title and text, and its whole-snapshot mapping dropped `key`. After "Show N more from lanes that ended over 12 hours ago", a left-out lane's note that reads like a kept twin lane's (a workflow run twice) was dropped as a duplicate, so the list came up one short of the N the button named. Found by review, by reading the code.
- **Fix.** `problemKey` in `tools/mission/index.html` uses `item.key` (falling back to the lane name for a snapshot without keys), and the whole snapshot's items keep `key`.
- Tests: `tools/test_mission_server.py`, `PageRuns`: with the twin fixture (now `twin_day()`, shared with the server test), the tap adds both old "Not shipped, as asked." notes, and the counts grow by exactly `left_out`.
- Seen to fail (`tools/fault.py` through `tools/light.sh`): 2 faults, each caught, each failure read: `problemKey` back on the lane name (routine notes 10, not 11), `key` dropped from the mapping (every older problem listed twice: 18 for 10).
- Not seen in a client: no new text; the page's problem list draws the same fields.

## Decisions pending (for the owner)
- Decided alone, yours to undo: n1204t-da-mission-page-problem-key-1: `problemKey` falls back to the lane name when an item has no `key`, because a page served by an older server still merges as before rather than listing every problem twice.
