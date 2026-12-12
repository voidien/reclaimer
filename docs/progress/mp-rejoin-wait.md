## Tests, CI & debug tools: mp.sh waits for a rejoin (2026-12-11, mp-rejoin-wait)

- Bug fix, found by the join-on-moving-deck builder: `tools/client-test/mp.sh second start` waited for "NAME joined the game" anywhere in the server log, so a rejoin returned at once ("in the server after 0s") on the first join's line, and a rejoin check ran before the player was in. It now waits only past the lines the log had when the client started (`await`'s new FROM argument).
- Tests: `bash -n`, and `await` run on a scratch log: a join line before FROM is not taken (times out), the same line with FROM 0 is. Not run against a server.
- Known issues: none. Not seen in a client: a tool.

## Decisions pending (for the owner)
- None.
