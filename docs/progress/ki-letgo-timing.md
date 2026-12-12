## Docs: the late let-go known issue gets the let-go's timing (2026-12-12, ki-letgo-timing)

- `docs/known-issues/mp-held-release-late-packet.md` (and the list, by `tools/known_issues.py`): the report's new "let-gos" line (`report-client-letgo`), read over `mp.sh check-held`'s recording of 12-11 22:36 with its two clients' files (`~/Projects/reclaimer-w62/run-server`, `run`, `run-2`; one machine, one clock, 150 ms each way), shows Tester2's client ending its hold 186, 196 and 203 ms after each of the server's 3 releases: one way's lag and about a tick. The pull backs come 17 ticks and more after the let-go, so the client is not still held when it falls back; the issue's own guess that it "may keep riding its lagging copy of the deck" is narrowed to what it does after its let-go. The 12-11 22:54 run gave +210 ms for its one let-go.
- Decisions pending (for the owner):
  - None (a known issue's evidence).
- Not seen in a client: no text a player reads changed.
- Ref: `ki-letgo-timing`.
