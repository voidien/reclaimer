## The made-up Backup Core in /vrphoto screen stands at the origin (2026-11-12, the owner's answer)
- `/vrphoto screen backup_core` made its core stand where the player does, so the "dark" line it can show was the real sky light of that place. The owner chose the other way: a fixed place, the origin, as the Artificial Mass picture's block has. `DebugScreens.BACKUP_CORE_AT` is `BlockPos.ZERO` and the opener uses it, so the picture is the same wherever the player is.
- What changes on screen: nothing in the test world (the origin is lit there, so no "dark" line shows, as before). Where the origin lies in a chunk that is not loaded, or underground, the line reads dark whatever the light is; the Backup Core note of the same day said so.
- `DebugScreensTest` (18 tests, 1 new) pins the place. The docs row of `docs/debug-commands.md` says the core stands at the origin.
- Fault-checked: 1 of 1 fault caught by the assertion meant for it: the place changed to (1, 0, 0) fails "a fixed place, as the Artificial Mass picture's block has".
- Seen in a game (the headless client at 427 x 240): the picture with the name `Hadar Station Outer Core`, two of three charges, the sunlight bar at 60%, Rename, Charge and Done, and `gui` listing four widgets with "No overlaps".

## Decisions pending (for the owner)
- None: the owner chose the origin on the Running Decisions page.

## Known issues
- The "dark" line is not seen by this picture in the test world (the origin is lit there), so that line still has no picture of its own: the earlier note's idea of a picture per state stands.
