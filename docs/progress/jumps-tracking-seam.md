## Tests: a seam for Sable's tracking in the jump code, and a catch-up test of a player riding the deck (2026-11-30)
- **What changed:** the owner's "Build it" on row `n1130w-jumps-tracking-seam`. Who Sable tracks an entity to, which a jump and an orbit catch-up ask to tell a player riding the vessel from one flying through its hull (`Jumps.aboard`, `Jumps.loose`), now goes through `Jumps.trackedBy`, Sable's own answer unless a test sets it, as `ShipFrame.trackedBy` already did for a body's frame. Sable tracks no test player to a vessel, so no GameTest could make a player the catch-up carries as riding it.
- **Tests:** GameTest `BlackHoleCatchUpGameTests.aPlayerSableTracksToADeckIsCaughtUpWithIt` (a player the seam says stands on a deck on its circle is caught up with it and keeps their place on it, within a block; beside the test that one flying through the hull stays).

Not seen in a client: a test aid only.

- Closes: n1130w-jumps-tracking-seam

## Decisions pending (for the owner)
- None.
