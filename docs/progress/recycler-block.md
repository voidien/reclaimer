## Recycler PR 2: the block
The rules came in PR 1; this is the machine that asks them (`recycler/RecyclerBlockEntity`; the owner's answers `n1226c-recycler-*`). Creative only: its recipe, JEI page and milestone are PR 3, its model, sound, handbook text, scene and showcase PR 4.

- **One item at a time:** 60 FE a tick for 2 seconds (`recycler.energyPerTick`, `recycler.ticks`; a switch `recycler.recycler` as every machine has). The item is used up at the end of its time, in the tick its dust goes in, and the work starts only when all of that dust fits. Redstone or a computer holds the work where it is.
- **What is refused stays in the slot**, and the goggles, Jade and `getStatus` say which reason: something is still in it, it gives no dust, a pack's tag, an addon, or more dust than the tank holds. An issued part is taken for nothing, and the goggles, the action bar and the block item's line say so.
- **New event `ItemRecycleEvent`:** an addon refuses an item or changes its dust before any power is spent on it.
- **Peripheral** `recycler`: `getStatus`, `getProgress`, `getEnergy`, `getEnergyCapacity`, `getDust`, `getDustCapacity`, `isEnabled`, `setEnabled`; dust leaves to a computer's order by CC's own `pushFluid`, items by its inventory methods. No far screen: it has no screen.
- **Kept:** slot, dust, power and progress through a save, a bearing and a vessel; dust of a gone mod's kind stays under its id. Broken, the item in it drops and the dust goes with the block's own item, as the Powered Press does.
- **Placeholder art:** the Powered Press's unlit open frame without its ram (`block/powered_press_off`), in the world and as an item. No new texture.

Tests: `RecyclerGameTests` (15), `theRecyclerIsAPeripheral`, `aRecyclerKeepsItsItemsOnceThroughEveryRemoval`, the Recycler in `everyBlockThatHoldsItemsKeepsThemOnceAboardAStation`, `RecyclerWorkTest`. No test pins a number of `DustWorth`: each asks the rules what the item gives.

Seen to fail: 21 faults, each read for its own reason. An item not used up; what waits its turn or what is refused at the wrong end of a hopper; no check for room, for redstone or for power; the event not fired, or not asked again; dust a pump drew not taken from the tank; the work done lost by a load, lost on a bearing, or kept for another item; an issued part refused; no fluid for a computer; the dust left off the dropped item; the slot not dropped, or doubled aboard a vessel; and three of the pure rules.

The help index every computer carries is at its 48,000-character cap (47,988): the first sentences of five older functions were cut shorter to fit the Recycler in. The next peripheral has to trim more, or raise the cap on purpose (`AssistProgramTest`).

Client look: idle, at work, a water bucket refused, a bucket put in and taken back by click, dust to an empty hand ("Took 5.5 dust from the tank"), and the placeholder model in the world and in the hand; the goggles' lines and Jade's agree. Read through the goggles only: cobblestone refused, and no room for an item's dust. Not seen in a client: an issued part.

From the review (2026-12-26, nothing lost or doubled found): the off hand puts nothing in (an empty hand's click for the dust put a stack of blocks from the off hand in the slot), and a listener that throws at a click no longer leaves the last item's answer on the new one.
Left: with the slot taken, a full Dust Bucket is poured out beside it, as at the press (`docs/known-issues/press-bucket-poured-out.md`); an empty bucket goes in as an item when the tank holds under 10 of each kind.

## Decisions pending (for the owner)
- (n1226r-recycler-takes-refused) **What the Recycler refuses can be taken out by a hopper or a funnel, not only by hand,** so one wrong item does not stop a line for good; what waits its turn is left alone. The other way: only a hand takes it out.
- (n1226r-recycler-tank-size) **Its tank holds as much of each dust kind as a Dust Tank** (`dust.tankCapacity`, 1,000), as the Matter Extractor's does. The other way: a smaller tank with a config number of its own.
- (n1226r-recycler-push-by-kind) **A computer sends its dust with CC's own `pushFluid`,** which moves one kind a call and can't pick which. The other way: a function of our own, `pushDust(tank, kind, amount)`.
- (n1226r-recycler-beside-fabricator) **A Fabricator beside it does not draw on its dust,** since the plan names a hand, a pipe and a computer, and a helper drone set on it by hand would take it for a Dust Tank to fill. The other way: it pays a Fabricator's jobs, as the Matter Extractor does.
- (n1226r-recycler-event-name) **The new API event is `ItemRecycleEvent`, a question that may be asked more than once for one item;** it is asked again every 5 seconds while the answer is no. An item left with no dust by a listener is refused, not destroyed. The other way: another name, or one event as the item is used up.
- (n1226r-recycler-names) **Names and numbers the plan left open:** the config ids `recycler.recycler`, `recycler.energyPerTick` and `recycler.ticks`; the computer functions and status words in `docs/CC_PERIPHERALS.md`, "Recycler"; and power for 40 items held (96,000 FE), lost when the block is broken, as the press's is. The other way: other names or another size, cheap to change until it has a recipe.
