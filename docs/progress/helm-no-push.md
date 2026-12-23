## 2026-12-23: the Helm says when no thruster pushes the way asked (`helm-no-push`)
- A key at the Helm for a way the vessel has no thruster for did nothing and said nothing. The pilot now gets one line above the hotbar as the key goes down, such as "No thruster pushes this vessel back". The MOVE glyph's dim arrows showed it before, for a pilot who knew to look.
- Once per press, and not while docked or with no working thruster at all, which the HUD already says.
- Client only. Tests: `NoPushThatWayTest`.

## Decisions pending (for the owner)
- (n1223e-da-helm-no-push) The six lines read "No thruster pushes this vessel forward / back / right / left / up / down", in yellow, once as the key goes down.
- Client look: seen, 2026-12-23 (play run 4). At the scene ship's Helm, S showed "No thruster pushes this vessel back" in yellow over the hotbar.
