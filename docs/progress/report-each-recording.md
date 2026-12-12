## Tool: the play-test report reads every session in the weekend's bundles (2026-12-12, report-each-recording)

- Given bundle zips, `tools/playtest_report.py` reported only the newest server recording in them; a weekend of several sessions (a restart, a LAN evening and a dedicated-server one) has several, and the others meant unzipping a bundle by hand. Now `--recording STAMP` reports one of them and `--all` reports each, oldest first, split by `---`, the "Bundles" section heading the first only. Beside each server recording go only the client files whose times overlap it (`clients_of`), so one session's clients no longer show beside another's; a client or a recording with no times keeps them all. An unknown stamp is refused, naming the stamps the bundles hold. Under the owner's yes to play-test data tools.
- Test: `tools/test_playtest_report.py` `test_all_and_recording_report_each_session_with_its_own_clients`. Seen to fail (`tools/fault.py`): 4 of 4 caught (clients not split by time, `--all` giving the newest only, `--recording` ignored, the Bundles section in every report).
- Decisions pending (for the owner):
  - (n1211w-da-report-each-recording-split) one Markdown stream with `---` between sessions, oldest first, rather than a file per session; clients go with the session they overlap in time (tool; decided alone).
- Not seen in a client: a tool's text.
- Ref: `report-each-recording`.
