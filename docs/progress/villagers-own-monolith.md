## Fix: two villages near each other count only their own villagers
- The mod review (2026-11-06) found that a Data Monolith counted every survivor within 96 blocks (`Villagers.around`), whoever called them. Two Monoliths across a sector line could see each other's villagers: the second's count was already full, so nobody came to it, and the first never replaced one who died while the other's stood in for them.
- A villager a Monolith calls now carries a second tag with its Monolith's spot, `void_reclaimer.survivor_of.X.Y.Z` (`Villagers.ownerTag`; dots, so `/tag` takes it), and `Villagers.around` counts only its own (`Villagers.belongsTo`). A survivor from before this has no such tag and counts for every Monolith within reach, as before.
- GameTests: the new `MonolithGameTests.twoVillagesNearEachOtherCountOnlyTheirOwn` (two Monolith spots 40 blocks apart, a survivor of each and one from before, in deep space: the count goes by the spot, not the block), and `aVillagerComesToEachHouseAndAnotherForOneWhoDies` now checks that an arrival carries its Monolith's tag. All 23 Monolith tests pass. Fault-checked: counting every survivor, counting none from before the tag, and an arrival left untagged each fail a test.

## Known issues
- A survivor from before the tag still counts for every Monolith within reach until it dies, so an old save with two villages near each other keeps the old miscount for those villagers.
- A Monolith broken and built again somewhere else leaves its survivors tagged with the old spot: they count for no Monolith and stay as plain wanderers, and the new Monolith calls new ones. One built again on the same spot keeps them.

## Decisions pending (for the owner)
- Survivors from before the tag: left counting for every Monolith in reach (the safe default, nothing changes for them). The other choice is that the nearest Monolith claims them on its next tick.
