## Debug: `debug still` holds the test player where it is (2026-11-11)
The owner's yes of 2026-11-11 to an idea from the HUD work: the `vrtest` player drifts about 1.4 blocks a second, which spoiled HUD sheets and needed a barrier box.

- `/void_reclaimer debug still`, `debug still on|off` (`debug/DebugStill`): the server keeps who is held and tells the client (`DebugStillPayload`); the client skips the held player's travel at the head of `LivingEntityTravelMixin`, so there is no thrust, drift, fall or walking, whatever body it wears. A `/tp` still moves a held player. A login tells the client how things are, and a logout lets go.
- GameTest `debugStillStopsAndHoldsAPlayer` (the command flips, stops the player, `on` and `off`); fault-checked.
- Seen in the test client: a Mech thrusting at about 0.5 b/s stopped dead on `debug still on`, did not move with W held for two seconds, and flew again after `off`.
- Listed in `docs/debug-commands.md`. `HANDOFF.md` gets the running decisions page's link.

## Known issues
- The drift itself is not explained: in this session the bare test player did not drift at all in two four-second readings, before any body preset. It may come with a scene or a body; `debug still` hides it either way.

## Decisions pending (for the owner)
- **`debug still` ends at logout** and is not saved (taken alone): a debug hold that outlives a restart would look like a bug in a later session.
