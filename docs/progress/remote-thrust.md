## Flight: remote-thrust, another player's thrusters show their trail and make their sound (2026-12-20)
The known issue L14 (thruster trails drawn only for the local player), also named in `docs/PLAYTEST.md` §9d ("another player's thrusters show no exhaust trail and make no sound"). Flight runs on each player's own client, and another client knew neither its keys nor whether its thrusters may fire: energy and the thruster switch are synced to their owner alone.

- `flight/ShownThrust`: each server tick, a player's direction keys while its thrusters are active and powered (`ThrusterFlight.isActive`, `Energy.canPowerSystems`), else none, go into the new transient attachment `ModAttachments.SHOWN_THRUST`, set only when it changes. It syncs to everyone who sees the player but the player itself (`ShownThrust.sendsTo`), so the owner's own keys are never overwritten by a late echo.
- `FlightInput.keysOnly()`: the six direction keys without the engaged, boost and speed-limit flags, so a flag alone sends nothing.
- `client/render/body/RemoteExhaust`, from `ClientBodyController`'s tick: for each other player in the level showing thrust, the trail (its cosmetic trail, when it has a thruster fitted) from the middle of its body against the thrust (`ThrusterFlight.thrust` on that player's look; the thruster mounts are probed only for the local player's model), and `client/sound/RemoteThrusterSound`, the thruster loop where that player is, fading in and out as the local one does, heard to about 16 blocks (linear attenuation at volume 0.35). `ClientBodyController.puff` is the trail's particle step, shared by both.
- `ModPayloads.PROTOCOL_VERSION` 20 to 21: a client without the new attachment cannot read its sync. The play-test pack from 59246670b keeps protocol 20 and the old behaviour; `docs/PLAYTEST.md` §9d says so.
- Deleted `docs/known-issues/L14.md`. `docs/design/body.md`'s cosmetics line names the remote trail.

Tests: `ShownThrustGameTests.othersAreShownTheKeysAPlayerThrustsWith` (keys shown without the flags, nothing after letting go, sent to a watcher and not to the player) and `keysThatFireNoThrusterShowNothing` (low power, thrusters switched off, then shown again); `FlightInputTest.keysOnlyKeepsTheDirectionKeysAndDropsTheFlags`.

Faults caught (`tools/fault.py`, 5 of 5, `main ShownThrust`): the active-thrusters check dropped; the power check dropped; `sendsTo` true for the player itself; the attachment never set; `keysOnly` keeping the flags.

CLIENT_LINE

REVIEW_RESULT

Known issues: the remote trail comes from the body's middle, not its thrusters' mounts; a remote player's roll is not known on another client, so a rolled player's strafe trail points along its unrolled axes.

## Decisions pending (for the owner)
- (n1220a-da-remote-thrust) Another player's thrusters show their trail, from the body's middle, and play their thruster sound, heard to about 16 blocks; protocol 21, so the play-test pack needs a rebuild to carry it (`remote-thrust`).
