## Tool: the report sets each client's let-go beside the server's release (2026-12-12, report-client-letgo)

- `tools/playtest_report.py`, `client_section` (new `letgo_lines`): under a client's corrections, a "let-gos" line pairs each server `release` of that client's player with the client's own `held` line turning false nearest it within 3 s (`LETGO_MS`), and gives the counts and the median, min and max of client minus server in ms, marked "two machines' clocks" (the spread says more than the sign). It serves the open known issue `mp-held-release-late-packet`: a weekend's numbers for how late a client hears it was let go, which the report did not give though both lines were already in the zips. `docs/debug-commands.md` (the report's paragraph) says so.
- Test: `test_client_files_give_low_fps_spikes_and_corrections_beside_the_server_pull_backs` (a client let-go 200 ms after the server's release; another player's release left out). Seen to fail (`tools/fault.py`): 4 of 4 caught (the let-go read as a grab, the sign flipped, other players' releases counted, a 100 ms window).
- Decisions pending (for the owner):
  - The pairing window is 3 s, nearest let-go to each release, a let-go free to pair twice: decided alone (a tool), row `n1211w-da-report-client-letgo`.
- Not seen in a client: no text a player reads changed.
- Ref: `report-client-letgo`.
