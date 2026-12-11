## Fix: the kitted lectern's Done button in adventure (2026-12-11, lectern-adventure-done)

- Known issue `vkit-lectern-adventure-done` (2026-12-03): on a kitted lectern opened by a player who may not build (adventure), `LecternScreen.createMenuControls` calls `BookViewScreen`'s, whose one Done button `LecternScreenKitMixin` (one target) never reached, so a kit panel sat over the page with a vanilla button under it. `BookViewScreenKitMixin` now wraps that button's `build()` in `createMenuControls` (vanilla's line 102), for a lectern only and while `VanillaKit.claim` lets the kit draw it: a `KitButton` in kit 3's thin look, vanilla's place, size, label and press kept. A written book read from the hand keeps vanilla's button.
- Tests: none new (a mixin's target; `require = 1` fails the game's start if vanilla's call moves).
- Client look: see below.
- Known issues: the known issue's file is deleted.

## Decisions pending (for the owner)
- None.
