## A bucket fills a Fluid Tank by hand (2026-11-23, tank-bucket)
**Asked by:** the owner's answer on the Running page, 2026-11-23, row `n1123k-tank-bucket`: "Build it: a bucket click fills a Fluid Tank, and an empty bucket fills from it" (as recommended).

**Why:** Create's Fluid Tank takes a bucket from a creative player only. In the playtest's sixth leg (`playtest-after-lattice`) four clicks with a Coolant Fluid Bucket on a tank did nothing, and the way in was an Item Drain. Worse than nothing in a real hand: Create passes a survival player's click on, so the game then uses the bucket and pours it out beside the tank.

**Built:** `create:fluid_tank` joins the block tag `#void_reclaimer:filled_by_click`, which held the Spout since this morning (`machine/HandFeeding`, no change to its code). A right-click on any block of a tank with a full bucket pours it in; an empty bucket fills from the tank; the click ends at the tank. A sneaking click is left alone, and so is Create's Creative Fluid Tank, which is not in the tag.

**Extension point:** none new. `docs/design/extension-points.md` names the tank in the tag's row.

**Tests:** `HandFeedingGameTests.aBucketFillsAFluidTankByHand`: a survival player's bucket pours 1,000 mB into a tank two blocks high and the click is not passed on, a second bucket on the upper block makes it 2,000, and an empty bucket takes 1,000 back.

**Known issues:** none.

- Closes: n1123k-tank-bucket

Seen to fail: with the tank out of the generated tag, "the tank holds 0 mB, not the bucket's 1000".
