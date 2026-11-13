## Link and railgun reads keep what they can't read whole (extensibility rule 9, 2026-11-13)
`ItemStack.parseOptional` reads a known item with a gone mod's component stripped of it. Four paths handed such a stripped stack on, and the component was lost for good. They now read with `SavedStacks.readWhole` (strict):
- **`Wrecks.salvage`** and **`CargoCrate.interact`**: such a stack stays in the wreck or crate, whole, with what can't be read at all.
- **`RailgunFlights.readable`**: a Catcher doesn't take a crate holding such a stack. It comes down whole, as one with an unreadable item already did.
- **`BodySnapshot.stacks`** (a half joining the body): its items that can't be read whole were lost. They now wait as saved among the body's kept items (`BodyData.plusUnreadPending`), without their `Slot`.
- **`BodySnapshot.applyTo(ServerPlayer)`** (a mind moving into a body): `Inventory.load` dropped an unreadable item and stripped the rest. It is now given only the stacks that read whole. The others wait among the body's kept items as saved, and come back with their mod.
- `IssuedParts.withoutIssued` keeps its lenient read on purpose: it writes back the original tag, and the read only decides whether an issued starter part leaves a wreck, which it should.

**Tests:**
- new: `TitanSplitGameTests.aJoinKeepsWhatTheHalfCarriedThatItCantRead`, `CargoCrateGameTests.aCrateKeepsWhatItCantReadWhole` and `RailgunShotGameTests.aCatcherLetsACrateItCantReadFall`;
- extended: `LinkWreckGameTests.aWreckKeepsAGoneModsParts`, a stick with a gone component;
- renamed and extended: `LinkGameTests.aBadItemCostsThatItemAndNotTheRest` is now `aBadItemWaitsWithTheBodyAndTheRestComeThrough`.

The five classes pass: 60 of 60.

**Seen to fail (`tools/fault.py`, 7 of 7 caught):**
- the join without `plusUnreadPending`;
- `stacks` read leniently;
- `applyTo` loading every entry;
- `applyTo` not keeping the unread;
- the wreck, the crate and the flight each read leniently.
