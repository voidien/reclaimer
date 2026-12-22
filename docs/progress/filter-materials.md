## 2026-12-21: Create's filters can be made in deep space (`filter-materials`)
- The Fabricator makes two White Wool from 8 Silicate dust alone, open from the start (`fabricator/white_wool`; 2 energy and 2 seconds, as Dried Kelp). The price and the source are the owner's answers of 2026-12-21 on storage sorting (PR 4 of its plan).
- That opens Create's Filter, Attribute Filter and Package Filter, each a nugget, any wool and a nugget: their recipes are Create's own, unchanged. Wool also opens string and what is made of it: 456 Create items can be made where 438 could (`docs/reachability.md`).
- Tests: GameTest `FabricatorGameTests.aFabricatorMakesWoolAndThenAFilter` makes the wool from dust, then all three filters from wool and nuggets in a chest touching the Fabricator.
- Seen to fail (`tools/fault.py`, in the generated recipe): 9 Silicate, 4 Silicate, one wool a job.
- Not seen in a client: no words or drawing changed; the Fabricator lists the recipe as it lists every other.
- Known issues: none.
