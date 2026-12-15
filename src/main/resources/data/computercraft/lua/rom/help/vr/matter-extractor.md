# Matter Extractor

Draws matter out of a black hole (black holes Phase 6): the controller of a 3 x 3 x 3 casing of frame blocks (`#void_reclaimer:matter_extractor_frame`), in the middle of its near face, formed by a sneak-use. It takes Forge Energy from any side and gives none back. Once a second the server's pass reads where its vessel stands round a black hole and the share of its kind's yield it earns, drawing `blackHoles.extractorEnergyPerTick` (200) FE a tick while it works. What it earns comes out in it (Phase 6 PR 7): its kind's loot in a 9-slot output, read and moved by CC's own inventory methods on the same peripheral (`list`, `pushItems`; nothing can be put in), and its dust in a store of its own, which a Fabricator draws from as from a Dust Tank.

- `isFormed()`: whether its casing is formed
- `getEnergy()`, `getEnergyCapacity()`: Forge Energy it holds, and the most it holds (config `blackHoles.extractorEnergyBuffer`)
- `getStanding()`: where its vessel stood at the last pass (once a second): `"orbit"`, `"held"` (held still by its Station Anchor) or `"none"`; nil when it is aboard no vessel, no black hole's pull reaches it, it is not formed, or no pass has read it yet
- `getShare()`: the share of its black hole kind's full yield it earned at the last pass: its depth in the working band (nothing at its outer side, rising by a 1.5 power to all at the inner band's edge), times its standing (config `blackHoles.extractorOrbitShare` 2 in orbit, `extractorHeldShare` 1 held), times the share of the power it wants that it had, over the number working the same black hole; 0 when something stops it
- `getRate()`: the loot rolls a minute it earned at the last pass: `getShare()` times its kind's `rolls_per_minute`
- `getSharing()`: how many extractors worked the same black hole at the last pass, this one among them; 0 when something stops it
- `getWhyNot()`: what stopped it at the last pass: `"not_formed"`, `"no_vessel"`, `"no_black_hole"`, `"not_in_orbit_or_held"`, `"yields_nothing"`, `"out_of_band"`, `"full"` (items it made wait for room in its output, or its dust store holds the most of every dust its kind gives) or `"unpowered"`; nil while it works
- `getDust()`, `getDustCapacity()`: the dust in its store, dust kind id to amount (kinds it holds none of left out), and the most of each kind it holds (a Dust Tank's, config `dust.tankCapacity`)
- `getWaiting()`: how many items its last rolls made that wait for room in its output: while any wait it is full and pauses, and they go in first
