## Hull Battery: a vessel's store of Forge Energy that feeds everything it touches (2026-11-14)
- The other half of i099 (`n1113h-i099-share`, your answer of 2026-11-14): a battery block. `hull/HullBatteryBlock` and `HullBatteryBlockEntity`, id `hull_battery`, in the vessel blocks tab. It holds 100,000 FE (`shipBlocks.hullBatteryFeCapacity`), takes power from any side and gives it to cables that pull, at most 1,000 FE a call (`shipBlocks.hullBatteryFePerTick`), and each tick hands each touching block that takes power (a Hull Lamp, a thruster, a Relay, a machine) up to that rate. Right-click, the goggles and Jade read it.
- **Batteries and wired plates even out by how full each is** (`hull/SharedCharge`, `WirePower.byFill`): each hands the other enough that both end equally full, rounded down, so the giver stays at least as full and nothing is ever handed back. A battery on a run of plates is charged from the run while the run is fuller and feeds it once it is emptier. Two batteries side by side even out the same way. This settles the trap the old plate rule had: a plate offered all it held to any neighbour that takes power, so a battery beside it would have been fed, pushed the power back, and traded it back and forth.
- **A wired plate serves its batteries last**, whatever side they are on: plates and lamps first, then the batteries by fill. Without that, an empty battery north of a plate (a plate looks down, up, north, south, west, east) took nearly all the plate had before the next plate east got any: in the test, the next plate's best is about 100 of the 400 FE with the order and about 4 without it. On a long fed run the difference is smaller (the fifth of 8 plates past a battery held 412 FE with it and 323 without).
- Another mod's battery is still a plain neighbour to both, so one beside ours trades power back and forth, as the plate's doc already said.
- CC peripheral `void_reclaimer:hull_battery`: `getEnergy()`, `getEnergyCapacity()`, `getTransferRate()` (`docs/CC_PERIPHERALS.md`).
- Recipe: Replicator, Blocks, at Diversified with the wired plates, one for 12 / 6 / 0 / 10 dust in 40 s (a placeholder). Sable mass 1.2 (a placeholder). Mag Boots hold to it (`magnetic`), it is display-readable, it drops empty (`dropSelf`).
- Placeholder texture `block/hull_battery.png` (dark hull plating with three brass cells and a green charge bar), listed in `docs/art/ASSETS.md`. A Ponder scene is listed in `docs/ponder-catalog.md` as worth making.
- Tests: `WirePowerTest` (4 new: even shares across sizes, downhill only and never handed back, held by rate, stock and room with no overflow at the largest sizes, a battery and plate settle in one round); `HullGameTests.aHullBatteryFeedsWhatItTouchesAndEvensOutWithAnother` (a charged battery lights a lamp on it and one at the end of a run of 4 plates, evens out with an empty battery beside it, and fills no plate past its own share) and `aRunOfWiredPlatesChargesAHullBatteryAndStillLightsTheLampPastIt` (a battery north of the fourth of 8 fed plates charges and the lamp past it still shines); `aHullBatteryAndAPlateSettleAndThenStayStill` (a battery at 90% and one plate even out, and then the plate's charge does not move by more than 2 FE over 40 ticks: nothing is handed back and forth); `aWiredPlateServesTheNextPlateBeforeItsBattery` (a plate with an empty battery north of it still gives the next plate east its share first); `CCPeripheralGameTests.theHullBatteryIsAPeripheral`. Faults: 5 of 5 caught: `byFill` handing uphill (`WirePowerTest`); the battery pushing into plates as into a lamp (the plate's charge swung between 1,765 and 2,000) and the plate pushing into the battery so (1,264 to 1,764), both by the settle test; the battery not evening out (`aHullBatteryFeeds...`); a plate evening with its batteries in side order instead of last (the next plate's best was 6 FE, not about 100).
- `debug charge` now gives a block up to 256 calls (was 64), so it fills a Hull Battery, which takes 1,000 FE a call, all the way (`debug/DebugCharge.MOST_CALLS`).
- Not seen in a client.

## Known issues
- A battery low on charge feeds a run of plates slowly: it fills them only to its own share, so a battery at 5% holds the plates at 5% (100 of 2,000 FE) and each plate hands on that much a step. A lamp or thruster touching the battery itself still gets the full rate.
- The wired plate sends the client nothing (no update tag), so its Create goggles may read 0 FE on the client while Jade, which reads the server, is right. Not checked in a client; the battery sends its charge once a second when it has changed by 100 FE.

- Wired plates do not step at different ticks as the plate's comment says: the step goes by `pos.asLong()`, whose lowest bits are the height, so every plate on one level of a hull steps on the same tick. Power still moves the same; only the work is not spread. Not changed here, since it would shift the timing of the older plate tests.

## Decisions pending (for the owner)
- The name "Hull Battery" (id `hull_battery`, package `hull/`), so player text never says "ship".
- 100,000 FE and 1,000 FE a tick, both config numbers.
- It drops empty: the charge is lost when it is broken.
- The price and milestone: Replicator at Diversified, 12 / 6 / 0 / 10 dust, 40 s, dust only.
- Batteries and plates even out by how full each is, and a plate serves its batteries last.
- Cables can pull from it as well as push into it.
- Mag Boots hold to it; Sable mass 1.2.

## Ideas for the owner
- A comparator reading of the battery's charge (0 to 15), so redstone can switch a generator on when it runs low.
- The battery could keep its charge when broken (a data component on the item), as many mods' batteries do.
- `debug charge` (or the goggles) could show which way power last moved between a plate and a battery, to see a hull's wiring at a glance.
