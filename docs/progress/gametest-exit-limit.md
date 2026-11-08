## GameTest exit limit raised to 60 s (approved idea i025, 2026-11-08)
- `tools/gametest.sh` now gives the server 60 s, not 40 s, to exit by itself after the test summary before it warns "did not exit ... CI would hang" and kills it. A clean shutdown takes about 33 s, close enough to 40 s that the warning fired on healthy runs. i025 is struck from `docs/approved-ideas.md`.
