# Held bodies (`space/hold`)

Read the held-bodies notes in `docs/design/ships-and-stations.md` and the plan `~/.claude/plans/piped-toasting-ocean.md` first.

- **Sable never tracks a held body** (mode A). We move it in the ship's coordinates (`FrameSweep` on its face's axis, exact: blocks are square; a box turned to `exactUp` off it, `TurnedSweep`; `sweptUp` is null only on a new hold, the axis after a move on it, so a box turns from where it stood) and place it in the world by the ship's pose with `setPos`.
- **`HeldEntityMixin` sends every `move` of a held body here**, so neither vanilla's nor Sable's collision runs for it. Hook vanilla methods only, never Sable's.
- **Let go of a standing body only after lifting it clear.** Its world-upright box would be in the deck, and vanilla and Sable would kick it out.
- **No world position ever crosses the network for a held body.** The server sends its feet and speed in the ship's coordinates (`HeldStatePayload`, `HeldMovePayload`). Each side places it by its own copy of the ship's pose.
- **The server sweeps a held player's move claim among the ship's blocks** (and the world's near it, `worldSweep`) (`Holds.acceptMove`), after turning its box to the claim's `sweptUp` (`HoldRule.claimedUp`; a push counts once), and refuses one for another frame, over 5 blocks, or with NaN or infinity in it (NaN passes every "longer than" check).
- **Physics runs before entities tick,** so placing by the pose in a body's own tick is exact.
- **Turned boxes: here only** (owner). Gather a step's blocks by `TurnedSweep.reach`.
- **A frame is a ship or the world** (`Holds.WORLD`). Take its pose from `Holds.pose`: `ship` is null for the world's, whose own blocks `worldNear` leaves out.
- **A held player's world yaw, pitch and head yaw come from `Hold.look`** once its mouse has turned (`Holds.face`, each tick). Set them nowhere else: the next tick overwrites. Its angles are in `Holds.lookBasis`. Measure view angles with `atan2`, not `acos`.
- **A held body's own box is turned** (`makeBoundingBox` gives `Holds.worldBox`), and its eyes are along its frame's up. The box it will have once let go is built from `getDimensions` (`liftClear`); `release` calls `setPos` after clearing the hold, upright again.
- **On the client, `Entity.pick` ignores the shifted eyes** (the server's doesn't). Its crosshair is `client/camera/HeldPick`'s direct `level.clip`; a new client ray clips from `getEyePosition` itself.
- **A held body saves its hold** (`SavedHold`, the `saved_hold` attachment, written in `saveWithoutId`), and one whose ship is missing waits still for it (`Holds.lost`, `waitForShip`) unless Sable removed that ship for good (`GONE`). Read the attachment only with `getExistingDataOrNull` or `hasData`: `getData` would store its null default. `WAITING` is touched on the server thread only. A saved hold's `leavePosted` keeps `Enter`/`Leave` paired across saves; a resumed hold's `fieldGrace` is all that keeps it before its field loads.
