## Slurry stays slurry in a hot Basin: Levitite Blend from it takes Carbon Flakes (2026-11-23, slurry-levitite)

Built from the owner's answer of 2026-11-23 on the Running row `n1123h-slurry-levitite`: "Levitite Blend from Slurry asks for a second ingredient, so it is a choice" (I had recommended a tooltip line). In the playtest the hot Basin that melts Liquid Silicon turned the first three Silicon-Carbide Slurry mixed in it into Levitite Blend within 20 seconds (`playtest-truss2`).

**What changed:**
- **The recipe** `air/levitite_blend_from_slurry` now takes Silicon-Carbide Slurry **and Carbon Flakes** in a heated Basin, for the same 250 mB of Levitite Blend. Slurry alone is left alone by the heat, so slurry for tiles can be mixed in the Basin that melts its silicon.
- **The JEI note** on Levitite Blend now reads: "Mixed in a heated Basin from Pure Silicon Dust and Fine Carbon Powder, the powder in first. Fed the dust first, the Basin melts it and makes Silicon-Carbide Slurry of the powder: Carbon Flakes added to slurry in a heated Basin make the blend of it."
- **What it costs:** a line that feeds dust and powder to a hot Basin no longer ends in the blend whatever the order (the owner's (a) of 2026-11-13 did that): fed the dust first it makes slurry, and stops there until flakes are fed too.

**The small choice, taken alone** (the row `n1123i-slurry-flakes-choices`): the second ingredient is **Carbon Flakes**. No other Basin recipe takes them, so none lie in a Basin by chance, and whoever mixes slurry has them: they are the Heater's fuel and what the powder is milled from. Fine Carbon Powder or Pure Silicon Dust would keep a dust-and-powder line ending in the blend, but a click puts a whole stack in a Basin, and what is over would eat the slurry as the heat did.

**Tests:** `BasinRigGameTests.aHeatedBasinFedTheDustFirstMakesSlurryThatStaysUntilCarbonFlakesJoinIt` (was `...StillMakesLevititeBlend`): the dust, then the powder, make slurry; 300 ticks later it is still slurry and there is no blend; Carbon Flakes put in make the blend and the slurry is gone. The powder-first test and the run of every Basin recipe on its rig pass as before.

**Fault checks** (`tools/fault.py`, two, in the generated recipe, each caught and read):
- The Carbon Flakes taken out of the recipe, as it was: "the hot Basin made the blend of the slurry by itself".
- Crushed Cryo-Ice asked for in their place: "no Levitite Blend of the slurry and the Carbon Flakes".

**Client look:** in the test client (`vrtest`, 2026-11-23), JEI's uses of Carbon Flakes show a Mixing page with Silicon-Carbide Slurry and Carbon Flakes, "Heated", making Levitite Blend. A click on the blend there opens its pages: Item Draining, Mixing and Information, and the Information page shows the new note whole in nine lines, on one page, with nothing cut off.

- Closes: n1123h-slurry-levitite
