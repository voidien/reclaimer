## Tools, Mission Control matches problems by lane key, and its start line stops suggesting --new-token for a given key file (2026-12-04, mission-problem-key)
- **The bug (b).** The smaller snapshot kept a problem when its lane name and PR slug matched a kept lane. Two lanes with one name and slug (a workflow run twice) both passed, so an old lane's problems showed under the kept lane and `left_out` did not count them.
- **The bug (c).** `key_lines` read the key's source from the path alone, so `--token-file` naming the default key file got the "restart with --new-token" hint, and `--new-token` refuses to run with a key file.
- **Fix b.** `glance.problems()` adds the lane's `key` (`lane_key`) to each item; `page_view` builds its shown set from (lane key, slug) and the slim items keep `key`.
- **Fix c.** `lan_token` returns its second value as a `KeySource`, a `str` with a `kind` ("token-file", "env" or "default"); `key_lines` gives the age and the `--new-token` hint only for the "default" kind. A plain string (no kind) still goes by the path, as before.
- Tests: `tools/test_mission_server.py`: two lanes with one name and slug, different keys: only the kept lane's problems show, and `left_out` counts the other's; `--token-file` at the default path gives one start line with no `--new-token` and no age, the default case keeps its hint, the variable's kind is "env".
- Seen to fail (`tools/fault.py` through `tools/light.sh`): 3 faults, each caught, each failure read: the shown set back on the lane name (the old lane's "The owner must pick for old20" found among the shown problems), `key` dropped from the problem items (5 tests failed), the kind ignored (2 start lines, not 1).
- Not seen in a client: no page or text change; the page's problem list reads the same fields.

## Decisions pending (for the owner)
- Decided alone, yours to undo: n1204p-da-mission-problem-key-1: the lane key rides in problem items rather than a new id, because `lane_key` already exists and the page's other lane references use it.
- Decided alone, yours to undo: n1204p-da-mission-problem-key-2: the key's kind rides on a `str` subclass, because `lan_token` keeps its two-value shape for every caller and test, and a plain string still works.
