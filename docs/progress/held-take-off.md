## Held bodies 2.9b: a body taking off from a moving deck keeps its frame (2026-11-08)
- `ShipFrame.aboard` returns the ship a body is held on (`Holds.of`). Sable never tracks a held body, so a player held for a while on a moving deck had no ship frame, and taking off it flew off at plain world speed instead of the deck's.
- GameTest `HeldPlayerGameTests.aBodyTakingOffFromAMovingDeckKeepsItsFrame` (X 318_400): held on a spinning, drifting 45° deck, the frame is the deck at its speed where the player is; let go, it still is.
