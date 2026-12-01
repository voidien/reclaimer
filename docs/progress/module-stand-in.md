## Body: a fitted module with no model shows as a plain box (2026-12-01)
Answers n1201a-p-prices-art: the stand-in half. The other half, one balance page for all the placeholder prices after a played run, is the owner's to call when that run has been played, so nothing is built for it here.
- **Why:** only 18 of the 54 module and tool items have a model (`geo/module/`). `BodyPartsLayer.drawPart` drew nothing for the other 36, among them every compressor, plating, gyro, Core Mk III and Mk IV, and most sensors and tools. That missed the pillar "Parts render on the body". i181's count of 28 in `docs/approved-ideas.md` was out of date.
- **What changed:**
  - New `client/render/body/ModuleStandIn`. A module with no model now draws a plain box, 3 pixels wide and 3 high, standing on its mount. It is tinted with the average colour of the item's icon: the alpha-weighted mean of the icon's pixels, grey when the icon can't be read. It is drawn on vanilla's `textures/misc/white.png`.
  - The colour is read once per item and cleared on resource reload: a reload listener, registered beside `BodyTextures`.
  - A previewed (ghost) module's box is see-through, as a ghost model is. The wear view tints it. It has no accent pass, and the photo mode's accent-only paint skips it.
  - A section with no model still draws nothing.
  - A module that gets a model draws its model, with no code change.
  - `docs/design/body.md` and `docs/design/art.md` say so. In art.md the box is listed as placeholder art.
- **Tests:**
  - `ModuleStandInTest` (unit, 5 tests): only a module with no model gets the box; the icon average, channel order and alpha weighting; the grey fallback; the channel-by-channel multiply.
  - Faults: 4 of 4 caught (one `tools/fault.py` chain, unit `*ModuleStandInTest`):
    - Every module given the box: `onlyAModuleWithNoModelGetsTheStandIn` fails with "a module with a model draws its model".
    - Red read from the blue channel: `theTintIsTheAverageOfTheIconsPixels` fails.
    - Alpha ignored: `seeThroughPixelsDoNotDarkenTheTint` fails with "the transparent background of an icon adds nothing", and `anIconWithNothingToShowFallsBackToGrey` fails too.
    - Dividing by 256 in the multiply: `coloursMultiplyChannelByChannel` fails.
  - `./gradlew fastTest` passes.
- Client look: the test client, arena, preset Mech, with the Mining Laser, Storm Scanner, Afterburner and Hull Plating Mk I fitted by `body fit`. The photo shows a tan box on the head's sensor mount (Storm Scanner) and a brown box at the left hand's tool mount (Mining Laser). The torso's utility mount (Afterburner, then Hull Plating Mk I, which took its place) showed nothing clear in the four views: on this rig the mount sits inside the torso section's own model. No error in the client log from our code.
- **Left:** the real models for the 36 modules stay the art drop i181 (Later). A box inside the torso can be hidden by the section around it.

## Decisions pending (for the owner)
- The stand-in's look was chosen alone. It is a 3 x 3 pixel box in the icon's average colour, with no glow. This is screen layout and art, which the trial lets me decide alone, and it is undone by deleting `ModuleStandIn` and its call. If you'd rather have something else, there are two other choices: a generic grey "module" model, or the item icon drawn flat on the mount. Running row: n1201c-da-standin-look.
