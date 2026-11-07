## UI 4.2f: Collect output on every Codex view (2026-11-07)
- Plan step 4.2, the owner's answer of 2026-11-07 on the decisions page ("Collect only on the Journal": "Show it on every view").
- Collect output now shows on Systems and Controls too, so finished items can be taken from any Codex view. It keeps its place at the right of the button row, where it sits on the Replicator tab and the Journal.
- On Systems it took the place of Ponder and Recipes, so those two move to the row's left, before Collect, half of that space each (`ReplicatorScreen.init`). Change Keys on Controls already sits at the left.
- No unit test: a screen's layout, checked in the client (`quick.sh gui` shows no overlaps on any of the three views).
- **In-game checklist:** queue something and let it finish, then open the Codex: Collect output shows on Systems, Journal and Controls, in the same place, and takes the items. On a Systems page with both links (Flight), Ponder and Recipes sit at the left of the row and open as before.

## Decisions pending (for the owner)
- **Collect keeps its place and the page links move left** (made without the owner), rather than Collect moving on Systems: a button that never moves is easier to find. The links no longer sit under the page's own box.
