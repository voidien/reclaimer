## A spectator's page buttons on the Station Core's chest draw as off (2026-11-15)
- A spectator can open the Core's chest (vanilla lets a spectator look into a chest), but the server drops a spectator's button presses, so it stays on page 1 while the `<` and `>` buttons drew as live (a known issue from the Core's chest). The buttons now draw as off for a spectator (`StationCoreScreen.canTurn`); a player in any other mode pages as before.
- Tests: unit `StationCoreScreenTest` (the buttons at the first and last page; a spectator's both off).

## Known issues
- This replaces the known issue "A spectator can open the Core's chest ... sees only page 1: the server ignores a spectator's button presses, and the buttons still draw as live".
- A spectator still sees only page 1 of a big chest. Letting one page would need the paging done on the client, or a button the server takes from a spectator; neither seemed worth it in a singleplayer mod.
