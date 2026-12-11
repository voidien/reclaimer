## Fix: the Control tab shows the action bar's line over its panel (2026-12-11, control-action-bar)

- Known issue `control-tab-rename-refusal-hidden` (2026-12-06): a rename the server refused from the Control tab said why on the action bar, which the tab's 320 by 236 panel covers at GUI scale 2, so the words showed only faintly through it. The Control screen now draws the action bar's line again as its last layer while it shows (`client/screen/ActionBarEcho`, reading vanilla's line through `GuiOverlayAccessor`): at vanilla's place, 68 px over the screen's foot, on a dark plate, fading as vanilla's does over its last second. The Control screen does not pause the game, so the line counts down as in play. Every action bar line shows there, not only a refusal: the newest thing the server said.
- Tests: `ActionBarEchoTest` (the fade, vanilla's place inside the panel at 640 x 360); faults 2 of 2 caught (the place 4 px low, a three-second fade).
- Client look: `/vrphoto screen control`, then `/title @s actionbar` with a red refusal line, at 1280 x 720 (GUI 3): the line reads on its dark plate over the panel's foot, above the hotbar (`cab2-foot`).
- Known issues: the known issue's file is deleted.

## Decisions pending (for the owner)
- n1211t-da-control-action-bar: over the Control tab, the action bar's line is drawn again on a dark plate at vanilla's place while it shows (any line, not only a refused rename's), rather than a line in the detail pane. (Decided alone: screen layout; a client-only fix of a known issue.)
