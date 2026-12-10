area: Tests and tools (GameTest harness, CI, scripts)
status: blocked
waits: an owner row, as raising the test limit weakens a refusal under rule 11
checked: 2026-12-09

The guard's hidden-forms test (`claude plugin test tools/claude-mods/reclaimer-guard`, 1592 forms) takes about 3.9 s against the test runner's 5 s limit; with the Omen's load near 10 it timed out once (2026-12-09, guard-gh-reads). Raising its limit changes the held hidden block, a weakening under rule 11, so it waits for a row. (guard-gh-reads, 2026-12-09) (`guard-gh-reads`, 2026-12-09)
