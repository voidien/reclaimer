# The Colossus stays in orbit (colossus-stays-in-orbit)

The owner's answer of 2026-12-06 ("Don't allow Colossus to go down"), given when an overview of the mod showed that only the Ship and Titan classes carried `stays_in_orbit`: the Colossus size class (scale 5, bigger than the Shuttle's 2) now carries it too, so a Colossus body is held back at the Atmospheric Portal with the same action-bar line as a Ship or Titan ("This body is too big for the portal. Take a Shuttle down."), and a block ship crossing leaves a Colossus aboard behind (`ShipPortalTravel.leaveTheTooBig`). Coming back up is still never blocked.

- `body/BuiltinBodies`: the Colossus size class adds `.inOrbit()`; `size_class/colossus.json` regenerated with `"stays_in_orbit": true`.
- Tests: `ColossusChassisTest` asserts the flag (was the opposite); `PortalGameTests.bigBodiesStayInOrbitAndAShuttleGoesDown` holds a Colossus back with the Ship and Titan.
- Faults (`tools/fault.py`): dropping `.inOrbit()` fails `ColossusChassisTest` ("expected: <true> but was: <false>"); dropping `"stays_in_orbit": true` from the generated `colossus.json` fails the GameTest ("colossus started through the portal"). The GameTest server reads the generated JSON, so a fault in `BuiltinBodies` alone passes it.
- Docs: `docs/design/body.md`, `docs/design/earth.md`, `docs/progression.md`.

## Decisions pending (for the owner)
- None: the owner's own answer.

## Known issues
- A Colossus already standing on ruined Earth in a save stays there and can still come back up (nothing strands it).

Not seen in a client: no new text; the portal's refusal line is the one the Ship and Titan already get.
