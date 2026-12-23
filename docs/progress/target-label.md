## 2026-12-23: your own label on a target contact (`target-label`)
- With a HUD Link Mk II, press Ctrl+T while looking at the contact that is already your target: a strip opens under the crosshair to type its label in, up to 24 letters. Enter keeps it, an empty one takes it off, Esc changes nothing. The label stands in the place of "Vessel" on that contact's mark, target or not.
- Picking a target now says how to label it: "Target: Vessel 120 b. Ctrl + T again to label it".
- Client only: no saves, networking or gameplay. Labels go by the thing's id, at most 64, and are gone when you leave the world, as the target is. `client/screen/TargetLabelScreen`, `client/hud/ContactTarget`.
- Tests: `ContactTargetTest` (3 new), `TargetLabelScreenTest`. Seen to fail: 6 of 6 faults (spaces kept, a blank or changed label's order, one label too many, the label not shown, the strip cut off in a small window, the strip on the crosshair).
- Not seen in a client yet.
- Known issues: none.

## Decisions pending (for the owner)
- (n1223d-da-target-label) Decided alone: Ctrl+T on the target itself opens the label box; a label is up to 24 letters and lasts for the visit.
