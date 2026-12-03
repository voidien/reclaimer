## UI: the terminal's tabs go through one routing function (2026-12-03, ai-tabs-route)
- From row(s): none; the Control Panel plan's first PR (the owner's go of 2026-12-03), a client refactor so the Control Panel's tab can be added in one place.
- **What changed:**
  - `AiTabs.route(tab)` names where each tab of the AI's screens leads (`AiTabs.Target`: Inventory, Replicator, Body, Codex), and a number that is no tab throws instead of quietly opening the recipes, as `AiTabs.start` did. `Target.start()` gives the Replicator screen's start for the three tabs it holds and throws for the Inventory. `AiTabs.start` is gone.
  - `ReplicatorScreen.openAiTab`, `BodyInventoryScreen` (its tab bar and its Body/Codex keys) and `ClientReplicatorController.openTab` all switch on the route. Each keeps its own way to open the Inventory: the Replicator's tab click still asks the server for the body inventory (which turns creative away, as before), the keys still go through `ClientInventoryController` (vanilla's inventory in creative).
  - `docs/design/extension-points.md`: `AiTabs.Target` listed under "Fixed sets" with the other client views.
- **Tests:** `AiTabsTest.eachTabRoutesToItsOwnTarget`, `aNumberThatIsNoTabThrowsInsteadOfOpeningTheReplicator`, `eachReplicatorTabStartsTheReplicatorsScreenOnItself` (replaces `eachTabStartsTheReplicatorsScreenOnItself`). No GameTest: client only.
- **Seen to fail:** 3 of 3 faults caught (the old default to the recipes put back; Body routed to the Codex; the Inventory given no throw from `start()`).
- Client look: survival at GUI scale 3: K opens the body inventory; each tab click from it (Replicator, Body, Codex) opens its tab; from the Replicator's screen Body, Codex, back to Replicator (the last recipe chip, Modules) and Inventory (the body inventory) all go where they did; K closes from the Body tab and opens it again there; R opens the recipes, also from the inventory; I opens the body inventory. Creative at GUI scale 2: R opens the recipes, the Body tab click works, I and E open vanilla's creative inventory; the Replicator's Inventory tab does nothing there, as on `main` before (the plan said creative got the body inventory from it; the server's `BodyInventoryMenu.open` turns creative away), recorded as a known issue.
- **Known issues:** `docs/known-issues/ai-tabs-creative-inventory-tab.md` (the creative Inventory tab is a dead click, older than this change).

## Decisions pending (for the owner)
- None.
