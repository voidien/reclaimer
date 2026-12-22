## 2026-12-22: A Light Ion Drive for the Mech (`light-ion-drive`)
- A new thruster module for a Mech or bigger, the owner's answer on row n1222y-q-small-ion: top speed 22, which is 31 blocks a second on a Mech (a Mk I gives 14, a Mk II 22), push and brake 0.01 (half the Ion Drive's), mass 0.3. A body goes as fast as its best thruster, so one among stronger engines is enough.
- Tier 3, as the Ion Drive: a Mech wears it on a Core Mk III, which opens at Starship with it and fits any body. On the Mk II core it is refused, and its Replicator line says so. A Mech with every mount full is 1% over its mass budget with a Mk III core and reaches 30.4 until a pod or an engine comes off.
- In the Replicator at Starship, Modules, 90 s: a motor and a superconductor with 6 Metallic, 20 Ice and 5 Carbon, or 60/46/40/35 in dust alone, counted as every other recipe is. The owner's 45 Silicate is 46: the two components alone stand for 46.
- Its own small model from the model kit (`tools/art/models/specs/module/light_ion_drive.js`): one ring on the bare core where the Ion Drive has two, three rails, a 3 x 3 grid. The icon is drawn from the model.
- Tests: `UtilityModuleGameTests.aLightIonDriveTakesAMechToThirtyOne` (a Drone too small even with a Mk III core, a Mech refused on its Mk II core, then 14 to 30.8 for less push), `BodyStatsTest.aLightIonDriveTakesAMechToThirtyOne`, `ComponentPricesTest.theLightIonDriveTakesAMotorAndASuperconductorAndPaysTheRest`, `ModuleModelsListedTest`, `test_models.js`. Seen to fail: a top speed of 16, no size class and tier 2 (the GameTest); a Mech factor of 1.2, the first thruster in place of the best, 40 Ice, and a module with no model (the unit tests). Seven of seven.
- Client look: a Mech with one on its back and four on its legs, from four sides, and the icon in the hotbar beside the Ion Drive's; they sit and face right. JEI hides the recipe until Starship is reached, as it does every locked one, so its recipe page was not seen, nor the flight at 31.
- Known issues: none.

## Decisions pending (for the owner)
- (n1222y-q-light-ion-tier) The Light Ion Drive is tier 3, so a Mech needs a Core Mk III for it. Tier 2 would let it go on the Mech's own Mk II core. Recommended: keep tier 3.
- (n1222y-q-light-ion-price) 45 Silicate became 46, and the dust is what it costs with no components, as the Ion Drive's is. Recommended: keep it.
- (n1222y-q-light-ion-big) On a Frigate, Shuttle, Titan or Colossus the size's limit of 40 holds, so there this module gives the same top speed as the dearer Ion Drive for half the push. Recommended: leave it; the Ion Drive keeps twice the push.
- (n1222y-q-light-ion-art) The new model and icon went in as made. Recommended: keep them.
