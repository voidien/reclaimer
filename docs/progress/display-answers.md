## Display scene API: the owner's answers written in (2026-12-15, display-answers)
All 17 rows of "Display API calls" (https://claude.ai/artifact/BHeUixwEGwLvmxtFed9DaT) were answered on 2026-12-15, as recommended but three. `docs/design/ui.md`, "Display scene API", now states the design as answered:
- `hud` is retired once `display` covers it: it works until the `"hud"` handle does all it does (`display-hud2d`), then leaves in a PR of its own (`display-hud-retire`).
- Events: `display_look`, `display_click` and the longer set, `display_scroll`, `display_drag`, `display_focus`, `display_disconnect` (CC's `monitor_touch` still sent).
- A `world`-frame layer is in the player's dimension, wherever they are.
- The rest as recommended; IDEA-001, 002, 003 and 006 are Later.
- The page now shows every row answered, with what came of it; the answered bullets of `display-review.md` leave "Decisions pending" at the fold (`--move-answered` with the page's answers).
- Not seen in a client: docs only.

## Decisions pending (for the owner)
- (n1215l-display-hud-retire) How `hud` is retired once the `"hud"` handle covers it: default, removed at once in its own PR after `display-hud2d` (with its cheat sheet lines and help page), no wrapper kept; the other choice is a deprecated wrapper over `display.get("hud")` for a while. Nothing is removed before you answer: the PR waits for this row.
