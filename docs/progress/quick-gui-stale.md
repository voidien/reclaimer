## `quick.sh gui` says "no screen open" instead of printing an old list (2026-11-22, `quick-gui-stale`)
`tools/client-test/quick.sh gui` presses F6 twice and printed `run/debug/gui.txt`. F6 writes that file only for a screen, so with none open it printed the last screen's list as if it were the one open now (tools only; the Omen's idea, 2026-11-22).

- **Fix.** The script reads the file's time before and after its two presses and prints it only if they rewrote it; otherwise it says "no screen open: F6 wrote no list", exits 1 and does not print the old list. No report at all reads the same.
- **Tests.** `tools/test_quick_gui.py` (4), run by `tools/verify.sh` when `tools/client-test/quick` or the test changes: a copy of `quick.sh` beside a stand-in for `xt.py`, with a screen open (its own list printed, not the old one), a screen open and no earlier report, no screen and an old report (says so, exit 1, nothing of the old list), and no screen and no report.
- **Docs.** The usage line in `quick.sh`, and the `client-test` skill's line for `gui`.

Seen to fail (2026-11-22, by hand, since `tools/fault.py` runs Java tests): with the new check turned off (`if false; then`), two of the four fail: "0 != 1 : OldScreen in a 427 x 240 GUI" (the old list printed, exit 0) and "'no screen open' not found in ''".

Not seen in a client: the real game's F6 with no screen open; the stand-in writes what the game does (`GuiDebug.dump` on a screen, nothing otherwise).
