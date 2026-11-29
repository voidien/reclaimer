## held-zeroing-not-a-knock: vanilla's zeroing of a slow speed no longer counts as a knock on a held body (2026-11-28)

The known-issues sweep (the owner, 2026-11-28), L35. A held body takes a change of its speed in the world since its last tick, over `OUTSIDE`, as a knock from outside (a push, an explosion) and folds it into its frame's velocity. `OUTSIDE` was 0.005, but vanilla zeroes each axis of a speed under 0.003 a tick before travel (`LivingEntity.aiStep`; `LivingEntityTravelMixin` skips that only for flight and drift), which on all three axes at once is about 0.0052: the zeroing could pass as a knock. That is the likely cause of the one slide of a grounded held player on the client (2026-11-08), never reproduced.

- **`Holds.OUTSIDE` is 0.006**, over the most the zeroing can change, and the two places that fold a knock (`Holds.tickLoose` for an item or orb, and a living body's travel) ask `Holds.knocked`. A real knock is far over it.
- Known issues: L35 deleted (no GameTest drives a client's grounded held player, so the slide itself is still unseen; if it comes back, it has another cause).
- **Test.** `OutsideKnockTest` (unit): a change of 0.00299 on all three axes is no knock, one of 0.01 is.

Faults caught: FAULTS.

Not seen in a client: no text changed; the slide was never reproduced.

## Decisions pending (for the owner)
- None.
