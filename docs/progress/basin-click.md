## A right-click puts the held item into a Basin (2026-11-23, basin-click)
**Asked by:** the owner's answer on the Running page, 2026-11-23, row `n1122a-drop-while-flying`: "Right-click a Basin with an item puts the item in".

**Built:** in deep space nothing falls, so an item thrown at Create's Basin floats beside it, and Q rolls a flying body rather than dropping anything. A right-click on a Basin with an item in the hand now puts the whole held stack in, as far as it fits (`machine/HandFeeding`, a listener on the right-click, with no change to Create). What the Basin already did with a click stays: an empty hand takes everything out, a bucket pours in or fills up, a bottle empties, a wrench turns it, the sponge soaks up its fluid, and a sneaking click places a block against it.

**Extension points:** the blocks fed this way are the block tag `#void_reclaimer:fed_by_click` (Create's Basin), and the items never put in are the item tag `#void_reclaimer:kept_in_hand` (`#c:tools/wrench`, the sponge). Both are in `docs/design/extension-points.md`; the test pack names the Dropper.

**Defaults taken alone (on the Running page, `n1123a-basin-click-choices`):**
- The whole stack goes in at one click, not one item.
- It works everywhere, on Earth too, not only where nothing falls.
- A block item in the hand goes in as well (andesite is a Basin ingredient), so placing a block against a Basin needs a sneaking click, as with a chest.

**Tests:** `HandFeedingGameTests.aClickPutsTheHeldStackIntoABasin` (a sneaking click feeds nothing, a click feeds the stack, a water bucket pours and is not put in, the sponge soaks and is not put in) and `aPackBlockInTheTagIsFedByClickToo` (the test pack's Dropper is fed, a Dispenser is not).

**Left as it is, by the same answer:** Q still drops nothing while a body flies (the owner chose the Basin click, not a drop key); an item leaves the inventory by dragging it out of the screen.

Seen to fail: four faults, four caught (the tag check removed: the Dispenser was fed; the kept-in-hand rule removed: the sponge went in; the sneak rule removed: a sneaking click fed it; the Basin taken out of the generated tag: the hand kept its nuggets).
