## 2026-11-16: the First Dust tier takes components too
The owner answered the Running page's row `n1115e-reprice-early-components` ("Which recipes before Expansion get a price with components") as recommended: "Every recipe whose dust covers a component, tier by tier from Awakening". Awakening is built (0c92856bd); this is the second tier. First Structure (14 recipes) and Diversified (16) are the next two, one PR each.

- **First Dust (13 of its 21 recipes):** each takes plates or a circuit, pays the old dust less what they stand for, and keeps the old dust as the second price (`dust_only`), so a body with no plates pays what it always paid. Dust shown as metallic / silicate / ice / carbon:
  - Salvage Tool, 2 plates: 15 / 5 / 0 / 0 becomes 11 / 5 / 0 / 0.
  - Nanite Swarm, a circuit: 20 / 10 / 0 / 10 becomes 16 / 2 / 0 / 10.
  - Mechanical Drill, 2 plates: 25 / 15 / 0 / 10 becomes 21 / 15 / 0 / 10.
  - Matter Harvester, a circuit and 2 plates: 40 / 25 / 10 / 20 becomes 32 / 17 / 10 / 20.
  - Backup Core, a circuit: 30 / 20 / 10 / 10 becomes 26 / 12 / 10 / 10.
  - Heater, 2 plates: 20 / 15 / 5 / 20 becomes 16 / 15 / 5 / 20.
  - Dust Tank, 4 plates: 25 / 15 / 0 / 0 becomes 17 / 15 / 0 / 0.
  - Core Mk I, a circuit: 15 / 10 / 0 / 5 becomes 11 / 2 / 0 / 5.
  - Storage Pod Mk I, 2 plates: 8 / 8 / 0 / 0 becomes 4 / 8 / 0 / 0.
  - Drone Hull, 4 plates: 20 / 10 / 0 / 0 becomes 12 / 10 / 0 / 0.
  - Sensor Dome, a plate: 4 / 4 / 0 / 0 becomes 2 / 4 / 0 / 0.
  - Tool Claw, a plate: 5 / 3 / 0 / 0 becomes 3 / 3 / 0 / 0.
  - Drone Kit (hull, dome, claw and 4 arms), 8 plates: 40 / 20 / 0 / 0 becomes 24 / 20 / 0 / 0. Its parts take 10 plates singly (4, 1, 1 and 4 for the arms), so the kit stays a little cheaper than the sum.
- **Left as they were (one price):** the Fabricator (it makes the components, so a first one has to be paid in dust), the Body Blueprint (a document, though its 2 Metallic would cover a plate), and the six raw items and the Oak Log and Planks (carbon, or one dust kind in another shape: a plate for Metallic Grains would loop).
- **Why plates and circuits only:** a Motor needs a Create part (a Shaft or an Andesite Alloy), a thing a First Dust body may not have; Awakening did the same. A Mechanical Drill and a Matter Harvester are the two recipes a motor would suit best.
- **Tests:** `ComponentPricesTest.theFirstDustTierTakesPlatesAndCircuitsAndKeepsItsDustAlone` (all 13: the takes, the milestone, the dust less the components, the second price; and the eight left alone have no inputs and one price). The guard test, `noRecipeBeforeExpansionTakesAComponentBeforeItsTierIsRepriced`, now covers First Structure and Diversified only.
- **Client look:** not seen in a client. The Replicator and JEI already show two prices for any recipe that has `dust_only` (the Awakening PR's note), and no player text was added.

### Decisions pending (for the owner)
- `t1116a-first-dust-takes`: which components each First Dust recipe takes is mine, taken alone (the table above). Default: as built. Say another set (for example a motor for the Mechanical Drill and the Matter Harvester, once a motor is a thing a First Dust body can have) and it changes in `ModRecipeProvider`. Also: the Fabricator and the Body Blueprint stay at one price.

## Known issues
- Repair and salvage price from the cheapest recipe (`Wear.repairCost`, `Salvage.refundFor`), as the Awakening note said: a repriced First Dust part costs less dust to repair and refunds less than its dust-only price (the Drone Hull's refund falls with its Metallic from 20 to 12). That keeps replicate-then-salvage from gaining dust, so it stays.
- Until a Fabricator stands, no body can hold a plate or a circuit, so a First Dust recipe's component price is shown as the cheaper one, a price a body without components cannot pay yet; the screen reads "Dust alone, or less dust with these", which is true.

### Ideas for the owner
- None.
