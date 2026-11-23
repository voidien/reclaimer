## A recipe spends our own Plate before a brass sheet (2026-11-23, pay-order)

Found in the playtest's third leg (`playtest-belt-line`): the Fabricator made a Circuit and a Motor and paid their three plates with three of my four brass sheets. Brass sheets count as plates by design (the plate tag holds our Plate and Create's iron, copper, brass and gold sheets), and the row read "1 x Plate (you have 4)"; the first matching slot paid. A brass sheet is a mined copper and a mined zinc, a heated mix and a press; a Plate is two for 4 Metallic.

**Built:** an input that several items can pay spends them in the input's own order, slot order within one item (`RecipeInputs.payers`). The plate tag lists our Plate, then iron, copper, brass and gold sheets, so the cheapest goes first and gold last; the motor, circuit and power cell tags list ours first too. An input one item pays takes the first slot as before, and so does a crafting job, which has its own picking. The Replicator's item recipes and the Fabricator's own recipes both pay through this, from the body or from storage.

**A default taken alone** (Running row `n1123d-pay-order-choices`): the tag's order is the spending order. A pack that adds a stand-in adds it after ours and it is spent after ours.

**Tests:** `RecipeInputsTest.anInputSeveralItemsCanPaySpendsThemInItsOwnOrder` and `anInputOneItemPaysStillTakesTheFirstSlot`; `FabricatorGameTests.theFabricatorMakesPlatesMotorsAndCircuits` now carries a brass and a copper sheet in the first slots, and the Motor leaves both for our Plate and the iron sheet (it took the first two slots before).

Faults caught: the sort switched off: the unit test failed with "both iron first, in slot order, then one gold ==> expected: <{0=1, 3=1, 1=1}> but was: <{0=3}>", after a green baseline; the GameTest, after its own green baseline, with "the motor, from our plate, an iron sheet and an andesite alloy: QUEUED, plates left 1, iron sheets 1, copper sheets 0, brass sheets 0": the first two slots had paid. Two of two caught.

### Known issues
- The row still reads "1 x Plate (you have 4)" and does not say which item it will take (idea `n1123d-pay-says-which`, in `playtest-belt-line`).
- A crafting job in the Fabricator (a vanilla or Create crafting recipe that takes a tag) still picks by its own rule, not by tag order.
