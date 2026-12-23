## 2026-12-23: a command no game took is thrown away (`quick-stale-command`)
- `tools/client-test/quick.sh` leaves each command in `run/debug/commands.txt` for the game. With no game running it said so and left the file, and the next client in that checkout ran the command as it joined. The likely cause of a play run spent wholly in photo mode: "/vrphoto sheet" ran one second after the join, and no script of that run sends it.
- A command not taken in five seconds is taken back, and `start` clears the file.
- Test: `tools/test_quick_measure.py` (`CommandNoGameTook`), seen to fail without the fix.
- Not seen in a client: a tool.
