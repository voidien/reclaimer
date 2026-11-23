## A right-click with an item puts it on a belt (2026-11-23, belt-hand-feed)

The owner's answer on the Running page (row `n1123d-belt-hand-feed`, "Build it"). Create's belt takes no item from a click (only a package), and in deep space an item let go over a belt drifts off, so a line had to start from a barrel or chest with a funnel.

**Built:** Create's belt joins `#void_reclaimer:fed_by_click`, so `machine/HandFeeding` puts the held stack on the belt where it was clicked, as it feeds a Basin. A belt gives its item handler to every face, so a click on its side or its underside feeds it too. The belt's own clicks stay its own: a sneaking click, a wrench (already in `kept_in_hand`), a fluid container, and a new list of the belt's own, the item tag `void_reclaimer:kept_in_hand/create/belt`: dyes, the Shaft, the Mechanical Belt item, Andesite and Brass Casing. That list is per block (`ModTags.keptInHandAt`, the tag `kept_in_hand/<namespace>/<path>` of a fed block's id) because a Basin takes all of those as ingredients.

**Extension points:** the per-block tag is in `docs/design/extension-points.md`; the test pack's `kept_in_hand/minecraft/dropper` names the stick.

**Tests:** GameTests `HandFeedingGameTests.aClickPutsTheHeldStackOnABelt` (a real belt between two shafts: a sneaking click puts nothing on it, five nuggets go on and leave the hand, three more go on from a click on its underside, a dye and a shaft are not carried) and `aPackBlockInTheTagIsFedByClickToo` (a stick, in the Dropper's own list, is not fed).

Faults caught, two of two after a green baseline: the block's own kept-in-hand list not read ("a stick, in the Dropper's own kept-in-hand tag, was fed: the Dropper holds 5 (want 3)") and the belt taken out of the generated `fed_by_click.json` ("a click with 5 nuggets on the belt left the hand holding 5 minecraft:iron_nugget"). A third showed dead code and it went: a fall-back that fed a block through its top when the clicked face gave no handler; with it taken out the click on the belt's underside still fed it, because Create's belt gives its handler to every face. The test waits five ticks after it makes the belt: a belt learns its length on its own first tick and carries nothing before.

Client look: over the arena a belt of four made with the Mechanical Belt item between two shafts. A real right-click straight down on it with 5 iron nuggets in a survival hand emptied the hand and the belt carried 5 iron nuggets where it was clicked; a real click on its north side with 3 gold nuggets put those on the next segment; a click with red dye dyed the belt red and put no dye on it. Both stacks lie on the belt in the shot.

**Defaults taken alone:** the whole stack goes on at one click, as at the Basin; a block item goes on too, so placing a block against a belt needs a sneaking click; the per-block list is a tag named after the block.

The known-issues line "A belt cannot be fed by hand in deep space" (playtest-belt-line) is deleted.

- Closes: n1123d-belt-hand-feed
