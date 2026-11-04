## Ship blocks, PR 3: powered lights
- **Hull Lamp** and **Light Strip** (a thin panel on any face): they shine only on Forge Energy (the owner's answer of 2026-11-04), 1 FE/t, from a 4,000 FE buffer, light level 15. `hull/ShipLightBlock`, `LightStripBlock`, `ShipLightBlockEntity`, pure `LightPower`.
- Touching lights share their power, half of the difference each step, so one cable lights a row of about twenty; a gap breaks the row. Decided unattended: the owner said powered, not how power reaches each light. A redstone signal holds a light off for free (a lever is a light switch), also unattended.
- Lights step every 10 ticks, at offsets by position, and send the client an update only when their state or a quarter of the buffer changes.
- Replicator at Diversified: 4 lamps for 2 Metallic, 3 Silicate, 1 Carbon, 20 s (placeholder). Crafting: a Hull Plate, a Viewport and redstone give 2 lamps; 3 lamps give 6 strips. Masses 0.4 and 0.1.
- CC: `ShipLightPeripheral` (`isLit`, `isOn`, `setOn`, `isHeldByRedstone`, `getEnergy`, `getEnergyCapacity`, `getEnergyUse`). Goggles, Jade and a right-click readout say why a light is dark.
- Config `shipBlocks`: `lightFePerTick`, `lightFeBuffer`.
- Tests: `LightPowerTest`, `HullGameTests.aShipLightShinesOnlyOnPower` and `lightsShareTheirPowerAlongARow`, `CCPeripheralGameTests.theShipLightIsAPeripheral`. Fault-checked on no sharing, redstone ignored, free light and an unwired `setOn`. Seen in the client.
- Found on the way: `GameTestHelper.onEachTick` called from a scheduled task (any `inLoadedArea` body) adds hundreds of entries to the map `GameTestInfo` is walking, which rehashes it, and the running task runs again; feed per tick with a task that reschedules itself (`HullGameTests.feed`). Noted in `CLAUDE.md`.
- Placeholder textures: `hull_lamp`, `hull_lamp_on`, `light_strip`, `light_strip_on`.
