## debug-portal-why: `debug portal why [player]`, whether a player crosses the Atmospheric Portal with its ship or alone, and why (2026-11-29)
A read-only debug command (the reviewer's idea from `crew-crosses-with-ship`, built under the owner's standing yes for read-only debug tools while the stretch waited on the Omen's `bh5-anchor-time-left`). It would have shown `crew-ahead-crosses-alone` in one command.

- **`ShipPortalTravel.whyLines` (new).** For the player: too big for the portal (it stays in orbit); aboard no ship ("a pane sends it alone"); or, for each ship it may be crew of, by which way (seated at its Helm, standing on it as Sable tracks it, held in its frame and how far off its blocks, crew within 2) and whether it is crew. Then for each lit portal within 128 blocks: how far the ship is off the portal's plane, how fast it moves through it, whether a crossing would take it now (within 1 block) and whether the pane would leave the player to it (within 3), and the ship's cooldown. Last, the pane the player stands in, if any, and what it would do. It reads the crossing's own tests (`approaching`, `crewOf`, `leftToItsShip`, the cooldown), so what it says is what the game does. Two small helpers: `offBlocks` (how far a body's box is outside a ship's world box) and `offPlane` (how far a ship is off a portal's plane).
- `ModCommands`: `debug portal why` and `debug portal why <player>`. Listed in `docs/debug-commands.md`.
- **Test.** `ShipPortalGameTests.aBodyHeldOnAShipIsItsCrewAndThePaneLeavesItToTheShipPassingThrough` reads it with the ship passing through: the held one is "held in its frame, 0.0 off its blocks ... crew" and the pane leaves it to the ship; the one a field holds ten blocks off is "not crew" and never left to it; the free one is "aboard no ship". Fault: every ship counted as the player's crew in the readout: caught (the far one read "crew").
- Not seen in a client: its lines are chat text from a debug command, read by the GameTest.

## Decided alone, yours to undo
- `t1129a-da-debug-portal-why`: `debug portal why`, built with no question asked (a read-only debug tool under the standing yes and the trial), its wording and what it lists.

## Decisions pending (for the owner)
- None.

## Ideas for the owner
- None.
