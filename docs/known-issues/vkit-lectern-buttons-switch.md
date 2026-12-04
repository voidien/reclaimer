area: UI and HUD

The lectern's Done and Take Book buttons are chosen kit or vanilla as the screen is built (`LecternScreenKitMixin`, asking `VanillaKit.claim` in `createMenuControls`), so turning `hud.kitVanillaScreens` off or on while a lectern is open changes the book's panel, text and arrows at once but the two buttons only at the next resize or opening. Every other kitted button is drawn each frame by a widget mixin; these are `KitButton`s built in vanilla's place. (vkit-lectern, 2026-12-03)
