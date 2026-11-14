## Fabricator answers, PR 6: two buttons on the screen for where it pays from and where its output goes

The owner's answers of 2026-11-14 ("the toggle that uses only the storage or only the body" and the output into the storage), as buttons on the Fabricator's screen. Under the recipe list sit two wide buttons: "Pay: both", "Pay: storage" or "Pay: body", and "Out: slots" or "Out: storage". Each says what the block is set to now, read from the block as the client has it (so a computer's change shows at once), and its tooltip says what that setting does and what a click does. A click sends the next mode (`FabricatorActionPayload.pay` / `.output`, the actions PR 3 took) and the block's update moves the words. The list shows five rows and not six, to give the buttons a band of their own under it; the search box and the Grid tab keep their places.

Not in this PR: the Storage tab (PRs 7 and 8).

Tests: `FabricatorSwitchLangTest` (every word and tooltip a button can show has a lang entry, for each mode and each button).

## Decisions pending (for the owner)
- **Five list rows, not six.** The two buttons took the sixth row's band so the panel keeps its size. The other way: a taller panel (240 px) with six rows and the buttons below them.
- **One click moves to the next mode, round and round (both, storage, body; slots, storage).** No menu and no second button. The other way: a right-click goes back a mode, or one small button for each mode.
- **The words are "Pay: both / storage / body" and "Out: slots / storage".** Short enough for the button; the tooltip says it in full.

## Ideas for the owner
- **A right-click on a switch could go back a mode.** With three pay modes a wrong click costs two more to get back. Not built without a yes.
