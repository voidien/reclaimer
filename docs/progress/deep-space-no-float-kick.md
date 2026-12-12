## Bug fix: nobody in deep space is kicked "for floating too long" (2026-12-11, deep-space-no-float-kick)

- **The bug:** on a dedicated server with `allow-flight=false` (the default), vanilla kicks a player whose moves do not go down the world's y for longer than their gravity allows. In deep space a body has gravity only under a field's pull it can stand under (`ZeroGravity.update`), and that pull goes any way: a body coasting round a big rock off its thrusters, or one held on a vessel's deck (which stands on a sub-level, not on the level's blocks), counted as floating, and was kicked "for floating too long" (seen in the held-release-grace builder's run of the rock orbit scene on the mp.sh dedicated server, 2026-12-11 21:34, Dev kicked 10 s after the scene). `FlyingKickMixin` spared only a body on its thrusters.
- **The fix:** `FlyingKickMixin` returns no limit for every player in deep space too; the server's checks of a deep-space body are the mod's (`ServerFlightHandler`, `space/hold`). Earth keeps vanilla's limit for a body off its thrusters.
- **Tests:** `HoverGameTests.aBodyInDeepSpaceIsNeverKickedForFloating` (a creative player, off thrusters, with its zero-G modifier taken off so it has full gravity, in deep space: no limit); `aBodyOnItsThrustersIsNeverKickedForFlying` still holds Earth to vanilla's 80 ticks. Seen to fail (`tools/fault.py`, in the ship's hold): the deep-space clause taken out.
- `docs/PLAYTEST.md` §9d's "Flying" line says so (it said deep space never kicks, which held only off every field).
- Not seen in a client: a server rule with no text; the weekend's dedicated server is where it shows.
- Ref: `deep-space-no-float-kick`.

## Decisions pending (for the owner)
- n1211w-da-deep-space-no-float-kick: vanilla's floating kick is off for everyone in deep space, not only for a body on thrusters or under a pull that is not straight down: there vanilla's down is not a field's, and a hack that hovers in a Gravity Generator's field is left to the mod's own checks. Decided alone (a bug fix; the narrower rule would still kick a held body on a deck that points down).
