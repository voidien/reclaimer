## 2026-11-15: `mine` on a real turtle (CC track, item 13, the real-turtle GameTest)
- **Done:** `CCRealTurtleGameTests` (new, ids from 5_227_000, its own batch `cc_real_turtle`) runs the `mine` program on CC's own Turtle block, with our Ore Prospector on its left and our Mechanical Drill on its right, in asteroid rock and ore. It is started as `CCRealComputerGameTests` starts a computer: a `startup.lua` in the turtle's folder in the save, the block entity loaded with `{ComputerId, On}`, then the two upgrades, the fuel and the facing set through `ITurtleAccess`.
  - `aRealTurtleMinesTheOreItIsToldToFaceThroughRockAndComesHome`: `mine iron north` with a block of asteroid rock in the way and the iron beyond it. Checks the two lines it prints, the fuel to the unit (two scans, two digs and four steps), the rock and the ore gone, both in the turtle's bag, the turtle back on its first cell and facing north.
  - `aRealTurtleThatIsNotToldWorksOutWhichWayItFacesAndComesHome`: `mine iron` on a turtle facing west with the iron behind it. Checks the same, with three scans, four steps and one dig, and that it faces west again at the end. The compass vote and the turns are what a stand-in cannot show: a real turtle turns and steps over game ticks.
- **Test-only change:** `CCRealComputerGameTests.startup`, `write` and `printed` are package-private instead of private, so the turtle test reuses them. No game code changed.
- **Not covered:** a turtle on a rotating ship (the prospector reads world axes, the turtle moves in the ship's), and a turtle whose bag fills or whose fuel runs short (`MineProgramTest` covers both on the stand-in).

## Decisions pending (for the owner)
- None: the test-only change takes no default of the owner's.
