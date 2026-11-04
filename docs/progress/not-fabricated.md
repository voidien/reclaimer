## Keeping items out of the Fabricator
- A new item tag, `#void_reclaimer:not_fabricated` (the owner's yes, 2026-11-04): a crafting recipe whose result is in it is neither listed in the Fabricator's screen nor run, so a pack (or the progression) can keep late items from showing early. Empty by default; listed in `docs/design/extension-points.md`.
- Test: `FabricatorGameTests.aTaggedItemIsNotFabricated`, with the test pack putting the flower pot in the tag.
- The reachability solver doesn't read the tag yet; with it empty, nothing changes.
