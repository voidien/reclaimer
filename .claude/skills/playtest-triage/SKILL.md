---
name: playtest-triage
description: Read the zips a multiplayer play test sent back (each player's /vrclient record bundle, the server's debug record bundle) and turn them into findings, known issues and fixes. Use when the owner hands over play-test bundles or a play-test report.
---

The testers send one zip each (`docs/PLAYTEST.md` §10); a LAN host may send two (theirs and the server's, made as the world closes). Keep them out of the repo: copy them to `~/Projects/reclaimer-audit/<stretch>/playtest/zips/` and work there.

1. **One report for the whole weekend:** `python3 tools/playtest_report.py --all ZIPS/*.zip > report.md` from a checkout of `main`. Each server recording is a report of its own, oldest first, split by `---`, with only the clients whose times overlap it. Read it with `sed -n` or `grep`, a section at a time; never print it whole.
2. **Read in this order** (`docs/debug-commands.md`, the report's paragraph, says what each line means):
   - "At a glance": who was pulled back, snapped, kicked or died, and their ping; under it, "No client recording from:" names whose `/vrclient record bundle` is missing: ask them for it (with the record option on, leaving the world made one: the newest zip in their `void_reclaimer/playtest-bundles/`).
   - "Problems": crash reports (is our code in the trace?) and the log lines naming the mod. A crash or an exception through our code comes first, before any lag finding. For a line's context, read the zip's own logs: `logs/latest.log`, the last two games' `logs/<date>-N.log.gz` (a crashed game's log is there once the tester started again) and `crash-reports/`, e.g. `unzip -p Z logs/latest.log | grep -n -m 20 -iE 'void_?reclaimer'` or `unzip -p Z 'logs/*.gz' | zcat | grep -n -m 20 ...`.
   - "Bundles": a tester on another jar of ours, or a mod version that differs.
   - Each player's section, then "Marks": what the testers flagged and the numbers around it.
   - Each client's section: its corrections beside the server's pull backs, and the "let-gos" line, how much later than the server's release the client saw its let-go (median, min, max). Two machines' clocks, so compare the spread across players, and set it beside their ping: a spread well past one ping is the late let-go of `mp-held-release-late-packet`.
3. **Match each finding to what is known** before calling it new: `docs/known-issues.md` (by area; the open multiplayer one is `mp-held-release-late-packet`: pull backs 17 to 41 ticks after a let-go from a fast deck), and the known lines at the end of `docs/PLAYTEST.md` §9d. A snap that lines up with a teleport, or a move carried on a vessel, is not a finding: the report already says so.
4. **Reproduce before fixing:** `tools/client-test/mp.sh` (a dedicated server, a second client, `lag MS [JITTER]`, `check-held`) and `/void_reclaimer debug vessel`, `debug speedcheck` (`python3 tools/debug_lookup.py <what you want to do>` finds the rest). A finding that only lag shows gets a `check-held`-style run first.
5. **Write it down:** one `docs/progress/playtest-<date>.md` note with the findings, each with its player, time (`t_ms`) and the report's numbers. A new problem gets its own `docs/known-issues/<slug>.md` (one paragraph; `python3 tools/known_issues.py`). A fix is its own small PR, bug fixes straight away; a design question from the test is a row on the Running page (`decision-page` skill).
6. **Tell the owner** what the testers met, worst first, in the stretch's report, with the report's file path.
