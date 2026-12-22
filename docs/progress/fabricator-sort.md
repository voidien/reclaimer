## 2026-12-22: `fabricator sort` says where an item would go (`fabricator-sort`, the owner's "Build it" on n1222z-idea-fabricator-sort)
- `/void_reclaimer fabricator sort <pos> <item>`, read only: the container one of the item goes into and why, or why it goes nowhere; then every container the Fabricator reaches, in the order they are asked, with its labels and what they are for, the rule it is asked by and its answer.
- It asks the rule a real put goes through, with nothing moved: `StoragePut.look` runs `insert` as a question and lists the containers by the same steps (`StorageOrder`). The labels speak in the words of their goggles, a refusal in those of `StorageRefusal`.
- It moves nothing, fires no `StorageSortedEvent` and saves nothing. It finds the containers as a put does (`StorageLinks.containers`), so it looks at no chunk a put would not.
- It says so when storage links or sorting are off in the config, and when the Fabricator's own output goes to its slots.
- Tests: `FabricatorSortGameTests`: the container named is the one a real put then uses, by a label, by what it holds, by an overflow label, an empty one and any with room; nowhere for each of the three reasons; the whole list with its labels; nothing moved or told by the asking.
- Not tested: the "across a Docking Clamp" words, and an addon's label with no goggles (named by its block).
- Seen to fail: `tools/fault.py`, four faults, all caught: the asking puts the item in, a container never needed said to take it, full and will-not-have-it swapped, and the wrong reason for nowhere.
- GameTests, run together with `scrap-twice`: 71 of 71 main tests passed (`FabricatorSort`, `StorageLabelSorting`, `StorageRefusal` and the parked bodies' classes), and 5 of 5 aero (what is put away on each side of a clamp, the labels on ships).
- Not seen in a client: the command prints to the chat only.
