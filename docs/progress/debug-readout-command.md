## Debug tools: `debug readout <pos>`, a block's readout kind and both its line sets (2026-12-06, debug-readout-command)
- The owner's Build it on row n1205d-idea-debug-readout-command (answered 2026-12-06). Read-only.
- **What changed:** `debug/ReadoutReadout` and `/void_reclaimer debug readout <pos>` (`command/ModCommands`): the kind its data map entry names (or none, or a gone addon's id), whether it is titled, the Display Link lines and the Control row lines. Listed in `docs/debug-commands.md`.
- **Tests:** `ReadoutReadoutGameTests.theReadoutReadoutNamesTheKindAndBothLineSets` (a Gravity Generator and a stone; X 789_000).
- **Seen to fail:** `tools/fault.py`, 2 of 2 caught: the Display Link lines read as the row's ("six Display Link lines, then five row lines: ...") and the kind read as not titled ("the kind line: ...").
- Check: one, in the main session (123 lines), no must.
- Not seen in a client: a chat readout; its lines are the test's.
