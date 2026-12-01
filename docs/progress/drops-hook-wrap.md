## Code: our hook on Create's drill drops now chains with other addons (2026-12-01)
- **What changed:** the owner's answer to row n1201a-r-drops-hook ("Fix it next"). Answers n1201a-r-drops-hook.
  - `mixin/CreateBlockBreakMixin` hooked the `Block.getDrops` call inside Create's `BlockHelper.destroyBlockAs` with a `@Redirect`. Only one mod can redirect a call, and the hook is in the required set (`void_reclaimer.mixins.json`), so a second addon redirecting the same call would have stopped the game at start.
  - It is now a MixinExtras `@WrapOperation`, the kind our other chaining hooks use (`HeldSlimeHopMixin` and others). It calls the original operation where the redirect called `Block.getDrops`, then gives a machine (no breaker) its share of asteroid ore through `MachineDrops.of`, as before. Another addon's wrap on the same call now runs in a chain with ours.
  - The towed-rock `@Inject` at the head of the same method is unchanged.
- **Behaviour:** unchanged.
- **Tests:** no new test. The existing GameTests `AsteroidGameTests.aCreateDrillGetsAShareOfTheOre` (a real Create drill on a motor: a share of 0 drops no ore, a share of 1 drops it all) and `AsteroidTugGameTests.aTowedRockCantBeMinedTillLetGo` pass with the wrap (`tools/gametest.sh main`, 2 of 2). `fastTest` passes.

Faults seen to fail (`tools/fault.py`, 2 of 2 caught, on `aCreateDrillGetsAShareOfTheOre`): the wrap returning the drops without the machine's share failed with "a share of 0 still dropped 1"; the wrap skipping the original call (an empty list) failed with "a share of 1 dropped 0".

## Ideas for the owner
- (n1201c-no-new-redirects) **A unit test that fails on a new `@Redirect` in our mixins** unless it is on an allow list: a redirect clashes with any other addon's on the same call and stops the game at start, and nothing stops one coming back quietly.

## Decisions pending (for the owner)
- None.
