## Held bodies: a held fall lands on the block under it as a fall under gravity does (2026-11-30)
- **What changed:** a body held in a ship's frame (`space/hold`) that landed after a fall was always hurt as on stone (`Holds` called `causeFallDamage` itself), so a hay bale, a bed or a slime block on a deck softened nothing, where the same fall under gravity on Earth is softened. The landing now goes through the landed-on block's `fallOn`, the block found under the feet as the step sound finds it: hay takes four fifths of the fall, a bed half, slime all of it (unless the body is sneaking), a dripstone tip makes it worse, farmland is trampled, as vanilla. Over air (an edge) it is hurt as before. Found by the known-issues triage (it sits beside L61, whose landing push on slime or hay is a number and stays open).
- **Tests:** GameTest `HeldHandoffGameTests.aHeldFallLandsOnTheBlockUnderIt` (three pigs fall ten blocks along a wall-mounted deck's down at full pull: onto iron they lose 5 or more, onto hay 1 to 2, onto slime nothing).

Not seen in a client: no text; the damage is the server's.

## Decisions pending (for the owner)
- **A held fall follows the landed-on block (n1130y-held-fall-block):** taken as a bug fix, since a held body stands "as under gravity": hay, beds, slime, dripstone and farmland act on a deck as on the ground. Undo: back to plain fall damage on any block.
