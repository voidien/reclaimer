## no-storm-in-space: the W crawl explained and ended: an addon's storm was pushing flying bodies in deep space (2026-11-27)

Replay finding 69 ("thrust one way crawls, the other way doubles", seen three times since 2026-11-26 and never explained) showed again in `vrfirst6` and was read this time from the running client. It is not a ship's frame, not Sable and not our flight code.

- **The cause:** the required addon Create: Advanced Electricity (mod id `light_bulb_addon_create_crafts_and__addions`) has a weather of its own, "stormy": it comes by itself every few days of game time and lasts minutes. While it lasts the addon's client (`StormClient.onClientTick`) pushes the player 0.015 of a block a tick along a slowly turning wind, blows gust particles and plays a wind sound, in every dimension with skylight and no ceiling where the player's eyes see the sky. Deep space is one. With the dampener on, the push is braked away each tick, so a body at rest shows nothing; thrust against the wind crawls (0.4 blocks in 1.5 s of W, against 12.2 with it) and with the dampener off the body runs away by itself, past its top speed (13 b/s at 10.6).
- **How it was found:** `debug flight`, the photo facts, the speed check and the weather all read normal. A read-only Java agent attached to the running client read Sable's hand-on velocity (zero), the client's entities (none near), our flight step from rest (zero) and the player's velocity at rest (0.005 a tick, exactly level), then sampled the render thread's stack at the moment that velocity appeared each tick: inside the addon's `StormClient`. Its `Storm.isClientActive()` read true.
- **The fix:** `space/StormInSpace.blows` (what the addon says, except in deep space: never) is asked by two mixins where the addon's client asks `Storm.hasWeather`: `mixin/StormInSpaceMixin` (the push and the gusts) and `mixin/StormSoundInSpaceMixin` (the wind sound). Both are in `void_reclaimer.compat.mixins.json`, not required, client only. Ruined Earth keeps the storm; the addon's wind turbines are untouched.
- **Tests:** `StormInSpaceTest` (unit; reads the addon's classes as the build has them and fails when the hook is gone or the mixins leave the client list), `SpaceGameTests.theAddonsStormBlowsNowhereInDeepSpace`.
- `frame-range-tracked` (2026-11-26) fixed a real fault in `ShipFrame.aboard` but was not this; the known-issues line is deleted.
- Closes: n1126h-thrust-one-way-crawl

Client look: in a copy of the replay's save with the fix, `/weather stormy 600` and `/stormy` saying "Stormy: 21 seconds left": dampener off and no key held, the Mech did not move in 5 s (before the fix, in the live save: 18 blocks in 3 s), and 2 s of W gave 8.5 blocks, the usual. Nothing to picture: it is a push that is gone.

Faults caught (3 of 3, `tools/fault.py`): the deep-space exception taken out of `StormInSpace.blows` ("the addon's storm blows in deep space"), the addon's own answer dropped from it ("a storm blows where the addon says none does"), and `StormInSpaceMixin` taken off the config's client list (`StormInSpaceTest.bothMixinsAreListedForTheClient`).

## Decisions pending (for the owner)

- **`n1127a-storm-on-earth`:** the addon's storm still pushes a player on ruined Earth (there is air there). Default taken: left as it is. Options: keep; or no storm push anywhere in our dimensions; or tie it to our own weather kinds.
- **`n1127a-wind-turbines-in-space`:** the addon's wind turbines still find "wind" in deep space (they ask the addon, not us). Default taken: untouched, since it changes what a machine makes. Options: keep; or no wind for turbines in deep space.

Known issues: none new. The addon's storm cycle itself still runs (`/stormy`); in deep space it now does nothing to the player.
