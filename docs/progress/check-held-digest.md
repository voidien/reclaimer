## Tool: mp.sh check-held prints the recording's grace and leaves (2026-12-12, check-held-digest)

- From the record-kicks-grace builder's idea, under the owner's yes to play-test data tools: after its run, `tools/client-test/mp.sh check-held` runs `tools/playtest_report.py` on the server's recording and prints each player's `let-go grace:` line and `left:` line with the indented lines under them (`check_held.report_digest`), so a lag check shows the grace's refusals beside their pull backs, and any kick with its text, with no separate report step. A player with neither line is left out; none at all says so.
- Tests: `tools/test_check_held.py` `DigestTest` (2 cases). Seen to fail (`tools/fault.py`): 3 of 3 caught (the indented lines dropped, a section heading not ending a player, the player's heading left out).
- Decisions pending (for the owner):
  - (n1211w-da-check-held-digest-lines) the digest prints only the grace and leaves lines, not the whole report (the pull backs and the PASS/WARN are already printed above it; the whole report stays one command away) (tool; decided alone).
- Not seen in a client: a tool's text.
- Ref: `check-held-digest`.
