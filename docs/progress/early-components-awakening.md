## 2026-11-16: the Awakening tier takes components too
The owner answered the Running page's row `n1115e-reprice-early-components` ("Which recipes before Expansion get a price with components") as recommended: "Every recipe whose dust covers a component, tier by tier from Awakening". The first tier is this PR; First Dust (21 recipes), First Structure (14) and Diversified (16) are the next three, one PR each.

- **Awakening:** the Dust Sensor takes a circuit (10 / 15 / 0 / 5 becomes 6 / 7 / 0 / 5 and a circuit), the Mk I thruster 2 plates (10 / 5 becomes 6 / 5 and 2 plates) and the Rotor Arm a plate (5 / 2 becomes 3 / 2 and a plate). Each keeps its old dust as the second price (`dust_only`), so a body with no plates pays what it always paid, and the first minutes, before a Fabricator stands (it opens at First Dust), are unchanged. The Scaffold's dust (8 Silicate) covers no component, so it has one price.
- **Why these numbers:** the most a recipe's dust covers of the kind that fits its part: a circuit for the sensor (it senses), plates for the structural parts. Placeholder prices, as the rest of the reprice (`docs/design/machines-and-materials.md`, "Components").
- **Tests:** `ComponentPricesTest.theAwakeningTierTakesPlatesAndACircuitAndKeepsItsDustAlone` (the takes, the dust less the components, and the second price); the old "nothing before Expansion takes a component" test now guards the three tiers still to do. The existing queue GameTests pay the dust alone, as a body with no components does.

## Known issues
- **Repair and salvage price from the cheapest recipe** (`Wear.repairCost`, `Salvage.refundFor`), so a repriced part costs less dust to repair and refunds less than its dust-only price: the Rotor Arm's full repair falls from 0.5 to 0.3 Metallic at the default fraction. That is what keeps replicate-then-salvage from gaining dust, so it stays; `SectionCareGameTests.repairCostsDustAndRestoresCondition` now expects 0.3 (it failed verify with 0.3 against the old 0.5, as the first of its kind: the Expansion reprice had only touched parts that test did not use).
- Until First Dust, no body can hold a plate or a circuit (the Fabricator opens then), so an Awakening recipe's component price is shown as the cheaper one, a price a new body cannot pay yet. It reads "Dust alone, or less dust with these", which is true; the first-hour row has one more line to read.

## Decisions pending (for the owner)
- **Which components each of the three takes** is mine: a circuit for the sensor, plates for the thruster and the arm. Default: as built. Say another set (for example a motor for the thruster, which costs more dust than the recipe has) and it changes in `ModRecipeProvider`.

## Ideas for the owner
- None.
