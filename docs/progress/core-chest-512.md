## Station Core: its chest starts at 16 slots and grows to 512 (2026-11-12)
The owner's note on `n1112i-core-start`, "Start with 16, cap at 512", and the answer to `n1112i-core-step`, "One slot per 16 blocks, like the Anchor".
- `station.coreChestSlots` is 16 (was 27), `station.coreChestMaxSlots` 512 (was 256), both with a range up to 512; the step stays 16 blocks a slot, so the chest is full-grown at 7,936 blocks.
- `StationCoreBlockEntity.SLOTS` is 512. A plain container's save holds 256 slots (the slot is one byte), so slots 0 to 255 are saved as before under `Items` and slots 256 to 511 under the Core's own list `more_items` (an int `slot` and the `item`). A save with 27 slots, or with 256, loads with every item in its slot.
- The item's container component refuses more than 256 stacks: `collectImplicitComponents` gives it the first 256 slots only. Nothing we ship copies that component to the item; the chest drops when the Core breaks, all 512 slots.
- The reviewer agent read the diff (saved data) and found one bug before it shipped: placing a Core item that carries a chest (a creative pick-block copy) loaded slots 256 to 511 from the item's block entity data and then emptied them, because the container component clears every slot past its own. `applyImplicitComponents` now puts those slots back. It found no loss or duplication in the chunk save, `/data merge`, `/clone` or structure templates.
- Three fault checks caught their breaks: the put-back removed, `more_items` not saved, the component given all 512 slots.
- Seen in the client: a fresh Core reads "Chest: 16 slots" with 16 open slots.
- Tests: `CoreChestGameTests.theCoresChestOpensOnlyItsSlotsAndTurnsItsPages` (slots 255, 256 and 511 through a save; saves of 27 and of 256 slots; the component; a placed copy; the drop), `StationGameTests.everyBlockThatHoldsItemsKeepsThemOnceAboardAStation` (the Core's items ride in slot 511), `DebugReadoutGameTests` ("1 of 16 open slots used, 512 in all").

## Known issues
- **A config file written before this change keeps its old numbers.** The defaults changed, but NeoForge leaves a value already in the file alone: a world or install that has `coreChestSlots = 27` and `coreChestMaxSlots = 256` in its config keeps them until the two lines are deleted or edited.
- A Core placed when the start was 27 has 11 slots closed until its station passes 176 blocks. What they hold stays and can be taken out; nothing goes in.
- A hopper or Helper Drone at a Core whose open slots are full now asks about up to 496 closed slots a tick (the open count itself is worked out once a tick).
- An item whose id no longer exists is dropped from `more_items` on load, as a plain container drops it from `Items`.
- A creative pick-block copy of a Core carries the original's `station_id` and owner, so placing it makes two Cores with one station id (it did before this change too).
- While an item's components are collected the Core hands out a copy of its first 256 slots; every caller found runs on the server thread. Whether Sable or Aeronautics collect components from another thread was not checked (their source is not read).

## Ideas for the owner
- A check at the start of a GameTest run (or in `tools/verify.sh`) that warns when a run directory's config file differs from the defaults: a stale file turns a changed default into a red test on one machine only. (The reviewer's idea.)
- Give a Core placed from a pick-block copy a fresh station id and no owner, so creative testing cannot make two Cores of one station. (The reviewer's idea.)

## Decisions pending (for the owner)
- **Old config files:** should the mod move an install's old 27 and 256 to 16 and 512 by itself (for example by renaming the two config keys, which resets them for everyone)? Default taken: no; the defaults changed and an existing file is left alone.
