## 2026-12-22: the First Ship's schematic only for a Starship reached from now on (`first-ship-from-now-on`)
- A save already past Starship gets no schematic at log-in any more (the owner's answer to n1222z-q-first-ship-old-saves, "Only when Starship is reached from now on"). The same goes for any milestone a pack gives a reward later.
- What the packs could not give as the milestone was reached (a missing loot table or structure) is still tried again at each log-in: it is saved as owed, beside what was given.
- `/void_reclaimer milestone grant` still gives a milestone's reward to a player who never had it, so an old save can ask for it; `milestone why` says "not given, the milestone was reached before it had this reward".
- Tests: `MilestoneRewardGameTests.aMilestoneReachedBeforeItsRewardGivesNone`, `aLogInGivesWhatWasOwed`, `aRewardNoPackCanGiveIsStillOwed`.
- Faults: 5 planted, all caught.
- Not seen in a client: nothing on the screen changes.
- Known issues: none.
