## Ship blocks, PR 6: doors and hatches
- **Hull Door**: a steel door two blocks tall with a window, on our `BlockSetType` (`void_reclaimer:hull`: opens by hand, iron's sounds, no wind charge or arrow).
- **Hull Hatch**: our own block, mounting on any face (the owner's answer of 2026-11-04: floor and ceiling, or a wall). `side` is where the shut panel lies, `hinge` where the open one stands. Placed, it lies across the player's look on the near side, so it sits flush, and hinges on the block it went against. Instant, like vanilla.
- Both open by hand and by redstone. CC: `DoorPeripheral` (`isOpen`, `open`, `close`, `toggle`, `isPowered`), a capability peripheral; a script never moves one against a redstone signal (`HullDoors.setOpen`).
- Replicator at First Structure: a door for 4 Metallic and 1 Silicate, 2 hatches for 3 Metallic (placeholder prices). Crafting: six plates make 3 doors or 2 hatches. Masses 0.3 and 0.2.
- The hatch is not in `#minecraft:trapdoors`: vanilla reads a trapdoor's `facing` from that tag's blocks.
- The owner asked during this PR for sliding hatches, iris hatches up to 16 x 16, and hatches on any face, animated, with sliding hatches joining into one door; those are the next PRs.
- Tests: `HullGameTests.hullDoorsOpenByHandRedstoneAndScript` (hand, script, redstone, a wall hatch's shapes, placement on a floor and a wall) and `CCPeripheralGameTests.theHullDoorIsAPeripheral`. Fault-checked on a script that overrides redstone, an open shape that stays shut, placement on the far side and an unregistered peripheral. Seen in the client from above: every panel lies against the face it should.
- Found on the way: a test that turns a player must set `setYHeadRot` too; placement reads the head (`LivingEntity.getViewYRot`).
- Placeholder textures: `hull_door_bottom`, `hull_door_top`, `hull_hatch`, item `hull_door`.
