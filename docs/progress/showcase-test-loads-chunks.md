## Tests: a showcase GameTest loads its site's chunks on the spot (2026-12-09, showcase-test-loads-chunks)

Red `main` on GitHub, run 48378847356 (on 4e4744ed1): `showcase_blocks_machines` and `showcase_shell_titan` "never finished building", each 400 ticks in 147 to 333 ms. The cause is the one `gametest-area-sync-load` fixed for `TestAreas`: the builder's "wait for chunks" step waits in ticks for chunks that load off-thread in wall time, while the GameTest server ticks back to back.
- `ShowcaseChecks.build` loads the site's chunks (and a 2-chunk ring when the exhibit needs entities) on the server thread before it queues the build. The builder itself is unchanged: in a game it still waits for its tickets.
- Tests: the whole main (2309) and aero (291) suites pass on the branch. No fault check: the old wait fails only by timing (a runner ticking faster than chunks load), which a local run does not reproduce.
- Not seen in a client: test harness only.

## Decisions pending (for the owner)
- None.
