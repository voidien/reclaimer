## heavy.sh says when it waits (approved idea i033, 2026-11-08)
- `tools/heavy.sh` prints "heavy.sh: waiting for another heavy job to finish" when the lock is already held, so a queued verify, landing or GameTest run is not taken for a hang. The other half of the idea, exit 134 read as a JVM crash, was already in `tools/verify.sh` ("the JVM crashed, not a test: run it again"). i033 is struck from `docs/approved-ideas.md`.
- Checked by hand while a full CI run held the lock: `timeout 3 tools/heavy.sh true` printed the line and waited.
