## tp-lock-says-why: a /tp into a locked dimension fails with the lock's line instead of saying "Teleported" (2026-11-28)

The known-issues sweep of 2026-11-28 (the owner's briefing: worst-first, one branch each). A survival player's `/execute in minecraft:overworld run tp @s ...` was stopped by `DimensionLock`, which cancels `EntityTravelToDimensionEvent`, but vanilla's `TeleportCommand` sends its "Teleported ..." line after the loop whatever `teleportTo` returned, so the chat said the player had gone while it had not.

- **`mixin/TeleportCommandLockMixin` (new):** wraps `Entity.teleportTo` in `TeleportCommand.performTeleport` (MixinExtras `@WrapOperation`, as our other wraps). A move into another dimension that `DimensionLock.refuses` throws `DimensionLock.LOCKED`, a command error with the lock's line ("Navigation error: no viable route to that destination."), where vanilla throws its own "Invalid position for teleport", so the command fails in red and sends no success line. A `/tp` within one dimension is never refused. As with vanilla's error, the targets before the refused one in a many-target `/tp` have moved.
- **`DimensionLock.refuses(entity, to)` (new)** is the lock's one rule (a locked dimension, for anything but a creative or spectator player), read by the event and the mixin both.
- **Test.** `DimensionLockGameTests.aTeleportIntoALockedDimensionFailsWithTheLocksLine`: a survival test player's `/tp` into the Overworld sends the lock's line and no teleport line and leaves it where it was; its `/tp` within deep space still moves it and says so; once creative, its `/tp` into the Overworld goes through.
- The known issue (World, flight and dust; `docs/known-issues/L15.md`) is deleted. `docs/design/world-and-dust.md` says how the lock meets `/tp`.

Faults caught: 2 of 2 (baseline green): the mixin's refusal taken out (the locked `/tp` said "Teleported" again), and `DimensionLock.refuses` without the creative bypass (the creative player's `/tp` was refused).

Not seen in a client: the line is the command's own error, read from the command's output in the test.

## Decisions pending (for the owner)
- None.
