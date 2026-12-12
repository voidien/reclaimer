## Debug: a play-test bundle takes the logs of the last two games (2026-12-12, bundle-earlier-logs)

- A bundle took only `logs/latest.log`, which the game starts afresh each time: a tester whose game crashed, and who started it again to run `/vrclient record bundle`, sent the new game's log, and the crashed game's sat in `logs/<date>-N.log.gz`. Now `PlaytestBundle.pick` also takes the newest `EARLIER_LOGS` (2) of the `logs/*.log.gz` written in the last 3 days, for both the client's bundle and the server's (a server restarted after a crash). `docs/PLAYTEST.md` §10: after a crash, start the game again, join any world and make the bundle there. Read-only, no save, no packet; under the owner's yes to play-test data tools.
- Test: `PlaytestBundleTest.theNewestTwoEarlierLogsOfTheLastThreeDaysGoInBesideTheLatest`. Seen to fail (`tools/fault.py`): 4 of 4 caught (every earlier log taken, the 3-day limit dropped, the oldest two taken, none taken).
- Decisions pending (for the owner):
  - (n1211w-da-bundle-earlier-logs) the newest 2 earlier logs of the last 3 days, beside `latest.log` (tool; decided alone).
- Not seen in a client: no text a player reads changed.
- Ref: `bundle-earlier-logs`.
