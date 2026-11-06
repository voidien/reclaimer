## Frozen results come in whole stacks
- **Why:** a low finding of the repository review. `FreezingFanType.process` gave one stack per result of its count times the items frozen, so a datapack recipe making 2 Snowballs of each of 64 items gave one stack of 128, over the Snowball's 16. The built-in recipe never showed it, as Water Buckets come one at a time.
- **Done:** each result is split into stacks no bigger than its own stack size. Line in `docs/design/machines-and-materials.md`.
- **Test:** `MachineGameTests.frozenResultsComeInWholeStacks`: the GameTest pack's recipe `void_reclaimer_test:freezing/snowballs_from_clay` freezes 64 Clay Balls to 8 stacks of 16 Snowballs.
- **Fault checked:** no split (`most = Integer.MAX_VALUE`): caught ("a result is over its stack size: [128 minecraft:snowball]").
