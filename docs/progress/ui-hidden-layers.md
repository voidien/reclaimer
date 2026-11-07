## UI 2.2b: hide any HUD layer by id (2026-11-06)
The second part of step 2.2 of the UI plan, HUD and Comfort options (`docs/design/ui.md`, "Hiding a layer").
- **The option:** `hud.hiddenLayers` in the client config, a list of GUI layer ids, empty by default. A bare name is ours (`dust_meter`), any other mod's or vanilla's is written in full (`minecraft:experience_bar`); a name that is no id is left out. Its comment lists our layers and what each draws.
- **How:** `client/hud/HiddenLayers` cancels NeoForge's `RenderGuiLayerEvent.Pre` for a listed layer, and reads the list again only when the config hands it a new one.
- **The slots stay right:** a hidden `right_of_hotbar` notes that it showed nothing, so the chat doesn't keep rising over it, and a hidden `top_centre` still notes the boss bars, so the pinned objective goes under those and not under the hidden stack.
- **Test:** `HiddenLayersTest` checks how the names read as ids, with a bare name ours and a bad one left out, and that a hidden stack takes no room.
- **Seen in the client:** with `hiddenLayers = ["dust_meter", "right_of_hotbar"]`, seated at a Helm, the dust meter and the whole stack right of the hotbar (the pilot's rows, the tool module) were gone and the rest drew as before.

## Known issues
- **A hidden dust meter leaves its room:** the pinned objective keeps its place under where the dust meter would be, so a gap shows over it. It could move up when `dust_meter` is hidden; left for step 2.5 (HUD work done once a tick), which touches how the top left is laid out.

## Ideas for the owner
- **A `debug layers` command** that lists every GUI layer registered this session, ours, vanilla's and other mods', with whether each is hidden: the ids for `hiddenLayers` without reading code, and a quick way to find which layer draws something odd.
