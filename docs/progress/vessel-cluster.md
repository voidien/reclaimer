## UI: the vessel's cluster against the bottom right corner (2026-12-11, vessel-cluster)

- UI plan, after the look: the first of the other HUD clusters (row n1202k-ui-hud-layout: the vessel bottom-right). The stack right of the hotbar (`client/hud/RightOfHotbarLayer`, still the layer `right_of_hotbar`) is now the vessel's cluster: one dim plate as wide as its widest piece, against the screen's right edge, 2 px in (`HudSlots.vesselClusterX`), never wider than the room it had from 5 px right of the hotbar. The rows are made for that whole room as before (same short forms and wraps), so a narrow cluster only moves right. Right-aligned rows (the Helm's) stay where they were; left-aligned ones (gravity, G-force, tether, orbit) now start at the plate's left, not by the hotbar.
- The chat and the action bar go by the plate's real left edge and top (`RightOfHotbarLayer.left()`, its top now with the plate's pad), so a chat or an action bar that does not reach a narrow cluster no longer makes room for it. The marks keep off it (`HudKeepOut`, claim `right_of_hotbar`), as they keep off the body's cluster.
- Docs: `docs/design/ui.md`, the slot list, "Right of the hotbar, the vessel's cluster", and the plan's "other HUD clusters" step.
- Tests: `HudSlotsTest` places the cluster at its widest with its plate in both overlap checks (the chat and the action bar keep off its plate), and the new seeded `theVesselsClusterHugsTheRightEdge` (20,000 widths 320 to 1920 and widest pieces, some over the room): the right edge 2 px in, never left of the old place, the plate off the hotbar and on the screen.
- Seen to fail: `tools/fault.py`, 2 of 2 caught. No edge gap ran the plate off the screen (3 tests). No limit to the room let a too-wide cluster reach the hotbar (the new test).
- Client look: PENDING
- Known issues: none new. The marks keep off a bottom box by moving down past it, as at the body's cluster (`KeepOut.below`), so a mark under the cluster's plate can go below the screen's edge.
- Ref: `vessel-cluster`, after `marker-layers-look` (fcee24764).

## Decisions pending (for the owner)
- n1211h-da-vessel-right-edge: the vessel's cluster is one plate as wide as its widest piece, against the screen's right edge (SE's ship cluster), not the full width from the hotbar: a short line leaves the middle clear. Decided alone (layout).
- n1211h-da-vessel-rows-align: rows keep their own alignment inside the plate (the Helm's right-aligned, the others from the plate's left) rather than all turning right-aligned: the smallest change, the rest waits for the cluster's own look. Decided alone (layout).
- n1211h-da-vessel-keep-id: the layer keeps its id `right_of_hotbar` (config ids and the HUD screen use it); a rename to the vessel's name is left for the owner, not done.
