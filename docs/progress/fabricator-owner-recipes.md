## Fabricator answers, PR 18: a computer uses the recipes the Fabricator's owner has learned

The owner's answer of 2026-11-14 on the Running page (`n1114b-fab-cc-limited`: "Use the recipes the Fabricator's owner has learned"). In a world that limits crafting to known recipes (`doLimitedCrafting`), a computer's job, a standing order's and a tree's had no crafting recipe to use, since a computer has learned none (`locked`). Now a Fabricator remembers the player who placed it, and uses the crafting recipes that player has learned.

`FabricatorBlock.setPlacedBy` saves the placing player's UUID on the block (`FabricatorBlockEntity.owner()`, saved as `owner`; never sent to a client, the update tag drops it as it drops the standing orders). A Fabricator placed by a machine or a command, or before it remembered, has none. `StorageCrafting.ownerKnows` asks the server for the player by that UUID and whether their recipe book holds the recipe; it is used by `craft` (and so `canCraft`, `getStock`, a standing order's job) and by the tree (`computerMay`, so `planTree` and `queueTree` count a pattern for a learned recipe). The owner has to be in the game: a player who is away learns nothing for the Fabricator, and no one is looked up offline. The Fabricator's own recipes are not touched: they are behind milestones, which a computer has not reached whoever placed it, and `doLimitedCrafting` is about the recipe book.

Tests: `FabricatorOwnerRecipesGameTests.aComputerUsesTheRecipesTheFabricatorsOwnerHasLearned` (a block placed by a player or by nothing; limited crafting locks a recipe the owner has not learned and opens one they have, the question taking nothing; a tree of a learned recipe is planned and one of another is not; an owner who is not in the game, and nobody, leave a computer no recipe; an unlimited world needs no owner; the owner is saved with the block and read back, and is not in what a client is sent).

Faults (`tools/fault.py`, 8 of 8 caught): every recipe counting as learned once the owner is in the game; a computer's job and a tree not looking at what the owner has learned; no owner looked up; a block placed by a player forgetting who; the owner not saved, not read back, and sent to a client.

## Decisions pending (for the owner)
- **Only the player who placed the Fabricator counts, and only while they are in the game.** The mod is a singleplayer one, so that is you; a LAN guest who places one owns it. The other way: any player in the game who has learned the recipe, or the nearest. A Fabricator placed before this (none has an owner) keeps locking a computer out of crafting recipes under limited crafting until it is broken and placed again.
- **Milestone-gated recipes of the Fabricator's own are still out of a computer's reach, even when the owner has reached the milestone.** The owner's answer was about learned recipes. The other way: a computer may use an own recipe whose milestone the owner has reached.

## Ideas for the owner
- **Say who a Fabricator belongs to** on its goggles and in Jade (a line "Placed by ..."), so a computer's `locked` can be explained. Not built without a yes.
- **A `getOwner()` and a way to change it** (a key item or a sneak-click), for a base that changed hands. Not built without a yes.
