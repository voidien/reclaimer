## Holograms: the model texture lookup and the map dots no longer run every frame (2026-12-01)
- **Why:** answers n1201a-g-holo-frame-cost ("Fix both next"). A model hologram asked every resource pack for its texture each frame, and a map hologram searched entities up to 256 blocks round and every ship each frame. Neither answer changes that often. Client only; nothing a player sees changes.
- **What changed:**
  - `client/render/holo/HoloModelTextures` (new): whether a model id has its own texture is looked up once and kept until a resource reload, the way `BodyTextures` keeps its painted textures. It is a client reload listener, registered on the mod bus as `BodyRenderEvents` registers `BodyTextures`. `HoloModels.draw` asks it instead of the resource manager; the texture path rule (`textures/PATH.png`) moved there with it.
  - `HoloCaches.dots`: a map's dots (an offset from the projector and a colour) are gathered once a client tick for each projector, through `client/hud/PerTick` as the rock markers do, and again at once when the map's radius changes. `HoloProjectorRenderer.drawMap` draws from that list each frame, adding the flicker. A ship's own map still gets no dots, and a contact map still gets none from the client.
  - `docs/design/plans.md`, "Models" and "Map": say both.
- **Tests:**
  - Unit test `HoloModelTexturesTest` (3): a model with its own texture is drawn with it, else the glow; twenty frames ask the packs once for each model; a reload asks again, so a pack added or taken away is seen.
  - `tools/fault.py`: 3 of 3 caught, each failure read:
    - the cache bypassed (the packs asked every frame): `theFramesBetweenReloadsAskThePacksOnce`, "each model's file asked about once";
    - a reload that forgets nothing: `aReloadAsksAgainAndSeesANewPack`, "a pack with the texture was added" (the glow was kept);
    - the answer turned around: all three tests (the glow where the model's own texture belongs, and the other way round).
  - The once-a-tick rule for the dots is `PerTick`'s, which `PerTickTest` already covers; the per-projector map round it is not tested (it needs a projector block entity).
  - `./gradlew fastTest` passes.
- Not seen in a client: no visible change; the textures, dots and colours are the same, only worked out less often.

## Decisions pending (for the owner)
- None.
