## Ship blocks, PR 7: the Sliding Hatch
- A steel panel across the middle of its block that slides aside into the wall, on any face (the owner's answers of 2026-11-04). Touching hatches across the same axis that slide the same way join into one door of up to 256 blocks (16 x 16), wide enough for a shuttle, and move as one. Open, a block is empty, so a ship passes.
- Animated: every panel slides the door's whole width, eased, in 10 to 40 ticks by width. Drawn by a plain block entity renderer from the block's own baked model, rather than GeckoLib as the owner's option said; it looks the same with less to keep in step.
- A computer can send a door partway and set its speed, 0.25 to 4 times (the owner's ask during this PR). Partway, the blocks the panels have wholly cleared let things through, from the side away from the wall. `SlidingHatchPeripheral`: `isOpen`, `open`, `close`, `toggle`, `isPowered`, `getOpenness`, `setOpenness`, `isMoving`, `getSpeed`, `setSpeed`, `getSize`.
- Redstone at any block holds the door fully open; a hand toggles it. A hatch placed beside a door takes its slide; placing or breaking one works the door out again.
- Replicator at Diversified: 2 for 4 Metallic, 1 Silicate, 1 Carbon (placeholder). Crafting: two Hull Plates and an andesite alloy make 2. Mass 0.25.
- Tests: `DoorGroupsTest`, `HullGameTests.slidingHatchesJoinIntoOneDoor`, `CCPeripheralGameTests.theSlidingHatchIsAPeripheral`. Fault-checked on no settle on removal, the wrong half clearing, an unclamped speed, joining any slide and a script against redstone. Seen in the client: shut, mid-slide and open, at quarter speed.
- No reviewer: the saved data is the panel's place in its slide, which a wrong value only draws wrong for a moment.
- Placeholder texture: `sliding_hatch`.
