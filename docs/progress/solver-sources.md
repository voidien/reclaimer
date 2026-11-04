## The reachability solver sees today's game
- `tools/reachability.py` reads what asteroid rock gives from its generated loot tables (stones, ice and snow by the Harvester, ore drops), so its "today's game" can't fall behind the rock. It gives the Heater's heat once a Heater and Carbon Flakes can be made (superheat with a Crafts & Additions alternator turning), and checks heat as the solve goes: it used to drop every heated recipe before the solve began.
- It knows a placed log stripped with an axe, a right-click no recipe file holds; without it no Andesite Casing, so no press, mixer or depot.
- Today's game now reads 3 of 4 Starship items and 424 Create items (it read 0 and 3). The one gap left is Dried Kelp, for belts and the Spout: the plan's "kelp from the Fabricator".
