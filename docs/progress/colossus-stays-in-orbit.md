## Body: the Colossus stays in orbit (2026-12-06, colossus-stays-in-orbit)
- The owner's answer of 2026-12-06 ("Don't allow Colossus to go down"), given when an overview of the mod showed that only the Ship and Titan size classes carried `stays_in_orbit`. The Colossus (scale 5, bigger than the Shuttle's 2) now carries it too: a Colossus body is held back at the Atmospheric Portal with the line the Ship and Titan get ("This body is too big for the portal. Take a Shuttle down."), and a block ship crossing leaves a Colossus aboard behind (`ShipPortalTravel.leaveTheTooBig`). Coming back up is still never blocked, so a Colossus already on ruined Earth in an older save can still leave.
- `body/BuiltinBodies`: the Colossus size class adds `.inOrbit()`; `size_class/colossus.json` regenerated with `"stays_in_orbit": true`.
- Tests: `ColossusChassisTest` asserts the flag (it asserted the opposite); `PortalGameTests.bigBodiesStayInOrbitAndAShuttleGoesDown` holds a Colossus back with the Ship and Titan.
- Faults (`tools/fault.py`): dropping `.inOrbit()` fails `ColossusChassisTest` ("expected: <true> but was: <false>"); dropping `"stays_in_orbit": true` from the generated `colossus.json` fails the GameTest ("colossus started through the portal"). The GameTest server reads the generated JSON, so a fault in `BuiltinBodies` alone passes it.
- Docs: `docs/design/body.md`, `docs/design/earth.md`, `docs/progression.md`.
- Decisions pending: none (the owner's own answer).
- Not seen in a client: no new text; the portal's refusal line is the one the Ship and Titan already get.
