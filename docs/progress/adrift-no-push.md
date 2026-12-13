## Flight: a body adrift can't push itself about with the walk keys (2026-12-13, adrift-no-push)
The owner, in the play test: "right now without thrusters, you can move around laterally in space. Is that intended? How can the body move without thrusters?" It was not: a body only drifted as `space/hold/Drift` has it when let go off a deck; one that switched its thrusters off in open space fell to vanilla's travel, whose air control moved it by the walk keys.
- `Drift.ownPush`: nothing for a body adrift (`ThrusterFlight.adrift`, from roll-kept-adrift) with nothing underfoot, else the walk keys as they are; `LivingEntityTravelMixin` puts vanilla's travel input through it. A body adrift still slows under vanilla's air drag as before; only its own push is gone.
- Design doc: `docs/design/world-and-dust.md`, "Thrusters off (X) in zero-G, adrift".
- Tests: `FlightGameTests.aBodyAdriftWithItsThrustersOffKeepsItsAttitude` (the walk keys push a body adrift nowhere; on ruined Earth they still walk).
- Seen to fail: `tools/fault.py` with `~/Projects/reclaimer-audit/solo-1213a/adrift-no-push/faults.txt`.
- Not seen in a client: the camera check tool (`camcheck`) is to move the body adrift; the next pack carries it.
- Ref: `adrift-no-push`.

## Decisions pending (for the owner)
- None.
