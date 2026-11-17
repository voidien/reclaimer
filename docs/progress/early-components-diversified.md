## 2026-11-16: the Diversified tier takes components too, the last of the early tiers
The owner answered the Running page's row `n1115e-reprice-early-components` ("Which recipes before Expansion get a price with components") as recommended: "Every recipe whose dust covers a component, tier by tier from Awakening". Awakening (0c92856bd), First Dust (`early-components-first-dust`) and First Structure (`early-components-first-structure`) are built; this is the fourth and last tier, so every recipe before Expansion whose dust covers a component now takes one.

- **Diversified (15 of 16 recipes):** each takes plates or circuits, pays the old dust less what they stand for, and keeps the old dust as the second price (`dust_only`), so a body with no plates pays what it always paid. Dust shown as metallic / silicate / ice / carbon; the blocks that come in batches (x4, x2) take one take per batch:
  - Cloud Collector, a circuit and 2 plates: 30 / 25 / 15 / 20 becomes 22 / 17 / 15 / 20.
  - Sky Sensor, a circuit: 15 / 20 / 5 / 10 becomes 11 / 12 / 5 / 10.
  - Holo Projector, 2 circuits: 30 / 40 / 10 / 20 becomes 22 / 24 / 10 / 20.
  - Electrolyzer, a circuit and 2 plates: 30 / 20 / 10 / 10 becomes 22 / 12 / 10 / 10.
  - Cloud Siphon, a circuit and 2 plates: 35 / 25 / 20 / 25 becomes 27 / 17 / 20 / 25.
  - Spinner, 2 plates: 25 / 15 / 0 / 15 becomes 21 / 15 / 0 / 15.
  - Running Lights, a plate: 8 / 4 / 0 / 4 becomes 6 / 4 / 0 / 4.
  - Cogwheel Crown, a plate: 8 / 0 / 0 / 4 becomes 6 / 0 / 0 / 4.
  - Wreck Finder, a circuit: 20 / 20 / 10 / 20 becomes 16 / 12 / 10 / 20.
  - Hull Plating Mk I, 4 plates: 40 / 20 / 10 / 0 becomes 32 / 20 / 10 / 0.
  - Solar Core Mk I, a circuit: 25 / 15 / 5 / 10 becomes 21 / 7 / 5 / 10.
  - Sliding Hatch x2, a plate: 4 / 1 / 0 / 1 becomes 2 / 1 / 0 / 1.
  - Hull Lamp x4, a plate: 2 / 3 / 0 / 1 becomes 0 / 3 / 0 / 1.
  - Wired Hull Plate x4, a plate: 2 / 8 / 0 / 2 becomes 0 / 8 / 0 / 2.
  - Hull Battery, 2 plates: 12 / 6 / 0 / 10 becomes 8 / 6 / 0 / 10.
- **Left at one price:** the Wired Conduit x8 (1 / 4 / 0 / 1). Its dust is 1 Metallic a piece, which covers no component (a plate is 2), so it keeps the one price, as the Scaffold did at Awakening.
- **Why plates and circuits only:** a Motor needs a Create part, which a Diversified body may not have; the three tiers before did the same. A power cell does not open until Expansion (the owner's answer `n1114d-components-gates`, "Keep: Expansion and Starship"), so no body at Diversified can make one, though the Cloud Collector, Cloud Siphon, Electrolyzer, Holo Projector and Wreck Finder have the dust to cover it.
- **Tests:** `ComponentPricesTest.theDiversifiedTierTakesPlatesAndCircuitsAndKeepsItsDustAlone` (the 15: the takes, the milestone, the dust less the components, the second price; and the Wired Conduit with one price). The old guard test, which kept Diversified dust only until its turn, is now `theEarlyTiersTakeOnlyPlatesAndCircuits`: no recipe at Awakening, First Dust, First Structure or Diversified takes a motor, a power cell or a superconductor, and 45 recipes there take a component.
- **Client look:** not seen in a client. The Replicator and JEI already show two prices for any recipe that has `dust_only`, and no player text was added.

### Decisions pending (for the owner)
- `t1116a-diversified-takes`: which components each Diversified recipe takes is mine, taken alone (the table above). Default: as built. Two to look at: the Hull Lamp x4 and the Wired Hull Plate x4 each have exactly 2 Metallic, so a plate takes all of it (the Viewport did the same at First Structure), and a "wired" plate takes a plate, not a circuit, because 2 Metallic and 8 Silicate cannot cover a circuit's 4 and 8. Say a different rule (for example no plate for a batch that costs under 4 Metallic) and the Hull Lamp, Wired Hull Plate, Sliding Hatch, Hull Hatch, Hull Truss, Deck Grating and Viewport change in `ModRecipeProvider`.

## Known issues
- Repair and salvage price from the cheapest recipe (`Wear.repairCost`, `Salvage.refundFor`), as the earlier tiers' notes said: a repriced part costs less dust to repair and refunds less than its dust-only price. That keeps replicate-then-salvage from gaining dust, so it stays.
- Until a Fabricator stands, no body can hold a plate or a circuit, so these recipes' component price is shown as the cheaper one, a price a body without components cannot pay yet; the screen reads "Dust alone, or less dust with these", which is true.
- The four machine recipes (Holo Projector, Electrolyzer, Cloud Siphon, Spinner) are behind their config toggles as before; a pack that turns one off leaves its price unread.

### Ideas for the owner
- None.
