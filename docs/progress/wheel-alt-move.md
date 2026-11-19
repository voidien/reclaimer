## UI: a Module Wheel saved on Left Alt moves to the key under Esc once (2026-11-19)

The owner's answer of 2026-11-19 on the Running page (row `n1119j-wheel-alt`, as recommended): "Move a saved Left Alt to the key under Esc once, at start".

- The Module Wheel moved from Left Alt to the key under Esc on 2026-11-13 (48ba51d2b), but a game's `options.txt` keeps the key it saved, so anyone who played before kept the wheel on Left Alt, where its screen stops the body's Free Look on any body with tool mounts.
- New `client/input/KeyMoves`: on the first client tick, a Module Wheel still on Left Alt with no modifier moves to its default (the key under Esc), the options are saved, and the key lookup is rebuilt, as the Codex's Controls page does. A line in the log says so.
- Once per game folder: the moves done are lines in `config/void_reclaimer-key-moves.txt`, and a move is marked done whether or not it changed anything, so a player who picks Left Alt again later keeps it, and a player who chose another key is never touched. Not a client config value, so it doesn't show on the config screen.
- Unit test `KeyMovesTest` (4): the old key moves the first time, never again once done, never from another key or with a modifier, and the file's blank lines and comments are skipped.
- `docs/design/ui.md` ("Keys") says so; the known-issues line about a saved Left Alt is gone.

Seen to fail (`tools/fault.py`, 3 of 3 caught):
- With the "not done before" check dropped, `aMoveDoneBeforeIsNotDoneAgain` failed: a player who put the wheel back on Left Alt after the move would lose it again.
- With the modifier check dropped, `anotherKeyOrAModifierIsLeftAlone` failed: Ctrl+Left Alt, a key the player chose, would move.
- With the comment skip dropped, `theFileSkipsBlankLinesAndComments` failed: the file's `#` line came back as a move done.

Client look (w13's own test client, 2026-11-19):
- With `options.txt` holding the wheel on `key.keyboard.left.alt` and no `config/void_reclaimer-key-moves.txt`, the game logged "Moved the Module Wheel from Left Alt, its key before 2026-11-13, to key.keyboard.grave.accent" on its first tick.
- `options.txt` was saved with the new key, and the file listed `module_wheel_off_left_alt`.
- Left Alt was then put back by hand and the game started again. The wheel stayed on Left Alt and no move was logged.
