## journal-log-scroll: a long log scrolls in the Journal (2026-11-21)
Found in the survival run's client pass (`docs/progress/survival-run-check.md`): at 1280 x 720 the Journal cut the Boot log, the first a new player reads, at "press R to open the", and gave no way to read on; four more logs (two relic logs and the Climate Shield's two) were longer than the column too. The open log's text now scrolls under its title, which stays put: with the mouse wheel over the right column, and with a scroll bar at the column's right edge that can be dragged or clicked (`ReplicatorScreen`, `logTextBar`, the design list's `ScrollBar`). Choosing another log starts it at the top. The text is 6 px narrower, room for the bar, so a bar showing never rewraps it.
- Client look: (2026-11-21, a fresh survival world, 1280 x 720 at GUI scale 3) Log 0001 Boot shows its bar; the wheel over the text, and a drag of the bar, both scroll it to its last words, "build a Dust Sensor.", the title staying put.

## Decisions pending

## Ideas for the owner
