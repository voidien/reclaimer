## A black hole pulls loose items and storm rocks (2026-11-14)
Black holes Phase 2, PR 10, a follow-up the phase's PRs had left out: the owner's answers of 2026-11-08 say a black hole pulls "loose items and storm rocks" as well as bodies and vessels, and only bodies and vessels were pulled. Now the loose things `#void_reclaimer:pulled_by_black_holes` names (items, XP orbs, falling blocks and storm rocks, `void_reclaimer:debris_rock`) fall toward the black hole by the same pull as a body (`blackhole/BlackHoleGravity.pullLoose`, from `space/ZeroGravity.update` each tick), so they fall in and the edge takes them (PR 7). On both sides, as a Gravity Generator's pull on items is, since both sides move them; a living thing a pack adds to the tag is pulled on the server alone. One aboard a vessel (on its deck, seated or held in its frame) or in a ship's plot is left alone, since it falls with its vessel, as a body in a ship's frame does. Players' bodies keep their own pull in their flight, and a body's mirror is never pulled. The tag is a new extension point (`docs/design/extension-points.md`).

Tests: `BlackHoleLooseGameTests.aBlackHolePullsTheLooseThingsItsTagNames`: an item, XP, a storm rock and a snowball (the GameTest pack adds snowballs to the tag) 3.5 edge radii out all fall in by over a block in 30 ticks; an egg and an armour stand, which the tag does not name, do not move.

## Known issues
- Not tested: an item lying on a vessel's deck, or in its plot, is left to its vessel. It uses the edge's own check (`BlackHoleShips.aboard`), which the edge's tests cover.
- Not built: the dust clouds' bend toward a black hole, also in the 11-08 danger list. Clouds come from noise, so a bend changes where dust lies near every black hole: it wants its own PR and a look at how clouds are drawn on the Dust Sensor.
- The client pulls a loose thing only by the black hole it was last told of (from 1.5 times its reach); the server corrects anything else the way it corrects a drifting item.

## Decisions pending (for the owner)
- **(a) What is pulled:** items, XP, falling blocks and storm rocks. Mobs, helper drones, parked shells and wrecks are not, so a parked shell or a wreck never drifts into a black hole on its own. Default: as built. Alternative: mobs too, or parked shells and wrecks too (a shell parked in reach would then be lost unless moved).
- **(b) A thing on a vessel's deck is not pulled on its own:** it falls with its vessel. Default: as built. Alternative: none (it is the same pull, so it only matters for a vessel an anchor holds still: then a loose item on its deck would slide toward the hole).

## Ideas for the owner
- The dust clouds' bend toward a black hole as its own PR (see the known issue), with the Dust Sensor's cloud marks bent the same way.
- No reviewer read this PR (rule 9: no saves, links or networking touched).
