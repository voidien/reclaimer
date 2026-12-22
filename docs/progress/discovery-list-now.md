## 2026-12-21: `debug discovery list` says where a run is now (`discovery-list-now`)
- Each run under way now reads "under way: ..., ends in 589 s, planned at 24088 268 19743, now at X Y Z". It gave only the planned place before, but a comet flies at 10 blocks a second and passes 200 blocks or more from it, and a rogue wreck drifts past it, so a client look that flew to the listed place found empty space.
- "Now" is the same place the HUD's mark uses (`DiscoveryType.Settings.where`). A run whose entry no pack has still reads "no pack has it: kept as saved".
- Tests: `RogueWreckGameTests.aRogueWreckIsBuiltNearAPlayerDriftsAndStays` reads the line for a wreck that has drifted off its planned place. Fault: the planned place given for both; caught (1 of 1, in the ship that merged this).
- Not seen in a client: a debug line, read by the GameTest.

## Decisions pending (for the owner)
- (n1221j-da-discovery-list-now) Decided alone: `debug discovery list` says where each run is now beside where it was planned.
