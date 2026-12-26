# Art asset list

Everything the mod draws, as of `main` on 2026-11-07, plus what the plan still needs. The list is for generating art with Retro Diffusion (RD); `assets.csv` next to this file has every row with its full prompt, ready for batch work. `python3 tools/art/asset_list.py` writes both from the game's own files (items, blocks, modules, models and animations), so rerun it whenever art or content changes.

## At a glance
The counts by group and status are generated: see "Counts (generated)" below the workflow notes. **made in code** is drawn by a script (`tools/art/faces`, `tools/art/plates`, `tools/art/models`): change the script, never the picture. **Placeholder** is programmer art made by us, **art drop 1** is the first RD batch (redo optional), **RD art** was promoted with `--promote`, **owner art** was handed over directly, and **missing** has no file yet.

## Retro Diffusion's modes used here
- **RD image:** pixel images. Item icons, tileable block textures (its tiling option is best at 16x16 or 32x32), block faces, HUD/GUI and sky sprites.
- **RD image, VFX/animation:** sprite-sheet animations. Used for the Nanite Swarm icon, the portal surface and the power beam. Minecraft wants the frames stacked in one vertical strip.
- **RD 3D, Blocky or Blocky Lite** (`rd_lowpoly__blocky`, `rd_lowpoly__blocky_lite`): boxes only, with pixel-art textures. Lite is $0.10 a model with simpler builds, good for drafts; Blocky costs $0.25–3.00 by size. The Detailed styles add cylinders and spheres, which GeckoLib and Minecraft can't use. It exports to Blockbench (`.bbmodel`, with animations) and as a Minecraft Java resource pack.
  - Static blocks (Space Thruster, Helm, Electrolyzer, Spinner, Monolith): use the **Java** export.
  - Anything rigged or animated (body parts, Mass Driver, Spire, drop pod, helper drone): use **`.bbmodel`**, then convert to GeckoLib.
- **RD 3D animate:** animations from a prompt. The first one rigs the model automatically. They come along in the `.bbmodel` export.

Costs from RD's API page: about $0.25–3.00 per model, $0.20–1.50 per revision and $0.15–1.00 per animation. Its estimate endpoint is free.

## 3D workflow (GeckoLib parts and rigs)
The body is built in code from separate part models. Each part attaches to its parent by bone name, so a model only works if it keeps the **socket contract**. The art drop already meets it; a regenerated part must too.

**Automatic:** `python3 tools/art/rd_generate.py --promote <asset>` does steps 2–4 and 6 for a part. It keeps our bones and positions, puts RD's boxes into the part's frame, scales the model to the old one's size, bakes rotated face UVs, and writes the model and texture with an empty accent mask. Details are in `tools/art/README.md`. It can also cut sections out of one whole model (`--from-group`, `--scale-like body/ship`), and `--promote-as entity/NAME` turns a whole model and its animations into a standalone GeckoLib model. The manual steps below are for body animations, body rigs and anything the tool can't map.

**By hand in Blockbench:**
1. **Generate** in RD 3D, blocky style, with the row's prompt. Up to 4 reference images help: the current item icon, or the old model's turntable.
2. **Export `.bbmodel`** and open it in Blockbench. Convert it to a GeckoLib model with the GeckoLib plugin.
3. **Rename bones** to the row's "Bones to keep" list. Line up their pivots with the old model's. Easiest: open the old `.geo.json` beside the new one and copy the pivots.
   - The pattern is `<part>` (root), `<part>_casing`, `<part>_frame`, `cog_internal`, `cap_<socket>` and `mount_<kind>_<n>`.
   - Whole rigs name their sockets after the chassis JSON (`hull`, `rotor_front_left`, ...).
