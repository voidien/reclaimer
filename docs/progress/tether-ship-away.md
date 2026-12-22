## 2026-12-21: A recall says when the anchor's ship is away (`tether-ship-away`)

Found by reading the code in the known-issues sweep.

- With the Tether Anchor built into a ship that has unloaded behind the player, holding the recall key said "Tether anchor is out of reach in another dimension.", though the ship was in the same one. It now says "Tether anchor is out of reach: its vessel is too far away, or gone."
- What a recall reaches is unchanged: a ship that is loaded, as before.
- Docs: `docs/design/replicator-and-tools.md`, the Tether Anchor.
- Test: `ShipTetherGameTests.aTetherAnchorAboardAShipRecallsToTheShip` reads the reason for an anchor on a loaded ship, in a plot with no ship, and in another dimension.
- A row on the Running page (decided alone, yours to undo): `n1221l-da-tether-ship-away`.

Not seen in a client: the test reads which line is chosen; it shows on the action bar as the other tether lines do.
