## Tool: the play-test report compares the bundles' systems and mod versions (2026-12-11, report-bundle-systems)

- Under the owner's "build any similar debug tool" for the weekend's play test, on top of `report-bundles`: given bundle zips, `tools/playtest_report.py` adds a "Bundles" section: one line per bundle (player, server kind, Java, memory, GPU, mod count, from its `system.txt`), then every mod whose version is not the same in all the bundles, each bundle's version beside it ("none" where it lacks the mod). A tester on an older jar of ours, or with a different Create, shows at the top of the report instead of as a strange bug. Listed in `docs/debug-commands.md`.
- Tests: `tools/test_playtest_report.py` `test_bundles_give_the_newest_server_recording_and_each_player_s_client` now checks the section. Seen to fail (`tools/fault.py`): 3 of 3 caught (a missing mod not counted as a difference, the mod list not read, the section left out).
- Not seen in a client: a tool's text.
- Ref: `report-bundle-systems`.

## Decisions pending (for the owner)
- n1211w-da-report-bundle-mods-all: the mod comparison lists every mod that differs, client-only mods on a server bundle included (they read "none" there), rather than keeping a list of client-only mods to leave out: a list would go stale, and a few expected lines cost little. Decided alone (tools).
