# flying-kick (2026-12-11, solo 12-11b, multiplayer readiness)

Bug fix for the owner's weekend multiplayer play test: a dedicated server (with `allow-flight` off, its default) kicks a player who floats over nothing longer than its gravity allows ("Flying is not enabled on this server"). In deep space's zero-G that never happens: the body's gravity is 0, and vanilla gives no limit then. But a body hovering on its thrusters where gravity is back (ruined Earth, a Gravity Generator's field) would be kicked after about 4 s at Earth's gravity. Singleplayer and LAN never kick, as their server allows flight.

- `mixin/FlyingKickMixin`: `ServerGamePacketListenerImpl.getMaximumFlyingTicks` gives no limit to a player flying on thrusters (`ThrusterFlight.isActive`). The mod checks thruster flight's speed itself (`ServerFlightHandler`). Vanilla's limit stays for anyone else (creative uses vanilla flight, which `mayfly` already allows).
- `ServerGamePacketListenerImplAccessor` gains an invoker for the limit, for the test.
- GameTest `HoverGameTests.aBodyOnItsThrustersIsNeverKickedForFlying`: a starter body on Earth may float forever; in creative the limit is vanilla's 80 ticks.
- Found by the multiplayer audit (`~/Projects/reclaimer-audit/solo-1211b/mp/server-audit.md`); the audit's claim that deep space kicks too was wrong (zero gravity has no limit).

## Decisions pending (for the owner)
- None.
