## HUD: the goggles readout gives way at the Helm (2026-11-10)
- **Why:** the owner's tick on "Stretch Calls 11-10". Looking at an RCS Thruster from the chair, Create's goggles panel ("Firing at 24% throttle / Energy") drew over the pilot's speed and exit rows.
- **Built:** `client/hud/HiddenLayers` cancels Create's layer `create:goggle_info` while the player sits at a Helm (`hiddenAtTheHelm`), whatever `hud.hiddenLayers` says. Hidden, not moved: the panel is Create's and sits by the crosshair. On foot nothing changes.
- **Tests:** unit, `HiddenLayersTest.theGogglesReadoutGivesWayOnlyWhileAtTheHelm`. Seen in the headless client (`build/client-shots/goggles-seated-before.png`, `-after.png`): seated at the scene ship's Helm with goggles on and an RCS Thruster under the crosshair, the panel lay over the Mechanical Drill, exit and speed rows with the rule switched off (hot-swapped) and is gone with it on; 8,673 pixels differ, all in the panel's place. Jade's panel at the top of the screen still names the block and its energy.
- **Known issues:** a pilot can no longer read a block through goggles from the chair (a thruster's throttle, a tank); the pilot HUD carries speed, fuel and power. No config switch.

## Decisions pending (for the owner)
- **Hidden or moved?** (default taken: hidden while seated, the smaller change.) The other way is to draw the goggles panel left of the pilot's stack while seated, which means a mixin into Create's renderer or our own copy of its panel. Say if you want to read blocks from the chair.
