## 2026-12-21: Scrap says which dust has no room (`scrap-no-room`)

Found by reading the code in the known-issues sweep.

- A piece of Scrap from a wreck is worth Metallic and Carbon dust, and is broken down only when all of it fits. With either one full, a right-click did nothing and said nothing.
- It now says on the action bar "No room for its Carbon dust: spend some, or store it in a Dust Tank.", naming the first dust that has no room. What it breaks down is unchanged.
- Docs: `docs/design/relics.md`.
- Test: `RelicSalvageGameTests.scrapBreaksDownUntilThereIsNoRoom` reads the line with Metallic full and with Carbon full.
- A row on the Running page (decided alone, yours to undo): `n1221n-da-scrap-no-room`.

Not seen in a client: the test reads the line; it shows where every other action bar line does.
