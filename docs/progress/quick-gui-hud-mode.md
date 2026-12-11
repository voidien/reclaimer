## Tools: quick.sh gui no longer changes the HUD mode (2026-12-11, quick-gui-hud-mode)

- Found in this stretch's client looks: `tools/client-test/quick.sh gui` presses F6 twice (the GUI outline key, which writes a screen's list); with no screen open F6 is now the game's HUD mode key (`hud-mode-key`), so each `gui` called with no screen up left the HUD two modes on, full to minimal. Two test clients came up minimal that way, hiding the pinned objective and the signal bars, which read at first like a missing layer. Now, when the presses wrote no list (no screen open), it presses F6 twice more, bringing the mode round its four steps to where it was, and says so.
- Tests: `HudModeTest.theModesGoRoundInFourAsQuickShGuiCounts` (four modes, four steps back to the start), so adding a fifth mode fails until the script is changed too; fault 1 of 1 caught. `docs/debug-commands.md`'s `gui` row says it.
- Not seen in a client: a test tool's key presses; nothing a player sees changes.

## Decisions pending (for the owner)
- n1211ze-da-quick-gui-hud-mode: `quick.sh gui` with no screen open presses F6 twice more to put the HUD mode back, rather than skipping its presses (it cannot tell from outside the game whether a screen is open until the presses write nothing). (Decided alone: a test tool.)
