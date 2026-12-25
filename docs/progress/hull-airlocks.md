## 2026-12-24: an Airlock Panel, a Blast Door and a Pressure Door (`hull-airlocks`)
The owner's pick of the next family of blocks ("Airlocks and sealed doors"). **Not on `main` before the owner's Keep.** No air behind them.
- **Airlock Panel**: inside a closed room with two hull doors or more it lets only one stand open. A press, or a redstone signal coming on, shuts the open door and opens the next a second later; a door opened by hand gets its way once the other is shut; one that redstone holds stays, and whoever is near a door it then shuts is told why. A cycle cut off by a restart goes on. It finds its room and doors by itself. Rule: `hull/AirlockCycle` (pure); room: `hull/AirlockRoom`.
- **Blast Door**: a Sliding Hatch 10 px thick, joined only to its own kind. **Pressure Door**: a Hull Door with a wheel and a round window.
- CC: Tweaked: `void_reclaimer:airlock_panel` (`getDoorCount`, `getOpenDoor`, `getState`, `cycle`, `openDoor`); the two doors answer as the doors they are.
- Limits: only our own doors count (no vanilla or other mod's door), a room open to space and one over 4096 blocks can't be told apart, and no event is fired when it cycles.
- Prices, weights, tiers and the rule for a door opened by hand are first guesses (rows for the owner).
- Tests: `AirlockCycleTest`, `AirlockGameTests`, `CCPeripheralGameTests.theAirlockPanelIsAPeripheral`. Faults (`tools/fault.py`): 5 of 5 caught, and FAULTS_RESULT
- Reviewed (12-24): no must-fix, seven findings, fixed in `hull-airlocks-review`: it notices a new door or a hole by itself, leaves unloaded doors alone, does not claim to open a door redstone holds shut, says why a door shut, and searches less while it finds no room. Not fixed: `MovingDoor.powered` still walks an open big door every look (2 ticks).
Client look: seen in the test client, 2026-12-24: a cycle from the Pressure Door to a Blast Door of twelve, never both open, the lamp dark, green, amber and red, both doors and the icons.
