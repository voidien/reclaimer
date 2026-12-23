## 2026-12-22: Tools, the milestone readout says what became of a reward (`reward-readout`)
- `/void_reclaimer milestone why <player> <milestone>` has one more line for a milestone with a reward: given, given when it is reached, still owed (a schematic in it asks for a structure no pack has), or not to be given because no datapack has its loot table. It answers "where is my First Ship?" and shows a pack author a typo.
- Read-only: it gives and rolls nothing.
- Tests: `MilestoneRewardGameTests.theReadoutSaysWhatBecameOfAReward` (the four answers, and a milestone with no reward).
- Seen to fail: 2 of 2 faults, each by its own message: a missing loot table not told, and owed told for given.
- Not seen in a client: one plain debug line, read back in the test.
- Known issues: none.

## Decisions pending (for the owner)
- (n1222z-da-reward-readout) Built under the standing yes for read-only debug commands: one more line in `milestone why`.
