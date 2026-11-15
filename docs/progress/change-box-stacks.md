## The assembly view's change box stays inside the view (2026-11-15)
- Hovering a part in the assembly view shows the stats it would change in a box at the view's bottom right (`AssemblyScreen.renderChanges`). With a long label and a long value (Core Mk II's "Sun charging" and `0.035 > 0.033 ↓`) that box was 155 px, 14 more than the view at 1280x720 and GUI 3, so it covered the tree's edge (a known issue from UI 4.3). Where a value beside its label would make the box wider than the view, each value now goes on the line under its label, indented 6 px (`client/screen/ChangeBoxLayout`). A box that fits is drawn as before. A stacked box too tall for the view (over about ten rows at that size) stays side by side.
- `AssemblyScreen.viewWidth` gives the view's width for a GUI size, and `init` sets the view's right edge from it.
- Unit test `ChangeBoxLayoutTest` (4): Core Mk II's four rows stack inside the 141 px view at 427 x 240, each value the line under its label; at 640 x 360 the box is the old one, to the pixel; a long part name sets the width; twelve rows stay side by side.
- Seen in the client (1280x720, GUI 3, a full Mech with Core Mk II, Core Mk III hovered): five rows stacked (Mass, Acceleration, Top speed, Energy, Sun charging), the box inside the view with the tree clear, worse rows dim with the arrow, better green.

## Known issues
- This replaces the known issue "The change box can run past the view's left edge".
