## The Codex: Uses is its own field on a page
- The owner's answer of 2026-11-07 on the decisions page (call "The button row"): "Uses as its own field". `CodexEntry` (`void_reclaimer:codex`) gains an optional `uses`, an item whose uses the page's Uses button opens in JEI; a page without one opens its `recipes` item's uses as before (`CodexEntry.usesItem`), so every existing pack page reads the same. The old ten-argument constructor stays for addons. The bare id is ours and an id nothing has is kept, like the other fields.
- Built in: the Dust page, which has no recipe of its own, gets `uses: metallic_grains`, so it shows Uses alone: what grains become (blasting, and Create's mixing and compacting).
- `/void_reclaimer codex list` prints a page's `uses` (`docs/debug-commands.md`).
- Docs: `docs/design/extension-points.md` (the `void_reclaimer:codex` row), `docs/design/ui.md` ("The Codex", the Uses sentence).
- Tests: `CodexEntryTest` (+1); `CodexGameTests.theBuiltInPagesAndAPacksPageLoad` checks each built-in `uses` names an item, that the GameTest pack's page keeps a `uses` no mod has, and that the Dust page has its own. Fault caught with `tools/fault.py`: with `usesItem` always the recipes item, the new unit test fails. Seen in the client: Codex, Cosmic Dust shows only Uses, and it opens JEI on Metallic Grains' uses.

## Decisions pending (for the owner)
- **Only the Dust page has a `uses` of its own** (made without the owner): Metallic Grains, the icon it already shows. The other built-in pages keep Uses on their recipe item. Say if another page should show a different item's uses.
