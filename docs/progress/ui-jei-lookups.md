## UI 4.6c: JEI's lookups work on the Fabricator and the Body tab (2026-11-07)
- Plan step 4.6, JEI follows the Replicator, part c of four. Audit finding A5: R and U worked over the Replicator's items but not over Fabricator rows or Body-tab parts.
- **Fabricator:** `FabricatorScreen.itemAt` gives JEI the item under the mouse: a list row's result (anywhere on the row), a ghost cell or the Grid's result, or a queued job. `VoidReclaimerJeiPlugin` registers a container handler for the screen that hands it to JEI, so R shows how it is made and U what it is used in.
- **Body tab:** `BodyPanel` remembers which item the mouse was on when it last drew (an installed section or module, a part that fits, or a design to queue) and where, and `ReplicatorScreen.itemAt` asks it on the Body tab. Over anything else it gives nothing.
- JEI's "+" (recipe transfer) to queue a recipe in the Fabricator comes in its own PR next (the owner's answer of 2026-11-07).
- No unit test: these are hit tests on drawn screens, checked in the client.
- **In-game checklist:** at a Fabricator, hover a list row and press R, then U; switch to the Grid, lay out a recipe, hover a ghost cell and the result and press R; queue a job and press R over it. On the Body tab, choose a socket, hover the installed part and a fitting part in the list, and press R.
- Seen in the client: R over a Fabricator row (Acacia Fence) and over a queued job (Acacia Boat) opens its crafting recipe, with the Fabricator among the catalysts; R over the Body tab's installed Drone Hull opens its Replicator recipe.

## Known issues
- **Coming back from JEI, the Body tab has lost its chosen socket:** the screen is set up again on return and the panel starts with nothing chosen. It's older than this PR, but the lookups make it show. Not checked: the Grid's ghost cells, which go through the same hit test as the rows.

## Decisions pending (for the owner)
- **A whole Fabricator row answers R and U, not only its icon** (made without the owner), as a click anywhere on the row queues it.
