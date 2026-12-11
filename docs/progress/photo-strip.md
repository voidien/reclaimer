# Photo mode's key strip (UI redo, small screens)

The last of the UI redo's small screens (docs/design/ui.md, "Redo (2026-12)", plan line; the 12-02 audit's "Photo mode overlays": "a one-line key strip in the panel style for 3 s on entering. Otherwise left alone"). When the photo mode key opens photo mode, a kit 3 pane along the bottom centre names its main keys for three seconds (60 ticks): Drag look, W A S D move, Space Left Shift up, down, Scroll zoom, Q E roll, Enter photo, and the photo mode key's own name leave. Keys in white, what they do dim; key names come from GLFW at run time; the entries wrap onto more lines where one does not fit (`PhotoStrip.wrap`). A script's entry (`/vrphoto`, `quick.sh photo`, `PhotoMode.enter(mc)`) and the return from photo mode's chat show none, so no scripted shot carries it. Enter or F2 while it shows hides it at once and takes the shot after one frame drawn without it.

- `client/camera/PhotoStrip` (new), `PhotoModeScreen` (the strip's ticks, the held shot), `PhotoMode` (`enter(mc, true)` from the key), 9 lang keys `screen.void_reclaimer.photo_mode.strip.*`.

Tests: `PhotoStripTest` (4 cases; one seeded, 2000 runs: every entry once in order, no empty line, each line of two or more in the room, a line breaks only where the next entry would not fit). Faults: 3 of 3 caught (the break at the room's edge, the empty first line, the width carried over a break).

Client look: the test client at 1280x720, GUI auto: F8 shows the strip in one line at the bottom centre ("Drag: look  W A S D: move  Space Left Shift: up, down  Scroll: zoom  Q E: roll  Enter: photo  F8: leave"), keys white, the rest dim, on a kit 3 pane; Enter at once took `photo_2026-12-11_07.07.12.png` with no strip in it, and the strip was gone from the screen after.

Known issues: none.

Ref: owner's 12-02 UI redo; audit `~/Projects/reclaimer-audit/ui-1202/audit-1202.json`, "Photo mode overlays".

## Decisions pending (for the owner)
- n1211l-da-photo-strip: photo mode's key strip names seven controls (look, move, up and down, zoom, roll, photo, leave) at the bottom centre in a kit 3 pane for 3 s after the key, never on a script's entry; the debug keys (G, L, K, O, P, T, R) stay in docs/debug-commands.md only. (Decided alone: layout and wording.)
- n1211l-da-photo-strip-shot: a shot asked for while the strip shows hides it and is taken a frame later, so no photo carries the strip. (Decided alone: implementation.)
