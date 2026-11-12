## GameTest failures say the game tick (i020, the first half)

- **The line.** After the game's own "NAME failed at X, Y, Z! ..." the log now has "NAME failed in game tick N, M ms into
  the test" (`gametest/TickReporter`, set as the reporter when the GameTest server is about to start, and nowhere else).
  It hands every call on to the game's own reporter first, so nothing that reads "failed at" changes.
- `tools/verify.sh` and `tools/ci-local.sh` print that line with the failure.
- **Tests:** `TickReporterTest` (the words). Seen in a real run: a test made to fail printed
  "thedebugcommandplantsunreadableitems failed in game tick 34, 379 ms into the test" under the game's line.
- **Left of i020:** a log line when a ship is assembled or removed. It needs a hook on Sable's side that we do not use
  yet; the line in `docs/approved-ideas.md` now says so.
