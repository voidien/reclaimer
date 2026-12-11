## Fix: the kitted lectern's buttons follow the kit switch at once (2026-12-11, lectern-buttons-switch)

- Known issue `vkit-lectern-buttons-switch` (2026-12-03): the lectern's Done and Take Book buttons (and, since `lectern-adventure-done`, the one Done button in adventure) were chosen kit or vanilla as the screen was built, so turning `hud.kitVanillaScreens` off or on while a lectern was open changed the page at once but the buttons only at the next resize or opening. Both lectern mixins now always build a `KitButton` from vanilla's builder, and `KitButton.kitWhen(...)` asks `VanillaKit.claim` every frame: no draws vanilla's own button in its place. Other `KitButton`s are unchanged (always the kit).
- Tests: `KitButtonTest` (a button draws the kit unless told otherwise; a lectern's follows the switch each frame); faults 2 of 2 caught.
- Client look: with `vanilla_lectern` open, `hud.kitVanillaScreens` turned off in `run/config/void_reclaimer-client.toml` (NeoForge reloads it): the book and both buttons went vanilla in the same frame; turned on again, all three came back in the kit look (`sw2-book`, `sw3-book`).
- Known issues: the known issue's file is deleted.

## Decisions pending (for the owner)
- None.
