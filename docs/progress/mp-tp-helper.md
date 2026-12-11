## Tests, CI & debug tools: mp.sh teleports a player in deep space (2026-12-11, mp-tp-helper)

- The owner's Build it to `n1211w-idea-mp-tp-helper`: `tools/client-test/mp.sh server tp NAME X Y Z [YAW PITCH]`, or `server tp NAME OTHER`, runs the teleport in `void_reclaimer:deep_space` over RCON, so a check no longer spells out `/execute in ...` (a console command runs in the Overworld, where the dimension lock refuses a teleport). Listed in `docs/debug-commands.md`.
- Tests: none beyond `bash -n` and the usage reply for a wrong count of arguments; it builds the same command the 12-11 multiplayer scripts ran by hand. Not run against a server in this PR.

## Decisions pending (for the owner)
- None.
