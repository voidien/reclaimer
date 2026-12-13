## Tooling: `tools/heavy.sh --checks` runs a branch's checks in one place in the queue (2026-12-13, heavy-checks)
The owner's "Build it" on `n1213a-idea-heavy-batch-verify` ("Build rn"): the jump builder queued its compile and fault checks as one batch and its verify apart, 20 to 40 minutes a wait each on a busy morning.
- `tools/heavy.sh --checks [FAULTS_FILE]` writes `build/heavy-checks.batch` with `./gradlew compileTestJava fastTest -q`, then `tools/fault.py --file FAULTS_FILE` when given, then `tools/verify.sh`, and runs it as `--batch` runs a file: one hold, stopping at the first step that fails, with its status. It refuses (status 2, no ticket) away from a checkout's top (no `tools/verify.sh`) or when the faults file cannot be read. `VR_CHECKS_PRINT=1` prints the steps and takes no ticket.
- The builder agent (`.claude/agents/builder.md`) is told to use it, and `docs/debug-commands.md` lists it.
- Tests: `tools/test_heavy.sh`, seven new checks: the steps with and without a faults file, a run through stand-ins for gradlew, fault.py and verify.sh in order as one job in the job log, a failing verify's status, both refusals, and no ticket left.
- Seen to fail: two faults by hand (the verify step left out: 4 checks fail; the fault step never written: 2 fail), then put back.
- Not seen in a client: a tool.
- Closes: n1213a-idea-heavy-batch-verify
- Ref: `heavy-checks`.

## Decisions pending (for the owner)
- None.
