# Held bodies

First read `docs/design/ships-and-stations.md`'s held-bodies notes and the plan `~/.claude/plans/piped-toasting-ocean.md`.

- **Sable never tracks a held body** (mode A). We move it in the ship's coordinates (`FrameSweep` on its face's axis, exact: blocks are square; a box turned to `exactUp` off it, `TurnedSweep`; `sweptUp` is null only on a new hold, the axis after a move on it, so a box turns from where it stood) and place it in the world by the ship's pose with `setPos`.
- **`HeldEntityMixin` sends every `move` of a held body here**, so vanilla's and Sable's collision never run. Hook vanilla methods only, never Sable's.
- **Lift a standing body clear before letting go:** else its upright box is in the deck and is kicked out.
- **No world position ever crosses the network for a held body.** Its feet and speed cross in ship coordinates (`HeldStatePayload`, `HeldMovePayload`); each side places it by its own copy of the pose.
- **The server sweeps a held player's move claim among the ship's blocks** and the world's near it (`worldSweep`, `Holds.acceptMove`), after turning its box to the claim's `sweptUp` (`HoldRule.claimedUp`; a push counts once), and refuses one for another frame, over 5 blocks, or with NaN or infinity (NaN passes every `>` check).
- **Physics runs before entities tick:** placing by the pose in a body's own tick is exact.
- **Turned boxes: here only** (owner). Gather a step's blocks by `TurnedSweep.reach`. New reads of a parked sweep join `RestSweep`'s key; of `BigBoxes.stand`, `KeptBoxes`'.
- **A frame is a ship or the world** (`Holds.WORLD`). Pose: `Holds.pose`; `ship` is null for the world's, whose own blocks `worldNear` leaves out.
- **A held player's world yaw, pitch and head yaw come from `Hold.look`** once it has one (mouse, `lookAlong`; `Holds.face`, each tick). Set them nowhere else (a tick overwrites). Its angles are in `Holds.lookBasis`. Measure view angles with `atan2`, not `acos`.
- **A held body's own box is turned** (`makeBoundingBox` gives `Holds.worldBox`), and its eyes are along its frame's up. Let go, `letGoBoxes` (real box, a big body's own too; `liftClear`); `release` calls `setPos` after clearing the hold, upright again.
- **On the client, `Entity.pick` ignores the shifted eyes** (the server's doesn't). Its crosshair is `client/camera/HeldPick`'s direct `level.clip`; a new client ray clips from `getEyePosition` itself.
- **A held body saves its hold** (`SavedHold`, attachment `saved_hold`, written in `saveWithoutId`; read it only by `getExistingDataOrNull` or `hasData`: `getData` stores its null default); one whose ship is missing waits still for it (`Holds.lost`, `waitForShip`) unless Sable removed it for good (`GONE`). `WAITING`: server thread only. A saved hold's `leavePosted` keeps `Enter`/`Leave` paired across saves; a resumed hold's `fieldGrace` is all that keeps it before its field loads.
- **Mag Boots keep no state:** `decide` asks `bootsPull` each tick, where no field gives a frame.
