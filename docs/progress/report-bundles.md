## Tool: the play-test report reads the testers' bundle zips (2026-12-11, report-bundles)

- Under the owner's "build any similar debug tool" for the weekend's play test: `python3 tools/playtest_report.py BUNDLE.zip... [DIR] [CLIENT_FILES...]` takes the zips `/vrclient record bundle` writes, as they come in, rather than each unzipped by hand. Each bundle's `void_reclaimer/playtest/` is unpacked to a temporary folder (only that folder; a name with `..` in it is skipped); every client recording in it is headed with the bundle's player (`## Client 20261212-195950 (Alex)`), so two players whose recordings started in the same second stay apart; with no DIR the newest server recording found is reported (one in two bundles, a LAN host's and a server's, counts once), the others named at the top; a folder given beside the bundles is the one reported. Listed in `docs/debug-commands.md`.
- Tests: `tools/test_playtest_report.py` `test_bundles_give_the_newest_server_recording_and_each_player_s_client`, `test_bundles_with_no_server_recording_are_refused`. Seen to fail (`tools/fault.py`): 4 of 4 caught (`..` names unpacked, clients keyed by stamp alone, the oldest recording picked, server folders not found).
- Not seen in a client: a tool's text.
- Ref: `report-bundles`.

## Decisions pending (for the owner)
- n1211w-da-report-bundles-newest: given only bundles, the report takes the newest server recording in them and names the others at the top, rather than one report per recording: one play test is one recording, and an older one in a host's folder is usually a rehearsal. Decided alone (tools).
