## Machines: the Swarm Dish gives Forge Energy from the swarm (2026-12-08, swarm-dish-block)

- The owner's answers of 2026-12-06 (rows n1206d-swarm-power, n1206d-swarm-tier1, n1206f-swarm-names, n1206f-swarm-dish-power, n1206f-swarm-prices): the **Swarm Dish**, a half-height block that takes its share of the swarm's beamed light as Forge Energy while it sees the sun. The swarm beams 2 FE a tick per light satellite at Dyson tier 1, x1.5 for each tier above (`dyson.dishFePerSatellite`, 2; `SwarmDishRules`), shared evenly among the loaded dishes that see the sun (`SwarmDishes`, once a server tick). 51 satellites at tier 2 give 153 FE a tick; 500 at tier 4, 3,375. Light satellites are the live ones until the mapping split comes (swarm-mapping-split). The tier is the one reached, so worn satellites lower the power but not the rate.
- It sees the sun as a Solar Panel does (`Sunlight.at` above 0, looked at once a second): a block or a hull overhead puts it in the dark, and a dark dish is not counted. It holds `dyson.dishBuffer` (20,000) FE, pushes into every touching block that takes Forge Energy each tick, and cables can pull from it; nothing goes in.
- Replicator, Blocks tab, opened by the Dyson tier 1 log; placeholder price `DustCost.of(120, 60, 40, 60)` with a motor, a power cell and four plates, 120 s (row n1206f-swarm-prices: placeholders in the house style).
- CC: `SwarmDishPeripheral` (`getGeneration`, `getEnergy`, `getEnergyCapacity`, `seesSun`, `getDishesSharing`, `getSwarmPower`), in `docs/CC_PERIPHERALS.md`. A Display Link reads it (the energy stores list).
- Also: `WarmRuns.SESSION_STATE` lists `SwarmDishes` (its stop listener); `docs/ponder-catalog.md` lists the dish under a scene to come.
- Tests: `SwarmDishRulesTest` (unit: the rate by tier, the design's sums, the even share, the buffer); `SwarmDishGameTests.twoDishesShareTheSwarmsPowerAndADarkOneTakesNone` (batch `swarm_dish`: 51 satellites, two dishes take 76 each, a block on one gives the other all 153, no satellites give none); `CCPeripheralGameTests.theSwarmDishIsAPeripheral`.
- Seen to fail (`tools/fault.py`): unit, 5 of 5 (a tier too many in the rate; power at tier 0; a dish not counted taking all; the buffer overfilling; the power past an int); GameTest, 3 of 3 (every dish taking the whole power, not a share; a dark dish taking its share; the computer's `getDishesSharing` reading none).
- Placeholders: the Solar Panel's half-height model, with faces copied from its own (`block/swarm_dish_top`, `_side`, `_bottom`), listed in `docs/art/ASSETS.md`. No Ponder scene yet (swarm-dish-ponder).
- Client look: in the test client at 51 satellites (look script `swarm-mapping-split/look.sh`, 2026-12-09), a right-click on a dish in the sun reads "Swarm Dish: taking 153 FE a tick, shared among 1 dishes, holding 14382 of 20000 FE" on the action bar, and covered by a block "Swarm Dish: it cannot see the sun, so it takes nothing; holding 20000 of 20000 FE"; both fit the bar. Its name, block and Replicator line were not looked at: owed to the batch look.
- Left: with one dish the line says "1 dishes"; a wording fix for a later PR (it needs a runData).
- Old wording: none.
- Known issues: none.

## Decisions pending (for the owner)

- (n1208j-swarm-dish-buffer, OPEN) How much a dish holds. Default taken: 20,000 FE (`dyson.dishBuffer`), about two minutes of one dish's share at 153 FE a tick. Other options: 10,000 FE, the Solar Panel's own size class; or 100,000 FE, enough for a late swarm's 3,375 FE a tick for half a minute.
- (n1208j-da-swarm-dish-share-lag) The count of dishes sharing is last tick's, so a dish placed or covered changes the shares one tick later. Implementation; decided alone.
- (n1208j-da-swarm-dish-model) The dish takes the Solar Panel's half-height shape, and its placeholder faces are copies of the panel's, until its own art. Placeholder art; decided alone.
