## 2026-12-24: a two-player check can freeze the second client (`mp-stall-client`)
- `tools/client-test/mp.sh second stall MS` stops the second client's process for that long and lets it go on, however the command ends. 1 to 20,000 ms: the server drops a client silent for 30 s.
- Why: the review of `coast-waits-for-client` found a fault only a client that hangs right after a portal can meet, and nothing could make one hang.
- Tests: `tools/test_stall.py` (it stops and goes on; told to stop early it still lets go; a wrong time is refused). Seen to fail: without the let-go, and with SIGTERM left to end it at once.
- Built without asking, as a test helper that touches no save and no gameplay (the standing yes).
Not seen in a client: no stall right after a portal has been flown with it yet; its own test freezes a plain process.
