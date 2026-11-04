## Fabricator, part 1: the block, its queue and payment
- A new block, the **Fabricator** (`fabricator/`), at First Dust from the Replicator for 30 Metallic and 20 Silicate (placeholder price). It runs vanilla crafting recipes from what the body carries: a job takes its items and 1 body energy when it's queued, works for 2 s, and puts what it made, with what the recipe leaves (a cake's empty buckets), into nine output slots. A done job waits while the output is full; pipes, funnels and hoppers take from the output and can't put anything in.
- Vanilla's recipe book picks which item fills which ingredient, then the laid-out grid must really match the recipe. Worn, enchanted and named items and artifacts are never spent; special recipes are refused; `doLimitedCrafting` is respected. A cancel gives the items back; a broken Fabricator drops its output and its jobs' items.
- Right-click reads it; Create's goggles and Jade show the job in front, the queue and what waits to be taken. A CC peripheral: `getJobs`, `getQueueLimit`, `getOutput`, `isWaitingForRoom`, and `cancel`, which puts the items into the output. The Lua functions still to come (queuing from storage, doors, airlocks, door groups) are planned in `docs/design/ships-and-stations.md`, "Planned peripherals", with the ship blocks' plan.
- The crafting stat and triggers come when a job puts its item out, for its owner, so queue-and-cancel can't farm them. `Clearable`, so a Sable ship lifting it or setting it down doesn't drop its items as well as carry them. A job whose item can't be read back gives back what it took.
- Config `fabricator`: `craftTicks` 40, `energyPerCraft` 1, `queueSize` 8.
- Tests: `FabricatorRulesTest`; `FabricatorGameTests` (sticks and a shaped bucket with the crafting stat, a cake's buckets, every refusal with armour and named, enchanted, damaged and artifact items kept, `doLimitedCrafting`, the recipe book's picker, a full output, cancel and pipes, breaking, the saved queue and owner, an unreadable job); `CCPeripheralGameTests.theFabricatorIsAPeripheral`; in the Aeronautics suite, `StationGameTests.aFabricatorAboardAStationKeepsItsItemsOnce`. Each was fault-checked.
- Reviewed by the reviewer agent (the ThinkPad and old PC were offline). Its finding that Sable duplicates a block's drops also holds on `main` for the Payload Chamber, Monolith and Probe Launcher: the next PR.
- Placeholder art: `block/fabricator_side.png`, `block/fabricator_top.png`.
- **Not yet:** there's no screen, so nothing in the game queues a job yet. The screen and its payload are part 2.

## Decisions pending (for the owner)
- **Whose items on a cancel:** a cancel gives the items to whoever cancels, not whoever paid. The screen (part 2) decides who may cancel.
- **Damaged items:** like the recipe book, it never spends a damaged item, so a modded crafting tool that comes back damaged works once. The crafting grid would take it.
- **Events:** the Replicator fires `ReplicatorJobFinishedEvent`; the Fabricator's own queued and finished events come in a later small PR (extensibility rule 4).
- **Energy on a cancel:** a cancel gives the items back but not the 1 energy, as the work had started. Say if it should come back.
- **Done jobs on a break:** a broken Fabricator gives back what a job took, even when that job was finished and only waiting for room in the output.
