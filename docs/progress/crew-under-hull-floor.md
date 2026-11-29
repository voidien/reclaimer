## crew-under-hull-floor: a crew member hung under a hull lands clear of the ground when the ship crosses the portal (2026-11-29)
Fixes known issue `crew-under-hull-lands-in-ground` (found by `held-crew-clear-spot`'s review of its own fix), away-work item 4. Since `held-crew-clear-spot` a crew member held on a hull's underside is set down below the hull (its clear spot), but the far side placed the hull only so its own lowest block cleared the gate's floor row, so such a body was set down a block or two into the floor or the ground under it.

- **`ShipPortalTravel.cross`** places the arriving hull by the lower of its lowest block and its crew's lowest feet (`lowestFeet`: each crew member at the spot it is set down by, those too big for the portal left out, in whole blocks from the ship's centre block as its blocks' offsets are). A hull whose crew stands on or in it is placed as before.
- `docs/known-issues/crew-under-hull-lands-in-ground.md` is deleted and the list rebuilt.
- **Test.** `ShipPortalGameTests.aCrewMemberHungUnderTheHullLandsClearOfTheGround` (aero, batch `ship_portal_under`, at 136_000 200 3_000): a deck moved up to the pane, a test player held under it (its up the world's down), its clear spot below the deck by its height; ground laid under where the hull lands beyond Earth's gate (its top the gate's floor row, as ruined Earth has; put back as it was after), the far side leaves the hull loose, and the player, crew, lands on Earth with its box clear of every block. The class's ten tests pass. Fault: the hull placed by its lowest block alone: caught (the body landed in the ground). A first version of the test, with no ground, did not catch it: the test world's space in front of the gate is air.

## Decisions pending (for the owner)
- None.

## Ideas for the owner
- None.
