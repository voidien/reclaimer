## A right-click with an item puts it on a belt (2026-11-23, belt-hand-feed)

The owner's answer on the Running page (row `n1123d-belt-hand-feed`, "Build it"). Create's belt takes no item from a click (only a package), and in deep space an item let go over a belt drifts off, so a line had to start from a barrel or chest with a funnel.

**Built:** Create's belt joins `#void_reclaimer:fed_by_click`, so `machine/HandFeeding` puts the held stack on the belt where it was clicked, as it feeds a Basin. A block that gives no item handler on the clicked face is fed through its top (a belt gives one to its top and open sides only). The belt's own clicks stay its own: a sneaking click, a wrench (already in `kept_in_hand`), a fluid container, and a new list of the belt's own, the item tag `void_reclaimer:kept_in_hand/create/belt`: dyes, the Shaft, the Mechanical Belt item, Andesite and Brass Casing. That list is per block (`ModTags.keptInHandAt`, the tag `kept_in_hand/<namespace>/<path>` of a fed block's id) because a Basin takes all of those as ingredients.

**Extension points:** the per-block tag is in `docs/design/extension-points.md`; the test pack's `kept_in_hand/minecraft/dropper` names the stick.

**Tests:** GameTests `HandFeedingGameTests.aClickPutsTheHeldStackOnABelt` (a real belt between two shafts: a sneaking click puts nothing on it, five nuggets go on and leave the hand, a dye and a shaft are not carried) and `aPackBlockInTheTagIsFedByClickToo` (a stick, in the Dropper's own list, is not fed).

CHECKS

CLIENTLOOK

**Defaults taken alone:** the whole stack goes on at one click, as at the Basin; a block item goes on too, so placing a block against a belt needs a sneaking click; the per-block list is a tag named after the block.

The known-issues line "A belt cannot be fed by hand in deep space" (playtest-belt-line) is deleted.

- Closes: n1123d-belt-hand-feed
