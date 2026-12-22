## 2026-12-22: Milestones, a reward can't be lost to a death, a link or a pack's typo (`gift-safe-hands`)
- The review of `first-ship-gift` found it: a player who logged in dead was handed the First Ship in the dead body's inventory, which the respawn does not bring, and it is given once. Now a reward for a dead player, or for one whose mind is in another body, waits in the Replicator's output, and the chat line says so.
- A reward that asks for a schematic of a structure no pack has is still owed, as one whose loot table is missing was: once the pack is mended, the next log-in gives it. Before, a typo cost the player the reward for good.
- **Older than the gift, found with it:** a creative player's inventory destroys what it has no room for, so Collect output, a cancelled job's refund and a finished job could lose items in creative. All of them now put in only what fits. And a job that finished on the death screen went into the dead body: a dead player's Replicator now waits for the new body.
- `/void_reclaimer milestone grant` gives the reward at once, so a pack author sees it without logging out.
- Tests: `MilestoneRewardGameTests` (the dead and the linked player, the two owed rewards, the grant command, one free slot at a time in both modes, a use of the Nanite Swarm on Starship's schematic), `ReplicatorGameTests.aDeadPlayersJobWaitsForTheNewBody`, and the test pack's dangling `reward` in `ExtensionGameTests.onlyTheTestPacksDanglingIdsAreFound`.
- Seen to fail: eight faults (tools/fault.py) in two server runs, each test failing with its own fault's message.
- Not seen in a client: one new chat line, by the same code as the two beside it.
- Known issues: none.

## Decisions pending (for the owner)
- (n1222z-q-first-ship-lost) Create's Schematicannon turns a schematic into an Empty Schematic when it is done, so a player who prints the First Ship with one can't print a second. Recommended: keep it; `/loot give @s loot void_reclaimer:reward/starship` gives another, and a Replicator recipe for a copy could come later.
- (n1222z-da-gift-waits-words) The chat line for a reward that waits for the player's own body.
