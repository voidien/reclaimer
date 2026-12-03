## Tools: `tools/ideas_built.py` dates an idea by its short id (2026-12-03, ideas-built-dates)
- From row(s): n1116z-ideas-built-dates (answered Later; built under the standing yes for test helpers and debug aids when a stretch runs out of approved work, owner 2026-11-16: the UI redo's next step, the Control Panel, waits on its calls `n1203d-cp-*`)
- Closes: n1116z-ideas-built-dates
- **Why:** the ideas checker matched only ideas that carry a written date, and new ideas start with a short id that holds the day instead (n1121b-x), so most new ideas were left out of a prune's check.
- **What changed:** `ideas_built.day(line)`: the first date in the line, else the day of its short id (`progress_fold.idea_id`; `n1121b-x` is 11-21), in this year or, for a day still to come, the last; an id with no such day (an i-number, month 13) gives none. The name match and the "left out" count both use it. The module docstring and its row in `docs/debug-commands.md` say so.
- **On the real list (main d1de2380b):** 44 of 453 ideas look built, against 12 by dates alone; 323 have neither date nor id and stay left out (404 before). A reading aid for the next prune: it closes nothing.
- **Tests:** `python3 tools/test_ideas_built.py`, two new tests (6 in all): an id-dated idea counts a command added after its day, its own day does not count, an idea with neither stays out; the year rolls back for a day still to come, a written date wins, an i-number and a month 13 give none.
- **Seen to fail:** 3 of 3 faults caught, each failure read (`tools/fault.py "tool python3 tools/test_ideas_built.py"`): the short id ignored, the year never rolled back, the "left out" count by dates alone.
- Not seen in a client: a script only, no game change.

## Decisions pending (for the owner)
- (n1203e-da-ideas-built-dates) Decided alone (a tool): `tools/ideas_built.py` reads an undated idea's day from its short id, this year or the last when the day is still to come. Why: ids carry no year, and the tool only ever looks back.
