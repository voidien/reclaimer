## A bucket fills a Spout by hand (2026-11-23, spout-bucket)
**Asked by:** the owner's answer on the Running page, 2026-11-23, row `n1122b-spout-bucket`: "Let a bucket fill a Spout by hand" (a change from the recommended option, which only said so in text).

**Built:** Create's Spout takes no bucket, so the Liquid Silicon for a Quartz Wafer had to be piped from the Basin it was melted in, with a pump, the only pipe in the four Starship chains. A right-click on a Spout with a full bucket now pours it into the Spout's tank (1,000 mB, one bucket), and an empty bucket takes it back out. A bucket the tank has no room for stays full, and is never emptied into the world beside the Spout. A click from below works too. It is the same listener as the Basin click (`machine/HandFeeding`), with no change to Create; a sneaking click is left alone.

**Extension point:** the blocks are the block tag `#void_reclaimer:filled_by_click` (Create's Spout), in `docs/design/extension-points.md`; the test pack names the Electrolyzer.

**Defaults taken alone (on the Running page, `n1123a-spout-bucket-choices`):**
- An empty bucket takes the fluid back out of a Spout, as it does from a Basin.
- Any fluid container that works on a tank counts, not only our buckets, and any fluid the Spout takes.
- Pipes and the pump still work and are still the way to automate it.

**Tests:** `HandFeedingGameTests.aBucketFillsASpoutByHand` (a bucket pours 1,000 mB in, a second stays full and its click ends at the Spout, an empty bucket from below takes it back) and `aPackBlockInTheTagIsFilledByClickToo` (the test pack's Electrolyzer).

Closes (n1122b-spout-bucket).

Seen to fail: four faults, four caught (the tag check off, the top-face fallback off, the click not ended, the Spout taken out of the generated tag; the third passed at first, since a GameTest click never goes on to use the bucket, so the test now reads the click's result).

## Ideas for the owner
- (n1123a-electrolyzer-bucket) **The Electrolyzer could take a water bucket by hand** (2026-11-23, the Omen): it has a water tank and no click of its own, so its water comes only by pipe. Adding it to `#void_reclaimer:filled_by_click` is one line of datagen (the test pack already does it for the test).
