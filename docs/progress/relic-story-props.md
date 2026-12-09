## Relics: four story props for wrecks to tell their stories with (2026-12-08, relic-story-props)

- The ambience plan's `relic-story-props` (IDEA-007, the owner's answer n1207a-clues-in-wrecks: "a small set of new prop blocks ... salvageable for scrap and nothing else"). Four plain blocks with placeholder art: Smashed Instruments (`relic_smashed_instruments`), Empty Pod Cradle (`relic_pod_cradle`), Cargo Rack (`relic_cargo_rack`) and Crossed-Out Chart (`relic_crossed_chart`). A new block tag `#void_reclaimer:relic_props` holds them, and is itself in `#void_reclaimer:salvageable` and `mineable/pickaxe`, so a pack's prop joins by the tag alone. The Salvage Tool gives each a scrap's worth of dust (salvage value 3 metal, 1 carbon, as Scrap); any other break drops one Scrap. No state, so no CC peripheral. No design places them yet: the story PRs (relic-stories-ships, relic-stories-minds) do.
- Tests: `RelicSalvageGameTests.eachStoryPropSalvagesForAScrapsWorth`: every block of the tag (four) salvages for exactly a scrap's metal and carbon and leaves no item; a rack broken otherwise drops one scrap.
- Seen to fail (`tools/fault.py` on the generated data, 3 of 3 caught): the smashed instruments out of the generated `#salvageable` tag ("gave DustData[amounts={}]"), the pod cradle's `salvage_value` changed ("gave {carbon=1.0, metallic=2.0}", not a scrap's), the cargo rack's loot table dropping stone ("a rack broken otherwise drops [1 minecraft:stone]").
- Docs: `docs/design/relics.md` ("Clues, not labels"), `docs/design/extension-points.md` (the tag), `docs/art/ASSETS.md` (four placeholders).
- Not seen in a client: the four props' placeholder look and names, for the stretch's batch client check after the merge.
- Known issues: none.

## Decisions pending (for the owner)

- (n1208k-prop-names) New names: "Smashed Instruments", "Empty Pod Cradle", "Cargo Rack" and "Crossed-Out Chart" for the four story props. Default: these names, until changed.
- (n1208k-prop-salvage) Numbers: each prop salvages for one scrap's worth (3 metal, 1 carbon) and drops one Scrap. Default: this, until changed.
- (n1208k-relic-props-tag) A tag: `#void_reclaimer:relic_props`, which the plan named for designs and palettes to ask. Default: this id, until changed.
