## UI 2.2d: camera comfort: the ship's roll, the orbit camera's mouse (2026-11-06)
The fourth part of step 2.2 of the UI plan, HUD and Comfort options (`docs/design/ui.md`, "Config").
- **A new `camera` section** in the client config.
- **`shipViewRoll`, on by default:** at a Helm the view rolls with the ship, as before. Off, the view stays upright and the ship banks around it, for players a rolling view makes uneasy. The view still follows the nose when the mouse steers.
- **`orbitSensitivity` (0.1 to 3, 1 by default) and `orbitInvertY` (off):** how fast the mouse swings the third-person orbit camera, and whether its up and down swap. The assembly view's drag keeps its own speed.
- **Test:** `OrbitStateTest.thePlayersSensitivityScalesTheTurnAndInvertSwapsUpAndDown`. With the invert dropped it fails ("up and down swap"). The roll's switch is one check in `ShipCamera`, an event handler no unit test reaches. Not seen in the client: the test scene's ship sits level, so the roll needs a banked ship.

## Decisions pending (for the owner)
- **The orbit camera has its own invert, not vanilla's "Invert Mouse".** Default taken: a separate option, off, so turning one doesn't flip the other. The other way: follow vanilla's. Reversible: `OrbitCamera.onClientTick`.

## Known issues
- **Step 2.2 is not finished: HUD scale and opacity are left.** Neither is a small change, so neither was started unattended:
  - *Scale:* every layer lays itself out from the GUI's width and height (`HudSlots`, vanilla's `leftHeight` and `rightHeight`, the chat), so a scaled layer needs those sizes divided by its scale. The likely way: scale only the free-standing corner pieces (the dust meter, the pinned objective, the markers' labels) and leave the slots by the hotbar at the GUI scale, which vanilla's own pieces there share.
  - *Opacity:* ImmediatelyFast batches the HUD's draws (`docs/toolchain.md`), so a tint set around a layer may not reach what it drew. Each draw would take its colour through one helper that scales the alpha (vanilla's font keeps an alpha of 4 and up; sprites take a colour through `blitSprite`'s tinted form or the shader colour, to be checked with ImmediatelyFast on). About 19 layers to touch; one PR per few layers.
