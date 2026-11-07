## UI 4.6e: JEI's "+" queues a recipe in the Fabricator (2026-11-07)
- Plan step 4.6, JEI follows the Replicator. The owner's answer of 2026-11-07: JEI's "+" queues the recipe in the Fabricator.
- **`compat/jei/FabricatorTransfer`** is a recipe transfer handler for `FabricatorMenu`, registered twice: once for crafting recipes and once for the Fabricator's own (`void_reclaimer:fabricating`). "+" on a recipe looked up from the Fabricator's screen sends `FabricatorActionPayload.queue`, as a click on its row does. It queues one job, or with shift as many as the queue holds. Nothing moves into a grid: the job takes its items from the body, and JEI goes back to the Fabricator's screen.
- **Grey when it would be refused:** `Fabricator.predict` gives the answer `Fabricator.queue` would, checked in the same order, without paying or asking addons. The checks run in this order: a recipe it runs, known (limited crafting), room, energy, the dust (own recipes), the items, the output fit. Over a grey "+", JEI shows the server's own action-bar line (`message.void_reclaimer.fabricator.*`, or "That opens at %s." for an own recipe's milestone). For missing items, the slots the body is short of show red (`Fabricator.shortOf`, from `Fabricator.needs`). Only an addon's refusal (`FabricatorJobQueuedEvent`) can't be foreseen; then the server says so on the action bar as before.
- **Tests:** `FabricatorShortOfTest` covers which slots show red (it needs a Bootstrap, so it runs under `test`, not `fastTest`). In `FabricatorGameTests`, every queue now goes through a helper that first asks `predict` and fails when the two answers differ. That covers the sticks, the bucket, every refusal (missing items, special recipes, a full queue, no energy, limited crafting) and the own recipes (dust, milestone).
- **In-game checklist:** at a Fabricator, carrying 3 oak planks, open a planks recipe from JEI (U over the planks). "+" on Oak Button queues it, and JEI goes back to the Fabricator with Queue 1/8 and 2 planks left. "+" on Oak Door is grey; hovering it shows "You don't carry what that takes." with the plank slots red.
- Seen in the client: both, as above.

## Known issues
- JEI's tooltip over "+" reads "Move Items" with "[CLICK to craft one]" and "[SHIFT + CLICK to craft many]". That is JEI's own text: nothing moves, but one and many fit.
- Not checked in the client: "+" on the Fabricator's own recipe category. It runs the same handler and payload as crafting recipes, and the GameTest checks its prediction.

## Decisions pending (for the owner)
- **"+" greys out when the Fabricator would refuse** (made without the owner): the server's reason shows over it, and the missing slots show red. The alternative was always allowing "+" and letting the server say no on the action bar.
- **Shift + "+" fills the queue** (made without the owner), as a shift-click on a row does.
- **"+" covers the Fabricator's own recipes too, not only crafting** (made without the owner).
