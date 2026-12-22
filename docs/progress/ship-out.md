## 2026-12-22: The Frigate leaves the game (the body called Ship; body overhaul, step 6: `ship-out`)
- **Gone:** the Frigate's 14 sections and their socket types, its Core Kit, Remote Shell, shell recipes at every price, chassis, size class (`void_reclaimer:ship`), preset, composed rig, section models and textures, first-person model, the item alias `ship_frame` and the words. Every built-in body is now the Drone, the Mech or the Colossus. A Frigate part in an old save is an item the game no longer knows; no old save is carried over (the owner, 2026-12-22).
- **Not touched, since they are other things with the same word:** ships and vessels of blocks, the milestone `starship`, the `SHIP_*` config, HeavyShips, the Iris Shutter's shapes, the Grid, the relic kind `ship`.
- **The Starship milestone** still opens the third body's pieces, which are the Colossus's: its recipes were already behind it.
- **Has no built-in user now, kept for addons and held by the test pack's stand-ins:** the first-person cockpit (`skiff`), parking aboard (`freighter`, `skiff`), hit boxes of a flying body (all three), mirrored pairs and wide trim (`freighter`), a rig composed of one model a section (`geo/body/` with `geo/section/`), casings with a paint of their own for each section, and the body areas for controls, weapons and cargo.
- **Numbers that moved by themselves:** `#void_reclaimer:artifact_bases` loses 13 more items (from 85 to 72; 99 before the three bodies went), so every other item is found that much more often in a big wreck.
- Tests moved from the Frigate to the Colossus or a stand-in: `ComponentGameTests.theColossussTorsoAndKitTakeTheirComponentsAndPayTheRestInDust` (a kit one component short is refused, and a kit costs what its sections do), `BodyPresetGameTests.colossusPiecesNeedTheirCore`, `StarshipGameTests.colossusRecipesWaitForTheStarshipMilestone`, the alias test in `SectionCareGameTests`, and the rows of `BodyRigsTest`, `BodyLookTest`, `RecipeRowsTest`, `DockingTest` and `BodyDockedTest`.
- Tests deleted, each about the Frigate itself: `shipPresetIsComplete`, `ComponentPricesTest.theShipsSectionsAndKitTakeTheirComponentsAndPayTheRest`, `ShipWordsTest.theSizeClassReadsFrigate`, `BodyBoxFitTest` (its hit boxes against its art), `BodyRigBonesTest.theComposedShipHasABoneAndACapForEverySocket`, `BodyRigNoseTest.theComposedShipFacesWhereItLooks`, and the two comparisons of the freighter with the body it was copied from (the freighter's shape is fixed by its files, `tools/stand_in_bodies.py --check`).
- `OldBodyWordsTest.nothingNamesABodyThatLeft` has no exceptions left: no text names a Frigate, a Shuttle or a Titan.
@TESTS@
- Seen to fail: @FAULTS@
- Not seen in a client: the creative tab, JEI, the Replicator and the Body tab without the Frigate's items.
- Left: the paths above with no built-in user wait for the owner's answer.
- Known issues: none closed; L73 reworded, since it named the Frigate.

## Decisions pending (for the owner)
- (n1222z-q-no-user) After the Frigate, no built-in body has a cockpit, parks aboard, wears casings or section paint, or is composed of a model a section. The code stays for addons and is tested on the test pack's bodies. The other way is to take out what the new bodies will not use.
- (n1222z-q-wreck-finds) `artifact_bases` falls from 99 items to 72 over the three bodies, so each other part is found more often in a big wreck. The other way is a rarer find in the wreck's loot.
