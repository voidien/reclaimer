## Tests & debug tools: check-held also reads the server's log (2026-12-12, `check-held-log`)

Solo 12-12a. A killed probe run (`probe-letgo`) printed "0 vanilla pull backs" for let-go 1, while the server's log had "Tester2 moved too quickly! 1.22,-19.60,0.30" 13 ticks after the let-go, inside the 2 s window. The log was cut short by the low-memory kill, so which side was wrong is not known; the ship-leave grace's merge waits on a `check-held` PASS, so that PASS should not rest on the counter alone.
- `tools/client-test/check_held.py`: `log_pullbacks(text, player)` counts the player's "moved too quickly" and "moved wrongly" warnings in a stretch of the server's log (`build/mp-server.log`, or `build/client-test.log` for `--lan`), read from where the file stood before each let-go's first reading. A "moved too quickly" line there counts against a PASS (`verdict` reads the window's `log`); a count unlike the counter's, or any "moved wrongly" line, is printed beside the let-go.
- `docs/debug-commands.md`: the `check-held` paragraph.

Tests: `test_a_pull_back_only_the_log_saw_warns`, `test_the_log_is_read_for_the_deck_player_s_warnings_only` (19 tool tests OK); each seen to fail by hand (the verdict ignoring `log`; the name match without its word boundary).
Left: not run in a game yet (heavy jobs paused this stretch); stacked on `mp-lan`, whose `--lan` it reads.

## Decisions pending (for the owner)
- (n1212a-da-check-held-log) Decided alone, a test tool: `check-held` also reads the server's log over each let-go, and a "moved too quickly" line there blocks a PASS even when the counter read none. Keep or Undo it.
