## Gravity Generator, PR B: the pull
- **Done:** `space/GravityFields`: the generators loaded on each side (added and removed with their block entities, in deep space only) and their fields, worked out once a tick per level; one on a ship is turned into the world through the ship's pose, so the field turns with a station (tested in PR C).
- `ZeroGravity.isZeroG` now means "no world-down gravity here": false inside a field one can stand under (within `shipBlocks.gravityStandAngle`, 30°, of straight down). Everything in deep space still starts weightless; `ZeroGravity.update` (each entity tick, both sides) then:
  - sets a living thing's gravity to a standing pull's strength, or back to zero, and clears its fall distance where it can't stand;
  - adds any other pull to a mob's velocity on the server, and to what `#void_reclaimer:pulled_by_gravity_fields` holds (items, XP, falling blocks; a new extension point) on both sides;
  - adds any pull to a parked shell's or wreck's velocity (`BodyHost` has vanilla gravity off), and leaves a mirror alone.
- Every question about a body is asked at the middle of its box (`ZeroGravity.pullOn`, `isZeroG(Entity)`).
- Falls: none where nothing stands; under a standing pull, the distance times the field's strength, so a fall hurts as the height reaching the same speed at normal gravity.
- Flight: a body hovers in a standing field as on Earth (`ThrusterFlight.canHover`), and Mechs walk; its weight is the pull times `hover.weightFactor` along the pull (`ThrusterFlight.weight`, `down`; `FlightPhysics.step` takes a `down` vector). A Landing Module brakes only a fall under a standing pull. A walker flying in zero-G counts as engaged, and stays so into a field until it lands (`FlightInput.engagedNext`).
- `ProbeFlights.landingSpot` uses the heightmap only on a planet.
- **Review (independent reviewer agent, the old PC and T14 being offline):** nine findings, all taken except the server-sent field list (known limit below). Its four serious ones, each now with a test: fall distance from zero-G charged on landing in a field; a Mech dropping out of thruster flight into a field; falling blocks floating; weak-field jumps hurting.
- **Tests:** `GravityGameTests.aFloorFieldBringsThingsDownAndLetsGoWhenOff` (a pig, an item, sand and a shell come down; half strength, half gravity and weight; the deck below untouched; redstone ends it), `aWallFieldHoldsThingsToTheWall`, `aPointFieldPullsItemsAndXpInward`, `aFallFromZeroGIsNotChargedInAField`, `aWeakFieldsFallsAreSoft`, `anEntityTypeInTheTagIsPulled` (the GameTest pack adds snowballs), `FlightPhysicsTest.aFieldsWeightPullsWhicheverWayItPoints`, `FlightInputTest.aWalkerFlyingIntoAFieldStaysEngagedUntilItLands`. Twelve faults checked in seven runs, each caught by the test meant for it.
- **Known limits:** standing is world-upright (Sable), so a wall or ceiling field holds you to it rather than letting you walk on it (the spike's second half). The client works the fields out from its own loaded blocks: a field larger than the client's view distance, or a generator in a loaded chunk that isn't ticking (lit, using no power), can differ from the server's; a server-sent field list would settle both. The HUD's "falling fast" warning reads only straight down.

## Ideas for the owner
- Gravity: should a Drone resting on a station floor, or held against a wall field, pay hover energy and thruster wear? It does today, as on Earth (`hoverShare` has no ground check).
- Gravity: send the server's field list to clients in a payload, to settle the view-distance and non-ticking-chunk gaps and ship-pose lag together.
- Gravity: an `api` gravity-source interface, so an addon block can make a field too (today only the Gravity Generator does).

## Decisions pending (for the owner)
- Gravity Generator, taken safely while you were away: a fall in a field hurts by the distance times the field's strength (a weak field's jumps are soft); a Mech flying into a field stays on thrusters until it lands, as on Earth. Keep both?
