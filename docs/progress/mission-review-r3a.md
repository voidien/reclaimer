## Tools: Mission Control's header, Needs you strip and plan labels after review r3-A (2026-12-04, mission-review-r3a)

Three "should" findings of the r3-A review of mission-sources and mission-sources-page, each checked against the code first and all three true.

- **The header no longer turns red on a normal refresh.** `generated` is stamped when a collect starts and a collect takes about 6 s here (more under load), so the shown age cycled 6-16 s against the 20 s limit. The time shown still comes from `generated`; red now counts from this tab's last good fetch (`late_refresh_s`), or from a snapshot that arrived already three limits old (the server's cache is stuck). New page test: a snapshot 16 s old on arrival is not red; one 8 s old with a 5 s limit is not red; one 16 s old with a 5 s limit is.
- **A failed source is one plain sentence in Needs you.** "Mission Control could not read the alert limits; the reason is under Where the data comes from." The raw error (a path, an errno, a script's stderr) stays only behind the sources fold's details tap. Tests: no `/` and no `Errno` in any source item, and a missing limits file at an absolute path.
- **Each plan's source has its own name.** The label comes from `glance.plan_name`, the name Health draws ("the progress of the control panel plan"), from the folder, so a broken plan file is named too. The label test now has two slug-named plans and a broken one.

Docs: `docs/debug-commands.md` (Mission Control's row) and the `late_refresh_s` line in `tools/mission/thresholds.json`.

Faults (`tools/fault.py`, 4 of 4 caught): red back on the stamp's age; the stuck-cache term removed; the error back in the strip; the plan label back to "a plan".

Not seen in a client: a page change, tested in node by `tools/test_mission_server.py`; no game text.

## Decisions pending (for the owner)
- n1204t-da-mission-review-r3a-1: the header also turns red when a snapshot arrives already three times `late_refresh_s` old, so a stuck server cache still shows; the factor 3 leaves room for a slow collect on a busy machine with no new setting.
- n1204t-da-mission-review-r3a-2: the Needs you sentence for a failed source points at the fold by its title ("the reason is under Where the data comes from") rather than saying "tap"; the item itself already opens that fold.
- n1204t-da-mission-review-r3a-3: a plan's source label is lower-cased inside the sentence ("the progress of the control panel plan") and gets " plan" added when its folder name lacks it, so the fold's sentences read as prose.

## Ideas for the owner
- (n1204t-mission-collect-time) **Show the collect time.** The header could show the collect's own duration behind a tap ("collected in 6 s"), which would make a slowing collector visible before it matters.
