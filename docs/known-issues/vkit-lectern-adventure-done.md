area: UI and HUD

On a kitted lectern opened in adventure mode (a player who may not build), the one Done button stays vanilla's: `LecternScreen.createMenuControls` then calls `BookViewScreen`'s, which `LecternScreenKitMixin` (one target, `LecternScreen`) does not reach, so a kit panel sits over the page with a vanilla button under it. A fix is a wrap of `BookViewScreen.createMenuControls`' `build()` in `BookViewScreenKitMixin`, gated on the lectern as its other hooks are. (vkit-lectern, 2026-12-03)
