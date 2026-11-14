## Components: a Motor takes a Create part

The owner's answer of 2026-11-14 ("a Motor takes a Create part (a Shaft or Andesite Alloy)"). The Fabricator's Motor recipe (`void_reclaimer:fabricator/motor`) now takes one more input: a Shaft or an Andesite Alloy, one of them (`ModRecipeProvider.components`: an ingredient of two items). The dust stays as it was (6 Metallic, 2 Silicate) and so does what a motor stands for in dust (`ComponentPrices.EQUIVALENT`, 10 Metallic and 2 Silicate), since the reprice counts dust and the Create part is an item. A motor that comes out of a wreck, Create's machines or another mod is as good as before (the kind's tag is unchanged), and a recipe that takes a Motor is unchanged.

Tests: `ComponentPricesTest.aMotorTakesACreatePart` (the generated recipe's inputs: plates, copper, redstone and an ingredient of exactly the Shaft and the Andesite Alloy), `FabricatorGameTests.theFabricatorMakesPlatesMotorsAndCircuits` (the motor now takes an andesite alloy too) and `aShaftServesAsTheMotorsCreatePart` (no part: refused and nothing taken; a Shaft serves).

## Decisions pending (for the owner)
- **A Shaft or an Andesite Alloy, either one.** The owner named both; the recipe takes one of them, so a Shaft (four from one alloy) serves as well as the alloy itself. The other way: only the alloy, or one of each.
- **The dust price of a motor is left as it was.** A motor now costs an item more but the same dust, so it is a little dearer overall; the components' placeholder prices are to be set by the owner when the items waiting on prices are. The other way: lower the Metallic by what an alloy is worth.
