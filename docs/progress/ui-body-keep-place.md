## The Body tab keeps its chosen socket when JEI hands it back
- Fixes the known issue "Coming back from JEI, the Body tab has lost its chosen socket". A screen JEI returns to, or one whose window is resized, sets itself up again, and both hosts of the body panel (`ReplicatorScreen`, `AssemblyScreen`) made a new panel with nothing chosen. `BodyPanel.keepPlace(last)` now hands the new panel the old one's chosen socket and mount, its area filter and the tree's scroll; a screen's first set-up keeps nothing.
- Seen in the client: Body tab, Torso chosen, R over a design to queue opened JEI's RecipesGui; Esc came back to the Body tab with Torso still chosen and its details shown.
- Tests: `BodyPanelKeepPlaceTest` (2). Fault caught with `tools/fault.py`: without the socket and mount handed over, the first test fails.

## Decisions pending (for the owner)
- **The area filter and the tree's scroll come back too** (made without the owner), not only the chosen socket: coming back to the same screen should look as it was left.
