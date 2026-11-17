## 2026-11-16: the First Structure tier takes components too
The owner answered the Running page's row `n1115e-reprice-early-components` ("Which recipes before Expansion get a price with components") as recommended: "Every recipe whose dust covers a component, tier by tier from Awakening". Awakening (0c92856bd) and First Dust (`early-components-first-dust`) are built; this is the third tier. Diversified (16 recipes) is the last, its own PR.

- **First Structure (all 14 recipes):** each takes plates or a circuit, pays the old dust less what they stand for, and keeps the old dust as the second price (`dust_only`), so a body with no plates pays what it always paid. Dust shown as metallic / silicate / ice / carbon; the blocks that come in batches (x8, x4, x2) take one take per batch:
  - Hull Plate x8, 2 plates: 6 / 2 / 0 / 0 becomes 2 / 2 / 0 / 0.
  - Hazard Plate x8, 2 plates: 6 / 2 / 0 / 1 becomes 2 / 2 / 0 / 1.
  - Hull Frame x4, a plate: 4 / 1 / 0 / 0 becomes 2 / 1 / 0 / 0.
  - Hull Truss x8, a plate: 3 / 0 / 0 / 0 becomes 1 / 0 / 0 / 0.
  - Deck Grating x8, a plate: 4 / 0 / 0 / 0 becomes 2 / 0 / 0 / 0.
  - Viewport x4, a plate: 2 / 4 / 0 / 0 becomes 0 / 4 / 0 / 0.
  - Hull Door, a plate: 4 / 1 / 0 / 0 becomes 2 / 1 / 0 / 0.
  - Hull Hatch x2, a plate: 3 / 0 / 0 / 0 becomes 1 / 0 / 0 / 0.
  - Brass Trim, a plate (a brass plate is one of the stand-ins): 5 / 0 / 0 / 0 becomes 3 / 0 / 0 / 0.
  - Tether Anchor, 2 plates: 15 / 5 / 0 / 0 becomes 11 / 5 / 0 / 0.
  - Station Anchor, a circuit and 2 plates: 30 / 20 / 10 / 20 becomes 22 / 12 / 10 / 20.
  - Vessel Sensor, 2 circuits: 30 / 20 / 10 / 20 becomes 22 / 4 / 10 / 20.
  - Compact Gyro, a circuit and 2 plates: 30 / 25 / 0 / 10 becomes 22 / 17 / 0 / 10.
  - Mag Boots, a circuit and 2 plates: 40 / 30 / 0 / 0 becomes 32 / 22 / 0 / 0.
- **Why plates and circuits only:** a Motor needs a Create part, which a First Structure body may not have; Awakening and First Dust did the same.
- **Tests:** `ComponentPricesTest.theFirstStructureTierTakesPlatesAndCircuitsAndKeepsItsDustAlone` (all 14: the takes, the milestone, the dust less the components, the second price). The guard test, `noRecipeBeforeExpansionTakesAComponentBeforeItsTierIsRepriced`, now covers Diversified only.
- **Client look:** not seen in a client. The Replicator and JEI already show two prices for any recipe that has `dust_only`, and no player text was added.

### Decisions pending (for the owner)
- `t1116a-first-structure-takes`: which components each First Structure recipe takes is mine, taken alone (the table above). Default: as built. Two to look at: the Viewport's Metallic falls to 0 with its plate (its 2 Metallic is exactly a plate), and a plate for every batch of eight trusses or gratings is a plate for 3 or 4 Metallic of dust; say a different rule (for example no plate for a batch that costs under 4 Metallic) and it changes in `ModRecipeProvider`.

## Known issues
- Repair and salvage price from the cheapest recipe (`Wear.repairCost`, `Salvage.refundFor`), as the Awakening note said: a repriced part costs less dust to repair and refunds less than its dust-only price. That keeps replicate-then-salvage from gaining dust, so it stays.
- Until a Fabricator stands, no body can hold a plate or a circuit, so these recipes' component price is shown as the cheaper one, a price a body without components cannot pay yet; the screen reads "Dust alone, or less dust with these", which is true.

### Ideas for the owner
- None.
