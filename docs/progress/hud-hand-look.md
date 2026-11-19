## 2026-11-19: the flight HUD over the first-person hand, looked at
The known issue "The flight HUD right of the hotbar overlaps the first-person hand area slightly" was marked "not rechecked". It is docs only; nothing in the game changes.

- **How:** `tools/client-test/quick.sh hud` in deep space, first with a full Mech holding an iron pickaxe in the busy state, then with a Drone. The sheets are `build/client-shots/hud-hand.png` and `hud-handdrone.png`.
- **What it showed:**
  - Both bodies still show vanilla's first-person hand.
  - At GUI 640x360 and larger, the tool name, speed and dampener lines right of the hotbar sit clear of the held pickaxe.
  - At 480x270, 427x240 and 320x240 they reach the end of its handle. They are drawn over it and stay readable.
  - The issue is still true, but it is small. The line in `docs/known-issues.md` now says so.
- **Seen beside it:** at the small GUIs, the mark labels at the right edge (black hole, anchors, a WRECK) sit over the pickaxe's head. HUD text is drawn over the view, and they stay readable, so this note doesn't list it as an issue.

Client look: the two sheets above. At GUI 427x240 the HUD's text overlaps the handle's lower end by a few pixels; at 320x240 the short form ("DMP ON") does too.
