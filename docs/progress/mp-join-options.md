## Dev tools: mp.sh join gets past a new worktree's first-launch screens (2026-12-11, mp-join-options)

- `tools/client-test/mp.sh join` in a worktree whose client had never run waited 150 s and gave up: with no `run/options.txt`, the game stopped at its first-launch screens (accessibility, the first server's warning) short of the server. It now copies the main checkout's `run/options.txt` first when the worktree has none, as `second start` copies `run/`'s for the second player. Found running config-sync's check in a fresh worktree. `docs/debug-commands.md`'s mp.sh entry says so.
- Tests: none (a client launch script); seen working in config-sync's dedicated-server check, which joined in 17 s once the worktree had the main checkout's options.
- Not seen in a client: no player-visible change; the harness's join.

## Decisions pending (for the owner)
- None.
