## No snow and no ice from the weather in deep space (2026-11-19)

Found while fixing drifting rocks: `debug drift why` showed snow layers on the top of every small rock of a real world high in deep space, and none lifted. The cause is vanilla:
- Deep space has skylight, so its level follows the overworld's rain.
- While it rains, `ServerLevel.tickPrecipitation` lays snow wherever `Biome.shouldSnow` holds. That ignores the biome's `has_precipitation: false`, and `deep_space`'s temperature of 0.5 falls below freezing with height, above about y 360.
- The same tick freezes open water there, rain or not (`Biome.shouldFreeze`). So a station's open water high up turned to ice and its roof gathered snow.

- New `mixin/DeepSpaceFrostMixin`: in deep space `tickPrecipitation` does nothing. Snow already laid stays, and a drifting rock carries it along (`#void_reclaimer:drifts_along`, drift-lift). Other levels are as before; Earth keeps its own weather (light-vanilla).
- GameTest `SpaceGameTests.noSnowSettlesAndNoWaterFreezesHighInDeepSpace`: at y 2000, where the test first checks the biome is cold enough for both, the weather tick is called 20 times on a rock's top and on open water while it rains, and leaves neither snow nor ice.
- Docs: `docs/design/world-and-dust.md` (deep space).
- A default taken alone, on the Running page (`n1119q-space-snow`): the deep space weather tick is off, not just its snow.

Seen to fail (`tools/fault.py`, 1 of 1 caught): with the mixin's deep space check made `if (false)`, the GameTest fails with "snow settled on a rock high in deep space".

Not seen in a client: a server weather tick only, read by the GameTest at y 2000.
