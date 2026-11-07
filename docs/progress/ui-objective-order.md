## UI 1.4a: objectives in the order of play (2026-11-06)
The first of two PRs for step 1.4 of the UI plan (`docs/design/ui.md`): the Objectives panel at the top of the Logs tab now reads in the order a player meets the milestones. The panel lists them by milestone order, and the built-in orders had drifted from `docs/progression.md`'s order of play.
- **Diversified (two kinds) now comes before First Structure**, whose Backup Core takes all four dusts: orders 2 and 3, were 3 and 2. `docs/progression.md` swaps its rows 3 and 4 to match.
- **The first three Dyson tiers sit between Starship and Earth**: tier 1 at 51, tier 2 (which opens the portal) at 52, tier 3 at 61, after Earthfall (60); they were 100 to 102, after everything. So after Starship the panel shows Dyson tier 1, Dyson tier 2, Earthfall, where it used to show Earthfall, Restoration and the Climate Shield. Tier 4 stays at 103. `docs/progression.md` lists Earthfall as 7a and Dyson tier 3 as 7b.
- Nothing opens or closes: an order only sorts the checks, the Logs and the panel. A datapack's own orders still win.
- **Tests** (`ObjectivesTest`, full `test` task): the built-in orders follow the order of play; after Starship the next three are Dyson tiers 1 and 2, then Earthfall.

**Test checklist:** a new world with one dust kind gathered: the Logs tab's Objectives read Diversified, First Structure, Expansion (it was First Structure first). `/void_reclaimer milestone grant @s starship` (with what comes before it): the Objectives read Dyson tier 1, Dyson tier 2, Earthfall.
