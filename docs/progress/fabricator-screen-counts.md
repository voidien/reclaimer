## Fabricator answers, PR 5: the screen and JEI count by the pay mode, and split the count

The owner's answers of 2026-11-14: "the screen splits the count, \"3 (+12 in storage)\"", and the toggle that uses only the storage or only the body. The screen's list (what the Fabricator can make is listed first and the rest greyed), a row's tooltip and JEI's "+" (its prediction and the red slots on a refusal) now count what the Fabricator's pay mode (`PayFrom`, read from the block as the client has it, the way the queue is) lets it pay from: the storage and then the body, the storage alone or the body alone, as the server's queue does, so a row no longer shows as makeable that the queue then refuses. A row's tooltip says what the body holds apart from what the storage does: "you have 3 (+12 in storage)", or "you have 0 (+12 in storage)", and plain "you have 3" when the storage holds none of it. `Fabricator.Need` carries it (`inStorage`, and `inBody()`; `held` is still the sum, so `missing()` and the computer's `getMissing` are as they were); `needs` and `ownNeeds` count it apart when given how many stacks at the start of the row are the storage's (`Fabricator.slots` puts the storage first).

Not in this PR: the screen's two buttons for the modes (the next client PR), and the Storage tab.

Tests: `FabricatorScreenCountsGameTests.aNeedSaysWhatTheStorageHoldsApartFromTheBody` (the row for each pay mode: held, in storage, in the body, and the older plain count). The tooltip's text and look were seen in the test client.

## Decisions pending (for the owner)
- **A recipe's tooltip names the storage's count only when the storage holds some of that ingredient.** The owner's example was "3 (+12 in storage)"; a recipe whose ingredients are all in the body reads as before. The other way: always show "(+0 in storage)" when the Fabricator pays from storage.
