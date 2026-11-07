## UI 4.3b: kit panels for the assembly view, module wheel and side preview; the inventory's band closed (2026-11-07)
- The second half of plan step 4.3 (one style).
- **Inventory:** the slots start just under the tab bar (`BodyInventoryMenu.GRID_Y` 44 → 24), closing the empty band where its own tabs were. The dust reserves move under the hotbar, in the slots' panel, and the body preview takes the whole height on the right (132 → 210 px tall).
- **Assembly view:** the kit's frame round the whole screen, reaching in up to 18 px where the screen has room (none at 1280x720 and GUI 3, where its band shows in the gutters only); the tree and the details on kit insets; the title on a plate; the blueprint grid in the AI cyan's mid tone; the grid label dim; socket markers the kit's cyan; the stat-change box a kit inset.
- **Side preview** (the body beside the Replicator's Body tab on roomy screens): a small kit panel of its own, which now stops before the Replicator's frame (it covered the frame's left edge, as its position was worked out from the content's edge).
- **Module wheel:** kit cells (dark outline, steel rim, cyan on the active tool, plum inside, the selected blue under the mouse); its title and the hovered tool's name on plates, so they read over the world.
- Tests: `SidePreviewTest` gains `theBoxStopsShortOfTheFrame`. Fault caught: a box reaching into the frame.
- Seen in a client: the inventory (GUI 3), the assembly view (GUI 3 and 2), the Body tab's side preview (GUI 2), the module wheel (GUI 3); `quick.sh gui` reports no overlaps on the inventory and the assembly view.
- **In-game checklist:** press E: slots just under the bar, dust reserves under the hotbar, the body tall on the right. Press R, Body, 3D view: the kit frame round the screen. At GUI scale 2, the Body tab's body preview sits left of the panel in its own frame, not over it. Hold Left Alt with two tool modules: kit cells.

## Decisions pending (for the owner)
- **The inventory's dust reserves under the hotbar, the body full height** (made without the owner): closing the band left 100 px empty under the hotbar; this fills it and gives the body room.
- **The assembly view's blueprint grid in the AI cyan's mid tone `#1A86A6`** (made without the owner), was a steel blue; the view's dark navy stays.
