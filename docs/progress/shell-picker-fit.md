## The Shell Picker's rows fit their buttons (2026-11-12)
- Found with `/vrphoto screen shell_picker` (i072) at GUI 427x240: "Shell 5, 26500 blocks off: old copy, recover?" and "Shell 7, in void_reclaimer:ruined_earth: out of range" were wider than their 220 px button, so the game showed their middle and cut both ends (and a shell in another dimension said its raw id).
- A row in another dimension now names it as the objectives list does (`dimension.<namespace>.<path>`: "Ruined Earth"), and a dimension no pack names stays as its id. "Shell %s, %s blocks off" is "Shell %s, %s blocks" (`screen.void_reclaimer.uplink.here`), and the three order buttons are 18 px, not 20, which gives the row 6 px more.
- Seen in the game: every row fits at 427x240, the widest one (an old copy 126,500 blocks off, six digits, now in the made-up list so the screen tool keeps showing it) with only a few pixels to spare. `DebugScreensTest` keeps that row in the list.

## Known issues
- A seven-digit distance would clip again. A shell that far (a million blocks) is not reachable in a normal game, so the row is left as it is; scaling long text down in `KitButton` would settle it for every screen and every language, and is a design call.
