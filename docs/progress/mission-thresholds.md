## Tools, Mission Control's alert limits move to tools/mission/thresholds.json (2026-12-04, mission-thresholds)
- **New file.** `tools/mission/thresholds.json` (with `as_of` and a `comment`) holds the alert limits that were constants in `glance.py`, at today's values: `look_hours` 12, `stuck_agent_min` 30, `quiet_s` 120, `stuck_lock_min` 75, `stuck_factor` 3, `stuck_slack_min` 15, `usual_runs` 3, `worktree_hours` 24, `page_hours` 12, `late_refresh_s` 20. Edit it and the next snapshot uses it; no restart.
- **glance.py.** `glance()` takes the file's dict (`limits`) and the reader's own error lines (`limits_errors`). `read_limits()` keeps every good key; a missing key, a value that is not a positive number (a whole one for `usual_runs`), or a key nothing reads takes the default or is ignored, and each gets one plain line in `limits_errors`. The constants stay as the defaults (`DE6 faults, each caught, each failure read: the file ignored in `snapshot()` (the limits came back 30, not 7), the stuck count back on `STUCK_AGENT_S` (0 stuck, not 1), a bad key kept (the odd values came through), the second `load_prices` back (2 calls, not 1), the page not reading the limits (empty help numbers), and `page_view` back on `PAGE_HOURS` (2 lanes left out, not 0).`). The glance carries `limits` and `limits_errors`. `doing`, `pr_line`, `build_lanes`, `lock_state`, `unshipped_worktrees` and `needs_you` take the limits too, defaulting to `DE6 faults, each caught, each failure read: the file ignored in `snapshot()` (the limits came back 30, not 7), the stuck count back on `STUCK_AGENT_S` (0 stuck, not 1), a bad key kept (the odd values came through), the second `load_prices` back (2 calls, not 1), the page not reading the limits (empty help numbers), and `page_view` back on `PAGE_HOURS` (2 lanes left out, not 0).`. The `sys.path` insert now happens only when the folder is not already on the path.
- **collect.py (fix d).** `snapshot()` reads `thresholds.json` once (`load_limits`; an unreadable file gives every default and one line) and `prices.json` once (`read_prices`), and passes the prices to `collect_agents` and to the cost note. The second `cost.load_prices()` is gone. `collect_agents` still reads the prices itself when a caller gives none. `snapshot(thresholds=PATH)` reads another limits file, for tests.
- **server.py.** The slim snapshot keeps an older lane for the glance's `limits.page_hours`, else `PAGE_HOURS`. It carries only the limits the page draws (`PAGE_LIMITS`: `stuck_agent_min`, `stuck_lock_min`, `late_refresh_s`), so the phone's snapshot stays under a third of the whole one. `PAGE_LANES` and `LANES_SHOWN` stay in code.
- **index.html.** The "Last 12 hours" help fold reads its 30 and 75 minutes from the limits, and the "updated" line turns red after `late_refresh_s`. A bad value leaves the page's own number.
- **Docs.** The `server.py` row in `docs/debug-commands.md` names the file and its keys.
- **Tests.** `tools/test_mission_collect.py` (`Limits`, and one in `CostOnCards`):
  - the real file reads clean and equals the defaults;
  - `stuck_agent_min` 1 marks an agent quiet for 2 minutes as stuck, and the defaults do not;
  - `quiet_s`, `stuck_lock_min` and `worktree_hours` change their lines;
  - a broken file, odd values and a non-object give the defaults plus one error line each, never a crash;
  - a snapshot calls `load_prices` once (a stub counts the calls) and uses the limits file it is given.
  `tools/test_mission_server.py`:
  - `page_hours` 24 keeps the lanes that ended 14 and 20 hours ago;
  - a glance with no limits keeps `PAGE_HOURS`;
  - the slim snapshot keeps only the page's limits;
  - the Mission row names the file and every key;
  - the page harness shows the help numbers from the limits (45 and 90), and a bad value is not written.
- Seen to fail (`tools/fault.py` through `tools/light.sh`): 6 faults, each caught, each failure read: the file ignored in `snapshot()` (the limits came back 30, not 7), the stuck count back on `STUCK_AGENT_S` (0 stuck, not 1), a bad key kept (the odd values came through), the second `load_prices` back (2 calls, not 1), the page not reading the limits (empty help numbers), and `page_view` back on `PAGE_HOURS` (2 lanes left out, not 0).
- Not seen in a client: the page change is two numbers in a help fold, which the node page harness reads, and the colour of the "updated" line, whose limit is unchanged at 20 s.

## Decisions pending (for the owner)
- Decided alone, yours to undo: n1204p-da-mission-thresholds-1: the values stay today's, because this PR moves the limits to a file and changes none of them.
- Decided alone, yours to undo: n1204p-da-mission-thresholds-2: the long limits are written in minutes (`stuck_agent_min`, `stuck_lock_min`, `stuck_slack_min`), because the owner thinks of them in minutes and the page's help says minutes.
- Decided alone, yours to undo: n1204p-da-mission-thresholds-3: one file holds all alert tuning, including the page's `page_hours` and `late_refresh_s`, so there is one place to look.
- Decided alone, yours to undo: n1204p-da-mission-thresholds-4: size caps (`PAGE_LANES`, `LANES_SHOWN`, the slim snapshot's text lengths) stay in code, because they shape the page's size, not when something needs the owner.
- Decided alone, yours to undo: n1204p-da-mission-thresholds-5: a key in the file that nothing reads is listed in `limits_errors`, because a typo (`stuck_agent_mins`) would otherwise be silently ignored.
- Decided alone, yours to undo: n1204p-da-mission-thresholds-6: `limits_errors` is in the snapshot but not drawn on the page yet, because drawing it is a page step of its own (rule 7); it shows in `/api/snapshot` and `collect.py --json`.
