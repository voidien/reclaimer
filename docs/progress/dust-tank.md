## 2026-11-14: the Dust Tank, the first dust source (dust-tank)

- **What:** a block that holds dust outside any body, up to `dust.tankCapacity` (1,000) of each kind, made by the Replicator at
  First Dust. A click with an empty hand stores all of the body's dust that fits; a sneaking click with both hands empty takes it
  back, as much as the reserve has room for, with an action-bar line either way. With an item in hand the item does what it does
  (a block goes on the tank), and a machine's fake player neither stores nor takes. It offers `void_reclaimer:dust_source` (the T14's `DustSource`, on
  every side and for no side), so the Fabricator can pay a job nobody is there for from it (the T14's next PR). Broken, its item
  keeps the dust (`void_reclaimer:held_dust`, copied by the loot table as the Electrolyzer's tanks are), and the item's tooltip
  lists it. Goggles and Jade show what it holds per kind. A CC peripheral reads it (`getDust`, `getTotal`, `getCapacity`).
- **Files:** `dust/DustTankBlock`, `DustTankBlockEntity`, `DustTransfer` (pure), `HeldDustLines`; `compat/cc/DustTankPeripheral`;
  `Config` `dust.tankCapacity`; `ModDataComponents.HELD_DUST`; registries, datagen (block state, loot, pickaxe tag, lang, recipe);
  a placeholder texture `block/dust_tank.png`.
- **Contract (the T14's reviewer, through the T14):** `take` and `give` refuse a null map or kind and any negative, NaN or infinite
  amount, never keep or change the caller's map, call `setChanged` on a real move, and `held()` is a snapshot.
- **Tests:** `DustTransferTest` (6), `DustTankGameTests` (a body stores and takes back, with the reserve and a nearly full tank;
  the capability all or nothing with simulation; a broken tank keeps its dust, an unknown kind too, and an empty one's item
  stacks; the save and the client's update), `CCPeripheralGameTests.theDustTankIsAPeripheral`.
- **Faults caught, 9 of 9** (`tools/fault.py`, cold): the body's dust not taken on a store; the sneak swapped; a simulated take that
  takes; the capability missing for no side; the item not keeping the dust; an empty tank's item keeping an empty component; an
  empty update for the client; NaN let through; the peripheral's total. After the review (Opus, 2026-11-14), 5 of 5 more: an
  emptied tank's update left empty (the client kept the old dust); `setChanged` dropped; a click holding an item storing dust; a
  fake player storing; an infinite amount kept.
- **Review fixes:** the update tag always carries `held_dust`, since NeoForge's `onDataPacket` skips an empty tag; `useItemOn`
  leaves an item in hand to its own use; a `FakePlayer` neither stores nor takes; `DustData` drops amounts that are not finite (a
  `/give` of 1e39 made an endless tank); the tests check the chunk is marked to be saved after every real change.
- **Placeholder art:** `textures/block/dust_tank.png` (16x16, one face on all sides), in `docs/art/ASSETS.md`.

## Decisions pending (for the owner)
- **Capacity:** 1,000 of each kind (`dust.tankCapacity`, 1 to 10^9). Default taken: 1,000, five times the starter reserve.
- **Controls:** a plain empty-hand click stores everything that fits, a sneaking click with both hands empty takes everything back that fits. Default
  taken: that; no screen. The other way would be a screen with a slider per kind.
- **Broken:** the tank keeps its dust on its item (the Electrolyzer's way), rather than spilling it or losing it. Default taken: keep.
- **Price:** 25 Metallic and 15 Silicate at First Dust, 600 ticks (30 seconds). Default taken: that, a placeholder.
- **No milestone credit** for dust taken back (it was gathered once already), and no event fired for a store or a take; the
  capability is the extension point. Default taken: both.
