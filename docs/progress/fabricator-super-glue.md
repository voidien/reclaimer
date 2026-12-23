## 2026-12-22: The Fabricator makes Super Glue (`fabricator-super-glue`)
- One Super Glue from an iron sheet, an iron nugget, 8 Carbon and 4 Ice, open from the start: the owner's price (`n1222z-q-glue-price`). Create's own recipe takes two slimeballs, which deep space has none of, so a Physics Assembler could join no ship there.
- `fabricator/super_glue`, by the shared tags `c:plates/iron` and `c:nuggets/iron`. It takes 2 energy and 40 ticks, as the Fabricator's other small recipes do.
- The Codex page "First vessel" says the Fabricator makes it. It said "made with slime".
- Tests: `theFabricatorMakesSuperGlue` (the price, a unit of Ice short, one glue out) and `theFabricatorMakesSuperGlueAndHoneyGlueTakesHoney`, the page's rule. Seen to fail: 2 of 2 faults (`reclaimer-audit/solo-1222b/glue-tests.log`).
- Not seen in a client: the page's changed line and the recipe in the Fabricator's list.
