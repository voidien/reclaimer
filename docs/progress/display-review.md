## Display scene API: the architect review (2026-12-15, display-review)
The owner's ideas file of 2026-12-15 (IDEA-001 to 007, now in `docs/history/owner-ideas-2026-12-15.md`, the owner's name written as "the owner") and three answers the same day: the Mk II's `ar` global is not built, a `display` API shared by monitors, Holo Projectors, the 2D HUD and the Mk II's 3D AR replaces it, each with its own renderer; the review is written today; a layer can change frame without a jump.
- `docs/design/ui.md`, "Display scene API (architect review, 2026-12-15)": the inventory of what each display has today, the principle, the proposal (targets and handles, kept layers with stable ids, one vocabulary of objects, frames and units, keep-place and keep-turn, one set of events, mirroring with private layers, what stays, an addon registry, assist) and a PR plan. The AR section's `ar` global is marked superseded.
- The `ar-api` branch (worktree w337, head `b8d33fd23`) is parked, never merged: its server state, lifetime, `ArChange` payload, `ArMirror` client copy and the 4,000-edit mirror test carry over to `display-core`; its Lua tables and the `ar` global do not.
- The open API calls are a page of their own, "Display API calls" (https://claude.ai/artifact/BHeUixwEGwLvmxtFed9DaT), rows `n1215k-display-*` (13) and the file's other ideas `n1215k-idea-*` (4: black-hole depth and glow, wormholes, ship cameras; Later recommended). Nothing is built until it is answered.
- Not seen in a client: docs only.

## Decisions pending (for the owner)
- (n1215k-display-surface) 1. How a program reaches a display: open on "Display API calls"; recommended: A display global: display.list(), display.get(name) gives a handle with the same calls on every display.
- (n1215k-display-names) 2. The names of your own two displays: open on "Display API calls"; recommended: "hud" for the 2D HUD, "world" for the Mk II's AR.
- (n1215k-display-hud-api) 3. The hud API you already have: open on "Display API calls"; recommended: Keep hud as it is; display.get("hud") draws into the same panel.
- (n1215k-display-events) 4. Look and click events: open on "Display API calls"; recommended: display_look and display_click for every display that has them; CC's monitor_touch still sent.
- (n1215k-display-units) 5. Where 2D things go: open on "Display API calls"; recommended: Each display says its unit (cells, pixels); 0..1 across the display works on all.
- (n1215k-display-monitor) 6. Scenes on a monitor: open on "Display API calls"; recommended: A ROM adapter draws the scene with term calls.
- (n1215k-display-holo) 7. Scenes on a Holo Projector: open on "Display API calls"; recommended: A scene mode on the existing projector.
- (n1215k-display-mirror) 8. Mirroring and privacy: open on "Display API calls"; recommended: Private unless public = true; a private layer never reaches a public display.
- (n1215k-display-rebind) 9. Moving a layer to another frame (IDEA-005): open on "Display API calls"; recommended: keepPlace and keepTurn on their own, keepWorld for both.
- (n1215k-display-dimension) 10. Which world a world-frame layer is in: open on "Display API calls"; recommended: The computer's own dimension.
- (n1215k-display-addons) 11. Addons' displays: open on "Display API calls"; recommended: A registry: addons add kinds of display.
- (n1215k-display-entities) 12. Semantic things: waypoint, docking port, alert: open on "Display API calls"; recommended: Later, after the scene works.
- (n1215k-display-order) 13. The order of the PRs: open on "Display API calls"; recommended: Core + 3D world display, its renderer, then the HUD, monitor, projector, events, mirroring.
- (n1215k-idea-bh-depth) IDEA-001: Black-hole depth and lensing: open on "Display API calls"; recommended: Later.
- (n1215k-idea-bh-glow) IDEA-002: Black-hole glow and contrast: open on "Display API calls"; recommended: Later.
- (n1215k-idea-wormholes) IDEA-003: Natural and abandoned synthetic wormholes: open on "Display API calls"; recommended: Later.
- (n1215k-idea-cameras) IDEA-006: Ship cameras and video screens: open on "Display API calls"; recommended: Later, after the display API.
