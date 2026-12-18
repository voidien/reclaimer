## Remote control: a shell left on a moving deck by a hop or a wake stays on it (2026-12-17)

Known issue `shell-takeover-on-deck`: a shell put back where the player left it (`Links.putBack`, by a hop or a wake) arrived at rest in the world, so on a moving deck with a field the hold rule took it a tick later at the deck's speed backwards and it slid along the deck and off.

- `Links.movesWithItsShip`: where the player was held by a ship when they hopped or woke (`HeldOn`, read before they leave), the shell put back is given the ship's speed at its spot (`ShipMotion.speedAt`, what a hold reads as the ship's), so the rule's next pass takes it at rest in the deck's frame. Not for a starter shell's wake (it stands at the wreck) or a lost shell (its wreck); a ship not loaded leaves it at rest as before. Server only; no saved data or packet.
- GameTest `ShellTakeoverOnDeckGameTests.aShellHoppedOutOfOnAMovingDeckStaysOnIt`: hopped into a Mech held on a drifting deck, then out of it, the Mech is held and stays within 0.5 of where it was left in the deck's frame for 40 ticks; the fault (no speed) caught (`tools/ship.sh --faults`).

Tests: `ShellTakeoverOnDeckGameTests.aShellHoppedOutOfOnAMovingDeckStaysOnIt` (new).

Not seen in a client: no player text changed.

## Decisions pending
- None.
