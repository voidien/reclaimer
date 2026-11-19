## 2026-11-18: the HUD's marks follow the view
A known issue from the Phases list (`docs/known-issues.md`): the Dust Sensor's markers, and every other mark the HUD places over the world, projected with the FOV setting (`mc.options.fov()`), so while sprinting, a speed effect, creative flight or a spyglass widened or narrowed the view a mark at the side of the screen sat off its target.

- `client/hud/HudFov` (new): the field of view the world was last drawn with, read from `ViewportEvent.ComputeFov` at `EventPriority.LOWEST` (after every other mod's change, photo mode's too) and only for the world's view (`usedConfiguredFov`), not the hand's. Before the first frame it gives the setting.
- The 14 layers that project marks (`ScreenProjection.project`) read `HudFov.current()` instead of the setting: the Dust Sensor, way home, stations, death, wrecks, relics, black holes, ore, the gravimeter, docking, prograde, rocks, the flight HUD's nose and the debug marks. Photo mode's own start still takes the setting.
- Unit test `HudFovTest` (the pure `HudFov.chosen`), seen to fail.
- `docs/design/ui.md`: a "Marks follow the view" line; the known-issues line is gone.

Client look: 2026-11-18 in the test client, `scene station` from 43 blocks off with the station right of the crosshair: the "Test Station 43 b" mark sat on the station's core, and under `/effect give @s minecraft:speed 60 9` the view widened, the station shrank toward the middle of the screen, and the mark moved with it and stayed on the core.
