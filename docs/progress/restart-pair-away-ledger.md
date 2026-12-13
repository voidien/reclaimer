## Tests: the away ledger's move over a real restart (2026-12-13, restart-pair-away-ledger)
The owner's Build it on `n1212c-idea-restart-pair-saved-moves` (2026-12-13): `away-ledgers-one-file` moved three attachments into one ledger and was tested in one run only.
- `AwayLedgerGameTests.anOldAwayLedgerSaveMovesIntoOneLedgerOverACrash` (a restart pair, main suite): the first half sets the three old attachments (`CORES_GONE`, `CREW_AWAY`, `SEATS_AWAY`), writes them to the disk (`RestartTests.saveLevelData`, in the same tick, so nothing moves them first) and crashes; the second half reads the attachments straight (no `AwayLedger.of`, which would move them itself) and finds them gone and every line in the ledger.
- In `.github/workflows/build.yml`'s `restart:` matrix; not in `tools/restart-batch.txt`, as its first half crashes.
- Faults: 2, run by `tools/ship.sh --faults` in the landing hold (the ledger not written by the move; one old attachment left behind).
- Closes: n1212c-idea-restart-pair-saved-moves
- Not seen in a client: a test only.
- Left: the row named "a restart pair for every saved-data move"; this is the one move it named. Later moves get theirs in their own PRs.
