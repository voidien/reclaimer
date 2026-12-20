## Tooling: look-window-corner, the test client's window at the screen's corner (2026-12-20)
Since the machine's display update of 2026-12-19 22:33 (Xvfb 21 to 26), the test client's window mapped at 0,152 on the 1280x720 Xvfb, not at its corner, so every shot (`quick.sh shot`, the look scripts, `look-regress.sh`) lost the bottom 152 px: the hotbar, the body's cluster and the dust meter. The exploration stretch's client looks showed no dust meter for that reason, not because of the HUD Link (`/vrclient hudgate` said the HUD was complete).

- `tools/client-test/quick.sh`: `corner_window` moves the game's window to 0,0 (`xdotool windowmove`; with no window manager it is granted as asked) while `start` waits for the world and once it has joined, so the loading-line check and every shot see the whole window again.
- The look baseline (`~/Projects/reclaimer-audit/look-baselines`, outside git) was recorded again from this branch, the whole window in every picture. The shifted one of 2026-12-20 02:34 is kept whole in `~/Projects/reclaimer-audit/look-baselines-xvfb26-shifted-2026-12-20`.

Tests: none new (a shell placement; the record's pictures are the check). Seen: `xdotool getwindowgeometry` gave 0,152 before; after the fix the record of 12-20 04:30 (135 looks) shows the whole window: the Codex panel centred with its bottom row, and the toasts at the bottom right.

Client look: the codex look, old and new side by side: the old one 152 px low with its bottom cut off, the new one whole.

Old wording: none.

## Decisions pending (for the owner)
- (n1220a-da-look-window-corner) The test client's window is moved to the screen's corner as it starts, since Xvfb 26 maps it 152 px down (`look-window-corner`).
- (n1220a-da-look-baseline-corner) The look baseline was recorded again from `look-window-corner`, the whole window in every picture; the shifted baseline of 12-20 02:34 is kept aside (`look-window-corner`).
