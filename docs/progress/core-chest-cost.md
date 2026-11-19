## The Core chest's closed slots cost nothing to ask (2026-11-19)
A known issue from `core-chest-512` (2026-11-12): a hopper or Helper Drone at a Core whose open slots are full asks about every closed slot, up to 496 of them, each tick, and the cost was "not measured". It is measured now, and it is nothing, so the line is cut to the one part that is still true (a Core placed when the start was 27 slots has 11 closed until its station passes 176 blocks).

- **Measured** with a throwaway GameTest (not kept; `System.nanoTime` over 2,000 sweeps, best of 12 rounds), on a Core whose 16 open slots hold full stacks, 512 slots in all: a sweep of `canPlaceItem` over every slot, the way a hopper's `addItem` asks, takes **225 ns**; a sweep of `chest().insertItem(slot, stack, true)` over every slot, the way a pipe or a capability user asks, takes **5.95 µs**. A hopper does one sweep every 8 ticks, so the worst case is about a thousandth of a millisecond per hopper per second. Nothing was changed in the code: `OpenSlots` already works the open count out once a tick, so each closed slot is a game-time compare.
- No code changed, so no faults to run.
- Docs: the line in `docs/known-issues.md`.
- Not seen in a client: docs only.
