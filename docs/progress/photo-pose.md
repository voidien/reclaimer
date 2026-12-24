# photo-pose: a photo command that holds a body mid-stride

- The owner's Build it (`n1223e-idea-photo-pose`): `/vrphoto pose walk|run|swing [percent]` holds every body at one moment of that animation, a quarter of the way through unless told, and `pose off` lets them go. Every other pose of the rigs works too.
- It holds by GeckoLib's own clock (`BodyAnimatable.Controller.adjustTick`), so layers, fallbacks and the easing in are the ones play uses.
- Tests: `HeldPoseTest`.