4. **Texture size:** keep 64x64 (128x128 for the Ship and ship parts), or tell me the new size.
   - RD's `size` setting (16–256 texels) controls how fine the texture is. Aim for Minecraft's density of 16 texels per block.
   - Then paint the `_accent` mask on top (white = tinted with the player's accent color).
5. **Animations** keep their exact names: `animation.void_reclaimer.<chassis>.<idle|thrust|brake|low_power|module_work|rotor_spin>`.
   - RD rigs its own bones, so an RD animation has to be retargeted to our bones in Blockbench.
   - For the existing rigs it is often quicker to keyframe there directly. For new models (Mass Driver, drop pod, helper drone) RD's rig can simply become the rig.
6. **Export** `.geo.json` and `.animation.json` to the paths in the row. Same names = no code change.

**Java block models** (the RD Java export) have Minecraft's limits:
- each box rotates on only one axis, in 22.5° steps;
- the model must fit within -16 to 32 pixels (3 blocks).

RD's blocky style "tilts where needed", so check tilted boxes in Blockbench; a block that needs free angles should be a GeckoLib block entity instead. Kinetic blocks (Space Thruster, Electrolyzer, Spinner) leave a hole for the shaft, because Create draws the turning shaft itself.

## How to use it
**Automatically (recommended):** `tools/art/rd_generate.py` sends the rows to Retro Diffusion's API, so no prompt is typed by hand. Setup and options are in `tools/art/README.md`. In short:
1. `export RD_API_KEY=rdpk-...` (your key; it is never written to a file).
2. `python3 tools/art/rd_generate.py --status placeholder --dry-run` shows the jobs and an offline price. Without `--dry-run` it prices them with RD's free estimates, checks your balance and asks before spending.
3. Results land in `art/rd/` (not committed): 4 variants per image, 1 model per 3D asset, and a contact sheet `art/rd/index.html`.
4. `python3 tools/art/rd_generate.py --promote quartz_wafer=2` copies a picked image into the mod (size-checked). `--promote core_mk1_model` converts a 3D model into the part's GeckoLib model (see the 3D workflow).
5. Tell me when a batch is promoted. I'll check it in game and update `PROGRESS.md`.

**By hand:** take the `prompt` column into RD's web app, in the mode the `method` column names, and save the result at exactly the `file` (or `model`) path and size.

Rows marked "code change needed" (GUI skins, the sun, dust meter icons, toast icon) have no slot in the game yet. They need a small change from me before they show up. The same goes for new models from future phases: their blocks and entities don't exist yet.

## Style guide
The full guide is `docs/art/STYLE_GUIDE.md`: mood, rules, colour ramps, a locked palette and a prompt template per category, and custom RD styles. `rd_generate.py` applies it to every job. This section is the short version for prompting by hand.

- **Resolution (decided):** 16x16 for item icons and blocks, like vanilla and Create. HUD, GUI and sky sprites are larger (sizes per row). The energy bar must stay 90x9.
- **Look:** Create mod's industrial style: andesite grey, brass, copper, cogs, rivets. Cyan for the AI's glow (lights, cores, lenses).
- **Icons:** transparent background, light from the top-left, dark 1-pixel outline, at most about 16 colors.
- **Blocks:** tile seamlessly. The asteroid rocks cover huge surfaces, so they need extra care to avoid visible repeats.
- **Dust kind colors** (used for asteroids, raw materials and HUD; from the datapack):

| Kind | Color |
|---|---|
| Metallic | `#B8C2CC` |
| Silicate (Silicon) | `#D9B38C` |
| Ice | `#9FE2FF` |
| Carbon | `#6E6A80` |

- **Fluid colors** (the fluids tint vanilla water; the buckets should match): Purified Water `#A8DCFF`, Oxygen `#B4C8FF`, Hydrogen `#FFC8C8`, Nebulite Propellant `#FF9638`, Coolant `#78DCE6`, Liquid Silicon `#D0D8EE`.
- **Prompt prefixes** (the CSV's prompts already include them):
  - Icons: `Minecraft item icon, 16x16 pixel art, transparent background, light from top-left, dark 1px outline, Create mod industrial style;`
  - Tiling blocks: `seamless tileable 16x16 Minecraft block texture, pixel art, Create mod style;`
  - Single block faces: `16x16 Minecraft block face texture, pixel art, Create mod style, not tiled;`
- **Unfinished items:** the `incomplete_*` icons are the finished item with parts missing (Create's convention). Make them from the finished icon (image-to-image) so the pair matches.
- **Animated textures:** a vertical strip of 16x16 frames plus a `.png.mcmeta`. The Nanite Swarm already works this way (4 frames). RD's animation output is a sprite sheet: restack its frames into one column.

## About the art drop
Art drop 1 came from your private art repo (`cosmicvoiddweller/void-reclaimer-art`, branch `art/tier-c-pilot`). If you redo any of those files, change them there too, or the next drop will overwrite the new ones. The art repo's README defines the conventions the 3D workflow above relies on (bones, base and accent layers, animation names, axes). Its `socket_contract.json` is the reference for bone pivots. The `_accent` file is a mask that the game tints with the player's accent color.

## The list

## Counts (generated)

| Group | Rows | Placeholder | Missing | Art drop 1 | RD art | Owner art | Made in code |
|---|---|---|---|---|---|---|---|
| Tools & modules | 85 | 0 | 0 | 2 | 0 | 0 | 83 |
| Body sections | 30 | 0 | 0 | 16 | 0 | 0 | 14 |
| Materials | 36 | 0 | 0 | 0 | 0 | 0 | 36 |
| Unfinished (Sequenced Assembly) | 8 | 0 | 0 | 0 | 0 | 0 | 8 |
| Fluid buckets | 8 | 0 | 1 | 0 | 0 | 0 | 7 |
| Blocks | 525 | 0 | 0 | 2 | 0 | 0 | 523 |
| HUD & GUI | 18 | 0 | 2 | 4 | 0 | 5 | 7 |
| Holo-displays | 2 | 0 | 0 | 0 | 0 | 0 | 2 |
| Sky | 1 | 0 | 1 | 0 | 0 | 0 | 0 |
| Body models (GeckoLib) | 85 | 0 | 0 | 20 | 0 | 0 | 65 |
| Body animations | 11 | 0 | 0 | 11 | 0 | 0 | 0 |
| Body skins (GeckoLib) | 170 | 0 | 0 | 40 | 0 | 0 | 130 |
| Entity and block models (GeckoLib) | 23 | 0 | 0 | 0 | 0 | 0 | 23 |
| Future phases | 12 | 0 | 12 | 0 | 0 | 0 | 0 |

### Tools & modules (85)

| Asset | File | Size | Tile | Status | Subject (prompt suffix) | Notes |
|---|---|---|---|---|---|---|
| dust_sensor | `item/dust_sensor.png` | 16x16 | no | made in code | handheld brass sensor with a round cyan glass lens and small antenna |  |
| planetary_grid | `item/planetary_grid.png` | 16x16 | no | made in code | handheld slate with a small 4 by 4 sector map, some cells green, the rest ash brown |  |
| portal_igniter | `item/portal_igniter.png` | 16x16 | no | made in code | small brass igniter with a pale-blue crystal ring at the tip | Lights an Atmospheric Portal frame; used up. Act III slice placeholder. |
| nanite_swarm | `item/nanite_swarm.png` | 16x16 | no | made in code | swirling cloud of tiny silver-cyan nanite specks around a small emitter | Animated (nanite_swarm.png.mcmeta): a 16x64 vertical strip of 4 frames (3 ticks each). RD VFX animation as a sprite sheet, then stack 4 frames top to bottom. |
| salvage_tool | `item/salvage_tool.png` | 16x16 | no | made in code | compact cutting tool with a copper handle and glowing orange cutting edge |  |
| heavy_salvage_tool | `item/heavy_salvage_tool.png` | 16x16 | no | made in code | heavy industrial cutter with a thick rust-orange housing, twin braces and a glowing plasma cutting head |  |
| mechanical_drill | `item/mechanical_drill.png` | 16x16 | no | made in code | industrial drill module: andesite casing, brass collar, spiral steel drill bit |  |
| matter_harvester | `item/matter_harvester.png` | 16x16 | no | made in code | mining module with a wide brass intake funnel and copper pipes, slower gentler cousin of a drill |  |
| body_blueprint | `item/body_blueprint.png` | 16x16 | no | art drop 1 (redo optional) | rolled blue engineering blueprint of a small robot drone, white line drawing |  |
| core_mk1 | `item/core_mk1.png` | 16x16 | no | made in code | small round power core: andesite shell, glowing cyan center, cog teeth around the rim |  |
| core_mk2 | `item/core_mk2.png` | 16x16 | no | made in code | larger power core: brass shell, bright white-cyan glowing center, two rings of cog teeth |  |
| solar_core_mk1 | `item/solar_core_mk1.png` | 16x16 | no | made in code | small round power core with a gold shell and a warm yellow center, thin solar vanes around the rim |  |
| solar_core_mk2 | `item/solar_core_mk2.png` | 16x16 | no | made in code | larger gold power core with a bright yellow center and two rings of solar vanes |  |
| solar_core_mk3 | `item/solar_core_mk3.png` | 16x16 | no | made in code | heavy gold and steel power core with a white-gold center and overlapping solar vanes |  |
| solar_core_mk4 | `item/solar_core_mk4.png` | 16x16 | no | made in code | dark gold power core with a blazing white center, solar vanes spread like a corona |  |
| thruster_mk1 | `item/thruster_mk1.png` | 16x16 | no | made in code | small copper rocket bell under an andesite chamber, a feed pipe at its side |  |
| thruster_mk2 | `item/thruster_mk2.png` | 16x16 | no | made in code | larger brass rocket thruster with a flared nozzle and a faint blue exhaust glow |  |
| storage_mk1 | `item/storage_mk1.png` | 16x16 | no | made in code | small andesite storage pod with a hatch and brass latches |  |
| storage_mk2 | `item/storage_mk2.png` | 16x16 | no | made in code | larger brass storage pod with two hatches and copper bands |  |
| dust_compressor_mk1 | `item/dust_compressor_mk1.png` | 16x16 | no | made in code | squat andesite pressure canister with one brass band, dust compressed inside |  |
| dust_compressor_mk2 | `item/dust_compressor_mk2.png` | 16x16 | no | made in code | heavier steel pressure canister with two bright bands and a small gauge |  |
| dust_compressor_mk3 | `item/dust_compressor_mk3.png` | 16x16 | no | made in code | dense dark pressure canister with three glowing cyan bands |  |
| hull_plating_mk1 | `item/hull_plating_mk1.png` | 16x16 | no | made in code | single riveted andesite armour plate with a brass edge |  |
| hull_plating_mk2 | `item/hull_plating_mk2.png` | 16x16 | no | made in code | two overlapping riveted steel armour plates |  |
| hull_plating_mk3 | `item/hull_plating_mk3.png` | 16x16 | no | made in code | thick dark layered armour plate with cyan seams |  |
| afterburner | `item/afterburner.png` | 16x16 | no | made in code | short flared brass nozzle with an orange glow in its throat |  |
| uplink_module | `item/uplink_module.png` | 16x16 | no | made in code | squat andesite box with a small brass dish on top and one cyan signal lamp |  |
| toxic_air_filter | `item/toxic_air_filter.png` | 16x16 | no | made in code | small brass respirator housing with a slotted grille and a green-tinted glass eye |  |
| filter_cartridge | `item/filter_cartridge.png` | 16x16 | no | made in code | short pale canister with a pleated paper filter visible at one end |  |
| wreck_finder | `item/wreck_finder.png` | 16x16 | no | made in code | small brass compass with an amber needle in a dark casing |  |
| relic_scanner | `item/relic_scanner.png` | 16x16 | no | made in code | a long dark antenna with a dish and one amber lamp |  |
| schematic | `item/schematic.png` | 16x16 | no | made in code | a rolled sheet of old blue plans, frayed at one edge |  |
| runaway_thruster | `item/runaway_thruster.png` | 16x16 | no | made in code | a scorched oversized thruster bell, cracked, with a faint orange glow inside |  |
| ark_cell | `item/ark_cell.png` | 16x16 | no | made in code | heavy pale cylinder battery with a small green lamp, old and scuffed |  |
| cargo_hold | `item/cargo_hold.png` | 16x16 | no | made in code | a battered square cargo container with rust at its corners |  |
| cutting_torch | `item/cutting_torch.png` | 16x16 | no | made in code | a long industrial cutting torch with a blue flame tip |  |
| minds_eye | `item/minds_eye.png` | 16x16 | no | made in code | a single round dark lens in a brass ring, a faint blue point at its centre |  |
| seed_vault | `item/seed_vault.png` | 16x16 | no | made in code | a sealed frosted steel canister with a small green seedling stamped on it |  |
| sensor_card | `item/sensor_card.png` | 16x16 | no | made in code | a flat dark card with a cyan circuit line and a brass contact strip |  |
| brass_trim_strip | `item/brass_trim_strip.png` | 16x16 | no | made in code | two slanting brass strips side by side with small rivets | Made in code: tools/art/plates/make_plates.py. |
| copper_trim_strip | `item/copper_trim_strip.png` | 16x16 | no | made in code | two slanting copper strips side by side with small rivets | Made in code: tools/art/plates/make_plates.py. |
| marking | `item/marking.png` | 16x16 | no | made in code | a thin sheet with a white painted arrow and a yellow and black hazard edge | Made in code: tools/art/markings/make_markings.py. |
| stencil | `item/stencil.png` | 16x16 | no | made in code | a square brass stencil card with an arrow cut through it, on a short dark grip | Made in code: tools/art/plates/make_plates.py. |
| plate_carver | `item/plate_carver.png` | 16x16 | no | made in code | a hand tool seen from the side, a dark grip, a brass collar and a broad steel blade with one glowing cyan edge |  |
| dome_builder | `item/dome_builder.png` | 16x16 | no | made in code | a small half ball of pale blue glass with dark ribs on a brass ring, on a short iron grip | Made in code: tools/art/plates/make_plates.py. |
| feed_card | `item/feed_card.png` | 16x16 | no | made in code | a flat dark card with a small camera lens printed on it and a brass contact strip |  |
| probe_casing | `item/probe_casing.png` | 16x16 | no | made in code | a narrow dark capsule shell with fins, empty |  |
| launcher_coil | `item/launcher_coil.png` | 16x16 | no | made in code | a heavy ring of copper windings on a dark core |  |
| data_core | `item/data_core.png` | 16x16 | no | made in code | small dark crystal block in a scarred metal cage, faint cyan glow |  |
| data_shard | `item/data_shard.png` | 16x16 | no | made in code | jagged dark crystal shard with a faint cyan edge |  |
| relic_scrap | `item/relic_scrap.png` | 16x16 | no | made in code | twisted piece of old rusted hull metal |  |
| shield_cell | `item/shield_cell.png` | 16x16 | no | made in code | squat dark canister with a band of cold blue light round its middle |  |
| ore_prospector | `item/ore_prospector.png` | 16x16 | no | made in code | stubby brass probe with a dark grip and a pale teal crystal set in its tip |  |
| tractor_beam | `item/tractor_beam.png` | 16x16 | no | made in code | short brass emitter with a ring of coils and a faint cyan glow at its tip |  |
| rcs_jets | `item/rcs_jets.png` | 16x16 | no | made in code | small square brass block with four tiny nozzles pointing out of its corners |  |
| ion_drive | `item/ion_drive.png` | 16x16 | no | made in code | slim andesite drive with a violet glow at a narrow nozzle |  |
| light_ion_drive | `item/light_ion_drive.png` | 16x16 | no | made in code | small round brass drive seen at a slant, a dark grid with cyan points in its open front | Drawn from the model kit still of its own model. |
| mining_laser | `item/mining_laser.png` | 16x16 | no | made in code | long andesite barrel on a brass mount with a red glow at the muzzle |  |
| repair_arm | `item/repair_arm.png` | 16x16 | no | made in code | jointed brass arm ending in a small welding tip with a cyan spark |  |
| ion_shield_upgrade | `item/ion_shield_upgrade.png` | 16x16 | no | made in code | small brass ring with a cyan coil set in it and four copper contact pins |  |
| compact_gyro | `item/compact_gyro.png` | 16x16 | no | made in code | tiny brass gimbal ring with a small steel flywheel and one cyan pin light |  |
| gyro_stabiliser | `item/gyro_stabiliser.png` | 16x16 | no | made in code | squat brass gimbal ring with a spinning steel flywheel in its middle |  |
| ion_shielding | `item/ion_shielding.png` | 16x16 | no | made in code | thin brass cage around a glowing cyan coil, with a copper earth strap |  |
| signal_mapper | `item/signal_mapper.png` | 16x16 | no | made in code | small brass slate with a glowing cyan grid and three bright dots on it |  |
| range_module | `item/range_module.png` | 16x16 | no | made in code | short brass mast with a cyan antenna tip and two thin rings round it, giving off faint waves |  |
| storm_scanner | `item/storm_scanner.png` | 16x16 | no | made in code | small brass dish on a stubby mast with a cyan lightning-shaped needle |  |
| deflector | `item/deflector.png` | 16x16 | no | made in code | small dished steel emitter with a cyan ring and a faint shield glow |  |
| landing_module | `item/landing_module.png` | 16x16 | no | made in code | stubby andesite landing strut with a brass foot and a small downward vent |  |
| running_lights | `item/running_lights.png` | 16x16 | no | made in code | short brass bar with copper ends and three lit lamps, the middle one the largest |  |
| brass_trim | `item/brass_trim.png` | 16x16 | no | art drop 1 (redo optional) | decorative curved brass trim plate with rivets (cosmetic part) |  |
| cogwheel_crown | `item/cogwheel_crown.png` | 16x16 | no | made in code | brass crown: a hoop with a cogwheel standing at each side and copper-tipped points (cosmetic part) |  |
| pressure_door | `item/pressure_door.png` | 16x16 | no | made in code | heavy steel ship door with a round window over a brass wheel, standing upright |  |
| hull_door | `item/hull_door.png` | 16x16 | no | made in code | steel ship door with a square window in the top half, standing upright |  |
| core_mk3 | `item/core_mk3.png` | 16x16 | no | made in code | heavy power core: steel shell, bright cyan-white center, three rings of cog teeth |  |
| core_mk4 | `item/core_mk4.png` | 16x16 | no | made in code | dense dark power core with a blazing white-cyan center and rings of cog teeth like a corona |  |
| helper_drone | `item/helper_drone.png` | 16x16 | no | made in code | small cargo drone with four rotors and a claw underneath, andesite and brass |  |
| helm | `item/helm.png` | 16x16 | no | made in code | ship helm console: brass control panel with two levers and a small cyan screen | Icon of the Helm block; the block itself is the GeckoLib model block/helm. |
| cloud_collector | `item/cloud_collector.png` | 16x16 | no | made in code | wide grey steel intake funnel narrowing to a short brass spout |  |
| gravimeter | `item/gravimeter.png` | 16x16 | no | made in code | squat brass-trimmed steel mast with a crossbar on top, a heavy pendulum weight feeling for mass |  |
| swarm_uplink | `item/swarm_uplink.png` | 16x16 | no | made in code | small brass dish antenna on a steel stalk, turned up toward a sun with a ring of tiny cyan sails round it |  |
| mag_boots | `item/mag_boots.png` | 16x16 | no | made in code | one heavy grey robot boot with a violet electromagnet pad on its sole and a brass ankle band |  |
| cortex | `item/cortex.png` | 16x16 | no | made in code | square computer chip: dark green board with a glowing pale-cyan core and pins on every side | The AI's own chip; crafted onto a CC: Tweaked pocket computer as the Cortex upgrade. |
| hud_link | `item/hud_link.png` | 16x16 | no | made in code | small square chip in a dark steel-blue frame with a glowing cyan core and a bright cyan visor bar along its top edge | Fitted in the core, it completes the HUD. |
| hud_link_mk2 | `item/hud_link_mk2.png` | 16x16 | no | made in code | small square chip in a dark plum frame with a glowing magenta core and a bright magenta visor bar along its top edge, a second thin bar under it | Fitted in the core, it completes the HUD and draws AR. |
| survey_probe | `item/survey_probe.png` | 16x16 | no | made in code | dark round probe face with a violet-white ring round a black centre, brass corner bolts | A probe payload that marks the black holes near where it lands. |

### Body sections (30)

| Asset | File | Size | Tile | Status | Subject (prompt suffix) | Notes |
|---|---|---|---|---|---|---|
| drone_hull | `item/drone_hull.png` | 16x16 | no | art drop 1 (redo optional) | small round drone hull: andesite casing, cyan eye light, cog detail (item icon of a body part) |  |
| rotor_arm | `item/rotor_arm.png` | 16x16 | no | art drop 1 (redo optional) | thin andesite drone arm ending in a small spinning rotor (item icon of a body part) |  |
| rotor_arm_mk2 | `item/rotor_arm_mk2.png` | 16x16 | no | art drop 1 (redo optional) | reinforced brass drone arm with a larger ducted rotor (item icon of a body part) |  |
| sensor_dome | `item/sensor_dome.png` | 16x16 | no | art drop 1 (redo optional) | small glass sensor dome on an andesite base, cyan glow inside (item icon of a body part) |  |
| tool_claw | `item/tool_claw.png` | 16x16 | no | art drop 1 (redo optional) | small mechanical claw with three copper fingers (item icon of a body part) |  |
| mech_torso | `item/mech_torso.png` | 16x16 | no | art drop 1 (redo optional) | robot mech torso: andesite chest plate, brass trims, glowing cyan core window (item icon of a body part) |  |
| mech_pelvis | `item/mech_pelvis.png` | 16x16 | no | art drop 1 (redo optional) | robot mech hip piece, andesite with brass joints (item icon of a body part) |  |
| mech_head | `item/mech_head.png` | 16x16 | no | art drop 1 (redo optional) | robot mech head with a visor slit glowing cyan (item icon of a body part) |  |
| mech_upper_arm | `item/mech_upper_arm.png` | 16x16 | no | art drop 1 (redo optional) | robot upper arm segment, andesite with a brass shoulder joint (item icon of a body part) |  |
| mech_forearm | `item/mech_forearm.png` | 16x16 | no | art drop 1 (redo optional) | robot forearm segment, andesite with a cog at the elbow (item icon of a body part) |  |
| mech_forearm_mk2 | `item/mech_forearm_mk2.png` | 16x16 | no | art drop 1 (redo optional) | heavier robot forearm, brass plating and copper pistons (item icon of a body part) |  |
| mech_hand | `item/mech_hand.png` | 16x16 | no | art drop 1 (redo optional) | robot hand with three thick fingers, copper and andesite (item icon of a body part) |  |
| mech_thigh | `item/mech_thigh.png` | 16x16 | no | art drop 1 (redo optional) | robot thigh segment, andesite with a brass knee cap (item icon of a body part) |  |
| mech_shin | `item/mech_shin.png` | 16x16 | no | art drop 1 (redo optional) | robot shin segment, andesite with a piston (item icon of a body part) |  |
| mech_shin_mk2 | `item/mech_shin_mk2.png` | 16x16 | no | art drop 1 (redo optional) | heavier robot shin, brass armor and twin pistons (item icon of a body part) |  |
| mech_foot | `item/mech_foot.png` | 16x16 | no | art drop 1 (redo optional) | flat robot foot with small thruster vents (item icon of a body part) |  |
| colossus_torso | `item/colossus_torso.png` | 16x16 | no | made in code | the house of a walking excavator: andesite plate under a brass roof, a cyan core window, a brass slewing ring below (item icon of a body part) | Icon only: this section is part of the Colossus's one whole model. |
| colossus_pelvis | `item/colossus_pelvis.png` | 16x16 | no | made in code | the undercarriage of a walking excavator: a brass slewing ring over an andesite block with two brass hip joints (item icon of a body part) | Icon only: this section is part of the Colossus's one whole model. |
| colossus_head | `item/colossus_head.png` | 16x16 | no | made in code | the cab of a walking excavator: a brass box with two tall cyan windows and two amber lamps on its roof (item icon of a body part) | Icon only: this section is part of the Colossus's one whole model. |
| colossus_hand | `item/colossus_hand.png` | 16x16 | no | made in code | the drum cutter of a walking excavator: an iron drum with steel teeth on an andesite wrist (item icon of a body part) | Icon only: this section is part of the Colossus's one whole model. |
| colossus_back_frame | `item/colossus_back_frame.png` | 16x16 | no | made in code | the engine of a walking excavator: an andesite block with louvres and two copper stacks (item icon of a body part) | Icon only: this section is part of the Colossus's one whole model. |
| diver_suit | `item/diver_suit.png` | 16x16 | no | made in code | barrel of a deep-sea diving suit, andesite plates with a brass collar and a pump wheel at the back (item icon of a body part) | Icon only: this section is part of the Diver's one whole model. |
| diver_helmet | `item/diver_helmet.png` | 16x16 | no | made in code | round deep-sea diving helmet, andesite and brass, a big cyan window in front (item icon of a body part) | Icon only: this section is part of the Diver's one whole model. |
| diver_arm | `item/diver_arm.png` | 16x16 | no | made in code | thick diving suit arm, dark rubber sleeve, andesite cuff with a brass ring, a mitt (item icon of a body part) | Icon only: this section is part of the Diver's one whole model. |
| diver_leg | `item/diver_leg.png` | 16x16 | no | made in code | short diving suit leg, dark rubber, andesite shin plate, a heavy boot with a brass toe (item icon of a body part) | Icon only: this section is part of the Diver's one whole model. |
| diver_tank | `item/diver_tank.png` | 16x16 | no | made in code | brass bracket for an air tank with a dark strap (item icon of a body part) | Icon only: this section is part of the Diver's one whole model. |
| runner_pack | `item/runner_pack.png` | 16x16 | no | made in code | small flying robot seen from the front, one cyan eye, two copper fans on its shoulders, two claw arms, rust and dark iron (item icon of a body part) |  |
| lifter_pack | `item/lifter_pack.png` | 16x16 | no | made in code | two jointed mechanical arms on a hinge block holding a wooden crate over it, brass knuckles, rust and dark iron (item icon of a body part) |  |
| crew_pack | `item/crew_pack.png` | 16x16 | no | made in code | small rust and dark iron locker with brass doors and a cyan lamp, a short mast on it with a ring aerial (item icon of a body part) |  |
| waker_pack | `item/waker_pack.png` | 16x16 | no | made in code | upright copper coil in a dark iron frame with a brass ring on top, a jointed iron boom beside it ending in a two-pronged contact with a cyan spark (item icon of a body part) |  |

### Materials (36)

| Asset | File | Size | Tile | Status | Subject (prompt suffix) | Notes |
|---|---|---|---|---|---|---|
| plate | `item/plate.png` | 16x16 | no | made in code | flat square grey metal plate with four rivets in the corners |  |
| motor | `item/motor.png` | 16x16 | no | made in code | small cylindrical electric motor with copper windings and a short shaft |  |
| circuit | `item/circuit.png` | 16x16 | no | made in code | small green circuit board with gold traces and a black chip |  |
| power_cell | `item/power_cell.png` | 16x16 | no | made in code | small steel battery can with a terminal cap and a glowing cyan charge band |  |
| superconductor | `item/superconductor.png` | 16x16 | no | made in code | short frosted pale-blue bar wound with cyan coils, a few sparkles round it |  |
| raw_ice_shards | `item/raw_ice_shards.png` | 16x16 | no | made in code | pile of pale cyan ice shards, sharp crystal edges |  |
| carbon_flakes | `item/carbon_flakes.png` | 16x16 | no | made in code | handful of dark grey-violet carbon flakes |  |
| silicon_grit | `item/silicon_grit.png` | 16x16 | no | made in code | pile of sandy tan silicon grit granules |  |
| metallic_grains | `item/metallic_grains.png` | 16x16 | no | made in code | pile of shiny silver-grey metal grains |  |
| crushed_cryo_ice | `item/crushed_cryo_ice.png` | 16x16 | no | made in code | crushed frosty blue ice powder in a small heap |  |
| coolant_frame_plate | `item/coolant_frame_plate.png` | 16x16 | no | made in code | square metal plate with frosty blue coolant channels |  |
| fine_carbon_powder | `item/fine_carbon_powder.png` | 16x16 | no | made in code | small heap of fine black carbon powder |  |
| carbon_paste | `item/carbon_paste.png` | 16x16 | no | made in code | blob of thick glossy black paste |  |
| carbon_composite_plate | `item/carbon_composite_plate.png` | 16x16 | no | made in code | woven dark carbon-fiber plate with a sheen |  |
| silicon_carbide_slurry | `item/silicon_carbide_slurry.png` | 16x16 | no | made in code | blob of grey-green gritty slurry |  |
| silicon_carbide_coating | `item/silicon_carbide_coating.png` | 16x16 | no | made in code | thin dark grey-green ceramic coating sheet |  |
| thermal_shielding_tile | `item/thermal_shielding_tile.png` | 16x16 | no | made in code | black ceramic heat shield tile with a white edge |  |
| high_purity_graphite | `item/high_purity_graphite.png` | 16x16 | no | made in code | glossy dark graphite ingot |  |
| carbon_thread | `item/carbon_thread.png` | 16x16 | no | made in code | spool of black carbon thread |  |
| pure_silicon_dust | `item/pure_silicon_dust.png` | 16x16 | no | made in code | small heap of bright silver-white silicon dust |  |
| quartz_wafer | `item/quartz_wafer.png` | 16x16 | no | made in code | thin round translucent quartz wafer disk |  |
| wafer_mould | `item/wafer_mould.png` | 16x16 | no | made in code | shallow grey metal casting tray with a round hollow in its middle |  |
| doped_silicon_ingot | `item/doped_silicon_ingot.png` | 16x16 | no | made in code | silicon ingot with faint blue-violet doping streaks |  |
| high_efficiency_solar_cell | `item/high_efficiency_solar_cell.png` | 16x16 | no | made in code | square dark blue solar cell with a silver grid |  |
| advanced_sensor_unit | `item/advanced_sensor_unit.png` | 16x16 | no | made in code | small electronic sensor box with a lens and a green status light |  |
| refined_metal_nodule | `item/refined_metal_nodule.png` | 16x16 | no | made in code | smooth round polished metal nodule |  |
| micro_alloy_sheet | `item/micro_alloy_sheet.png` | 16x16 | no | made in code | thin flexible shiny alloy sheet, slightly curled |  |
| high_output_solar_sail | `item/high_output_solar_sail.png` | 16x16 | no | made in code | folded gold-and-blue solar sail panel |  |
| zero_g_precision_frame | `item/zero_g_precision_frame.png` | 16x16 | no | made in code | precise square metal frame with graphite struts |  |
| dyson_swarm_satellite_payload | `item/dyson_swarm_satellite_payload.png` | 16x16 | no | made in code | compact satellite with folded solar panels on a frame |  |
| dyson_shell_truss_module | `item/dyson_shell_truss_module.png` | 16x16 | no | made in code | heavy triangular truss segment with heat tiles |  |
| rcs_thruster | `item/rcs_thruster.png` | 16x16 | no | made in code | small maneuvering thruster block with a nozzle and propellant line |  |
| reaction_wheel_gyroscope | `item/reaction_wheel_gyroscope.png` | 16x16 | no | made in code | gyroscope with a spinning brass wheel inside a frame |  |
| atmospheric_catalyst_core | `item/atmospheric_catalyst_core.png` | 16x16 | no | made in code | glowing green-blue crystal core inside a metal cage |  |
| void_alloy | `item/void_alloy.png` | 16x16 | no | made in code | dark violet-black metal ingot with a faint purple shimmer |  |
| exotic_matter | `item/exotic_matter.png` | 16x16 | no | made in code | a small near-black sphere of matter with a swirling core and a bright teal-to-violet rim, as if bent light |  |

### Unfinished (Sequenced Assembly) (8)

| Asset | File | Size | Tile | Status | Subject (prompt suffix) | Notes |
|---|---|---|---|---|---|---|
| incomplete_zero_g_precision_frame | `item/incomplete_zero_g_precision_frame.png` | 16x16 | no | made in code | half-built precise square metal frame with graphite struts, parts missing, exposed frame | Create convention: the finished icon with pieces missing. Generate from the finished icon (img2img) to keep them matched. |
| incomplete_dyson_swarm_satellite_payload | `item/incomplete_dyson_swarm_satellite_payload.png` | 16x16 | no | made in code | half-built compact satellite with folded solar panels on a frame, parts missing, exposed frame | Create convention: the finished icon with pieces missing. Generate from the finished icon (img2img) to keep them matched. |
| incomplete_dyson_shell_truss_module | `item/incomplete_dyson_shell_truss_module.png` | 16x16 | no | made in code | half-built heavy triangular truss segment with heat tiles, parts missing, exposed frame | Create convention: the finished icon with pieces missing. Generate from the finished icon (img2img) to keep them matched. |
| incomplete_rcs_thruster | `item/incomplete_rcs_thruster.png` | 16x16 | no | made in code | half-built small maneuvering thruster block with a nozzle and propellant line, parts missing, exposed frame | Create convention: the finished icon with pieces missing. Generate from the finished icon (img2img) to keep them matched. |
| incomplete_reaction_wheel_gyroscope | `item/incomplete_reaction_wheel_gyroscope.png` | 16x16 | no | made in code | half-built gyroscope with a spinning brass wheel inside a frame, parts missing, exposed frame | Create convention: the finished icon with pieces missing. Generate from the finished icon (img2img) to keep them matched. |
| incomplete_atmospheric_catalyst_core | `item/incomplete_atmospheric_catalyst_core.png` | 16x16 | no | made in code | half-built glowing green-blue crystal core inside a metal cage, parts missing, exposed frame | Create convention: the finished icon with pieces missing. Generate from the finished icon (img2img) to keep them matched. |
| incomplete_high_output_solar_sail | `item/incomplete_high_output_solar_sail.png` | 16x16 | no | made in code | half-built folded gold-and-blue solar sail panel, parts missing, exposed frame | Create convention: the finished icon with pieces missing. Generate from the finished icon (img2img) to keep them matched. |
| incomplete_quantum_receiver | `item/incomplete_quantum_receiver.png` | 16x16 | no | made in code | half-built receiver dish on a brass mount, panels missing, exposed frame | Create convention: the finished block icon with pieces missing. |

### Fluid buckets (8)

| Asset | File | Size | Tile | Status | Subject (prompt suffix) | Notes |
|---|---|---|---|---|---|---|
| purified_water_bucket | `item/purified_water_bucket.png` | 16x16 | no | made in code | vanilla-style iron bucket filled with clear light-blue water | Keep the vanilla bucket shape; only the contents change. Fluid tint in code: #A8DCFF. |
| oxygen_gas_bucket | `item/oxygen_gas_bucket.png` | 16x16 | no | made in code | vanilla-style iron bucket filled with pale blue gas swirls | Keep the vanilla bucket shape; only the contents change. Fluid tint in code: #B4C8FF. |
| hydrogen_gas_bucket | `item/hydrogen_gas_bucket.png` | 16x16 | no | made in code | vanilla-style iron bucket filled with pale pink gas swirls | Keep the vanilla bucket shape; only the contents change. Fluid tint in code: #FFC8C8. |
| nebulite_propellant_bucket | `item/nebulite_propellant_bucket.png` | 16x16 | no | made in code | vanilla-style iron bucket filled with glowing orange propellant | Keep the vanilla bucket shape; only the contents change. Fluid tint in code: #FF9638. |
| coolant_fluid_bucket | `item/coolant_fluid_bucket.png` | 16x16 | no | made in code | vanilla-style iron bucket filled with cyan coolant | Keep the vanilla bucket shape; only the contents change. Fluid tint in code: #78DCE6. |
| liquid_silicon_bucket | `item/liquid_silicon_bucket.png` | 16x16 | no | made in code | vanilla-style iron bucket filled with glowing silver-white molten silicon | Keep the vanilla bucket shape; only the contents change. Fluid tint in code: #D0D8EE. |
| bio_nutrient_slurry_bucket | `item/bio_nutrient_slurry_bucket.png` | 16x16 | no | made in code | vanilla-style iron bucket filled with thick green bio-nutrient slurry | Keep the vanilla bucket shape; only the contents change. Fluid tint in code: #6FA83A. |
| dust_bucket | `item/dust_bucket.png` | 16x16 | no | missing (future) | vanilla-style iron bucket heaped with fine powder, the powder in light grey so code can tint it | Keep the vanilla bucket shape. Two layers: the bucket, and the powder alone in light grey. Tint in code: the dust kind's colour. Now NeoForge's bucket model. |

### Blocks (525)

| Asset | File | Size | Tile | Status | Subject (prompt suffix) | Notes |
|---|---|---|---|---|---|---|
| asteroid_silicate | `block/asteroid_silicate.png` | 16x16 | yes | made in code | sandy tan porous space rock | Dust kind color #D9B38C. Worlds have huge surfaces of it: it must tile without visible seams or repeats. |
| asteroid_ice | `block/asteroid_ice.png` | 16x16 | yes | made in code | pale cyan frozen space rock with frost cracks | Dust kind color #9FE2FF. Worlds have huge surfaces of it: it must tile without visible seams or repeats. |
| asteroid_carbon | `block/asteroid_carbon.png` | 16x16 | yes | made in code | dark grey-violet sooty space rock | Dust kind color #6E6A80. Worlds have huge surfaces of it: it must tile without visible seams or repeats. |
| asteroid_metallic | `block/asteroid_metallic.png` | 16x16 | yes | made in code | silver-grey metallic space rock with small shiny specks | Dust kind color #B8C2CC. Worlds have huge surfaces of it: it must tile without visible seams or repeats. |
| scaffold | `block/scaffold.png` | 16x16 | yes | art drop 1 (redo optional) | light andesite metal scaffold grid with open gaps |  |
| backup_core | `block/backup_core.png` | 16x16 | no | art drop 1 (redo optional) | brass machine casing with a glowing cyan core window in the center | All six faces use this one texture now (cube_all). |
| vessel_sensor | `block/vessel_sensor.png` | 16x16 | no | made in code | dark violet-grey sensor block with an orange-red ring in the middle | All six faces use it. |
| sky_sensor | `block/sky_sensor.png` | 16x16 | no | made in code | blue-grey steel sensor block with a cyan glass lens ring in the middle | All six faces use it. |
| hull_camera | `block/hull_camera.png` | 16x16 | no | made in code | small camera lens: a cyan glass lens in a dark steel ring, seen head on |  |
| video_screen | `block/video_screen.png` | 16x16 | yes | made in code | dark blue-black glass screen face with faint scanlines, no border |  |
| survey_scanner | `block/survey_scanner.png` | 16x16 | no | made in code | dark green-grey sensor block with a lime-green ring in the middle | All six faces use it. |
| matter_extractor_front | `block/matter_extractor_front.png` | 16x16 | no | made in code | heavy dark-violet machine face with a round iris intake in its middle, rimmed in brass, a teal glow deep inside | The face toward the casing it stands in front of. |
| matter_extractor_side | `block/matter_extractor_side.png` | 16x16 | no | made in code | dark-violet riveted machine casing with a brass band across it |  |
| matter_extractor_top | `block/matter_extractor_top.png` | 16x16 | no | made in code | top plate of the dark-violet machine with a vent grille |  |
| station_anchor_side | `block/station_anchor_side.png` | 16x16 | no | made in code | small brass station core casing, a warmer cousin of the Station Core |  |
| station_anchor_top | `block/station_anchor_top.png` | 16x16 | no | made in code | top of the small brass station core |  |
| station_anchor_bottom | `block/station_anchor_bottom.png` | 16x16 | no | made in code | bottom of the small brass station core |  |
| airship_envelope | `block/airship_envelope.png` | 16x16 | yes | made in code | pale patched canvas with a stitched seam |  |
| gondola_hull | `block/gondola_hull.png` | 16x16 | yes | made in code | dark oiled planks with brass rivets at the corners |  |
| bio_engine_side | `block/bio_engine_side.png` | 16x16 | no | made in code | brass engine casing with green glass tubes |  |
| bio_engine_back | `block/bio_engine_back.png` | 16x16 | no | made in code | brass plate with a shaft hole in the middle |  |
| bio_engine_nozzle | `block/bio_engine_nozzle.png` | 16x16 | no | made in code | dark nozzle with a green glow in its throat |  |
| charging_pad_top | `block/charging_pad_top.png` | 16x16 | no | made in code | dark metal plate seen from above with a square copper charging coil glowing cyan and brass corner rivets |  |
| charging_pad_side | `block/charging_pad_side.png` | 16x16 | no | made in code | dark metal casing, the lower half of the block, with a thin glowing cyan band |  |
| heater_side | `block/heater_side.png` | 16x16 | no | made in code | steel heater casing with a dark slotted grille and corner rivets, cold |  |
| heater_side_heated | `block/heater_side_heated.png` | 16x16 | no | made in code | the same steel heater casing, its grille glowing orange |  |
| heater_side_superheated | `block/heater_side_superheated.png` | 16x16 | no | made in code | the same steel heater casing, its grille glowing bright cyan |  |
| heater_top | `block/heater_top.png` | 16x16 | no | made in code | dark steel plate seen from above with a checkered vent grate in the middle |  |
| blueprint_printer_side | `block/blueprint_printer_side.png` | 16x16 | no | made in code | steel machine casing tinted blueprint blue, a pale grid panel with a thin glowing cyan print head slot, corner rivets |  |
| blueprint_printer_top | `block/blueprint_printer_top.png` | 16x16 | no | made in code | blue steel plate seen from above, a schematic sheet clamped under glass with white grid lines |  |
| dust_tank | `block/dust_tank.png` | 16x16 | no | made in code | riveted steel tank face with a round glass window showing grey and ochre dust swirling inside, a brass band across it |  |
| light_alloy_plating | `block/light_alloy_plating.png` | 16x16 | yes | made in code | smooth pale silver plate, a thin dark seam around its edge |  |
| hull_plating | `block/hull_plating.png` | 16x16 | yes | made in code | medium grey riveted steel plate, soft darker blotches, a thin dark seam around its edge and a rivet in each corner |  |
| armored_plating | `block/armored_plating.png` | 16x16 | yes | made in code | thick dark iron plate with a raised edge and bolts, a thin copper band across the middle |  |
| plum_hull_plating | `block/plum_hull_plating.png` | 16x16 | yes | made in code | the Hull Plate painted plum |  |
| cyan_hull_plating | `block/cyan_hull_plating.png` | 16x16 | yes | made in code | the Hull Plate painted teal |  |
| pale_hull_plating | `block/pale_hull_plating.png` | 16x16 | yes | made in code | the Hull Plate painted warm white |  |
| dark_hull_plating | `block/dark_hull_plating.png` | 16x16 | yes | made in code | the Hull Plate painted near-black |  |
| hazard_plating | `block/hazard_plating.png` | 16x16 | yes | made in code | the Hull Plate painted in slanting yellow and black stripes |  |
| steel_hull_plating | `block/steel_hull_plating.png` | 16x16 | yes | made in code | broad plain blue-grey steel with a crisp bevel and a bolt near each corner | Made in code: tools/art/plates/looks.py. |
| freighter_hull_plating | `block/freighter_hull_plating.png` | 16x16 | yes | made in code | old olive paint chipped to primer and rust, dark seams, stained bolts | Made in code: tools/art/plates/looks.py. |
| brass_hull_plating | `block/brass_hull_plating.png` | 16x16 | yes | made in code | warm bronze plate with dark seams and rows of bright brass rivets | Made in code: tools/art/plates/looks.py. |
| tread_plating | `block/tread_plating.png` | 16x16 | yes | made in code | dark steel deck plate with raised slanting bars, worn bright on top | Made in code: tools/art/plates/looks.py. |
| padded_plating | `block/padded_plating.png` | 16x16 | yes | made in code | tan cushions with a brass button where four meet | Made in code: tools/art/plates/looks.py. |
| container_plating | `block/container_plating.png` | 16x16 | yes | made in code | a freight container's red ribbed wall, worn to primer along its rails | Made in code: tools/art/plates/looks.py. |
| heat_tile_plating | `block/heat_tile_plating.png` | 16x16 | yes | made in code | black glassy heat-shield tiles laid as bricks with thin gaps | Made in code: tools/art/plates/looks.py. |
| light_alloy_plating_sheet | `block/light_alloy_plating_sheet.png` | 64x64 | yes | made in code | four by four blocks of the same plate, the seams inside each bigger panel painted over | Drawn over a hull by client/render/JoinedPlateModel. |
| light_alloy_plating_door | `block/light_alloy_plating_door.png` | 64x64 | yes | made in code | four by four blocks of the same metal with no panel lines, bolts or marks | A hangar door in this paint, drawn by client/render/HangarDoorModel. |
| hull_plating_sheet | `block/hull_plating_sheet.png` | 64x64 | yes | made in code | four by four blocks of the same plate, the seams inside each bigger panel painted over | Drawn over a hull by client/render/JoinedPlateModel. |
| hull_plating_door | `block/hull_plating_door.png` | 64x64 | yes | made in code | four by four blocks of the same metal with no panel lines, bolts or marks | A hangar door in this paint, drawn by client/render/HangarDoorModel. |
| armored_plating_sheet | `block/armored_plating_sheet.png` | 64x64 | yes | made in code | four by four blocks of the same plate, the seams inside each bigger panel painted over | Drawn over a hull by client/render/JoinedPlateModel. |
| armored_plating_door | `block/armored_plating_door.png` | 64x64 | yes | made in code | four by four blocks of the same metal with no panel lines, bolts or marks | A hangar door in this paint, drawn by client/render/HangarDoorModel. |
| plum_hull_plating_sheet | `block/plum_hull_plating_sheet.png` | 64x64 | yes | made in code | four by four blocks of the same plate, the seams inside each bigger panel painted over | Drawn over a hull by client/render/JoinedPlateModel. |
| plum_hull_plating_door | `block/plum_hull_plating_door.png` | 64x64 | yes | made in code | four by four blocks of the same metal with no panel lines, bolts or marks | A hangar door in this paint, drawn by client/render/HangarDoorModel. |
| cyan_hull_plating_sheet | `block/cyan_hull_plating_sheet.png` | 64x64 | yes | made in code | four by four blocks of the same plate, the seams inside each bigger panel painted over | Drawn over a hull by client/render/JoinedPlateModel. |
| cyan_hull_plating_door | `block/cyan_hull_plating_door.png` | 64x64 | yes | made in code | four by four blocks of the same metal with no panel lines, bolts or marks | A hangar door in this paint, drawn by client/render/HangarDoorModel. |
| pale_hull_plating_sheet | `block/pale_hull_plating_sheet.png` | 64x64 | yes | made in code | four by four blocks of the same plate, the seams inside each bigger panel painted over | Drawn over a hull by client/render/JoinedPlateModel. |
| pale_hull_plating_door | `block/pale_hull_plating_door.png` | 64x64 | yes | made in code | four by four blocks of the same metal with no panel lines, bolts or marks | A hangar door in this paint, drawn by client/render/HangarDoorModel. |
| dark_hull_plating_sheet | `block/dark_hull_plating_sheet.png` | 64x64 | yes | made in code | four by four blocks of the same plate, the seams inside each bigger panel painted over | Drawn over a hull by client/render/JoinedPlateModel. |
| dark_hull_plating_door | `block/dark_hull_plating_door.png` | 64x64 | yes | made in code | four by four blocks of the same metal with no panel lines, bolts or marks | A hangar door in this paint, drawn by client/render/HangarDoorModel. |
| hazard_plating_sheet | `block/hazard_plating_sheet.png` | 64x64 | yes | made in code | four by four blocks of the same plate, the seams inside each bigger panel painted over | Drawn over a hull by client/render/JoinedPlateModel. |
| hazard_plating_door | `block/hazard_plating_door.png` | 64x64 | yes | made in code | four by four blocks of the same metal with no panel lines, bolts or marks | A hangar door in this paint, drawn by client/render/HangarDoorModel. |
| steel_hull_plating_sheet | `block/steel_hull_plating_sheet.png` | 64x64 | yes | made in code | four by four blocks of the same plate, the seams inside each bigger panel painted over | Drawn over a hull by client/render/JoinedPlateModel. |
| steel_hull_plating_door | `block/steel_hull_plating_door.png` | 64x64 | yes | made in code | four by four blocks of the same metal with no panel lines, bolts or marks | A hangar door in this paint, drawn by client/render/HangarDoorModel. |
| freighter_hull_plating_sheet | `block/freighter_hull_plating_sheet.png` | 64x64 | yes | made in code | four by four blocks of the same plate, the seams inside each bigger panel painted over | Drawn over a hull by client/render/JoinedPlateModel. |
| freighter_hull_plating_door | `block/freighter_hull_plating_door.png` | 64x64 | yes | made in code | four by four blocks of the same metal with no panel lines, bolts or marks | A hangar door in this paint, drawn by client/render/HangarDoorModel. |
| brass_hull_plating_sheet | `block/brass_hull_plating_sheet.png` | 64x64 | yes | made in code | four by four blocks of the same plate, the seams inside each bigger panel painted over | Drawn over a hull by client/render/JoinedPlateModel. |
| brass_hull_plating_door | `block/brass_hull_plating_door.png` | 64x64 | yes | made in code | four by four blocks of the same metal with no panel lines, bolts or marks | A hangar door in this paint, drawn by client/render/HangarDoorModel. |
| tread_plating_sheet | `block/tread_plating_sheet.png` | 64x64 | yes | made in code | four by four blocks of the same plate, the seams inside each bigger panel painted over | Drawn over a hull by client/render/JoinedPlateModel. |
| tread_plating_door | `block/tread_plating_door.png` | 64x64 | yes | made in code | four by four blocks of the same metal with no panel lines, bolts or marks | A hangar door in this paint, drawn by client/render/HangarDoorModel. |
| padded_plating_sheet | `block/padded_plating_sheet.png` | 64x64 | yes | made in code | four by four blocks of the same plate, the seams inside each bigger panel painted over | Drawn over a hull by client/render/JoinedPlateModel. |
| padded_plating_door | `block/padded_plating_door.png` | 64x64 | yes | made in code | four by four blocks of the same metal with no panel lines, bolts or marks | A hangar door in this paint, drawn by client/render/HangarDoorModel. |
| container_plating_sheet | `block/container_plating_sheet.png` | 64x64 | yes | made in code | four by four blocks of the same plate, the seams inside each bigger panel painted over | Drawn over a hull by client/render/JoinedPlateModel. |
| container_plating_door | `block/container_plating_door.png` | 64x64 | yes | made in code | four by four blocks of the same metal with no panel lines, bolts or marks | A hangar door in this paint, drawn by client/render/HangarDoorModel. |
| heat_tile_plating_sheet | `block/heat_tile_plating_sheet.png` | 64x64 | yes | made in code | four by four blocks of the same plate, the seams inside each bigger panel painted over | Drawn over a hull by client/render/JoinedPlateModel. |
| heat_tile_plating_door | `block/heat_tile_plating_door.png` | 64x64 | yes | made in code | four by four blocks of the same metal with no panel lines, bolts or marks | A hangar door in this paint, drawn by client/render/HangarDoorModel. |
| viewport | `block/viewport.png` | 16x16 | yes | made in code | steel-framed ship window, clear glass with two pale cyan streaks, small brass rivets at the corners; the glass itself left empty |  |
| viewport_frame | `block/viewport_frame.png` | 16x16 | yes | made in code | the steel round a window as strips: a light and a dark edge, and a brass rivet |  |
| viewport_glass_sheet | `block/viewport_glass_sheet.png` | 64x64 | yes | made in code | four by four blocks of one window: clear glass with a few slanting pale streaks | Drawn by client/render/WindowModel. |
| viewport_tinted_sheet | `block/viewport_tinted_sheet.png` | 64x64 | yes | made in code | four by four blocks of one window: white see-through glass, tinted in the game by a dye | Drawn by client/render/WindowModel. |
| viewport_pane_top | `block/viewport_pane_top.png` | 16x16 | yes | made in code | the edge of a thin viewport: steel frame seen end on |  |
| deck_grating | `block/deck_grating.png` | 16x16 | yes | made in code | open steel deck grating, a grid of narrow bars in a dark frame, the gaps between the bars open |  |
| hull_door_bottom | `block/hull_door_bottom.png` | 16x16 | no | made in code | lower half of a steel ship door: framed panel with a brass latch and a diagonal tread pattern near the foot |  |
| hull_door_top | `block/hull_door_top.png` | 16x16 | no | made in code | upper half of the same door: framed panel with a square window hole cut through and a cyan strip below it |  |
| pressure_door_bottom | `block/pressure_door_bottom.png` | 16x16 | no | made in code | lower half of a heavy steel door: brass dogs at both edges, the lower half of a brass wheel at the top, a dark kick plate with a hazard line |  |
| pressure_door_top | `block/pressure_door_top.png` | 16x16 | no | made in code | upper half of the same door: a round window hole in a dark bolted ring, the upper half of the brass wheel below it |  |
| blast_door | `block/blast_door.png` | 16x16 | yes | made in code | a blast door panel: two heavy steel ribs across with brass bolts, a hazard band between them |  |
| hull_hatch | `block/hull_hatch.png` | 16x16 | no | made in code | a square steel hatch: framed, a dark X brace, a small cyan handle near one edge |  |
| sliding_hatch | `block/sliding_hatch.png` | 16x16 | yes | made in code | a sliding steel door panel: horizontal ribs, a thin cyan seam down the middle, hazard stripes on the two side edges |  |
| iris_hatch | `block/iris_hatch.png` | 16x16 | no | made in code | a shut steel iris seen face on: eight curved blades meeting at the middle, in two tones, dark rim, brass corner rivets |  |
| iris_blade | `block/iris_blade.png` | 16x16 | no | made in code | one iris blade, drawn stretched along the blade: steel with a cyan lip at the inner edge and a seam along one side |  |
| hull_frame | `block/hull_frame.png` | 16x16 | yes | made in code | side of a steel I-beam running up the block: flanges at both edges, a row of brass rivets down the web |  |
| hull_frame_end | `block/hull_frame_end.png` | 16x16 | yes | made in code | the end of the same steel I-beam: an I profile on dark steel |  |
| brass_trim_strip_face | `block/brass_trim_strip.png` | 16x16 | yes | made in code | thin brass strips along the four edges and through the middle, a rivet every eight pixels | Made in code: tools/art/plates/make_plates.py. Each strip of the block shows its own two rows or columns. |
| marking_line | `block/marking/line.png` | 16x16 | yes | made in code | the line marking, white where a dye colours it, cut out | Made in code: tools/art/markings/make_markings.py. |
| marking_dashed_line | `block/marking/dashed_line.png` | 16x16 | yes | made in code | the dashed line marking, white where a dye colours it, cut out | Made in code: tools/art/markings/make_markings.py. |
| marking_line_corner | `block/marking/line_corner.png` | 16x16 | yes | made in code | the line corner marking, white where a dye colours it, cut out | Made in code: tools/art/markings/make_markings.py. |
| marking_line_tee | `block/marking/line_tee.png` | 16x16 | yes | made in code | the line tee marking, white where a dye colours it, cut out | Made in code: tools/art/markings/make_markings.py. |
| marking_line_cross | `block/marking/line_cross.png` | 16x16 | yes | made in code | the line cross marking, white where a dye colours it, cut out | Made in code: tools/art/markings/make_markings.py. |
| marking_double_line | `block/marking/double_line.png` | 16x16 | yes | made in code | the double line marking, white where a dye colours it, cut out | Made in code: tools/art/markings/make_markings.py. |
| marking_double_corner | `block/marking/double_corner.png` | 16x16 | yes | made in code | the double corner marking, white where a dye colours it, cut out | Made in code: tools/art/markings/make_markings.py. |
| marking_hazard_stripes | `block/marking/hazard_stripes.png` | 16x16 | yes | made in code | the hazard stripes marking, white where a dye colours it, cut out | Made in code: tools/art/markings/make_markings.py. |
| marking_hazard_corner | `block/marking/hazard_corner.png` | 16x16 | yes | made in code | the hazard corner marking, white where a dye colours it, cut out | Made in code: tools/art/markings/make_markings.py. |
| marking_arrow | `block/marking/arrow.png` | 16x16 | yes | made in code | the arrow marking, white where a dye colours it, cut out | Made in code: tools/art/markings/make_markings.py. |
| marking_arrow_right | `block/marking/arrow_right.png` | 16x16 | yes | made in code | the arrow right marking, white where a dye colours it, cut out | Made in code: tools/art/markings/make_markings.py. |
| marking_arrow_left | `block/marking/arrow_left.png` | 16x16 | yes | made in code | the arrow left marking, white where a dye colours it, cut out | Made in code: tools/art/markings/make_markings.py. |
| marking_arrow_both_ways | `block/marking/arrow_both_ways.png` | 16x16 | yes | made in code | the arrow both ways marking, white where a dye colours it, cut out | Made in code: tools/art/markings/make_markings.py. |
| marking_chevrons | `block/marking/chevrons.png` | 16x16 | yes | made in code | the chevrons marking, white where a dye colours it, cut out | Made in code: tools/art/markings/make_markings.py. |
| marking_caution | `block/marking/caution.png` | 16x16 | yes | made in code | the caution marking, white where a dye colours it, cut out | Made in code: tools/art/markings/make_markings.py. |
| marking_high_voltage | `block/marking/high_voltage.png` | 16x16 | yes | made in code | the high voltage marking, white where a dye colours it, cut out | Made in code: tools/art/markings/make_markings.py. |
| marking_radiation | `block/marking/radiation.png` | 16x16 | yes | made in code | the radiation marking, white where a dye colours it, cut out | Made in code: tools/art/markings/make_markings.py. |
| marking_fire | `block/marking/fire.png` | 16x16 | yes | made in code | the fire marking, white where a dye colours it, cut out | Made in code: tools/art/markings/make_markings.py. |
| marking_moving_parts | `block/marking/moving_parts.png` | 16x16 | yes | made in code | the moving parts marking, white where a dye colours it, cut out | Made in code: tools/art/markings/make_markings.py. |
| marking_landing_circle_1 | `block/marking/landing_circle_1.png` | 16x16 | yes | made in code | the landing circle 1 marking, white where a dye colours it, cut out | Made in code: tools/art/markings/make_markings.py. |
| marking_landing_circle_2 | `block/marking/landing_circle_2.png` | 16x16 | yes | made in code | the landing circle 2 marking, white where a dye colours it, cut out | Made in code: tools/art/markings/make_markings.py. |
| marking_landing_circle_3 | `block/marking/landing_circle_3.png` | 16x16 | yes | made in code | the landing circle 3 marking, white where a dye colours it, cut out | Made in code: tools/art/markings/make_markings.py. |
| marking_landing_circle_4 | `block/marking/landing_circle_4.png` | 16x16 | yes | made in code | the landing circle 4 marking, white where a dye colours it, cut out | Made in code: tools/art/markings/make_markings.py. |
| marking_landing_circle_5 | `block/marking/landing_circle_5.png` | 16x16 | yes | made in code | the landing circle 5 marking, white where a dye colours it, cut out | Made in code: tools/art/markings/make_markings.py. |
| marking_landing_circle_6 | `block/marking/landing_circle_6.png` | 16x16 | yes | made in code | the landing circle 6 marking, white where a dye colours it, cut out | Made in code: tools/art/markings/make_markings.py. |
| marking_landing_circle_7 | `block/marking/landing_circle_7.png` | 16x16 | yes | made in code | the landing circle 7 marking, white where a dye colours it, cut out | Made in code: tools/art/markings/make_markings.py. |
| marking_landing_circle_8 | `block/marking/landing_circle_8.png` | 16x16 | yes | made in code | the landing circle 8 marking, white where a dye colours it, cut out | Made in code: tools/art/markings/make_markings.py. |
| marking_landing_circle_9 | `block/marking/landing_circle_9.png` | 16x16 | yes | made in code | the landing circle 9 marking, white where a dye colours it, cut out | Made in code: tools/art/markings/make_markings.py. |
| marking_0 | `block/marking/0.png` | 16x16 | yes | made in code | the 0 marking, white where a dye colours it, cut out | Made in code: tools/art/markings/make_markings.py. |
| marking_1 | `block/marking/1.png` | 16x16 | yes | made in code | the 1 marking, white where a dye colours it, cut out | Made in code: tools/art/markings/make_markings.py. |
| marking_2 | `block/marking/2.png` | 16x16 | yes | made in code | the 2 marking, white where a dye colours it, cut out | Made in code: tools/art/markings/make_markings.py. |
| marking_3 | `block/marking/3.png` | 16x16 | yes | made in code | the 3 marking, white where a dye colours it, cut out | Made in code: tools/art/markings/make_markings.py. |
| marking_4 | `block/marking/4.png` | 16x16 | yes | made in code | the 4 marking, white where a dye colours it, cut out | Made in code: tools/art/markings/make_markings.py. |
| marking_5 | `block/marking/5.png` | 16x16 | yes | made in code | the 5 marking, white where a dye colours it, cut out | Made in code: tools/art/markings/make_markings.py. |
| marking_6 | `block/marking/6.png` | 16x16 | yes | made in code | the 6 marking, white where a dye colours it, cut out | Made in code: tools/art/markings/make_markings.py. |
| marking_7 | `block/marking/7.png` | 16x16 | yes | made in code | the 7 marking, white where a dye colours it, cut out | Made in code: tools/art/markings/make_markings.py. |
| marking_8 | `block/marking/8.png` | 16x16 | yes | made in code | the 8 marking, white where a dye colours it, cut out | Made in code: tools/art/markings/make_markings.py. |
| marking_9 | `block/marking/9.png` | 16x16 | yes | made in code | the 9 marking, white where a dye colours it, cut out | Made in code: tools/art/markings/make_markings.py. |
| marking_a | `block/marking/a.png` | 16x16 | yes | made in code | the a marking, white where a dye colours it, cut out | Made in code: tools/art/markings/make_markings.py. |
| marking_b | `block/marking/b.png` | 16x16 | yes | made in code | the b marking, white where a dye colours it, cut out | Made in code: tools/art/markings/make_markings.py. |
| marking_c | `block/marking/c.png` | 16x16 | yes | made in code | the c marking, white where a dye colours it, cut out | Made in code: tools/art/markings/make_markings.py. |
| marking_d | `block/marking/d.png` | 16x16 | yes | made in code | the d marking, white where a dye colours it, cut out | Made in code: tools/art/markings/make_markings.py. |
| marking_e | `block/marking/e.png` | 16x16 | yes | made in code | the e marking, white where a dye colours it, cut out | Made in code: tools/art/markings/make_markings.py. |
| marking_f | `block/marking/f.png` | 16x16 | yes | made in code | the f marking, white where a dye colours it, cut out | Made in code: tools/art/markings/make_markings.py. |
| marking_g | `block/marking/g.png` | 16x16 | yes | made in code | the g marking, white where a dye colours it, cut out | Made in code: tools/art/markings/make_markings.py. |
| marking_h | `block/marking/h.png` | 16x16 | yes | made in code | the h marking, white where a dye colours it, cut out | Made in code: tools/art/markings/make_markings.py. |
| marking_i | `block/marking/i.png` | 16x16 | yes | made in code | the i marking, white where a dye colours it, cut out | Made in code: tools/art/markings/make_markings.py. |
| marking_j | `block/marking/j.png` | 16x16 | yes | made in code | the j marking, white where a dye colours it, cut out | Made in code: tools/art/markings/make_markings.py. |
| marking_k | `block/marking/k.png` | 16x16 | yes | made in code | the k marking, white where a dye colours it, cut out | Made in code: tools/art/markings/make_markings.py. |
| marking_l | `block/marking/l.png` | 16x16 | yes | made in code | the l marking, white where a dye colours it, cut out | Made in code: tools/art/markings/make_markings.py. |
| marking_m | `block/marking/m.png` | 16x16 | yes | made in code | the m marking, white where a dye colours it, cut out | Made in code: tools/art/markings/make_markings.py. |
| marking_n | `block/marking/n.png` | 16x16 | yes | made in code | the n marking, white where a dye colours it, cut out | Made in code: tools/art/markings/make_markings.py. |
| marking_o | `block/marking/o.png` | 16x16 | yes | made in code | the o marking, white where a dye colours it, cut out | Made in code: tools/art/markings/make_markings.py. |
| marking_p | `block/marking/p.png` | 16x16 | yes | made in code | the p marking, white where a dye colours it, cut out | Made in code: tools/art/markings/make_markings.py. |
| marking_q | `block/marking/q.png` | 16x16 | yes | made in code | the q marking, white where a dye colours it, cut out | Made in code: tools/art/markings/make_markings.py. |
| marking_r | `block/marking/r.png` | 16x16 | yes | made in code | the r marking, white where a dye colours it, cut out | Made in code: tools/art/markings/make_markings.py. |
| marking_s | `block/marking/s.png` | 16x16 | yes | made in code | the s marking, white where a dye colours it, cut out | Made in code: tools/art/markings/make_markings.py. |
| marking_t | `block/marking/t.png` | 16x16 | yes | made in code | the t marking, white where a dye colours it, cut out | Made in code: tools/art/markings/make_markings.py. |
| marking_u | `block/marking/u.png` | 16x16 | yes | made in code | the u marking, white where a dye colours it, cut out | Made in code: tools/art/markings/make_markings.py. |
| marking_v | `block/marking/v.png` | 16x16 | yes | made in code | the v marking, white where a dye colours it, cut out | Made in code: tools/art/markings/make_markings.py. |
| marking_w | `block/marking/w.png` | 16x16 | yes | made in code | the w marking, white where a dye colours it, cut out | Made in code: tools/art/markings/make_markings.py. |
| marking_x | `block/marking/x.png` | 16x16 | yes | made in code | the x marking, white where a dye colours it, cut out | Made in code: tools/art/markings/make_markings.py. |
| marking_y | `block/marking/y.png` | 16x16 | yes | made in code | the y marking, white where a dye colours it, cut out | Made in code: tools/art/markings/make_markings.py. |
| marking_z | `block/marking/z.png` | 16x16 | yes | made in code | the z marking, white where a dye colours it, cut out | Made in code: tools/art/markings/make_markings.py. |
| copper_trim_strip_face | `block/copper_trim_strip.png` | 16x16 | yes | made in code | the same strips in copper | Made in code: tools/art/plates/make_plates.py. |
| engine_housing | `block/engine_housing.png` | 16x16 | no | made in code | the side of an engine cowling: a heat-stained copper lip at the top, a dark gap, upright cooling ribs, a brass band and a foot | Made in code: tools/art/plates/make_plates.py. The exhaust end is up. |
| engine_housing_end | `block/engine_housing_end.png` | 16x16 | no | made in code | the end of the same cowling: dark plate with a grid of round heads | Made in code: tools/art/plates/make_plates.py. |
| strapped_fuel_tank | `block/strapped_fuel_tank.png` | 16x16 | yes | made in code | a side of a round pale tank, a weld at each end | Made in code: tools/art/plates/make_plates.py. |
| strapped_fuel_tank_end | `block/strapped_fuel_tank_end.png` | 16x16 | no | made in code | the same tank's domed end from its steel lid out | Made in code: tools/art/plates/make_plates.py. |
| strapped_fuel_tank_strap | `block/strapped_fuel_tank_strap.png` | 16x16 | yes | made in code | a brass strap with a bolt | Made in code: tools/art/plates/make_plates.py. |
| engine_bell | `block/engine_bell.png` | 16x16 | yes | made in code | a rocket nozzle's outer wall: upright steel cooling tubes, two texels each | Made in code: tools/art/plates/make_plates.py. |
| engine_bell_inside | `block/engine_bell_inside.png` | 16x16 | yes | made in code | the same tubes burnt near-black, a few stained copper | Made in code: tools/art/plates/make_plates.py. |
| engine_bell_trim | `block/engine_bell_trim.png` | 16x16 | no | made in code | the nozzle's copper lip (top half) and brass hoops (bottom half) | Made in code: tools/art/plates/make_plates.py. |
| engine_bell_mount | `block/engine_bell_mount.png` | 16x16 | yes | made in code | the dark bolted plate the nozzle stands on | Made in code: tools/art/plates/make_plates.py. |
| tube_plate | `block/tube_plate.png` | 16x16 | yes | made in code | the outside of a station tube: pale plates, a seam across the tube and small heads | Made in code: tools/art/plates/make_plates.py. |
| tube_rib | `block/tube_rib.png` | 16x16 | yes | made in code | a rib round a station tube: cool grey metal | Made in code: tools/art/plates/make_plates.py. |
| tube_end | `block/tube_end.png` | 16x16 | yes | made in code | the cut end of a station tube: dark plate with heads | Made in code: tools/art/plates/make_plates.py. |
| tube_lining | `block/tube_lining.png` | 16x16 | yes | made in code | the inside of a station tube: a light grey panel with a groove | Made in code: tools/art/plates/make_plates.py. |
| docking_collar_band | `block/docking_collar_band.png` | 16x16 | yes | made in code | the brass band and the box of a docking collar | Made in code: tools/art/plates/make_plates.py. |
| docking_collar_latch | `block/docking_collar_latch.png` | 16x16 | yes | made in code | a docking collar's latch: yellow and black stripes | Made in code: tools/art/plates/make_plates.py. |
| solar_wing_cells | `block/solar_wing_cells.png` | 16x16 | yes | made in code | two sheets of a solar wing: blue cells between steel hinges | Made in code: tools/art/plates/make_plates.py. |
| solar_wing_back | `block/solar_wing_back.png` | 16x16 | yes | made in code | the backs of those sheets: grey metal with two ribs | Made in code: tools/art/plates/make_plates.py. |
| solar_wing_root | `block/solar_wing_root.png` | 16x16 | no | made in code | the brass housing a solar wing folds into | Made in code: tools/art/plates/make_plates.py. |
| hull_vent_slat | `block/hull_vent_slat.png` | 16x16 | yes | made in code | a grey steel louvre, lit along its upper edge, a dark joint every eight pixels | Made in code: tools/art/plates/make_plates.py. |
| hull_vent_well | `block/hull_vent_well.png` | 16x16 | yes | made in code | the dark duct behind the louvres, a faint mesh | Made in code: tools/art/plates/make_plates.py. |
| registry_plate_rim | `block/registry_plate_rim.png` | 16x16 | yes | made in code | a brass rim, a rivet every eight pixels | Made in code: tools/art/plates/make_plates.py. |
| registry_plate_field | `block/registry_plate_field.png` | 16x16 | yes | made in code | near-black metal with a faint grain, behind lit letters | Made in code: tools/art/plates/make_plates.py. |
| hangar_cradle_deck | `block/hangar_cradle_deck.png` | 16x16 | yes | made in code | a plain andesite plate with worn edges, the top of the deck | Made in code: tools/art/plates/make_plates.py. |
| hangar_cradle_side | `block/hangar_cradle_side.png` | 16x16 | yes | made in code | the side of the deck, a brass strip between andesite lips | Made in code: tools/art/plates/make_plates.py. |
| hangar_cradle_rim | `block/hangar_cradle_rim.png` | 16x16 | yes | made in code | the hazard curb at the edge of a pad | Made in code: tools/art/plates/make_plates.py. |
| hangar_cradle_rail | `block/hangar_cradle_rail.png` | 16x16 | yes | made in code | a brass rail with a dark rubber top | Made in code: tools/art/plates/make_plates.py. |
| hangar_cradle_lamp | `block/hangar_cradle_lamp.png` | 16x16 | no | made in code | four lamp colours side by side: off, ready, moving, parked | Made in code: tools/art/plates/make_plates.py. |
| poster_gap | `block/poster_gap.png` | 32x32 | no | made in code | the sign MIND THE GAP, a foot over a gap | Made in code: tools/art/pictures/make_pictures.py. |
| poster_planet | `block/poster_planet.png` | 32x32 | no | made in code | a ringed planet | Made in code: tools/art/pictures/make_pictures.py. |
| poster_hold | `block/poster_hold.png` | 32x32 | no | made in code | HOLD ON, a hand on a rail | Made in code: tools/art/pictures/make_pictures.py. |
| poster_greens | `block/poster_greens.png` | 32x32 | no | made in code | GROW GREEN, a leafy head | Made in code: tools/art/pictures/make_pictures.py. |
| poster_seals | `block/poster_seals.png` | 32x32 | no | made in code | CHECK SEALS, a porthole | Made in code: tools/art/pictures/make_pictures.py. |
| poster_comet | `block/poster_comet.png` | 32x32 | no | made in code | a comet over hills | Made in code: tools/art/pictures/make_pictures.py. |
| poster_quiet | `block/poster_quiet.png` | 32x32 | no | made in code | QUIET, a crescent moon | Made in code: tools/art/pictures/make_pictures.py. |
| poster_up | `block/poster_up.png` | 32x32 | no | made in code | THIS WAY UP, an arrow | Made in code: tools/art/pictures/make_pictures.py. |
| poster_back | `block/poster_back.png` | 16x16 | no | made in code | the plain paper of a poster's back and edges | Made in code: tools/art/pictures/make_pictures.py. |
| wall_screen_orbits | `screen/orbits.png` | 96x64 | no | made in code | moons on their rings round a teal planet | Made in code: tools/art/pictures/make_pictures.py. Shown by a Wall Screen, cut from the middle to its shape. |
| wall_screen_waves | `screen/waves.png` | 96x64 | no | made in code | still layered waves under a pale moon | Made in code: tools/art/pictures/make_pictures.py. Shown by a Wall Screen, cut from the middle to its shape. |
| wall_screen_stars | `screen/stars.png` | 96x64 | no | made in code | a violet band of stars | Made in code: tools/art/pictures/make_pictures.py. Shown by a Wall Screen, cut from the middle to its shape. |
| wall_screen_dawn | `screen/dawn.png` | 96x64 | no | made in code | the sun over a planet's edge | Made in code: tools/art/pictures/make_pictures.py. Shown by a Wall Screen, cut from the middle to its shape. |
| wall_screen_chart | `screen/chart.png` | 96x64 | no | made in code | a contour chart with a course across it | Made in code: tools/art/pictures/make_pictures.py. Shown by a Wall Screen, cut from the middle to its shape. |
| wall_screen (item) | `item/wall_screen.png` | 16x16 | no | made in code | a thin screen with the orbits in small | Made in code: tools/art/pictures/make_pictures.py. |
| deck_railing | `block/deck_railing.png` | 16x16 | yes | made in code | dark steel railing posts, lit on the left, with a lighter lower rail | Made in code: tools/art/plates/make_plates.py. |
| hull_rungs | `block/hull_rungs.png` | 16x16 | yes | made in code | worn steel rungs with a yellow grip in the middle | Made in code: tools/art/plates/make_plates.py. |
| hull_grille | `block/hull_grille.png` | 16x16 | no | made in code | a framed panel of steel bars, open between them | Made in code: tools/art/plates/make_plates.py. |
| hull_pipe | `block/hull_pipe.png` | 16x16 | no | made in code | copper pipe: its barrel at the left, a joint face, a collar edge and the dark open end | Made in code: tools/art/plates/make_plates.py. Each part of the model takes its own patch. |
| hull_truss | `block/hull_truss.png` | 16x16 | yes | made in code | an open steel lattice: a square frame with an X of struts, brass rivets at the corners; cutout, open between the struts |  |
| gravity_generator_face | `block/gravity_generator_face.png` | 16x16 | no | made in code | the emitter face of a gravity generator: a dark steel ring around a deep violet lens, unlit, four brass clamps at the edges |  |
| gravity_generator_face_lit | `block/gravity_generator_face_lit.png` | 16x16 | no | made in code | the same emitter face running: the violet lens glowing bright with a soft pale-violet ring around it |  |
| gravity_generator_side | `block/gravity_generator_side.png` | 16x16 | no | made in code | side of a heavy steel machine casing with a band of violet coil windings across the middle |  |
| gravity_generator_back | `block/gravity_generator_back.png` | 16x16 | no | made in code | the plain steel back plate of the same casing, four bolts, where it is fixed to a floor or wall |  |
| artificial_mass | `block/artificial_mass.png` | 16x16 | no | made in code | a heavy dark steel cube casing with a dense core seen through a round violet-black window, unlit, brass corner clamps |  |
| artificial_mass_lit | `block/artificial_mass_lit.png` | 16x16 | no | made in code | the same casing running: the window glows deep violet with a pale ring, as if something very heavy sits inside |  |
| hull_lamp | `block/hull_lamp.png` | 16x16 | yes | made in code | a ship lamp, dark: steel frame with brass corner rivets around a dim plum-grey glass panel |  |
| hull_lamp_on | `block/hull_lamp_on.png` | 16x16 | yes | made in code | the same ship lamp lit: the panel glows pale cyan-white |  |
| wired_hull_plate | `block/wired_hull_plate.png` | 16x16 | yes | made in code | the Hull Plate with a glowing cyan cable in a channel across the middle |  |
| wired_hull_plate_end | `block/wired_hull_plate_end.png` | 16x16 | yes | made in code | the Hull Plate with a round copper socket in the middle: the top and foot of the wired plate |  |
| wired_conduit | `block/wired_conduit.png` | 16x16 | yes | made in code | dark hull plating with a copper wire crossed on it, bright at the middle: it is wrapped on the post and the arms of the conduit |  |
| light_cover_frame | `block/light_cover_frame.png` | 16x16 | no | made in code | an open square frame of pale light alloy round a dark well, a thin cross brace and a small copper hub in the middle: a bare frame that waits for a cover |  |
| cover_frame | `block/cover_frame.png` | 16x16 | no | made in code | the same open frame in the Hull Plate's steel |  |
| armored_cover_frame | `block/armored_cover_frame.png` | 16x16 | no | made in code | the same open frame in the Armored Plate's dark steel |  |
| storage_link_cable | `block/storage_link_cable.png` | 16x16 | yes | made in code | a dark steel braided cable, cyan strands crossing diagonally over a steel base, edged in darker steel: it is wrapped on the post and the arms of the Storage Link Cable |  |
| storage_label | `block/storage_label.png` | 16x16 | no | made in code | a dark steel plate with a thin cyan rim and a darker square in the middle where the filter item is drawn: the face of the Storage Label |  |
| storage_label_overflow | `block/storage_label_overflow.png` | 16x16 | no | made in code | the same dark steel plate with a brass rim: the face of a Storage Label marked as an overflow |  |
| hull_battery | `block/hull_battery.png` | 16x16 | no | made in code | a dark hull block with a recessed frame holding three upright brass cells and a green charge bar along its foot, the same on every face |  |
| jump_drive | `block/jump_drive.png` | 16x16 | no | made in code | a dark hull block with a recessed square frame round a violet ring and a white-hot core, the same on every face |  |
| light_strip | `block/light_strip.png` | 16x16 | yes | made in code | a thin ship light panel, dark: steel plate with a dim band across the middle |  |
| nav_light | `block/nav_light.png` | 16x16 | yes | made in code | a Nav Light's glass, dark and white, for a dye to colour |  |
| nav_light_on | `block/nav_light_on.png` | 16x16 | yes | made in code | a Nav Light's glass, lit and white, for a dye to colour |  |
| nav_light_flash | `block/nav_light_flash.png` | 16x16 | yes | made in code | a Nav Light's glass flashing: two frames, dark and lit |  |
| alarm_light | `block/alarm_light.png` | 16x16 | yes | made in code | an Alarm Light's glass, dark and white, for a dye to colour |  |
| alarm_light_on | `block/alarm_light_on.png` | 16x16 | yes | made in code | an Alarm Light's glass, lit and white: four frames, the beam going round |  |
| nav_light_foot | `block/nav_light_foot.png` | 16x16 | yes | made in code | a Nav Light's andesite foot, with its brass collar in the corner |  |
| light_strip_on | `block/light_strip_on.png` | 16x16 | yes | made in code | the same light panel lit: the band glows pale cyan-white |  |
| pylon_stone | `block/pylon_stone.png` | 16x16 | yes | made in code | pale grey stone banded with thin lines of cold blue metal, the body of a tall pylon |  |
| shield_pylon | `block/shield_pylon.png` | 16x16 | no | made in code | pale grey stone with a shaft socket at its middle and a ring of cold blue metal |  |
| paint_fugitive_rust | `block/paint_fugitive_rust.png` | 16x16 | yes | made in code | pitted rust brown metal plates, a hull paint |  |
| paint_ark_white | `block/paint_ark_white.png` | 16x16 | yes | made in code | clean pale panels with thin seams, a hull paint |  |
| paint_mind_black | `block/paint_mind_black.png` | 16x16 | yes | made in code | near black casing with thin blue lines, a hull paint |  |
| paint_hazard_stripes | `block/paint_hazard_stripes.png` | 16x16 | yes | made in code | diagonal yellow and black hazard stripes, a hull paint |  |
| cargo_railgun | `block/cargo_railgun.png` | 16x16 | yes | made in code | blue-grey steel housing with two long copper rails and a square muzzle |  |
| railgun_catcher | `block/railgun_catcher.png` | 16x16 | yes | made in code | amber-grey steel housing with a wide padded square throat |  |
| probe_capsule | `block/probe_capsule.png` | 16x16 | yes | made in code | scorched pale metal plating of a landing pod |  |
| probe_launcher | `block/probe_launcher.png` | 16x16 | yes | made in code | dark steel housing with a round barrel mouth at the centre |  |
| relic_hull | `block/relic_hull.png` | 16x16 | yes | made in code | pitted grey ship hull plate, old rivets, scorched and streaked with rust, plain |  |
| relic_hull_plain | `block/relic_hull_plain.png` | 16x16 | yes | made in code | the same pitted grey ship hull plate with no rust, three blocks in six of a wreck |  |
| relic_hull_worn | `block/relic_hull_worn.png` | 16x16 | yes | made in code | the same pitted grey ship hull plate, darker with stains |  |
| relic_hull_patched | `block/relic_hull_patched.png` | 16x16 | yes | made in code | the same pitted grey ship hull plate with a small riveted patch over it |  |
| relic_seat | `block/relic_seat.png` | 16x16 | yes | made in code | worn brown seat cushion, cracked, with a grey metal frame |  |
| relic_casing | `block/relic_casing.png` | 16x16 | yes | made in code | smooth black machine casing with thin dim blue lines |  |
| relic_array | `block/relic_array.png` | 16x16 | yes | made in code | dark grid of small dead sensor lenses, faint teal |  |
| engine_assembly | `block/engine_assembly.png` | 16x16 | yes | made in code | heavy grey engine housing with a scorched copper turbine ring in the middle |  |
| reactor_housing | `block/reactor_housing.png` | 16x16 | yes | made in code | thick dark green reactor casing with a dim glowing core slot, warning stripes |  |
| cargo_crane | `block/cargo_crane.png` | 16x16 | yes | made in code | yellow steel crane lattice with diagonal struts, heavy and dented |  |
| relic_smashed_instruments | `block/relic_smashed_instruments.png` | 16x16 | yes | made in code | a console of cracked dials and dead screens, glass scattered |  |
| relic_pod_cradle | `block/relic_pod_cradle.png` | 16x16 | yes | made in code | an empty escape-pod cradle: clamps open, a dark round socket |  |
| relic_cargo_rack | `block/relic_cargo_rack.png` | 16x16 | yes | made in code | a metal cargo rack, a few crates strapped, most shelves bare |  |
| relic_crossed_chart | `block/relic_crossed_chart.png` | 16x16 | yes | made in code | a pale star chart on a panel, worlds circled and crossed out in red |  |
| wreck_nav_light | `block/wreck_nav_light.png` | 16x16 | yes | made in code | a green nav lens in a scorched housing, blinking: two frames, dim and lit |  |
| wreck_emergency_light | `block/wreck_emergency_light.png` | 16x16 | yes | made in code | a red emergency lens behind a cracked grille, glowing steady |  |
| wreck_sparks | `block/wreck_sparks.png` | 16x16 | yes | made in code | a torn panel with burnt cables, a few bright yellow sparks |  |
| wreck_door | `block/wreck_door.png` | 16x16 | no | made in code | a sealed door from outside: scorched hull plate in two halves with a dark seam between them, a dead red lamp across the seam |  |
| wreck_door_inside | `block/wreck_door_inside.png` | 16x16 | no | made in code | the same door from inside: the seam, and a worn brass pull bar on each half |  |
| relic_locker | `block/relic_locker.png` | 16x16 | yes | made in code | rust orange metal locker door with a heavy latch |  |
| relic_core | `block/relic_core.png` | 16x16 | yes | made in code | dark housing with a faintly glowing cyan crystal core in the middle |  |
| monolith_stone | `block/monolith_stone.png` | 16x16 | yes | made in code | smooth black stone with a faint vertical grain, plain, the body of a tall monolith |  |
| data_monolith | `block/data_monolith.png` | 16x16 | no | made in code | smooth black glassy stone with faint carved lines of data running up it |  |
| data_monolith_lit | `block/data_monolith_lit.png` | 16x16 | no | made in code | the same black stone with its carved lines glowing soft violet |  |
| spinner_side | `block/spinner_side.png` | 16x16 | no | made in code | machine side: brass casing with a spinning spool of black thread visible | Wants a real model: RD 3D blocky, Minecraft Java export. Leave the shaft hole on both ends; the spool could spin later (GeckoLib). |
| spinner_end | `block/spinner_end.png` | 16x16 | no | made in code | machine end face: brass casing with a shaft hole in the middle |  |
| asteroid_coal_ore | `block/asteroid_coal_ore.png` | 16x16 | yes | made in code | dark grey asteroid rock with embedded black coal lumps | An ore inside asteroid rock: it tiles like the rock around it. |
| asteroid_copper_ore | `block/asteroid_copper_ore.png` | 16x16 | yes | made in code | dark grey asteroid rock with embedded orange and green copper lumps | An ore inside asteroid rock: it tiles like the rock around it. |
| asteroid_gold_ore | `block/asteroid_gold_ore.png` | 16x16 | yes | made in code | dark grey asteroid rock with embedded bright gold nuggets | An ore inside asteroid rock: it tiles like the rock around it. |
| asteroid_iron_ore | `block/asteroid_iron_ore.png` | 16x16 | yes | made in code | dark grey asteroid rock with embedded pale tan iron ore lumps | An ore inside asteroid rock: it tiles like the rock around it. |
| asteroid_lead_ore | `block/asteroid_lead_ore.png` | 16x16 | yes | made in code | dark grey asteroid rock with embedded dull blue-grey lead nuggets | An ore inside asteroid rock: it tiles like the rock around it. |
| asteroid_lithium_ore | `block/asteroid_lithium_ore.png` | 16x16 | yes | made in code | dark grey asteroid rock with embedded pale pink-white lithium crystals | An ore inside asteroid rock: it tiles like the rock around it. |
| asteroid_nickel_ore | `block/asteroid_nickel_ore.png` | 16x16 | yes | made in code | dark grey asteroid rock with embedded pale yellow-green nickel grains | An ore inside asteroid rock: it tiles like the rock around it. |
| asteroid_platinum_ore | `block/asteroid_platinum_ore.png` | 16x16 | yes | made in code | dark grey asteroid rock with embedded bright silver-white platinum nuggets | An ore inside asteroid rock: it tiles like the rock around it. |
| asteroid_quartz_ore | `block/asteroid_quartz_ore.png` | 16x16 | yes | made in code | dark grey asteroid rock with embedded white quartz crystals | An ore inside asteroid rock: it tiles like the rock around it. |
| asteroid_redstone_ore | `block/asteroid_redstone_ore.png` | 16x16 | yes | made in code | dark grey asteroid rock with embedded glowing red redstone specks | An ore inside asteroid rock: it tiles like the rock around it. |
| asteroid_void_alloy_ore | `block/asteroid_void_alloy_ore.png` | 16x16 | yes | made in code | dark grey asteroid rock with embedded dark violet crystals with a faint glow | An ore inside asteroid rock: it tiles like the rock around it. |
| asteroid_zinc_ore | `block/asteroid_zinc_ore.png` | 16x16 | yes | made in code | dark grey asteroid rock with embedded pale blue-green zinc lumps | An ore inside asteroid rock: it tiles like the rock around it. |
| rich_asteroid_silicate | `block/rich_asteroid_silicate.png` | 16x16 | yes | made in code | sandy tan space rock packed with bright crystal clusters of the same colour | A rich vein: a denser, brighter cousin of asteroid_silicate. |
| rich_asteroid_ice | `block/rich_asteroid_ice.png` | 16x16 | yes | made in code | pale cyan space rock packed with bright crystal clusters of the same colour | A rich vein: a denser, brighter cousin of asteroid_ice. |
| rich_asteroid_carbon | `block/rich_asteroid_carbon.png` | 16x16 | yes | made in code | dark grey-violet space rock packed with bright crystal clusters of the same colour | A rich vein: a denser, brighter cousin of asteroid_carbon. |
| rich_asteroid_metallic | `block/rich_asteroid_metallic.png` | 16x16 | yes | made in code | silver-grey space rock packed with bright crystal clusters of the same colour | A rich vein: a denser, brighter cousin of asteroid_metallic. |
| crystal_silicate | `block/crystal_silicate.png` | 16x16 | no | made in code | a small cluster of glowing pale grey-white crystal spikes on a clear background | Drawn as a cross (two crossed planes), like an amethyst cluster; the item uses the same texture flat. |
| crystal_ice | `block/crystal_ice.png` | 16x16 | no | made in code | a small cluster of glowing icy blue crystal spikes on a clear background | Drawn as a cross (two crossed planes), like an amethyst cluster; the item uses the same texture flat. |
| crystal_carbon | `block/crystal_carbon.png` | 16x16 | no | made in code | a small cluster of glowing violet crystal spikes on a clear background | Drawn as a cross (two crossed planes), like an amethyst cluster; the item uses the same texture flat. |
| crystal_metallic | `block/crystal_metallic.png` | 16x16 | no | made in code | a small cluster of glowing amber orange crystal spikes on a clear background | Drawn as a cross (two crossed planes), like an amethyst cluster; the item uses the same texture flat. |
| dense_core | `block/dense_core.png` | 16x16 | yes | made in code | very dark violet-black compressed rock with a faint glowing violet seam, heavy and smooth | The heavy heart of a big asteroid; it glows a little. |
| repair_bay | `block/repair_bay.png` | 16x16 | no | made in code | repair bay controller: orange-tinted steel panel with a wrench emblem and a small status light |  |
| repair_bay_frame | `block/repair_bay_frame.png` | 16x16 | no | made in code | repair bay frame: orange-tinted open steel girder |  |
| asteroid_tug_face | `block/asteroid_tug_face.png` | 16x16 | no | made in code | asteroid tug face: rust-tinted steel collar with heavy grapple jaws |  |
| asteroid_tug_side | `block/asteroid_tug_side.png` | 16x16 | no | made in code | rust-tinted steel casing with a hazard band |  |
| asteroid_tug_back | `block/asteroid_tug_back.png` | 16x16 | no | made in code | rust-tinted steel back plate with four bolts |  |
| kinetic_drive_base_side | `block/kinetic_drive_base_side.png` | 16x16 | no | made in code | andesite casing with a brass gear housing |  |
| kinetic_drive_base_end | `block/kinetic_drive_base_end.png` | 16x16 | no | made in code | andesite casing with a shaft hole in the middle |  |
| launch_controller_front | `block/launch_controller_front.png` | 16x16 | no | made in code | control panel with a small screen and a red launch button |  |
| launch_controller_side | `block/launch_controller_side.png` | 16x16 | no | made in code | steel casing with a cable conduit |  |
| launch_controller_top | `block/launch_controller_top.png` | 16x16 | no | made in code | steel top plate with vents |  |
| magnetic_barrel_nozzle | `block/magnetic_barrel_nozzle.png` | 16x16 | no | made in code | end of a magnetic launch barrel: copper rings around a dark bore |  |
| payload_chamber | `block/payload_chamber.png` | 16x16 | no | made in code | steel chamber casing with a hatch and copper coil bands |  |
| solar_panel_top | `block/solar_panel_top.png` | 16x16 | no | made in code | flat solar panel face: dark blue cells in a grey grid with a light frame |  |
| solar_panel_side | `block/solar_panel_side.png` | 16x16 | no | made in code | thin grey metal panel frame, half a block high |  |
| solar_panel_bottom | `block/solar_panel_bottom.png` | 16x16 | no | made in code | underside of a solar panel: plain grey plate |  |
| swarm_dish_top | `block/swarm_dish_top.png` | 16x16 | no | made in code | top of a swarm dish: a shallow silver receiving dish with a gold focus at its middle, catching beamed light |  |
| swarm_dish_side | `block/swarm_dish_side.png` | 16x16 | no | made in code | thin steel dish mount, half a block high, with a faint gold seam |  |
| swarm_dish_bottom | `block/swarm_dish_bottom.png` | 16x16 | no | made in code | underside of a swarm dish: plain steel plate with a ring of bolts |  |
| station_core_side | `block/station_core_side.png` | 16x16 | no | made in code | steel station core casing with a glowing cyan band and corner rivets |  |
| station_core_top | `block/station_core_top.png` | 16x16 | no | made in code | top of the station core: a round cyan-lit hub |  |
| station_core_bottom | `block/station_core_bottom.png` | 16x16 | no | made in code | bottom of the station core: plain steel with a ring of bolts |  |
| air_vent | `block/air_vent.png` | 32x32 | no | made in code (model kit) | an air vent: a square frame, a brass collar, louvres over a dark duct | Change the spec in tools/art/models/specs/block, not the picture. |
| air_vent_particle | `block/air_vent_particle.png` | 16x16 | no | made in code (model kit) | the metal of the break dust of air_vent | Change the spec in tools/art/models/specs/block, not the picture. |
| airlock_panel | `block/airlock_panel.png` | 32x32 | no | made in code (model kit) | painted by the model kit with its model | Change the spec in tools/art/models/specs/block, not the picture. |
| airlock_panel_particle | `block/airlock_panel_particle.png` | 16x16 | no | made in code (model kit) | the metal of the break dust of airlock_panel | Change the spec in tools/art/models/specs/block, not the picture. |
| airlock_panel_across | `block/airlock_panel_across.png` | 32x32 | no | made in code (model kit) | painted by the model kit with its model | Change the spec in tools/art/models/specs/block, not the picture. |
| airlock_panel_across_particle | `block/airlock_panel_across_particle.png` | 16x16 | no | made in code (model kit) | the metal of the break dust of airlock_panel_across | Change the spec in tools/art/models/specs/block, not the picture. |
| airlock_panel_cycling | `block/airlock_panel_cycling.png` | 32x32 | no | made in code (model kit) | painted by the model kit with its model | Change the spec in tools/art/models/specs/block, not the picture. |
| airlock_panel_cycling_particle | `block/airlock_panel_cycling_particle.png` | 16x16 | no | made in code (model kit) | the metal of the break dust of airlock_panel_cycling | Change the spec in tools/art/models/specs/block, not the picture. |
| airlock_panel_cycling_across | `block/airlock_panel_cycling_across.png` | 32x32 | no | made in code (model kit) | painted by the model kit with its model | Change the spec in tools/art/models/specs/block, not the picture. |
| airlock_panel_cycling_across_particle | `block/airlock_panel_cycling_across_particle.png` | 16x16 | no | made in code (model kit) | the metal of the break dust of airlock_panel_cycling_across | Change the spec in tools/art/models/specs/block, not the picture. |
| airlock_panel_held | `block/airlock_panel_held.png` | 32x32 | no | made in code (model kit) | painted by the model kit with its model | Change the spec in tools/art/models/specs/block, not the picture. |
| airlock_panel_held_particle | `block/airlock_panel_held_particle.png` | 16x16 | no | made in code (model kit) | the metal of the break dust of airlock_panel_held | Change the spec in tools/art/models/specs/block, not the picture. |
| airlock_panel_held_across | `block/airlock_panel_held_across.png` | 32x32 | no | made in code (model kit) | painted by the model kit with its model | Change the spec in tools/art/models/specs/block, not the picture. |
| airlock_panel_held_across_particle | `block/airlock_panel_held_across_particle.png` | 16x16 | no | made in code (model kit) | the metal of the break dust of airlock_panel_held_across | Change the spec in tools/art/models/specs/block, not the picture. |
| airlock_panel_ready | `block/airlock_panel_ready.png` | 32x32 | no | made in code (model kit) | painted by the model kit with its model | Change the spec in tools/art/models/specs/block, not the picture. |
| airlock_panel_ready_particle | `block/airlock_panel_ready_particle.png` | 16x16 | no | made in code (model kit) | the metal of the break dust of airlock_panel_ready | Change the spec in tools/art/models/specs/block, not the picture. |
| airlock_panel_ready_across | `block/airlock_panel_ready_across.png` | 32x32 | no | made in code (model kit) | painted by the model kit with its model | Change the spec in tools/art/models/specs/block, not the picture. |
| airlock_panel_ready_across_particle | `block/airlock_panel_ready_across_particle.png` | 16x16 | no | made in code (model kit) | the metal of the break dust of airlock_panel_ready_across | Change the spec in tools/art/models/specs/block, not the picture. |
| alarm_panel | `block/alarm_panel.png` | 32x32 | no | made in code (model kit) | painted by the model kit with its model | Change the spec in tools/art/models/specs/block, not the picture. |
| alarm_panel_particle | `block/alarm_panel_particle.png` | 16x16 | no | made in code (model kit) | the metal of the break dust of alarm_panel | Change the spec in tools/art/models/specs/block, not the picture. |
| alarm_panel_across | `block/alarm_panel_across.png` | 32x32 | no | made in code (model kit) | painted by the model kit with its model | Change the spec in tools/art/models/specs/block, not the picture. |
| alarm_panel_across_particle | `block/alarm_panel_across_particle.png` | 16x16 | no | made in code (model kit) | the metal of the break dust of alarm_panel_across | Change the spec in tools/art/models/specs/block, not the picture. |
| alarm_panel_on | `block/alarm_panel_on.png` | 32x32 | no | made in code (model kit) | painted by the model kit with its model | Change the spec in tools/art/models/specs/block, not the picture. |
| alarm_panel_on_particle | `block/alarm_panel_on_particle.png` | 16x16 | no | made in code (model kit) | the metal of the break dust of alarm_panel_on | Change the spec in tools/art/models/specs/block, not the picture. |
| alarm_panel_on_across | `block/alarm_panel_on_across.png` | 32x32 | no | made in code (model kit) | painted by the model kit with its model | Change the spec in tools/art/models/specs/block, not the picture. |
| alarm_panel_on_across_particle | `block/alarm_panel_on_across_particle.png` | 16x16 | no | made in code (model kit) | the metal of the break dust of alarm_panel_on_across | Change the spec in tools/art/models/specs/block, not the picture. |
| antenna_dish | `block/antenna_dish.png` | 32x32 | no | made in code (model kit) | painted by the model kit with its model | Change the spec in tools/art/models/specs/block, not the picture. |
| antenna_dish_particle | `block/antenna_dish_particle.png` | 16x16 | no | made in code (model kit) | the metal of the break dust of antenna_dish | Change the spec in tools/art/models/specs/block, not the picture. |
| antenna_dish_across | `block/antenna_dish_across.png` | 32x32 | no | made in code (model kit) | painted by the model kit with its model | Change the spec in tools/art/models/specs/block, not the picture. |
| antenna_dish_across_particle | `block/antenna_dish_across_particle.png` | 16x16 | no | made in code (model kit) | the metal of the break dust of antenna_dish_across | Change the spec in tools/art/models/specs/block, not the picture. |
| antenna_mast | `block/antenna_mast.png` | 16x16 | no | made in code (model kit) | painted by the model kit with its model | Change the spec in tools/art/models/specs/block, not the picture. |
| antenna_mast_particle | `block/antenna_mast_particle.png` | 16x16 | no | made in code (model kit) | the metal of the break dust of antenna_mast | Change the spec in tools/art/models/specs/block, not the picture. |
| antenna_mast_end | `block/antenna_mast_end.png` | 16x16 | no | made in code (model kit) | painted by the model kit with its model | Change the spec in tools/art/models/specs/block, not the picture. |
| antenna_mast_end_particle | `block/antenna_mast_end_particle.png` | 16x16 | no | made in code (model kit) | the metal of the break dust of antenna_mast_end | Change the spec in tools/art/models/specs/block, not the picture. |
| bridge_console | `block/bridge_console.png` | 64x64 | no | made in code (model kit) | a console desk: keys and lamps on the slope, a screen at the back | Change the spec in tools/art/models/specs/block, not the picture. |
| bridge_console_particle | `block/bridge_console_particle.png` | 16x16 | no | made in code (model kit) | the metal of the break dust of bridge_console | Change the spec in tools/art/models/specs/block, not the picture. |
| bunk | `block/bunk.png` | 64x64 | no | made in code (model kit) | painted by the model kit with its model | Change the spec in tools/art/models/specs/block, not the picture. |
| bunk_particle | `block/bunk_particle.png` | 16x16 | no | made in code (model kit) | the metal of the break dust of bunk | Change the spec in tools/art/models/specs/block, not the picture. |
| bunk_head | `block/bunk_head.png` | 64x64 | no | made in code (model kit) | painted by the model kit with its model | Change the spec in tools/art/models/specs/block, not the picture. |
| bunk_head_particle | `block/bunk_head_particle.png` | 16x16 | no | made in code (model kit) | the metal of the break dust of bunk_head | Change the spec in tools/art/models/specs/block, not the picture. |
| cable_reel | `block/cable_reel.png` | 32x32 | no | made in code (model kit) | painted by the model kit with its model | Change the spec in tools/art/models/specs/block, not the picture. |
| cable_reel_particle | `block/cable_reel_particle.png` | 16x16 | no | made in code (model kit) | the metal of the break dust of cable_reel | Change the spec in tools/art/models/specs/block, not the picture. |
| cable_reel_across | `block/cable_reel_across.png` | 32x32 | no | made in code (model kit) | painted by the model kit with its model | Change the spec in tools/art/models/specs/block, not the picture. |
| cable_reel_across_particle | `block/cable_reel_across_particle.png` | 16x16 | no | made in code (model kit) | the metal of the break dust of cable_reel_across | Change the spec in tools/art/models/specs/block, not the picture. |
| cable_tray | `block/cable_tray.png` | 32x32 | no | made in code (model kit) | painted by the model kit with its model | Change the spec in tools/art/models/specs/block, not the picture. |
| cable_tray_particle | `block/cable_tray_particle.png` | 16x16 | no | made in code (model kit) | the metal of the break dust of cable_tray | Change the spec in tools/art/models/specs/block, not the picture. |
| cable_tray_across | `block/cable_tray_across.png` | 32x32 | no | made in code (model kit) | painted by the model kit with its model | Change the spec in tools/art/models/specs/block, not the picture. |
| cable_tray_across_particle | `block/cable_tray_across_particle.png` | 16x16 | no | made in code (model kit) | the metal of the break dust of cable_tray_across | Change the spec in tools/art/models/specs/block, not the picture. |
| cargo_crate | `block/cargo_crate.png` | 32x32 | no | made in code (model kit) | a strapped freight crate | Change the spec in tools/art/models/specs/block, not the picture. |
| cargo_crate_particle | `block/cargo_crate_particle.png` | 16x16 | no | made in code (model kit) | the metal of the break dust of cargo_crate | Change the spec in tools/art/models/specs/block, not the picture. |
| cargo_net | `block/cargo_net.png` | 32x32 | no | made in code (model kit) | painted by the model kit with its model | Change the spec in tools/art/models/specs/block, not the picture. |
| cargo_net_particle | `block/cargo_net_particle.png` | 16x16 | no | made in code (model kit) | the metal of the break dust of cargo_net | Change the spec in tools/art/models/specs/block, not the picture. |
| cargo_net_across | `block/cargo_net_across.png` | 32x32 | no | made in code (model kit) | painted by the model kit with its model | Change the spec in tools/art/models/specs/block, not the picture. |
| cargo_net_across_particle | `block/cargo_net_across_particle.png` | 16x16 | no | made in code (model kit) | the metal of the break dust of cargo_net_across | Change the spec in tools/art/models/specs/block, not the picture. |
| chemical_thruster | `block/chemical_thruster.png` | 64x64 | no | made in code (model kit) | the heavy ship engine: a square mount with a shaft socket in its back, a banded iron combustion chamber fed by two bent copper pipes, a deep stepped copper bell with an ember throat | Change the spec in tools/art/models/specs/block, not the picture. Nozzle +Y, back y 0; the bell ends at y 17 |
| chemical_thruster_particle | `block/chemical_thruster_particle.png` | 16x16 | no | made in code (model kit) | the metal of the break dust of chemical_thruster | Change the spec in tools/art/models/specs/block, not the picture. |
| cloud_siphon | `block/cloud_siphon.png` | 64x64 | no | made in code (model kit) | a dust vacuum: two wide copper horns on +X and -X, each a deep funnel from a bright lip down to a dark throat with a fan in it, on a ribbed andesite filter drum; a brass cyclone cap on top, a dust drawer below | Change the spec in tools/art/models/specs/block, not the picture. Shaft along Z through a copper bearing at both ends |
| cloud_siphon_particle | `block/cloud_siphon_particle.png` | 16x16 | no | made in code (model kit) | the metal of the break dust of cloud_siphon | Change the spec in tools/art/models/specs/block, not the picture. |
| container_latch | `block/container_latch.png` | 32x32 | no | made in code (model kit) | painted by the model kit with its model | Change the spec in tools/art/models/specs/block, not the picture. |
| container_latch_particle | `block/container_latch_particle.png` | 16x16 | no | made in code (model kit) | the metal of the break dust of container_latch | Change the spec in tools/art/models/specs/block, not the picture. |
| container_latch_across | `block/container_latch_across.png` | 16x16 | no | made in code (model kit) | painted by the model kit with its model | Change the spec in tools/art/models/specs/block, not the picture. |
| container_latch_across_particle | `block/container_latch_across_particle.png` | 16x16 | no | made in code (model kit) | the metal of the break dust of container_latch_across | Change the spec in tools/art/models/specs/block, not the picture. |
| crew_locker | `block/crew_locker.png` | 64x64 | no | made in code (model kit) | a crew locker: two narrow doors with louvres, handles and name cards | Change the spec in tools/art/models/specs/block, not the picture. |
| crew_locker_particle | `block/crew_locker_particle.png` | 16x16 | no | made in code (model kit) | the metal of the break dust of crew_locker | Change the spec in tools/art/models/specs/block, not the picture. |
| crew_station | `block/crew_station.png` | 64x64 | no | made in code (model kit) | a crew chair: a low andesite pedestal on an iron foot, a padded brown pan and short back with a brass rail, brass arm rests, and at the knees a small slanted console on an iron post with a dark glass screen and a copper dial | Change the spec in tools/art/models/specs/block, not the picture. Static |
| crew_station_particle | `block/crew_station_particle.png` | 16x16 | no | made in code (model kit) | the metal of the break dust of crew_station | Change the spec in tools/art/models/specs/block, not the picture. |
| dock_strut | `block/dock_strut.png` | 16x16 | no | made in code (model kit) | painted by the model kit with its model | Change the spec in tools/art/models/specs/block, not the picture. |
| dock_strut_particle | `block/dock_strut_particle.png` | 16x16 | no | made in code (model kit) | the metal of the break dust of dock_strut | Change the spec in tools/art/models/specs/block, not the picture. |
| dock_strut_end | `block/dock_strut_end.png` | 32x32 | no | made in code (model kit) | painted by the model kit with its model | Change the spec in tools/art/models/specs/block, not the picture. |
| dock_strut_end_particle | `block/dock_strut_end_particle.png` | 16x16 | no | made in code (model kit) | the metal of the break dust of dock_strut_end | Change the spec in tools/art/models/specs/block, not the picture. |
| docking_clamp | `block/docking_clamp.png` | 64x64 | no | made in code (model kit) | a docking port: an octagonal collar round a dark well, four brass jaws at the quarters on iron knuckles with copper pistons behind | Change the spec in tools/art/models/specs/block, not the picture. Parts jaw_n jaw_e jaw_s jaw_w, open at rest; each closes by turning about 14 degrees inward about its knuckle (y 6, 6 out from the middle) |
| docking_clamp_particle | `block/docking_clamp_particle.png` | 16x16 | no | made in code (model kit) | the metal of the break dust of docking_clamp | Change the spec in tools/art/models/specs/block, not the picture. |
| electrolyzer | `block/electrolyzer.png` | 64x64 | no | made in code (model kit) | two gas bells side by side on a copper water trough: brass cap for oxygen, iron cap for hydrogen, a brass busbar across | Change the spec in tools/art/models/specs/block, not the picture. Shaft along Z through a brass bearing in a bolted cap at both ends; the bells and the divider hide the turning cross, which sweeps 6.2 round the middle |
| electrolyzer_particle | `block/electrolyzer_particle.png` | 16x16 | no | made in code (model kit) | the metal of the break dust of electrolyzer | Change the spec in tools/art/models/specs/block, not the picture. |
| fabricator | `block/fabricator.png` | 64x64 | no | made in code (model kit) | an open machine bench: cabinet, iron bed, four posts and a frame, a copper gantry with a print and press head over a half-made plate | Change the spec in tools/art/models/specs/block, not the picture. Whole, for the baked model |
| fabricator_particle | `block/fabricator_particle.png` | 16x16 | no | made in code (model kit) | the metal of the break dust of fabricator | Change the spec in tools/art/models/specs/block, not the picture. |
| floating_clutter_mug | `block/floating_clutter_mug.png` | 16x16 | no | made in code (model kit) | painted by the model kit with its model | Change the spec in tools/art/models/specs/block, not the picture. |
| floating_clutter_mug_particle | `block/floating_clutter_mug_particle.png` | 16x16 | no | made in code (model kit) | the metal of the break dust of floating_clutter_mug | Change the spec in tools/art/models/specs/block, not the picture. |
| floating_clutter_notebook | `block/floating_clutter_notebook.png` | 16x16 | no | made in code (model kit) | painted by the model kit with its model | Change the spec in tools/art/models/specs/block, not the picture. |
| floating_clutter_notebook_particle | `block/floating_clutter_notebook_particle.png` | 16x16 | no | made in code (model kit) | the metal of the break dust of floating_clutter_notebook | Change the spec in tools/art/models/specs/block, not the picture. |
| floating_clutter_pouch | `block/floating_clutter_pouch.png` | 16x16 | no | made in code (model kit) | painted by the model kit with its model | Change the spec in tools/art/models/specs/block, not the picture. |
| floating_clutter_pouch_particle | `block/floating_clutter_pouch_particle.png` | 16x16 | no | made in code (model kit) | the metal of the break dust of floating_clutter_pouch | Change the spec in tools/art/models/specs/block, not the picture. |
| floating_clutter_spanner | `block/floating_clutter_spanner.png` | 16x16 | no | made in code (model kit) | painted by the model kit with its model | Change the spec in tools/art/models/specs/block, not the picture. |
| floating_clutter_spanner_particle | `block/floating_clutter_spanner_particle.png` | 16x16 | no | made in code (model kit) | the metal of the break dust of floating_clutter_spanner | Change the spec in tools/art/models/specs/block, not the picture. |
| galley_counter | `block/galley_counter.png` | 64x64 | no | made in code (model kit) | a galley counter: cupboards, a hob with a pot and a sink with a tap | Change the spec in tools/art/models/specs/block, not the picture. |
| galley_counter_particle | `block/galley_counter_particle.png` | 16x16 | no | made in code (model kit) | the metal of the break dust of galley_counter | Change the spec in tools/art/models/specs/block, not the picture. |
| grab_rail | `block/grab_rail.png` | 32x32 | no | made in code (model kit) | painted by the model kit with its model | Change the spec in tools/art/models/specs/block, not the picture. |
| grab_rail_particle | `block/grab_rail_particle.png` | 16x16 | no | made in code (model kit) | the metal of the break dust of grab_rail | Change the spec in tools/art/models/specs/block, not the picture. |
| grab_rail_across | `block/grab_rail_across.png` | 16x16 | no | made in code (model kit) | painted by the model kit with its model | Change the spec in tools/art/models/specs/block, not the picture. |
| grab_rail_across_particle | `block/grab_rail_across_particle.png` | 16x16 | no | made in code (model kit) | the metal of the break dust of grab_rail_across | Change the spec in tools/art/models/specs/block, not the picture. |
| greenhouse | `block/greenhouse.png` | 64x64 | no | made in code (model kit) | a greenhouse: an andesite tray on brass feet with a copper water pipe round it, rows of plain green plants in dark soil, a faceted glass dome on brass ribs, a vent cap | Change the spec in tools/art/models/specs/block, not the picture. Static, translucent |
| greenhouse_particle | `block/greenhouse_particle.png` | 16x16 | no | made in code (model kit) | the metal of the break dust of greenhouse | Change the spec in tools/art/models/specs/block, not the picture. |
| holo_projector | `block/holo_projector.png` | 64x64 | no | made in code (model kit) | a projector table: an iron plinth with vents and a brass rim, four fins leaning in at the corners, a cyan lens in a copper ring, an andesite control ledge in front | Change the spec in tools/art/models/specs/block, not the picture. Static |
| holo_projector_particle | `block/holo_projector_particle.png` | 16x16 | no | made in code (model kit) | the metal of the break dust of holo_projector | Change the spec in tools/art/models/specs/block, not the picture. |
| hull_link | `block/hull_link.png` | 32x32 | no | made in code (model kit) | painted by the model kit with its model | Change the spec in tools/art/models/specs/block, not the picture. |
| hull_link_particle | `block/hull_link_particle.png` | 16x16 | no | made in code (model kit) | the metal of the break dust of hull_link | Change the spec in tools/art/models/specs/block, not the picture. |
| hull_link_across | `block/hull_link_across.png` | 32x32 | no | made in code (model kit) | painted by the model kit with its model | Change the spec in tools/art/models/specs/block, not the picture. |
| hull_link_across_particle | `block/hull_link_across_particle.png` | 16x16 | no | made in code (model kit) | the metal of the break dust of hull_link_across | Change the spec in tools/art/models/specs/block, not the picture. |
| hull_link_in | `block/hull_link_in.png` | 32x32 | no | made in code (model kit) | painted by the model kit with its model | Change the spec in tools/art/models/specs/block, not the picture. |
| hull_link_in_particle | `block/hull_link_in_particle.png` | 16x16 | no | made in code (model kit) | the metal of the break dust of hull_link_in | Change the spec in tools/art/models/specs/block, not the picture. |
| hull_link_in_across | `block/hull_link_in_across.png` | 32x32 | no | made in code (model kit) | painted by the model kit with its model | Change the spec in tools/art/models/specs/block, not the picture. |
| hull_link_in_across_particle | `block/hull_link_in_across_particle.png` | 16x16 | no | made in code (model kit) | the metal of the break dust of hull_link_in_across | Change the spec in tools/art/models/specs/block, not the picture. |
| hull_link_in_on | `block/hull_link_in_on.png` | 32x32 | no | made in code (model kit) | painted by the model kit with its model | Change the spec in tools/art/models/specs/block, not the picture. |
| hull_link_in_on_particle | `block/hull_link_in_on_particle.png` | 16x16 | no | made in code (model kit) | the metal of the break dust of hull_link_in_on | Change the spec in tools/art/models/specs/block, not the picture. |
| hull_link_in_on_across | `block/hull_link_in_on_across.png` | 32x32 | no | made in code (model kit) | painted by the model kit with its model | Change the spec in tools/art/models/specs/block, not the picture. |
| hull_link_in_on_across_particle | `block/hull_link_in_on_across_particle.png` | 16x16 | no | made in code (model kit) | the metal of the break dust of hull_link_in_on_across | Change the spec in tools/art/models/specs/block, not the picture. |
| hull_link_on | `block/hull_link_on.png` | 32x32 | no | made in code (model kit) | painted by the model kit with its model | Change the spec in tools/art/models/specs/block, not the picture. |
| hull_link_on_particle | `block/hull_link_on_particle.png` | 16x16 | no | made in code (model kit) | the metal of the break dust of hull_link_on | Change the spec in tools/art/models/specs/block, not the picture. |
| hull_link_on_across | `block/hull_link_on_across.png` | 32x32 | no | made in code (model kit) | painted by the model kit with its model | Change the spec in tools/art/models/specs/block, not the picture. |
| hull_link_on_across_particle | `block/hull_link_on_across_particle.png` | 16x16 | no | made in code (model kit) | the metal of the break dust of hull_link_on_across | Change the spec in tools/art/models/specs/block, not the picture. |
| intake | `block/intake.png` | 64x64 | no | made in code (model kit) | painted by the model kit with its model | Change the spec in tools/art/models/specs/block, not the picture. |
| intake_particle | `block/intake_particle.png` | 16x16 | no | made in code (model kit) | the metal of the break dust of intake | Change the spec in tools/art/models/specs/block, not the picture. |
| intake_across | `block/intake_across.png` | 64x64 | no | made in code (model kit) | painted by the model kit with its model | Change the spec in tools/art/models/specs/block, not the picture. |
| intake_across_particle | `block/intake_across_particle.png` | 16x16 | no | made in code (model kit) | the metal of the break dust of intake_across | Change the spec in tools/art/models/specs/block, not the picture. |
| ion_thruster | `block/ion_thruster.png` | 64x64 | no | made in code (model kit) | an ion thruster: an iron drum in three copper coils, four brass clamps down the sides, a flat grid over a cyan disc, a cathode arm beside the mouth | Change the spec in tools/art/models/specs/block, not the picture. Static |
| ion_thruster_particle | `block/ion_thruster_particle.png` | 16x16 | no | made in code (model kit) | the metal of the break dust of ion_thruster | Change the spec in tools/art/models/specs/block, not the picture. |
| landing_leg | `block/landing_leg.png` | 32x32 | no | made in code (model kit) | painted by the model kit with its model | Change the spec in tools/art/models/specs/block, not the picture. |
| landing_leg_particle | `block/landing_leg_particle.png` | 16x16 | no | made in code (model kit) | the metal of the break dust of landing_leg | Change the spec in tools/art/models/specs/block, not the picture. |
| landing_leg_end | `block/landing_leg_end.png` | 64x64 | no | made in code (model kit) | painted by the model kit with its model | Change the spec in tools/art/models/specs/block, not the picture. |
| landing_leg_end_particle | `block/landing_leg_end_particle.png` | 16x16 | no | made in code (model kit) | the metal of the break dust of landing_leg_end | Change the spec in tools/art/models/specs/block, not the picture. |
| mag_clamp | `block/mag_clamp.png` | 64x64 | no | made in code (model kit) | an electromagnet: a horseshoe of dark iron in an andesite cradle, thick copper windings round both legs, a brass yoke, two flat pole shoes with an open gap, a junction box with two cables | Change the spec in tools/art/models/specs/block, not the picture. Poles +Y, ending at y 16; back y 0 |
| mag_clamp_particle | `block/mag_clamp_particle.png` | 16x16 | no | made in code (model kit) | the metal of the break dust of mag_clamp | Change the spec in tools/art/models/specs/block, not the picture. |
| medicine_cabinet | `block/medicine_cabinet.png` | 32x32 | no | made in code (model kit) | painted by the model kit with its model | Change the spec in tools/art/models/specs/block, not the picture. |
| medicine_cabinet_particle | `block/medicine_cabinet_particle.png` | 16x16 | no | made in code (model kit) | the metal of the break dust of medicine_cabinet | Change the spec in tools/art/models/specs/block, not the picture. |
| medicine_cabinet_across | `block/medicine_cabinet_across.png` | 32x32 | no | made in code (model kit) | painted by the model kit with its model | Change the spec in tools/art/models/specs/block, not the picture. |
| medicine_cabinet_across_particle | `block/medicine_cabinet_across_particle.png` | 16x16 | no | made in code (model kit) | the metal of the break dust of medicine_cabinet_across | Change the spec in tools/art/models/specs/block, not the picture. |
| parts_shelf | `block/parts_shelf.png` | 64x64 | no | made in code (model kit) | painted by the model kit with its model | Change the spec in tools/art/models/specs/block, not the picture. |
| parts_shelf_particle | `block/parts_shelf_particle.png` | 16x16 | no | made in code (model kit) | the metal of the break dust of parts_shelf | Change the spec in tools/art/models/specs/block, not the picture. |
| parts_shelf_across | `block/parts_shelf_across.png` | 32x32 | no | made in code (model kit) | painted by the model kit with its model | Change the spec in tools/art/models/specs/block, not the picture. |
| parts_shelf_across_particle | `block/parts_shelf_across_particle.png` | 16x16 | no | made in code (model kit) | the metal of the break dust of parts_shelf_across | Change the spec in tools/art/models/specs/block, not the picture. |
| plant_tray_greens | `block/plant_tray_greens.png` | 64x64 | no | made in code (model kit) | painted by the model kit with its model | Change the spec in tools/art/models/specs/block, not the picture. |
| plant_tray_greens_particle | `block/plant_tray_greens_particle.png` | 16x16 | no | made in code (model kit) | the metal of the break dust of plant_tray_greens | Change the spec in tools/art/models/specs/block, not the picture. |
| plant_tray_herbs | `block/plant_tray_herbs.png` | 64x64 | no | made in code (model kit) | painted by the model kit with its model | Change the spec in tools/art/models/specs/block, not the picture. |
| plant_tray_herbs_particle | `block/plant_tray_herbs_particle.png` | 16x16 | no | made in code (model kit) | the metal of the break dust of plant_tray_herbs | Change the spec in tools/art/models/specs/block, not the picture. |
| plant_tray_sprouts | `block/plant_tray_sprouts.png` | 64x64 | no | made in code (model kit) | painted by the model kit with its model | Change the spec in tools/art/models/specs/block, not the picture. |
| plant_tray_sprouts_particle | `block/plant_tray_sprouts_particle.png` | 16x16 | no | made in code (model kit) | the metal of the break dust of plant_tray_sprouts | Change the spec in tools/art/models/specs/block, not the picture. |
| plant_tray_tomatoes | `block/plant_tray_tomatoes.png` | 64x64 | no | made in code (model kit) | painted by the model kit with its model | Change the spec in tools/art/models/specs/block, not the picture. |
| plant_tray_tomatoes_particle | `block/plant_tray_tomatoes_particle.png` | 16x16 | no | made in code (model kit) | the metal of the break dust of plant_tray_tomatoes | Change the spec in tools/art/models/specs/block, not the picture. |
| porthole | `block/porthole.png` | 64x64 | no | made in code (model kit) | a round window through a hull block, a brass rim each side | Change the spec in tools/art/models/specs/block, not the picture. |
| porthole_particle | `block/porthole_particle.png` | 16x16 | no | made in code (model kit) | the metal of the break dust of porthole | Change the spec in tools/art/models/specs/block, not the picture. |
| powered_press | `block/powered_press.png` | 64x64 | no | made in code (model kit) | the Powered Press at work (lit=true) and as an item: a grey hull panel foot and head, dark posts, four pads of cyan light, a little brass | Change the spec in tools/art/models/specs/block, not the picture. |
| powered_press_particle | `block/powered_press_particle.png` | 16x16 | no | made in code (model kit) | the metal of the break dust of powered_press | Change the spec in tools/art/models/specs/block, not the picture. |
| powered_press_off | `block/powered_press_off.png` | 64x64 | no | made in code (model kit) | the Powered Press waiting (lit=false): the same, its lights dark | Change the spec in tools/art/models/specs/block, not the picture. |
| powered_press_off_particle | `block/powered_press_off_particle.png` | 16x16 | no | made in code (model kit) | the metal of the break dust of powered_press_off | Change the spec in tools/art/models/specs/block, not the picture. |
| quantum_receiver | `block/quantum_receiver.png` | 64x64 | no | made in code (model kit) | painted by the model kit with its model | Change the spec in tools/art/models/specs/block, not the picture. |
| quantum_receiver_particle | `block/quantum_receiver_particle.png` | 16x16 | no | made in code (model kit) | the metal of the break dust of quantum_receiver | Change the spec in tools/art/models/specs/block, not the picture. |
| quantum_receiver_upright | `block/quantum_receiver_upright.png` | 64x64 | no | made in code (model kit) | the grand dish aimed straight up: a generator drum with copper windings round the upright shaft, four brass posts, a wide shallow dish with a brass rim, and a feed mast in its middle with one cyan focus, stayed by four struts | Change the spec in tools/art/models/specs/block, not the picture. Part dish turns about y through 0,18,0; part focus moves with it (its light may follow the power) |
| quantum_receiver_upright_particle | `block/quantum_receiver_upright_particle.png` | 16x16 | no | made in code (model kit) | the metal of the break dust of quantum_receiver_upright | Change the spec in tools/art/models/specs/block, not the picture. |
| radiator_panel | `block/radiator_panel.png` | 32x32 | no | made in code (model kit) | painted by the model kit with its model | Change the spec in tools/art/models/specs/block, not the picture. |
| radiator_panel_particle | `block/radiator_panel_particle.png` | 16x16 | no | made in code (model kit) | the metal of the break dust of radiator_panel | Change the spec in tools/art/models/specs/block, not the picture. |
| radiator_panel_across | `block/radiator_panel_across.png` | 32x32 | no | made in code (model kit) | painted by the model kit with its model | Change the spec in tools/art/models/specs/block, not the picture. |
| radiator_panel_across_particle | `block/radiator_panel_across_particle.png` | 16x16 | no | made in code (model kit) | the metal of the break dust of radiator_panel_across | Change the spec in tools/art/models/specs/block, not the picture. |
| rcs_thruster | `block/rcs_thruster.png` | 32x32 | no | made in code (model kit) | a small jet cluster: a thin mount, a low iron valve block, four copper nozzles splayed round a brass cap with a cyan pip, two feed lines | Change the spec in tools/art/models/specs/block, not the picture. Jets +Y, plate y 0; 14 x 14, 10 high |
| rcs_thruster_particle | `block/rcs_thruster_particle.png` | 16x16 | no | made in code (model kit) | the metal of the break dust of rcs_thruster | Change the spec in tools/art/models/specs/block, not the picture. |
| reaction_wheel_gyroscope | `block/reaction_wheel_gyroscope.png` | 32x32 | no | made in code (model kit) | a reaction wheel: a square andesite cage with brass corners, a heavy copper-rimmed iron wheel on an upright spindle, a leaning brass gimbal | Change the spec in tools/art/models/specs/block, not the picture. Parts wheel (spins about y through 0,8,0) and ring (rocks about x through 0,8,0; its rest lean is in the file, so turn it 0 to -45) |
| reaction_wheel_gyroscope_particle | `block/reaction_wheel_gyroscope_particle.png` | 16x16 | no | made in code (model kit) | the metal of the break dust of reaction_wheel_gyroscope | Change the spec in tools/art/models/specs/block, not the picture. |
| recycler | `block/recycler.png` | 64x64 | no | made in code (model kit) | the Recycler at work (lit=true) and as an item: the Powered Press's grey foot and dark posts, an open rim, two toothed rollers over a tray of cyan light, a little brass | Change the spec in tools/art/models/specs/block, not the picture. |
| recycler_particle | `block/recycler_particle.png` | 16x16 | no | made in code (model kit) | the metal of the break dust of recycler | Change the spec in tools/art/models/specs/block, not the picture. |
| recycler_off | `block/recycler_off.png` | 64x64 | no | made in code (model kit) | the Recycler waiting (lit=false): the same, its lights dark | Change the spec in tools/art/models/specs/block, not the picture. |
| recycler_off_particle | `block/recycler_off_particle.png` | 16x16 | no | made in code (model kit) | the metal of the break dust of recycler_off | Change the spec in tools/art/models/specs/block, not the picture. |
| relay | `block/relay.png` | 32x32 | no | made in code (model kit) | a deep-space antenna mast two blocks tall, dark (lit=false): a low foot with power sockets, a thin four-rod boom, a big brass-lipped dish ahead, electronics behind it, a small copper dish looking back, a lamp and two needles on top | Change the spec in tools/art/models/specs/block, not the picture. Reaches y 32, look only |
| relay_particle | `block/relay_particle.png` | 16x16 | no | made in code (model kit) | the metal of the break dust of relay | Change the spec in tools/art/models/specs/block, not the picture. |
| relay_lit | `block/relay_lit.png` | 32x32 | no | made in code (model kit) | the antenna mast with its head lamp and both dish feeds lit (lit=true) | Change the spec in tools/art/models/specs/block, not the picture. |
| relay_lit_particle | `block/relay_lit_particle.png` | 16x16 | no | made in code (model kit) | the metal of the break dust of relay_lit | Change the spec in tools/art/models/specs/block, not the picture. |
| solar_tracker | `block/solar_tracker.png` | 64x64 | no | made in code (model kit) | painted by the model kit with its model | Change the spec in tools/art/models/specs/block, not the picture. |
| solar_tracker_particle | `block/solar_tracker_particle.png` | 16x16 | no | made in code (model kit) | the metal of the break dust of solar_tracker | Change the spec in tools/art/models/specs/block, not the picture. |
| solar_tracker_mk2 | `block/solar_tracker_mk2.png` | 64x64 | no | made in code (model kit) | painted by the model kit with its model | Change the spec in tools/art/models/specs/block, not the picture. |
| solar_tracker_mk2_particle | `block/solar_tracker_mk2_particle.png` | 16x16 | no | made in code (model kit) | the metal of the break dust of solar_tracker_mk2 | Change the spec in tools/art/models/specs/block, not the picture. |
| solar_tracker_mk2_upright | `block/solar_tracker_mk2_upright.png` | 64x64 | no | made in code (model kit) | painted by the model kit with its model | Change the spec in tools/art/models/specs/block, not the picture. |
| solar_tracker_mk2_upright_particle | `block/solar_tracker_mk2_upright_particle.png` | 16x16 | no | made in code (model kit) | the metal of the break dust of solar_tracker_mk2_upright | Change the spec in tools/art/models/specs/block, not the picture. |
| solar_tracker_upright | `block/solar_tracker_upright.png` | 64x64 | no | made in code (model kit) | the sun-catcher: two wide dark petals in brass frames, leaning on a fork over a drum round the upright shaft, the cyan eye in the middle between them | Change the spec in tools/art/models/specs/block, not the picture. Part yoke (petals, axle, eye): a renderer may lean it a few degrees about z through 0,21.4,0 |
| solar_tracker_upright_particle | `block/solar_tracker_upright_particle.png` | 16x16 | no | made in code (model kit) | the metal of the break dust of solar_tracker_upright | Change the spec in tools/art/models/specs/block, not the picture. |
| steam_turbine | `block/steam_turbine.png` | 64x64 | no | made in code (model kit) | painted by the model kit with its model | Change the spec in tools/art/models/specs/block, not the picture. |
| steam_turbine_particle | `block/steam_turbine_particle.png` | 16x16 | no | made in code (model kit) | the metal of the break dust of steam_turbine | Change the spec in tools/art/models/specs/block, not the picture. |
| steam_turbine_upright | `block/steam_turbine_upright.png` | 64x64 | no | made in code (model kit) | painted by the model kit with its model | Change the spec in tools/art/models/specs/block, not the picture. |
| steam_turbine_upright_particle | `block/steam_turbine_upright_particle.png` | 16x16 | no | made in code (model kit) | the metal of the break dust of steam_turbine_upright | Change the spec in tools/art/models/specs/block, not the picture. |
| stool | `block/stool.png` | 32x32 | no | made in code (model kit) | a round stool: a padded leather seat, a brass post, a foot ring and a broad iron foot | Change the spec in tools/art/models/specs/block, not the picture. |
| stool_particle | `block/stool_particle.png` | 16x16 | no | made in code (model kit) | the metal of the break dust of stool | Change the spec in tools/art/models/specs/block, not the picture. |
| suit_rack | `block/suit_rack.png` | 64x64 | no | made in code (model kit) | painted by the model kit with its model | Change the spec in tools/art/models/specs/block, not the picture. |
| suit_rack_particle | `block/suit_rack_particle.png` | 16x16 | no | made in code (model kit) | the metal of the break dust of suit_rack | Change the spec in tools/art/models/specs/block, not the picture. |
| suit_rack_upper | `block/suit_rack_upper.png` | 64x64 | no | made in code (model kit) | painted by the model kit with its model | Change the spec in tools/art/models/specs/block, not the picture. |
| suit_rack_upper_particle | `block/suit_rack_upper_particle.png` | 16x16 | no | made in code (model kit) | the metal of the break dust of suit_rack_upper | Change the spec in tools/art/models/specs/block, not the picture. |
| suit_rack_whole | `block/suit_rack_whole.png` | 64x64 | no | made in code (model kit) | painted by the model kit with its model | Change the spec in tools/art/models/specs/block, not the picture. |
| suit_rack_whole_particle | `block/suit_rack_whole_particle.png` | 16x16 | no | made in code (model kit) | the metal of the break dust of suit_rack_whole | Change the spec in tools/art/models/specs/block, not the picture. |
| table | `block/table.png` | 32x32 | no | made in code (model kit) | painted by the model kit with its model | Change the spec in tools/art/models/specs/block, not the picture. |
| table_particle | `block/table_particle.png` | 16x16 | no | made in code (model kit) | the metal of the break dust of table | Change the spec in tools/art/models/specs/block, not the picture. |
| table_edge | `block/table_edge.png` | 16x16 | no | made in code (model kit) | painted by the model kit with its model | Change the spec in tools/art/models/specs/block, not the picture. |
| table_edge_particle | `block/table_edge_particle.png` | 16x16 | no | made in code (model kit) | the metal of the break dust of table_edge | Change the spec in tools/art/models/specs/block, not the picture. |
| table_leg | `block/table_leg.png` | 16x16 | no | made in code (model kit) | painted by the model kit with its model | Change the spec in tools/art/models/specs/block, not the picture. |
| table_leg_particle | `block/table_leg_particle.png` | 16x16 | no | made in code (model kit) | the metal of the break dust of table_leg | Change the spec in tools/art/models/specs/block, not the picture. |
| table_side | `block/table_side.png` | 32x32 | no | made in code (model kit) | painted by the model kit with its model | Change the spec in tools/art/models/specs/block, not the picture. |
| table_side_particle | `block/table_side_particle.png` | 16x16 | no | made in code (model kit) | the metal of the break dust of table_side | Change the spec in tools/art/models/specs/block, not the picture. |
| table_top | `block/table_top.png` | 32x32 | no | made in code (model kit) | painted by the model kit with its model | Change the spec in tools/art/models/specs/block, not the picture. |
| table_top_particle | `block/table_top_particle.png` | 16x16 | no | made in code (model kit) | the metal of the break dust of table_top | Change the spec in tools/art/models/specs/block, not the picture. |
| tether_anchor | `block/tether_anchor.png` | 32x32 | no | made in code (model kit) | a mooring post: an octagonal bolted foot, an iron bollard, a copper cable reel, a big brass clip ring on top with its gate standing open and a cyan light in the hinge | Change the spec in tools/art/models/specs/block, not the picture. |
| tether_anchor_particle | `block/tether_anchor_particle.png` | 16x16 | no | made in code (model kit) | the metal of the break dust of tether_anchor | Change the spec in tools/art/models/specs/block, not the picture. |
| tool_hooks | `block/tool_hooks.png` | 32x32 | no | made in code (model kit) | tool hooks: two rails on a thin backboard with two pegs each | Change the spec in tools/art/models/specs/block, not the picture. |
| tool_hooks_particle | `block/tool_hooks_particle.png` | 16x16 | no | made in code (model kit) | the metal of the break dust of tool_hooks | Change the spec in tools/art/models/specs/block, not the picture. |
| tool_rack | `block/tool_rack.png` | 32x32 | no | made in code (model kit) | painted by the model kit with its model | Change the spec in tools/art/models/specs/block, not the picture. |
| tool_rack_particle | `block/tool_rack_particle.png` | 16x16 | no | made in code (model kit) | the metal of the break dust of tool_rack | Change the spec in tools/art/models/specs/block, not the picture. |
| tool_rack_across | `block/tool_rack_across.png` | 32x32 | no | made in code (model kit) | painted by the model kit with its model | Change the spec in tools/art/models/specs/block, not the picture. |
| tool_rack_across_particle | `block/tool_rack_across_particle.png` | 16x16 | no | made in code (model kit) | the metal of the break dust of tool_rack_across | Change the spec in tools/art/models/specs/block, not the picture. |
| uplink_seat | `block/uplink_seat.png` | 64x64 | no | made in code (model kit) | a link seat: a stout pedestal, a padded seat pan with a foot plate before it, a tall padded back, two arm rests, and over the pan a level head halo with copper windings and three thin cyan contacts, held from the back | Change the spec in tools/art/models/specs/block, not the picture. The front is open. Static |
| uplink_seat_particle | `block/uplink_seat_particle.png` | 16x16 | no | made in code (model kit) | the metal of the break dust of uplink_seat | Change the spec in tools/art/models/specs/block, not the picture. |
| wall_shelf | `block/wall_shelf.png` | 32x32 | no | made in code (model kit) | a wall shelf: two bare plates with lips on brackets, for things to stand on | Change the spec in tools/art/models/specs/block, not the picture. |
| wall_shelf_particle | `block/wall_shelf_particle.png` | 16x16 | no | made in code (model kit) | the metal of the break dust of wall_shelf | Change the spec in tools/art/models/specs/block, not the picture. |
| helm_particle | `block/helm_particle.png` | 16x16 | no | made in code | dark mossy green-grey speckled metal, plain | Only the break and walk particles of the Helm block (its body is the GeckoLib model block/helm). |
| wear_crack_1 | `block/wear_crack_1.png` | 16x16 | no | made in code | one short thin dark crack, nothing else drawn | Wear stage 1 of 3: an overlay drawn over the worn block's own texture (cutout), so everything but the cracks stays transparent. |
| wear_crack_2 | `block/wear_crack_2.png` | 16x16 | no | made in code | a branching dark crack across the face, nothing else drawn | Wear stage 2 of 3: an overlay drawn over the worn block's own texture (cutout), so everything but the cracks stays transparent. |
| wear_crack_3 | `block/wear_crack_3.png` | 16x16 | no | made in code | many dark cracks spread over the whole face, about to break, nothing else drawn | Wear stage 3 of 3: an overlay drawn over the worn block's own texture (cutout), so everything but the cracks stays transparent. |
| ashen_slag | `block/ashen_slag.png` | 16x16 | yes | made in code | grey-black ashen slag ground with cinders | The whole ruined Earth surface: it must tile without visible seams. The Spire turns it into soil. |
| portal_frame | `block/portal_frame.png` | 16x16 | no | made in code | brass and andesite portal frame block with a pale-blue inlay | Built into a flat rectangle (up to 32 x 32 inside) around the Atmospheric Portal. |
| atmospheric_portal | `block/atmospheric_portal.png` | 16x16 | no | made in code | swirling pale-blue atmosphere, translucent | The portal pane: drawn translucent on a thin plate. Still static; an animated strip (like the Nether portal) can come later. |
| terraforming_spire | `block/terraforming_spire.png` | 16x16 | no | made in code | terraforming machine face: green-lit brass column with a glowing emitter | The single-block Spire of the Act III slice; the multiblock with its 3D model is a future row. |

### HUD & GUI (18)

| Asset | File | Size | Tile | Status | Subject (prompt suffix) | Notes |
|---|---|---|---|---|---|---|
| energy_full | `gui/sprites/hud/energy_full.png` | 90x9 | no | art drop 1 (redo optional) | HUD energy bar, 90x9, ten cyan battery cells in a row, full segment | Replaces the hunger bar slot. Must stay exactly 90x9. |
| energy_half | `gui/sprites/hud/energy_half.png` | 90x9 | no | art drop 1 (redo optional) | HUD energy bar, 90x9, ten cyan battery cells in a row, half-filled segment | Replaces the hunger bar slot. Must stay exactly 90x9. |
| energy_empty | `gui/sprites/hud/energy_empty.png` | 90x9 | no | art drop 1 (redo optional) | HUD energy bar, 90x9, ten cyan battery cells in a row, empty segment | Replaces the hunger bar slot. Must stay exactly 90x9. |
| energy_empty_warning | `gui/sprites/hud/energy_empty_warning.png` | 90x9 | no | art drop 1 (redo optional) | HUD energy bar, 90x9, ten cyan battery cells in a row, empty segment flashing red warning | Replaces the hunger bar slot. Must stay exactly 90x9. |
| dust_icon_metallic | `gui/sprites/hud/dust_metallic.png` | 9x9 | no | made in code | tiny icon, 9x9, a small pile of silver-grey metal grains (#B8C2CC), dark 1px outline | Beside the dust amounts in the HUD meter, the Replicator prices and the Dust Sensor panel. Must stay 9x9; it reads at a glance, so keep the shape simple and distinct from the other three kinds (placeholders: diamond, block, cross, disc). |
| dust_icon_silicate | `gui/sprites/hud/dust_silicate.png` | 9x9 | no | made in code | tiny icon, 9x9, a small pile of sandy tan rock grit (#D9B38C), dark 1px outline | Beside the dust amounts in the HUD meter, the Replicator prices and the Dust Sensor panel. Must stay 9x9; it reads at a glance, so keep the shape simple and distinct from the other three kinds (placeholders: diamond, block, cross, disc). |
| dust_icon_ice | `gui/sprites/hud/dust_ice.png` | 9x9 | no | made in code | tiny icon, 9x9, a small pile of pale cyan ice shards (#9FE3FF), dark 1px outline | Beside the dust amounts in the HUD meter, the Replicator prices and the Dust Sensor panel. Must stay 9x9; it reads at a glance, so keep the shape simple and distinct from the other three kinds (placeholders: diamond, block, cross, disc). |
| dust_icon_carbon | `gui/sprites/hud/dust_carbon.png` | 9x9 | no | made in code | tiny icon, 9x9, a small pile of dark grey-violet soot flakes (#6E6A80), dark 1px outline | Beside the dust amounts in the HUD meter, the Replicator prices and the Dust Sensor panel. Must stay 9x9; it reads at a glance, so keep the shape simple and distinct from the other three kinds (placeholders: diamond, block, cross, disc). |
| dust_icon_comet | `gui/sprites/hud/dust_comet.png` | 9x9 | no | made in code | tiny icon, 9x9, a small pale violet comet (#E6B8FF) with a short fading tail, dark 1px outline | Beside the Comet Dust amount in the HUD meter (its row shows only while some is held), the Replicator prices and the Dust Sensor. |
| kit_panel | `gui/sprites/kit/panel.png` | 72x72 | no | owner art | sci-fi GUI frame, steel rim with corner badges, blue circuit band, plain dark plum middle, 9-slice friendly | The owner's GUI kit 2 (2026-11-03), nine-slice with a 24 px border. A brass version is coming from RD: same size and border. |
| kit_button | `gui/sprites/kit/button.png` | 70x20 | no | owner art | GUI button bar, rounded steel ends, cyan studs top and bottom, dark circuit middle | Kit 2, nine-slice (6 px ends, 4 px top and bottom); hover and disabled are tints of it. |
| kit_slot | `gui/sprites/kit/slot.png` | 18x18 | no | owner art | item slot, steel rim, plain dark plum inside | Kit 2. |
| kit_slot_lit | `gui/sprites/kit/slot_lit.png` | 18x18 | no | owner art | item slot, steel rim, lit blue inside | Kit 2: a selected slot. |
| kit3_thin_panel | `gui/sprites/kit/thin_panel.png` | 12x12 | no | made in code | thin GUI frame, 1px dark outline, 1px andesite grey rim, small brass rivet in each corner, empty middle, 9-slice friendly | Kit 3 of the UI redo (2026-12-02, row n1202k-ui-art-kit), nine-slice with a 4 px border; the middle stays transparent (the code fills it, see-through). |
| module_wheel | `gui/sprites/hud/module_wheel.png` | 128x128 | no | missing (future) | radial selection wheel, six segments, dark translucent metal with cyan highlight | Same: code change needed. |
| milestone_toast_icon | `gui/sprites/toast/milestone.png` | 16x16 | no | missing (future) | icon of a glowing AI core with a data spark | Toast shows no icon now; code change needed. |
| ai_core_glyph | `gui/sprites/icon/ai_core.png` | 16x16 | no | made in code | glyph of a glowing AI core, cyan ring round a bright eye, brass mounting ticks | The Replicator's mark: its Codex page (the page's sprite) and its JEI category. |
| mod_logo | `src/main/resources/logo.png` | 500x100 | no | owner art | pixel art game logo banner: "VOID RECLAIMER" on one line in rusted metal letters with cyan and magenta neon, over stars | neoforge.mods.toml logoFile, drawn unblurred (logoBlur false) in the mod list. |

### Holo-displays (2)

| Asset | File | Size | Tile | Status | Subject (prompt suffix) | Notes |
|---|---|---|---|---|---|---|
| holo_panel | `holo/panel.png` | 16x16 | no | made in code | translucent hologram panel, faint scanlines, white and light grey, 16x16 | Tinted in code, so keep it white and grey. HoloTexturesTest checks the texel the globe marks sample: it must stay opaque white. |
| holo_glow | `holo/glow.png` | 16x16 | no | made in code | soft round glow, white fading out to nothing, 16x16 | Tinted in code, so keep it white. |

### Sky (1)

| Asset | File | Size | Tile | Status | Subject (prompt suffix) | Notes |
|---|---|---|---|---|---|---|
| sun | `environment/sun.png` | 64x64 | no | missing (future) | distant pale star alone, soft glow, small bright core | Deep space draws vanilla's sun texture now (DeepSpaceEffects). A custom one needs a one-line code change. |

### Body models (GeckoLib) (85)

| Model | File | Texture | Status | Prompt | Bones to keep |
|---|---|---|---|---|---|
| drone (body) | `geo/body/drone.geo.json` | 64x64 tex | art drop 1 (redo optional) | complete small hovering robot drone: round andesite hull, four rotor arms, sensor dome on top, small claw underneath; boxy Minecraft-style model | root_body, hull, hull_casing, hull_frame, cog_internal, cap_sensor_dome, cap_rotor_fl, cap_rotor_fr, cap_rotor_bl, cap_rotor_br, cap_tool_claw, mount_core_1, mount_storage_1, mount_cosmetic_1, sensor_dome, rotor_front_left, rotor_front_right, rotor_back_left, rotor_back_right, tool_claw |
| mech (body) | `geo/body/mech.geo.json` | 64x64 tex | art drop 1 (redo optional) | complete humanoid robot mech: andesite and brass plating, cyan visor, piston limbs, Create mod style; boxy Minecraft-style model | root_body, torso, torso_casing, torso_frame, cog_internal, head, pelvis, back, left_upper_arm, left_forearm, left_hand, right_upper_arm, right_forearm, right_hand, left_thigh, left_shin, left_foot, right_thigh, right_shin, right_foot, cap_head, cap_pelvis, cap_back, cap_left_upper_arm, cap_right_upper_arm, cap_left_thigh, cap_right_thigh, mount_core_1, mount_storage_1, mount_storage_2, mount_cosmetic_1, head__mount_sensor_1, head__mount_sensor_2, pelvis__mount_cosmetic_1, left_forearm__mount_tool_1, left_hand__mount_tool_1, left_shin__mount_thruster_1, left_foot__mount_thruster_1, right_forearm__mount_tool_1, right_hand__mount_tool_1, right_shin__mount_thruster_1, right_foot__mount_thruster_1, back__mount_thruster_1 |
| drone (first person) | `geo/first_person/drone.geo.json` | 64x64 tex | art drop 1 (redo optional) | first-person view of the drone's arms/front: complete small hovering robot drone: round andesite hull, four rotor arms, sensor dome on top, small claw underneath; boxy Minecraft-style model | fp_root, hull_rim, tool_claw, claw_left, claw_right |
| mech (first person) | `geo/first_person/mech.geo.json` | 64x64 tex | art drop 1 (redo optional) | first-person view of the mech's arms/front: complete humanoid robot mech: andesite and brass plating, cyan visor, piston limbs, Create mod style; boxy Minecraft-style model | fp_root, right_arm, right_hand, right_finger_front, right_finger_back, left_arm, left_hand, left_finger_front, left_finger_back |
| crew_pack (section) | `geo/section/crew_pack.geo.json` | 64x64 tex | made in code (model kit) | the Diver's Crew pack: a narrow locker with lamps and a mast with a ring aerial, salvaged; single body part, boxy Minecraft-style model | crew_pack, case, lid, mast, top, ring |
| crew_pack_mk2 (section) | `geo/section/crew_pack_mk2.geo.json` | 64x64 tex | made in code (model kit) | the Diver's Crew pack: a narrow locker with lamps and a mast with a ring aerial, clean; single body part, boxy Minecraft-style model | crew_pack_mk2, case, lid, mast, top, ring |
| drone_hull (section) | `geo/section/drone_hull.geo.json` | 64x64 tex | art drop 1 (redo optional) | small round drone hull: andesite casing, cyan eye light, cog detail; single body part, boxy Minecraft-style model | drone_hull, drone_hull_casing, drone_hull_frame, cog_internal, cap_sensor_dome, cap_rotor_fl, cap_rotor_fr, cap_rotor_bl, cap_rotor_br, cap_tool_claw, mount_core_1, mount_storage_1, mount_cosmetic_1 |
| lifter_pack (section) | `geo/section/lifter_pack.geo.json` | 64x64 tex | made in code (model kit) | the Diver's Lifter pack: two jointed arms on a hinge block, with broad hands that carry a block, salvaged; single body part, boxy Minecraft-style model | lifter_pack, hinge, cog, arm_l, fore_l, hand_l, arm_r, fore_r, hand_r, load |
| lifter_pack_mk2 (section) | `geo/section/lifter_pack_mk2.geo.json` | 64x64 tex | made in code (model kit) | the Diver's Lifter pack: two jointed arms on a hinge block, with broad hands that carry a block, clean; single body part, boxy Minecraft-style model | lifter_pack_mk2, hinge, cog, arm_l, fore_l, hand_l, arm_r, fore_r, hand_r, load |
| mech_foot (section) | `geo/section/mech_foot.geo.json` | 64x64 tex | art drop 1 (redo optional) | flat robot foot with small thruster vents; single body part, boxy Minecraft-style model | mech_foot, mech_foot_body, mech_foot_casing, mech_foot_frame, mount_thruster_1 |
| mech_forearm (section) | `geo/section/mech_forearm.geo.json` | 64x64 tex | art drop 1 (redo optional) | robot forearm segment, andesite with a cog at the elbow; single body part, boxy Minecraft-style model | mech_forearm, mech_forearm_body, mech_forearm_casing, mech_forearm_frame, cap_hand |
| mech_forearm_mk2 (section) | `geo/section/mech_forearm_mk2.geo.json` | 64x64 tex | art drop 1 (redo optional) | heavier robot forearm, brass plating and copper pistons; single body part, boxy Minecraft-style model | mech_forearm_mk2, mech_forearm_mk2_body, mech_forearm_mk2_casing, mech_forearm_mk2_frame, cap_hand, mount_tool_1 |
| mech_hand (section) | `geo/section/mech_hand.geo.json` | 64x64 tex | art drop 1 (redo optional) | robot hand with three thick fingers, copper and andesite; single body part, boxy Minecraft-style model | mech_hand, mech_hand_body, mech_hand_casing, mech_hand_frame, finger_front, finger_back, thumb, mount_tool_1 |
| mech_head (section) | `geo/section/mech_head.geo.json` | 64x64 tex | art drop 1 (redo optional) | robot mech head with a visor slit glowing cyan; single body part, boxy Minecraft-style model | mech_head, mech_head_body, mech_head_casing, mech_head_frame, mech_head_visor, mount_sensor_1, mount_sensor_2 |
| mech_pelvis (section) | `geo/section/mech_pelvis.geo.json` | 64x64 tex | art drop 1 (redo optional) | robot mech hip piece, andesite with brass joints; single body part, boxy Minecraft-style model | mech_pelvis, mech_pelvis_casing, mech_pelvis_frame, cap_left_thigh, cap_right_thigh, mount_cosmetic_1 |
| mech_shin (section) | `geo/section/mech_shin.geo.json` | 64x64 tex | art drop 1 (redo optional) | robot shin segment, andesite with a piston; single body part, boxy Minecraft-style model | mech_shin, mech_shin_body, mech_shin_casing, mech_shin_frame, nozzle_flap_top, nozzle_flap_bottom, cap_foot, mount_thruster_1 |
| mech_shin_mk2 (section) | `geo/section/mech_shin_mk2.geo.json` | 64x64 tex | art drop 1 (redo optional) | heavier robot shin, brass armor and twin pistons; single body part, boxy Minecraft-style model | mech_shin_mk2, mech_shin_mk2_body, mech_shin_mk2_casing, mech_shin_mk2_frame, nozzle_flap_top, nozzle_flap_bottom, cap_foot, mount_thruster_1 |
| mech_thigh (section) | `geo/section/mech_thigh.geo.json` | 64x64 tex | art drop 1 (redo optional) | robot thigh segment, andesite with a brass knee cap; single body part, boxy Minecraft-style model | mech_thigh, mech_thigh_body, mech_thigh_casing, mech_thigh_frame, cap_shin |
| mech_torso (section) | `geo/section/mech_torso.geo.json` | 64x64 tex | art drop 1 (redo optional) | robot mech torso: andesite chest plate, brass trims, glowing cyan core window; single body part, boxy Minecraft-style model | mech_torso, mech_torso_casing, mech_torso_frame, cog_internal, cap_head, cap_pelvis, cap_back, cap_left_upper_arm, cap_right_upper_arm, mount_core_1, mount_storage_1, mount_storage_2, mount_cosmetic_1 |
| mech_upper_arm (section) | `geo/section/mech_upper_arm.geo.json` | 64x64 tex | art drop 1 (redo optional) | robot upper arm segment, andesite with a brass shoulder joint; single body part, boxy Minecraft-style model | mech_upper_arm, mech_upper_arm_body, mech_upper_arm_casing, mech_upper_arm_frame, cap_forearm |
| rotor_arm (section) | `geo/section/rotor_arm.geo.json` | 64x64 tex | art drop 1 (redo optional) | thin andesite drone arm ending in a small spinning rotor; single body part, boxy Minecraft-style model | rotor_arm, rotor_arm_casing, rotor_arm_frame, rotor_spin, nozzle_flap_top, nozzle_flap_bottom, mount_thruster_1 |
| rotor_arm_mk2 (section) | `geo/section/rotor_arm_mk2.geo.json` | 64x64 tex | art drop 1 (redo optional) | reinforced brass drone arm with a larger ducted rotor; single body part, boxy Minecraft-style model | rotor_arm_mk2, rotor_arm_mk2_casing, rotor_arm_mk2_frame, rotor_spin, nozzle_flap_top, nozzle_flap_bottom, mount_thruster_1 |
| runner_pack (section) | `geo/section/runner_pack.geo.json` | 64x64 tex | made in code (model kit) | the Diver's first pack: a small flying bot in a cradle, with its crate, salvaged; single body part, boxy Minecraft-style model | runner_pack, cradle, bot, fan_r, fan_l, arm_r, arm_l, crate |
| runner_pack_mk2 (section) | `geo/section/runner_pack_mk2.geo.json` | 64x64 tex | made in code (model kit) | the Diver's first pack: a small flying bot in a cradle, with its crate, clean; single body part, boxy Minecraft-style model | runner_pack_mk2, cradle, bot, fan_r, fan_l, arm_r, arm_l, crate |
| sensor_dome (section) | `geo/section/sensor_dome.geo.json` | 64x64 tex | art drop 1 (redo optional) | small glass sensor dome on an andesite base, cyan glow inside; single body part, boxy Minecraft-style model | sensor_dome, sensor_dome_casing, sensor_dome_frame, sensor_lens, mount_sensor_1 |
| tool_claw (section) | `geo/section/tool_claw.geo.json` | 64x64 tex | art drop 1 (redo optional) | small mechanical claw with three copper fingers; single body part, boxy Minecraft-style model | tool_claw, tool_claw_casing, tool_claw_frame, claw_left, claw_right, mount_tool_1, mount_tool_2 |
| waker_pack (section) | `geo/section/waker_pack.geo.json` | 64x64 tex | made in code (model kit) | the Diver's Waker pack: a copper coil in a frame, a ring on top and a jointed boom with a two-pronged contact, salvaged; single body part, boxy Minecraft-style model | waker_pack, frame, coil, boom, fore, contact, prong_l, prong_r, spark |
| waker_pack_mk2 (section) | `geo/section/waker_pack_mk2.geo.json` | 64x64 tex | made in code (model kit) | the Diver's Waker pack: a copper coil in a frame, a ring on top and a jointed boom with a two-pronged contact, clean; single body part, boxy Minecraft-style model | waker_pack_mk2, frame, coil, boom, fore, contact, prong_l, prong_r, spark |
| afterburner (module) | `geo/module/afterburner.geo.json` | 64x64 tex | made in code (model kit) | short flared brass nozzle with an orange glow in its throat; single body part, boxy Minecraft-style model | afterburner, afterburner_mount |
| ark_cell (module) | `geo/module/ark_cell.geo.json` | 64x64 tex | made in code (model kit) | heavy pale cylinder battery with a small green lamp, old and scuffed; single body part, boxy Minecraft-style model | ark_cell, ark_cell_mount |
| brass_trim (module) | `geo/module/brass_trim.geo.json` | 64x64 tex | made in code (model kit) | decorative curved brass trim plate with rivets (cosmetic part); single body part, boxy Minecraft-style model | brass_trim, brass_trim_mount, brass_trim_mech, brass_trim_diver |
| cargo_hold (module) | `geo/module/cargo_hold.geo.json` | 64x64 tex | made in code (model kit) | a battered square cargo container with rust at its corners; single body part, boxy Minecraft-style model | cargo_hold, cargo_hold_mount |
| cloud_collector (module) | `geo/module/cloud_collector.geo.json` | 64x64 tex | made in code (model kit) | wide grey steel intake funnel narrowing to a short brass spout; single body part, boxy Minecraft-style model | cloud_collector, cloud_collector_mount, cloud_collector_fan |
| cogwheel_crown (module) | `geo/module/cogwheel_crown.geo.json` | 64x64 tex | made in code (model kit) | brass crown: a hoop with a cogwheel standing at each side and copper-tipped points (cosmetic part); single body part, boxy Minecraft-style model | cogwheel_crown, cogwheel_crown_mount, crown_cog, cog_back, cog_left, cog_right |
| compact_gyro (module) | `geo/module/compact_gyro.geo.json` | 64x64 tex | made in code (model kit) | tiny brass gimbal ring with a small steel flywheel and one cyan pin light; single body part, boxy Minecraft-style model | compact_gyro, compact_gyro_mount, compact_gyro_ring, compact_gyro_wheel |
| core_mk1 (module) | `geo/module/core_mk1.geo.json` | 64x64 tex | made in code (model kit) | small round power core: andesite shell, glowing cyan center, cog teeth around the rim; single body part, boxy Minecraft-style model | core_mk1, core_mk1_mount, core_mk1_gear |
| core_mk2 (module) | `geo/module/core_mk2.geo.json` | 64x64 tex | made in code (model kit) | larger power core: brass shell, bright white-cyan glowing center, two rings of cog teeth; single body part, boxy Minecraft-style model | core_mk2, core_mk2_mount, core_mk2_ring, core_mk2_gear |
| core_mk3 (module) | `geo/module/core_mk3.geo.json` | 64x64 tex | made in code (model kit) | heavy power core: steel shell, bright cyan-white center, three rings of cog teeth; single body part, boxy Minecraft-style model | core_mk3, core_mk3_mount, core_mk3_ring, core_mk3_gear |
| core_mk4 (module) | `geo/module/core_mk4.geo.json` | 64x64 tex | made in code (model kit) | dense dark power core with a blazing white-cyan center and rings of cog teeth like a corona; single body part, boxy Minecraft-style model | core_mk4, core_mk4_mount, core_mk4_ring, core_mk4_gear |
| cutting_torch (module) | `geo/module/cutting_torch.geo.json` | 64x64 tex | made in code (model kit) | a long industrial cutting torch with a blue flame tip; single body part, boxy Minecraft-style model | cutting_torch, cutting_torch_mount, cutting_torch_lance |
| deflector (module) | `geo/module/deflector.geo.json` | 64x64 tex | made in code (model kit) | small dished steel emitter with a cyan ring and a faint shield glow; single body part, boxy Minecraft-style model | deflector, deflector_mount, deflector_dish |
| dust_compressor_mk1 (module) | `geo/module/dust_compressor_mk1.geo.json` | 64x64 tex | made in code (model kit) | squat andesite pressure canister with one brass band, dust compressed inside; single body part, boxy Minecraft-style model | dust_compressor_mk1, dust_compressor_mk1_mount, dust_compressor_mk1_press |
| dust_compressor_mk2 (module) | `geo/module/dust_compressor_mk2.geo.json` | 64x64 tex | made in code (model kit) | heavier steel pressure canister with two bright bands and a small gauge; single body part, boxy Minecraft-style model | dust_compressor_mk2, dust_compressor_mk2_mount, dust_compressor_mk2_press |
| dust_compressor_mk3 (module) | `geo/module/dust_compressor_mk3.geo.json` | 64x64 tex | made in code (model kit) | dense dark pressure canister with three glowing cyan bands; single body part, boxy Minecraft-style model | dust_compressor_mk3, dust_compressor_mk3_mount, dust_compressor_mk3_press |
| dust_sensor (module) | `geo/module/dust_sensor.geo.json` | 64x64 tex | made in code (model kit) | handheld brass sensor with a round cyan glass lens and small antenna; single body part, boxy Minecraft-style model | dust_sensor, dust_sensor_mount, dust_sensor_feelers |
| gravimeter (module) | `geo/module/gravimeter.geo.json` | 64x64 tex | made in code (model kit) | squat brass-trimmed steel mast with a crossbar on top, a heavy pendulum weight feeling for mass; single body part, boxy Minecraft-style model | gravimeter, gravimeter_mount, gravimeter_bob |
| gyro_stabiliser (module) | `geo/module/gyro_stabiliser.geo.json` | 64x64 tex | made in code (model kit) | squat brass gimbal ring with a spinning steel flywheel in its middle; single body part, boxy Minecraft-style model | gyro_stabiliser, gyro_stabiliser_mount, gyro_stabiliser_ring, gyro_stabiliser_wheel |
| heavy_salvage_tool (module) | `geo/module/heavy_salvage_tool.geo.json` | 64x64 tex | made in code (model kit) | heavy industrial cutter with a thick rust-orange housing, twin braces and a glowing plasma cutting head; single body part, boxy Minecraft-style model | heavy_salvage_tool, heavy_salvage_tool_mount, heavy_salvage_tool_head |
| hull_plating_mk1 (module) | `geo/module/hull_plating_mk1.geo.json` | 64x64 tex | made in code (model kit) | single riveted andesite armour plate with a brass edge; single body part, boxy Minecraft-style model | hull_plating_mk1, hull_plating_mk1_mount |
| hull_plating_mk2 (module) | `geo/module/hull_plating_mk2.geo.json` | 64x64 tex | made in code (model kit) | two overlapping riveted steel armour plates; single body part, boxy Minecraft-style model | hull_plating_mk2, hull_plating_mk2_mount |
| hull_plating_mk3 (module) | `geo/module/hull_plating_mk3.geo.json` | 64x64 tex | made in code (model kit) | thick dark layered armour plate with cyan seams; single body part, boxy Minecraft-style model | hull_plating_mk3, hull_plating_mk3_mount |
| ion_drive (module) | `geo/module/ion_drive.geo.json` | 64x64 tex | made in code (model kit) | slim andesite drive with a violet glow at a narrow nozzle; single body part, boxy Minecraft-style model | ion_drive, ion_drive_mount |
| ion_shielding (module) | `geo/module/ion_shielding.geo.json` | 64x64 tex | made in code (model kit) | thin brass cage around a glowing cyan coil, with a copper earth strap; single body part, boxy Minecraft-style model | ion_shielding, ion_shielding_mount |
| landing_module (module) | `geo/module/landing_module.geo.json` | 64x64 tex | made in code (model kit) | stubby andesite landing strut with a brass foot and a small downward vent; single body part, boxy Minecraft-style model | landing_module, landing_module_mount, landing_module_leg |
| light_ion_drive (module) | `geo/module/light_ion_drive.geo.json` | 64x64 tex | made in code (model kit) | small round brass drive seen at a slant, a dark grid with cyan points in its open front; single body part, boxy Minecraft-style model | light_ion_drive, light_ion_drive_mount |
| mag_boots (module) | `geo/module/mag_boots.geo.json` | 64x64 tex | made in code (model kit) | one heavy grey robot boot with a violet electromagnet pad on its sole and a brass ankle band; single body part, boxy Minecraft-style model | mag_boots, mag_boots_mount |
| matter_harvester (module) | `geo/module/matter_harvester.geo.json` | 64x64 tex | made in code (model kit) | mining module with a wide brass intake funnel and copper pipes, slower gentler cousin of a drill; single body part, boxy Minecraft-style model | matter_harvester, matter_harvester_mount, matter_harvester_rotor |
| mechanical_drill (module) | `geo/module/mechanical_drill.geo.json` | 64x64 tex | made in code (model kit) | industrial drill module: andesite casing, brass collar, spiral steel drill bit; single body part, boxy Minecraft-style model | mechanical_drill, mechanical_drill_mount |
| minds_eye (module) | `geo/module/minds_eye.geo.json` | 64x64 tex | made in code (model kit) | a single round dark lens in a brass ring, a faint blue point at its centre; single body part, boxy Minecraft-style model | minds_eye, minds_eye_mount, minds_eye_ball |
| mining_laser (module) | `geo/module/mining_laser.geo.json` | 64x64 tex | made in code (model kit) | long andesite barrel on a brass mount with a red glow at the muzzle; single body part, boxy Minecraft-style model | mining_laser, mining_laser_mount, mining_laser_barrel |
| nanite_swarm (module) | `geo/module/nanite_swarm.geo.json` | 64x64 tex | made in code (model kit) | swirling cloud of tiny silver-cyan nanite specks around a small emitter; single body part, boxy Minecraft-style model | nanite_swarm, nanite_swarm_mount, nanite_swarm_low, nanite_swarm_high |
| ore_prospector (module) | `geo/module/ore_prospector.geo.json` | 64x64 tex | made in code (model kit) | stubby brass probe with a dark grip and a pale teal crystal set in its tip; single body part, boxy Minecraft-style model | ore_prospector, ore_prospector_mount, ore_prospector_probe, ore_prospector_crystal |
| range_module (module) | `geo/module/range_module.geo.json` | 64x64 tex | made in code (model kit) | short brass mast with a cyan antenna tip and two thin rings round it, giving off faint waves; single body part, boxy Minecraft-style model | range_module, range_module_mount, range_module_ring_low, range_module_ring_high |
| rcs_jets (module) | `geo/module/rcs_jets.geo.json` | 64x64 tex | made in code (model kit) | small square brass block with four tiny nozzles pointing out of its corners; single body part, boxy Minecraft-style model | rcs_jets, rcs_jets_mount |
| relic_scanner (module) | `geo/module/relic_scanner.geo.json` | 64x64 tex | made in code (model kit) | a long dark antenna with a dish and one amber lamp; single body part, boxy Minecraft-style model | relic_scanner, relic_scanner_mount, relic_scanner_boom |
| repair_arm (module) | `geo/module/repair_arm.geo.json` | 64x64 tex | made in code (model kit) | jointed brass arm ending in a small welding tip with a cyan spark; single body part, boxy Minecraft-style model | repair_arm, repair_arm_mount, repair_arm_turn, repair_arm_upper, repair_arm_fore, repair_arm_tip |
| runaway_thruster (module) | `geo/module/runaway_thruster.geo.json` | 64x64 tex | made in code (model kit) | a scorched oversized thruster bell, cracked, with a faint orange glow inside; single body part, boxy Minecraft-style model | runaway_thruster, runaway_thruster_mount |
| running_lights (module) | `geo/module/running_lights.geo.json` | 64x64 tex | made in code (model kit) | short brass bar with copper ends and three lit lamps, the middle one the largest; single body part, boxy Minecraft-style model | running_lights, running_lights_mount |
| salvage_tool (module) | `geo/module/salvage_tool.geo.json` | 64x64 tex | made in code (model kit) | compact cutting tool with a copper handle and glowing orange cutting edge; single body part, boxy Minecraft-style model | salvage_tool, salvage_tool_mount, salvage_tool_arm, salvage_tool_wheel |
| seed_vault (module) | `geo/module/seed_vault.geo.json` | 64x64 tex | made in code (model kit) | a sealed frosted steel canister with a small green seedling stamped on it; single body part, boxy Minecraft-style model | seed_vault, seed_vault_mount, seed_vault_wheel |
| signal_mapper (module) | `geo/module/signal_mapper.geo.json` | 64x64 tex | made in code (model kit) | small brass slate with a glowing cyan grid and three bright dots on it; single body part, boxy Minecraft-style model | signal_mapper, signal_mapper_mount, signal_mapper_slate |
| solar_core_mk1 (module) | `geo/module/solar_core_mk1.geo.json` | 64x64 tex | made in code (model kit) | small round power core with a gold shell and a warm yellow center, thin solar vanes around the rim; single body part, boxy Minecraft-style model | solar_core_mk1, solar_core_mk1_mount |
| solar_core_mk2 (module) | `geo/module/solar_core_mk2.geo.json` | 64x64 tex | made in code (model kit) | larger gold power core with a bright yellow center and two rings of solar vanes; single body part, boxy Minecraft-style model | solar_core_mk2, solar_core_mk2_mount, solar_core_mk2_left, solar_core_mk2_right |
| solar_core_mk3 (module) | `geo/module/solar_core_mk3.geo.json` | 64x64 tex | made in code (model kit) | heavy gold and steel power core with a white-gold center and overlapping solar vanes; single body part, boxy Minecraft-style model | solar_core_mk3, solar_core_mk3_mount |
| solar_core_mk4 (module) | `geo/module/solar_core_mk4.geo.json` | 64x64 tex | made in code (model kit) | dark gold power core with a blazing white center, solar vanes spread like a corona; single body part, boxy Minecraft-style model | solar_core_mk4, solar_core_mk4_mount, solar_core_mk4_flower |
| storage_mk1 (module) | `geo/module/storage_mk1.geo.json` | 64x64 tex | made in code (model kit) | small andesite storage pod with a hatch and brass latches; single body part, boxy Minecraft-style model | storage_mk1, storage_mk1_mount |
| storage_mk2 (module) | `geo/module/storage_mk2.geo.json` | 64x64 tex | made in code (model kit) | larger brass storage pod with two hatches and copper bands; single body part, boxy Minecraft-style model | storage_mk2, storage_mk2_mount |
| storm_scanner (module) | `geo/module/storm_scanner.geo.json` | 64x64 tex | made in code (model kit) | small brass dish on a stubby mast with a cyan lightning-shaped needle; single body part, boxy Minecraft-style model | storm_scanner, storm_scanner_mount, storm_scanner_dish, storm_scanner_needle |
| swarm_uplink (module) | `geo/module/swarm_uplink.geo.json` | 64x64 tex | made in code (model kit) | small brass dish antenna on a steel stalk, turned up toward a sun with a ring of tiny cyan sails round it; single body part, boxy Minecraft-style model | swarm_uplink, swarm_uplink_mount, swarm_uplink_dish, swarm_uplink_ring |
| thruster_mk1 (module) | `geo/module/thruster_mk1.geo.json` | 64x64 tex | made in code (model kit) | small copper rocket bell under an andesite chamber, a feed pipe at its side; single body part, boxy Minecraft-style model | thruster_mk1, thruster_mk1_mount |
| thruster_mk2 (module) | `geo/module/thruster_mk2.geo.json` | 64x64 tex | made in code (model kit) | larger brass rocket thruster with a flared nozzle and a faint blue exhaust glow; single body part, boxy Minecraft-style model | thruster_mk2, thruster_mk2_mount, nozzle_flap_top, nozzle_flap_bottom |
| toxic_air_filter (module) | `geo/module/toxic_air_filter.geo.json` | 64x64 tex | made in code (model kit) | small brass respirator housing with a slotted grille and a green-tinted glass eye; single body part, boxy Minecraft-style model | toxic_air_filter, toxic_air_filter_mount |
| tractor_beam (module) | `geo/module/tractor_beam.geo.json` | 64x64 tex | made in code (model kit) | short brass emitter with a ring of coils and a faint cyan glow at its tip; single body part, boxy Minecraft-style model | tractor_beam, tractor_beam_mount, tractor_beam_coils, tractor_beam_prongs |
| uplink_module (module) | `geo/module/uplink_module.geo.json` | 64x64 tex | made in code (model kit) | squat andesite box with a small brass dish on top and one cyan signal lamp; single body part, boxy Minecraft-style model | uplink_module, uplink_module_mount, uplink_module_dish |
| wreck_finder (module) | `geo/module/wreck_finder.geo.json` | 64x64 tex | made in code (model kit) | small brass compass with an amber needle in a dark casing; single body part, boxy Minecraft-style model | wreck_finder, wreck_finder_mount, wreck_finder_case, wreck_finder_needle |

### Body animations (11)

| Animation (exact name) | File | Prompt |
|---|---|---|
| `animation.void_reclaimer.drone.idle` | `animations/body/drone.animation.json` | drone: gentle hover bob, cogs turning slowly |
| `animation.void_reclaimer.drone.thrust` | `animations/body/drone.animation.json` | drone: leaning into thrust, cogs spinning fast |
| `animation.void_reclaimer.drone.brake` | `animations/body/drone.animation.json` | drone: pitching back to brake |
| `animation.void_reclaimer.drone.low_power` | `animations/body/drone.animation.json` | drone: drooping, cogs winding down |
| `animation.void_reclaimer.drone.module_work` | `animations/body/drone.animation.json` | drone: tool arm working, cogs spinning |
| `animation.void_reclaimer.drone.rotor_spin` | `animations/body/drone.animation.json` | drone: rotors spinning |
| `animation.void_reclaimer.mech.idle` | `animations/body/mech.animation.json` | mech: gentle hover bob, cogs turning slowly |
| `animation.void_reclaimer.mech.thrust` | `animations/body/mech.animation.json` | mech: leaning into thrust, cogs spinning fast |
| `animation.void_reclaimer.mech.brake` | `animations/body/mech.animation.json` | mech: pitching back to brake |
| `animation.void_reclaimer.mech.low_power` | `animations/body/mech.animation.json` | mech: drooping, cogs winding down |
| `animation.void_reclaimer.mech.module_work` | `animations/body/mech.animation.json` | mech: tool arm working, cogs spinning |

### Body skins (GeckoLib) (170)

The ones marked art drop 1 came from it and are UV-mapped to their models. If you regenerate a model with RD 3D, its base texture comes with it. The `_accent` masks are painted by hand in Blockbench (white where the accent color shows). A model made in code (`tools/art/models`) paints both itself. Sizes: 128x128 for the Ship rig and ship parts, 64x64 for the rest. Full list in `assets.csv`.

### Entity and block models (GeckoLib) (23)

| Asset | File | Size | Tile | Status | Subject (prompt suffix) | Notes |
|---|---|---|---|---|---|---|
| mining_probe (entity) | `entity/mining_probe.png` | 128x128 tex | no | made in code (model kit) | a small mining probe: a riveted andesite hull on four feet, a steel drill in a brass chuck, two copper arms with claws, a copper hatch, two thrusters | In use: holo-displays show it. Change the spec in tools/art/models/specs/entity, not the files. Animations: idle, thrust. |
| cargo_crate (entity) | `entity/cargo_crate.png` | 128x64 tex | no | made in code (model kit) | the Cargo Railgun's crate: an eight-sided dark iron shell in copper bands, brass corner shoes, a hatch with a cyan lamp | In use (a crate out in the world). Change the spec in tools/art/models/specs/entity, not the files. Animations: idle, open. |
| debris_rock (entity) | `entity/debris_rock.png` | 64x64 tex | no | made in code (model kit) | a debris storm's rock, stubby: a broken lump of dark cool stone with one pale fresh break | In use (every other rock of a debris storm). Change the spec in tools/art/models/specs/entity, not the files. Animations: idle. |
| debris_rock_long (entity) | `entity/debris_rock_long.png` | 64x64 tex | no | made in code (model kit) | a debris storm's rock, long: a split shard of dark cool stone, blunt at one end and pointed at the other | In use (every other rock of a debris storm). Change the spec in tools/art/models/specs/entity, not the files. Animations: idle. |
| helper_drone (entity) | `entity/helper_drone.png` | 64x64 tex | no | made in code (model kit) | the helper drone: a small courier with four ducted fans, a brass cradle, a two-finger claw and a tank | In use (the Helper Drone). Change the spec in tools/art/models/specs/entity, not the files. Animations: idle, thrust, claw_open, claw_close, carry. |
| mass_driver (entity) | `entity/mass_driver.png` | 256x256 tex | no | made in code (model kit) | an electromagnetic launcher on a stepped andesite pad: a barrel of copper coils between square brass collars, an iron breech in two yokes, lattice towers, cranes and dishes | In use: the launch complex's Mass Driver. Change the spec in tools/art/models/specs/entity, not the files. Animations: idle. |
| station (entity) | `entity/station.png` | 256x128 tex | no | made in code (model kit) | a ring station: an andesite hub under a copper dome, three rings with lit windows and brass rails, glass sun wings, three pairs of curved docking arms | Only on holo-displays, by its id. Change the spec in tools/art/models/specs/entity, not the files. Animations: none. |
| colossus (entity) | `entity/colossus.png` | 128x64 tex | no | made in code (model kit) | the Colossus: a walking excavator of 9 blocks, a glazed cab on a slewing house, two copper stacks, a drum cutter and a clamshell grab, in andesite, iron and brass | In use (the Colossus). Made by the model kit. Change the spec in tools/art/models/specs/entity, not the files. Animations: idle, idle_long, walk, run, fly, fly_back, fly_left, fly_right, swing. |
| colossus (entity), paint layer | `entity/colossus_paint.png` | 128x64 tex | no | made in code (model kit) | the painted plates of colossus in light greys, to be multiplied by a colour | Written with the model: `coat` in its spec says which plates. |
| drone_gyroscope_mk1 (entity) | `entity/drone_gyroscope_mk1.png` | 64x64 tex | no | made in code (model kit) | the Drone's body, salvaged: a rusty nested gyroscope round a cyan core, four thruster pods and a claw arm | In use (the Drone's body, below a Core Mk II). The owner's page model; its spec is in tools/art/models/specs/entity. Change the spec in tools/art/models/specs/entity, not the files. Animations: idle, thrust. |
| drone_gyroscope_mk1 (entity), paint layer | `entity/drone_gyroscope_mk1_paint.png` | 64x64 tex | no | made in code (model kit) | the painted plates of drone_gyroscope_mk1 in light greys, to be multiplied by a colour | Written with the model: `coat` in its spec says which plates. |
| drone_gyroscope_mk2 (entity) | `entity/drone_gyroscope_mk2.png` | 64x64 tex | no | made in code (model kit) | the Drone's body, clean: the same gyroscope in andesite, iron, brass and copper | In use (the Drone's body, from a Core Mk II on). The owner's page model; its spec is in tools/art/models/specs/entity. Change the spec in tools/art/models/specs/entity, not the files. Animations: idle, thrust. |
| drone_gyroscope_mk2 (entity), paint layer | `entity/drone_gyroscope_mk2_paint.png` | 64x64 tex | no | made in code (model kit) | the painted plates of drone_gyroscope_mk2 in light greys, to be multiplied by a colour | Written with the model: `coat` in its spec says which plates. |
| knight_mk1 (entity) | `entity/knight_mk1.png` | 128x64 tex | no | made in code (model kit) | the knight, Mk I: an armoured clockwork walker of 1.8 blocks in rust, scrap and primer, a shield on its left arm, a cape of iron plates | In use (the Mech, below a Core Mk III). Made by the model kit. Change the spec in tools/art/models/specs/entity, not the files. Animations: idle, idle_long, walk, run, fly, fly_back, fly_left, fly_right, swing, seated. |
| knight_mk1 (entity), paint layer | `entity/knight_mk1_paint.png` | 128x64 tex | no | made in code (model kit) | the painted plates of knight_mk1 in light greys, to be multiplied by a colour | Written with the model: `coat` in its spec says which plates. |
| knight_mk2 (entity) | `entity/knight_mk2.png` | 128x128 tex | no | made in code (model kit) | the knight, Mk II: the same walker clean, in andesite, iron and brass with copper hems | In use (the Mech, from a Core Mk III on). Made by the model kit. Change the spec in tools/art/models/specs/entity, not the files. Animations: idle, idle_long, walk, run, fly, fly_back, fly_left, fly_right, swing, seated. |
| knight_mk2 (entity), paint layer | `entity/knight_mk2_paint.png` | 128x128 tex | no | made in code (model kit) | the painted plates of knight_mk2 in light greys, to be multiplied by a colour | Written with the model: `coat` in its spec says which plates. |
| diver_mk1 (entity) | `entity/diver_mk1.png` | 128x128 tex | no | made in code (model kit) | the Diver's body, salvaged: a small deep-sea diving suit of rust, scrap and primer, a pincer for a left hand, an air line at its back | In use (the Diver's body, below a Core Mk II). Change the spec in tools/art/models/specs/entity, not the files. Animations: idle, idle_long, walk, run, thrust, brake, low_power, back, strafe_left, strafe_right, seated, swing_tool_arms. |
| diver_mk1 (entity), paint layer | `entity/diver_mk1_paint.png` | 128x128 tex | no | made in code (model kit) | the painted plates of diver_mk1 in light greys, to be multiplied by a colour | Written with the model: `coat` in its spec says which plates. |
| diver_mk2 (entity) | `entity/diver_mk2.png` | 128x128 tex | no | made in code (model kit) | the Diver's body, clean: the same suit in andesite, iron, brass and copper | In use (the Diver's body, from a Core Mk II on). Change the spec in tools/art/models/specs/entity, not the files. Animations: idle, idle_long, walk, run, thrust, brake, low_power, back, strafe_left, strafe_right, seated, swing_tool_arms. |
| diver_mk2 (entity), paint layer | `entity/diver_mk2_paint.png` | 128x128 tex | no | made in code (model kit) | the painted plates of diver_mk2 in light greys, to be multiplied by a colour | Written with the model: `coat` in its spec says which plates. |
| spire_tower (entity) | `entity/spire_tower.png` | 256x128 tex | no | made in code (model kit) | the Terraforming Spire's tower: buttressed foot, ribbed iron column, turning brass collars, copper coils, a crown of petals round a cyan emitter | In use: drawn over the 5 x 5 tower, 24 blocks tall. Change the spec in tools/art/models/specs/entity, not the files. Animations: idle, charge, pulse. |
| helm (block) | `block/helm.png` | 128x128 tex | no | made in code (model kit) | the pilot's station: a padded seat on a brass slew ring, a flight stick, a throttle and two small consoles | In use (the Helm block, which turns to face the pilot). Change the spec in tools/art/models/specs/entity, not the files. Animations: turn_180. |

### Future phases (12)

| Phase | Asset | What | Method | Prompt idea | Notes |
|---|---|---|---|---|---|
| 7b | space_thruster | block model | RD 3D blocky -> Minecraft Java | Create-style space thruster block: andesite casing, copper bell nozzle on one face, shaft input on the back | Kinetic block: Create draws the turning shaft itself, so leave a shaft hole. Static block model: Java export. The Chemical and Ion Thrusters are plain cubes with face textures for now (rows under Blocks). |
| 9 | quantum_receiver_dish | animated block | RD 3D blocky + animate (GeckoLib) | large receiver dish on a brass mount, cyan energy focus at the center | Turns to track the beam; bigger than one block. |
| 9 | power_beam | effect texture | RD image (VFX animation) | vertical beam of soft cyan-white light, fading at the edges, 16x64 strip | Drawn from the Dyson swarm to the receiver. |
| 9 | dyson_swarm_sprites | sky textures | RD image | tiny satellites / lattice segments / shell panels around a sun | DysonSky draws these procedurally now; textures optional. |
| 11 | ruined_earth sky | sky textures | RD image | smoggy brown-orange sky, three eras: choked, clearing, healed | Three-era sky. |
| 11 | atmospheric_portal_animation | animated surface | RD image (VFX animation) | swirling pale-blue atmosphere surface | Animated version of the pane: a vertical strip of 16x16 frames, like the nether portal (RD sprite-sheet output, restacked). |
| 11 | acid_drizzle | weather texture | RD image | sickly yellow-green rain streaks, vanilla rain layout 64x256 | Weather replacement texture. |
| 11 | drop_pod | animated entity | RD 3D blocky + animate (GeckoLib) | scorched landing pod, brass ribs and heat shield underside | Animations: fall, land, open. |
| 11 | industrial_mech | body or entity | RD 3D blocky + animate (GeckoLib) | heavy industrial mech, copper and andesite, hazard stripes | Defined in the design doc; if it is a body chassis it follows the socket contract. |
| 11 | planetary_grid_hud | GUI | RD image | 4x4 planetary sector map, dark screen with cyan grid lines | 256x256 GUI sprite. |
| 13 | data_monolith | block model | RD 3D blocky | tall black monolith with faint cyan circuit lines and an output drawer | Design not settled in the doc yet. |
| 14 | restoration_hud | GUI | RD image | planet restoration progress panel, green and blue | 256x256 GUI sprite. |

