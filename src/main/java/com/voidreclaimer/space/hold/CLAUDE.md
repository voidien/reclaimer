# Held bodies (`space/hold`)

Read the held-bodies notes in `docs/design/ships-and-stations.md` and the plan `~/.claude/plans/piped-toasting-ocean.md` first. A held body moves in its ship's own frame. The rules a newcomer breaks:

- **Sable never tracks a held body** (mode A). We move it in the ship's coordinates (`FrameSweep` on its face's axis, exact: blocks are square; a box turned to `exactUp` off it, `TurnedSweep`; `sweptUp` is null only on a new hold, the axis after a move on it, so a box turns from where it stood) and place it in the world by the ship's pose with `setPos`.
- **`HeldEntityMixin` sends every `move` of a held body here**, so neither vanilla's nor Sable's collision runs for it. Hook vanilla methods only: Sable's code is off limits (no-AI policy).
- **Let go of a standing body only after lifting it clear.** Its world-upright box would be in the deck, and vanilla and Sable would kick it out.
- **No world position ever crosses the network for a held body.** The server sends its feet and speed in the ship's coordinates (`HeldStatePayload`, `HeldMovePayload`). Each side places it by its own copy of the ship's pose.
- **The server sweeps a held player's move claim among the ship's blocks** (`Holds.acceptMove`), after turning its box as the client did (`turnBox`: a turn's push counts once), and refuses one for another frame, longer than 5 blocks, or with NaN or infinity in it (NaN passes every "longer than" check).
- **Physics runs before entities tick,** so placing a held body by the pose in its own tick is exact.
- **Turned boxes are allowed here only** (owner, 2026-11-05).
- **A held player's world yaw, pitch and head yaw come from `Hold.look`** once its mouse has turned (`Holds.face`, each tick). Set them nowhere else while it is held: the next tick overwrites them. Measure view angles with `atan2`, not `acos` (vanilla's view vector isn't quite unit).
- **A held body's own box is turned** (`makeBoundingBox` gives `Holds.worldBox`), and its eyes are along its frame's up. Anything that wants the box it will have once let go builds it from `getDimensions` (`liftClear`), and `release` calls `setPos` after clearing the hold so the box is upright again.
- **On the client, `Entity.pick` ignores the shifted eyes** (the server's doesn't). A held player's crosshair is `client/camera/HeldPick`'s direct `level.clip`; any new client ray for a held body clips from `getEyePosition` itself.
- **A held body saves its hold** (`SavedHold`, the `saved_hold` attachment, written in `saveWithoutId`), and one whose ship is missing waits still for it (`Holds.lost`, `waitForShip`) unless Sable removed that ship for good (`GONE`). Read the attachment only with `getExistingDataOrNull` or `hasData`: its default is null, so `getData` would store a null. `WAITING` is touched on the server thread only. A saved hold's `leavePosted` keeps `Enter`/`Leave` paired across saves; a resumed hold's `fieldGrace` is all that keeps it before its field loads.
