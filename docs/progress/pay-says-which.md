## The Fabricator names what a tagged input will take (2026-11-23, pay-says-which)

The owner's answer on the Running page (row `n1123d-pay-says-which`, "Build it"). A row's tooltip read "1 x Plate (you have 4)" whatever the four were, so a brass sheet could be spent as a plate unseen (`pay-order` and `pay-order-storage` fixed the order; this says it).

**Built:** `RecipeInputs.shares(inventory, inputs, first)` is what each input would take, paid as `plan` pays them (`plan` now shares its inner loop with it). `Fabricator.ownTakes` gives that for one of our recipes in the recipe's own input order, the stacks of one item joined, and `Fabricator.standIns` says when a line should name them: when any item taken is not the tag's first. The row's tooltip (`FabricatorScreen.tooltip`) then reads "1 x Plate (takes Brass Sheet; you have 4)", or with counts for an input of several, "2 x Plate (takes 1 Plate, 1 Brass Sheet; you have 5)". An input our own item pays reads as before. Two lang lines; `docs/design/machines-and-materials.md`, "Which one is spent".

**Tests:** `RecipeInputsTest.sharesAreWhatAPlanSpendsInputByInputAndWhatThereIsForAShortOne` and the GameTest `FabricatorGameTests.aTaggedInputNamesTheStandInItWillTake` (a Circuit with a brass sheet in the chest and a Plate carried names the brass sheet, the job then takes that sheet, and with the Plate alone nothing is named).

Faults caught, three of three after green baselines: the shares paid with no storage count ("the plate input takes the storage's last gold before the pockets' iron ==> expected: <[1 gold_ingot, 1 iron_ingot]> ..."), `standIns` turned round, and `ownTakes` passing no storage count (the GameTest, both: "with a brass sheet in the chest and a Plate in the pockets the plate input names [] (want 1 brass sheet)").

Client look: in the playtest world, with a brass sheet in the chest touching the Fabricator and one carried, the Circuit row's tooltip read "1 x Plate (takes Brass Sheet; you have 1 (+1 in storage))", then "2 x Redstone Dust (you have 0 (+26 in storage))" as before.

**Defaults taken alone:** the line is in the row's tooltip, where the inputs are listed (the row itself shows no inputs); only the Fabricator's own recipes say it (a vanilla crafting recipe's inputs are matched by vanilla's own code); a mixed payment lists our own item too, with counts.

The known-issues line "The Fabricator's row for a recipe that takes a tag ... does not say which item it will take" (pay-order) is deleted.

- Closes: n1123d-pay-says-which
