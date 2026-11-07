## JEI's Fabricator category shows its dust costs as the Replicator's does
- Fixes the known issue "JEI's Fabricator category still draws its dust costs as plain coloured squares with no tooltip". The Replicator category's cost row (each kind's own icon and number, and over one of them "Metallic: 4 needed" and where that dust is found) moved into `compat/jei/DustCostRow`, and both categories draw and explain their costs through it. Which cost the mouse is on is a pure function, `DustCostRow.costAt`, with the Replicator's rule unchanged: only over an icon and its number, not the gap before the next.
- Docs: `docs/design/replicator-and-tools.md` (the Fabricator's JEI line).
- Seen in the client: U on the Fabricator, its JEI tab: the Metallic icon and "4", and over it "Metallic: 4 needed" and "Found in Metallic clouds (about 1 cloud in 3)".
- Tests: `DustCostRowTest` (3). Fault caught with `tools/fault.py`: without the gap check, the gap test fails.
