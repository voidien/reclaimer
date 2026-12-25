## 2026-12-24: an Airlock Panel, a Blast Door and a Pressure Door (`hull-airlocks`)
The owner's pick of the next family of blocks ("Airlocks and sealed doors"). **Not on `main` before the owner's Keep.** No air behind them.
- **Airlock Panel**: inside a closed room with two hull doors or more it lets only one stand open. A press, or a redstone signal coming on, shuts the open door and opens the next a second later; a door opened by hand gets its way once the other is shut; one that redstone holds stays. It finds its room and doors by itself. Rule: `hull/AirlockCycle` (pure); room: `hull/AirlockRoom`.
- **Blast Door**: a Sliding Hatch 10 px thick, joined only to its own kind. **Pressure Door**: a Hull Door with a wheel and a round window.
- CC: Tweaked: `void_reclaimer:airlock_panel` (`getDoorCount`, `getOpenDoor`, `getState`, `cycle`, `openDoor`); the two doors answer as the doors they are.
- Limits: only our own doors count (no vanilla or other mod's door), and no event is fired when it cycles.
- Prices, weights, tiers and the rule for a door opened by hand are first guesses (rows for the owner).
- Tests: `AirlockCycleTest`, `AirlockGameTests`, `CCPeripheralGameTests.theAirlockPanelIsAPeripheral`.
Client look: PENDING
