## Debug: `/vrphoto layers` lists every HUD layer (i156)

- **The command.** `/vrphoto layers` prints every HUD layer of the next frame, ours, vanilla's and other mods', numbered in
  the order drawn, in chat and the log (`[layers]`), with "(hidden)" after one whose drawing was cancelled: by the client
  config's `hud.hiddenLayers`, by the goggles rule at a Helm, or by another mod. The ids are the ones `hiddenLayers` takes.
- **How.** `client/debug/LayerCensus` listens to NeoForge's layer event last of all, cancelled ones included, for one frame
  when asked, and prints at the frame's end. It reads no private field of the game. `lines` is pure (`LayerCensusTest`).
- `docs/debug-commands.md` lists it; `docs/design/ui.md` ("Hiding a layer") points to it.

## Decisions pending (for the owner)

- **Where `debug layers` lives (i156):** the idea called it `debug layers`; layers exist only on the client, so it is
  `/vrphoto layers`, with the other client debug commands. Default taken: as built.
- **Seen in the headless client (2026-11-12):** `/vrphoto layers` listed 60 layers in the log, ours, vanilla's, Create's and its addons', none hidden. A hidden layer's "(hidden)" is held by `LayerCensusTest` only.
