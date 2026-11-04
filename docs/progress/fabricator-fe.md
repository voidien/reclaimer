## The Fabricator on Forge Energy
- The Fabricator takes Forge Energy from any side into an 8,000 FE buffer. Each tick it works with 50 FE stored, it works 4 times as fast (the owner's answer of 2026-11-04: 4x at 50 FE/t), so a 2 s job takes half a second. Idle it spends nothing; body energy still pays for each job. Config `fabricator`: `fePerTick`, `feBuffer`, `feSpeed`.
- The screen says "4x faster" while it is; the goggles and Jade show the buffer and the speed-up. A row's tooltip now says what a job costs and how long it takes, which freed the column for the status.
- CC: `getEnergy`, `getEnergyCapacity`, `isPowered`.
- Tests: `FabricatorRulesTest.powerMakesWorkFasterAndNeedsATicksWorth`, `FabricatorGameTests.forgeEnergyMakesItFaster` (a 40-tick job takes 10 powered ticks and 500 FE, none idle), and the CC test's new rows. Fault-checked on the speed-up and on idle spending. Checked in the client.
