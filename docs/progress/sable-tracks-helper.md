## Tests: crew tests fail at once when Sable tracks a body they take as untracked (2026-12-09, sable-tracks-helper)

Built under the owner's standing yes for test helpers that touch no saves, networking or gameplay (2026-11-16), from the debug-tools backlog.
- `gametest/ships/AeronauticsGameTests.assertUntracked(helper, entity, what)`: fails with "<what> is tracked by Sable on <ship>, so this test of a body Sable does not track proves nothing" unless `Sable.HELPER.getTrackingOrVehicleSubLevel` finds no ship for the entity. Our crew counts (`ShipPortalTravel.crewOf`, `BlackHoleShips.crewOf`) add by hand the held bodies Sable does not track; a test of that half proved nothing when Sable tracked its body anyway, and only a fault run showed it.
- Used in `ShipPortalGameTests.aBodyHeldOnAShipIsItsCrewAndThePaneLeavesItToTheShipPassingThrough` (the body and the Frigate-sized body held on the deck) and `BlackHoleShipGameTests.theCrewGoWithTheVesselTheEdgeTakes` (the body and the cow held in the vessel's frame), before their crew counts.
- The `gametest` skill says when to call it; `docs/debug-tools-backlog.md`: its line goes.
- Closes: n1130t-sable-tracks-helper
- Tests: both GameTests pass with the check. Seen to fail: `tools/fault.py` pointed the black hole test's check at the cow on a Create seat, which Sable tracks through its seat: the test failed with the helper's message, 1 of 1 caught.
- Not seen in a client: test code only.
- Known issues: none.
