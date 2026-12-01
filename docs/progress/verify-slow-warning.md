## Tools: verify warns when the main suite runs 20% over its week's median (2026-11-30)
- **What changed:** the owner's answer to row n1201a-i-tests ("verify warns when the main suite runs 20% over its weekly median").
  - `python3 tools/run_log.py slow SUITE SECONDS` reads the run log. It takes the passing verify runs of that suite, on this machine, in the last 7 days.
  - When there are at least 10 of them and SECONDS is more than 20% over their median, it prints one `slow` line. The line gives the seconds, how far over, the median and how many runs it rests on, with the hint to compare the `Running test batch` start times in `build/gametest-main.log` against a run from before (how the 11-29 slowdown was found).
  - Otherwise it prints nothing. It never fails: an error is printed to stderr and swallowed, as `append` does.
  - `tools/verify.sh` asks it in one line, after a passing `main` suite and before that run's own line goes in the log, so the run is not part of its own median.
  - On the Omen's log tonight the median is 503.5 s over 158 runs: 900 s warns, 400 s says nothing.
- **Docs:** `docs/testing.md` (the run log's paragraph) and `docs/debug-commands.md` (the `run_log.py` row) describe the warning.
- **Tests:** `tools/test_run_log.py` gains `SlowTest`, five cases:
  - a run well over the median warns, with its numbers and the hint;
  - exactly 20% over, or under, says nothing;
  - nine runs say nothing;
  - other machines', failed, other suites', `ci` and week-old runs are left out, and do not pull the median down;
  - an unreadable log says nothing and exits 0.
  - All 8 tests of the file pass, and `tools/test_verify_order.py` passes.
- **Faults (`tools/fault.py`, tool test), 6 of 6 caught:**
  - the 20% line raised to 100%: "'main took 400 s' not found in ''";
  - the 10-run minimum dropped: the too-few case failed, "'' != 'slow  main took 900 s, 200% over its medi...'";
  - each of these failed the left-out case with that same line: the machine filter dropped, the result filter dropped, the 7-day window dropped, the suite filter dropped.
- **Left:** the warning reads only verify's own runs. A run beside the Aeronautics suite (two test slots) and one alone are mixed in one median. On the Omen both kinds are common, so the median sits between them.

## Decisions pending (for the owner)
- None.
