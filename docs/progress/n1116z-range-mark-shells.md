## Tooling: link shells says whether each parked shell relays (2026-12-09, n1116z-range-mark-shells)

Closes: n1116z-range-mark-shells

- `link shells` adds a line under each shell: whether it passes the signal on as a node of the network (Range Module) and its reach, or
  why not (left without one or its power; left wearing one but in use, gone, wrecked or missing). `debug/ShellRelays`;
  `RangeModule.relaysNow` is now the one rule `RangeModule.nodes` reads too (same conditions). Read-only.
- Tests: `ShellRelaysTest` (unit): a shell left relaying with its reach, one left without, and each reason one left wearing it does not.
- Seen to fail (tools/fault.py, 3 of 3 caught): a shell left without one read as relaying; "gone" dropped; "in use" dropped.
- Listed in `docs/debug-commands.md` (`link shells`); its backlog line deleted.
- Not seen in a client: a chat line of a debug command, read by the unit test.
- Known issues: none.

## Decisions pending (for the owner)

- None.
