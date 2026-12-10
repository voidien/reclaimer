## tools/ship.sh reads a quoted same-test target (ship-same-test-quoted)

2026-12-10, tools. Found by the `swarm-earth-night` lane: its faults file's first line was `same-test: 'main aTest'`, quoted as each fault line writes its own test, and the quotes reached `tools/fault.py` as part of the target, which refused it ("Run what?") only after the lane's whole heavy-queue wait.

## What was built
- `tools/ship.sh` reads the `same-test:` target as a shell would (`shlex.split`, then joined), so `same-test: 'main aTest'` and `same-test: main aTest` are the same target. A quote left open is refused as before ("cannot read the faults").
- `tools/test_ship.sh`: a quoted header reaches `fault.py` as `--same-test|main aTest`. Fault-checked: the fix taken out, the test fails.

## Decisions pending (for the owner)
- (Decided alone: tools.) A quoted target is read, not refused; the lane's other suggestion, checking the target in `--precheck`, is left: with quotes read, the only bad target left is a misspelt kind, which `fault.py` refuses at once.

Not seen in a client: a tool change.
