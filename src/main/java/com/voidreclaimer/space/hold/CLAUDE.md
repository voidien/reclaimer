# Held bodies

Read first: `docs/design/ships-and-stations.md` (held bodies), `~/.claude/plans/piped-toasting-ocean.md`.

- **Sable never tracks a held body** (mode A). We move it in ship coordinates (`FrameSweep` on its face's axis, exact: blocks are square; a box turned to `exactUp` off it, `TurnedSweep`; `sweptUp` is null only on a new hold, the axis after a move on it, so a box turns from where it stood), placed in the world by the ship's pose (`setPos`).
- **`HeldEntityMixin` sends every `move` of a held body here**, so no vanilla or Sable collision runs. Hook vanilla's methods, never Sable's.
- **No world position crosses the network for a held body**, but `Holds.tellResumedPlace`'s vanilla teleport: a client whose resumed hold waits for its ship learns where it stands; the hold's word places it once the ship is there. Feet and speed cross in ship coordinates (`HeldStatePayload`, `HeldMovePayload`); each side places it by its pose copy.
- **The server sweeps a held player's move claim among the ship's blocks** and the world's near (`worldSweep`, `Holds.acceptMove`), after turning its box to the claim's `sweptUp` (`HoldRule.claimedUp`; a push counts once); refuses one for another frame, over 5 blocks, or NaN or infinite (NaN passes any `>` check).
- **A new way the server moves a body without telling a player its position calls `Holds.serverMoved`.**
- **Turned boxes: here only** (owner). A step's blocks: `TurnedSweep.reach`. New reads of a parked sweep join `RestSweep`'s key, of `BigBoxes.stand` `KeptBoxes`'.
- **A frame is a ship or the world** (`Holds.WORLD`). Pose: `Holds.pose`; `ship` is null for the world's, whose blocks `worldNear` leaves out.
- **A held player's world yaw, pitch and head yaw come from `Hold.look`** once it has one (mouse, `CrewLook`; `Holds.face` each tick); set nowhere else (a tick overwrites). Angles: `Holds.lookBasis`. View angles: `atan2`, not `acos`.
- **A held body's own box is turned** (`makeBoundingBox` gives `Holds.worldBox`), its eyes along its frame's up. Let go, `letGoBoxes` (real box, a big body's own too; `liftClear` lifts a standing one clear first, else its upright box in the deck is kicked out); `release` `setPos`es after clearing the hold, upright again.
- **On the client, `Entity.pick` ignores the shifted eyes** (the server's doesn't). The crosshair is `client/camera/HeldPick`'s direct `level.clip`; a new client ray clips from `getEyePosition`.
- **A held body saves its hold** (`SavedHold`, attachment `saved_hold`, written in `saveWithoutId`; read only by `getExistingDataOrNull` or `hasData`: `getData` stores its null default); one whose ship is missing waits still (`Holds.lost`, `waitForShip`) unless Sable removed it for good (`GONE`). `WAITING`: server thread only. A saved hold's `leavePosted` pairs `Enter`/`Leave` across saves; only a resumed hold's `fieldGrace` keeps it before its field loads.
- **Mag Boots keep no state:** `decide` asks `bootsPull` each tick, where no field gives a frame.
