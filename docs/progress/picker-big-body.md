## `debug screen shell_picker` for a Titan or a Shuttle (2026-11-19)

The approved idea `n1119o-picker-big-body` (the owner, 2026-11-19, the ideas page). The debug opener set the seat three blocks along the gaze from the eyes, and the picker shuts when the feet are more than 8 blocks from the seat, so with a tall body it shut the moment it opened, saying nothing.

- `DebugMenus.defaultPos(player, entry)`: an Uplink Seat whose usual spot is past the picker's reach of the feet goes just past the body's side the way it faces (half its width and a block and a half out, never past 7 blocks), level with its feet. Every other screen, and a seat for a body of the usual height, keeps the usual spot.
- The picker's 8 blocks are one constant now, `PickShellPayload.USE_DISTANCE`, which `ShellPickerScreen` reads too (the order and recovery payloads keep their own 8).
- Test: GameTest `DebugMenusGameTests.debugScreenShellPickerForATallBodyPutsTheSeatInReach`: for a body of the usual height the spot is the usual one; with a Titan's body (a Shuttle's eyes, about 3.2 blocks up at scale 2, keep the usual spot in reach when it looks level) the usual spot is out of reach (else the test proves nothing; the test player's eyes and box follow the Titan's scale only once `refreshDimensions()` runs, which a real player's own tick does and a test player's does not, so the first two runs proved nothing), and the seat placed, its list sent, is within the picker's reach of the feet and outside the body.
- Seen to fail: 4 of 4 faults caught (`tools/fault.py`): the command left on the old `defaultPos(player)` (the seat 12.85 blocks from the feet), the reach check cut (a body of the usual height moved too), the seat 1.5 blocks out (2.06 from the feet, inside the Titan's box), the seat at eye height (13.12 from the feet).
- Not seen in a client: the screen's own check is unchanged but for reading the constant; the seat's place, the list sent and its distance are checked by the GameTest.
- Docs: `docs/debug-commands.md` (`debug screen`); `docs/approved-ideas.md` drops the row.

## Ideas for the owner

- (n1119s-big-body-seat-reach) **Measure a seat's 8 blocks from a tall body's nearest point, not its feet**: a real Titan or Shuttle that clicks an Uplink Seat at its eye height (its reach is scaled) is still measured from its feet, so its picker can shut at once and its pick, order or recovery be refused, saying nothing (`ShellPickerScreen`, `PickShellPayload`, `OrderShellPayload`, `RecoverShellPayload`). Not measured in a client; found building n1119o-picker-big-body.
