# Builds docs/art/assets.csv and docs/art/ASSETS.md (tools/art/assets_header.md + generated tables) from one list.
# Run from anywhere: python3 tools/art/asset_list.py
# 'art drop 1' status comes from the files changed by the art-drop commit 0df8a88; update the lists below when assets change.
import csv, os, struct, subprocess, sys

ROOT = os.path.join(os.path.dirname(os.path.abspath(__file__)), '..', '..')
A = 'src/main/resources/assets/void_reclaimer'
T = A + '/textures/'
os.chdir(ROOT)

drop = set(p.replace(T, '') for p in subprocess.run(
    ['git', 'diff', '--name-only', '0df8a88^1', '0df8a88', '--', T], capture_output=True, text=True).stdout.split())

# Textures promoted from RD (tools/art/rd_generate.py --promote records them in docs/art/promoted.txt).
PROMOTED = os.path.join('docs', 'art', 'promoted.txt')
promoted = set(open(PROMOTED).read().split()) if os.path.exists(PROMOTED) else set()

# Art the owner hands over directly, not through RD's promote (the art drop of 2026-11-03).
OWNER_ART = {'src/main/resources/logo.png', 'gui/sprites/kit/panel.png', 'gui/sprites/kit/button.png',
             'gui/sprites/kit/slot.png', 'gui/sprites/kit/slot_lit.png',
             # Whole models the owner made in RD and committed with their animations (2026-10-29 on).
             'entity/titan.png', 'entity/shuttle.png', 'entity/station.png', 'entity/mining_probe.png',
             'entity/mass_driver.png', 'entity/mech_suit.png'}

def full(rel):
    """A row's file: under textures/, unless the row gives a path from the repo root (the mod logo)."""
    return rel if rel.startswith('src/') else T + rel

def size_of(rel):
    p = full(rel)
    if not os.path.exists(p):
        return None
    d = open(p, 'rb').read(24)
    return '%dx%d' % struct.unpack('>II', d[16:24])

def status(rel):
    if rel in promoted:
        return 'RD art (promoted)'
    if rel in drop:
        return 'art drop 1 (redo optional)'
    if rel in OWNER_ART:
        return 'owner art'
    if os.path.exists(full(rel)):
        return 'placeholder'
    return 'missing (future)'

ITEM = ('Minecraft item icon, 16x16 pixel art, transparent background, light from top-left, '
        'dark 1px outline, Create mod industrial style; ')
BLOCK = ('seamless tileable 16x16 Minecraft block texture, pixel art, Create mod style; ')
BLOCK_FACE = ('16x16 Minecraft block face texture, pixel art, Create mod style, not tiled; ')

rows = []

def add(group, asset, rel, size, tile, method, prompt, notes='', phase='now', model=''):
    rows.append(dict(group=group, asset=asset, file=full(rel) if rel else '', size=size,
                     tileable=tile, method=method, status=status(rel) if rel else 'missing (future)',
                     phase=phase, model=model, prompt=prompt, notes=notes))

def item(group, iid, desc, notes='', phase='now'):
    add(group, iid, 'item/%s.png' % iid, '16x16', 'no', 'RD image', ITEM + desc, notes, phase)

# ---------- items: tools and modules ----------
G = 'Tools & modules'
item(G, 'dust_sensor', 'handheld brass sensor with a round cyan glass lens and small antenna')
item(G, 'planetary_grid', 'handheld slate with a small 4 by 4 sector map, some cells green, the rest ash brown',
     'Placeholder drawn by script until RD art.')
item(G, 'portal_igniter', 'small brass igniter with a pale-blue crystal ring at the tip',
     'Lights an Atmospheric Portal frame; used up. Act III slice placeholder.', phase='11')
item(G, 'nanite_swarm', 'swirling cloud of tiny silver-cyan nanite specks around a small emitter',
     'Animated (nanite_swarm.png.mcmeta): a 16x64 vertical strip of 4 frames (3 ticks each). RD VFX animation as a sprite sheet, then stack 4 frames top to bottom.')
item(G, 'salvage_tool', 'compact cutting tool with a copper handle and glowing orange cutting edge')
item(G, 'heavy_salvage_tool', 'heavy industrial cutter with a thick rust-orange housing, twin braces and a glowing plasma cutting head',
     'Placeholder: the Salvage Tool recoloured, until RD art.')
item(G, 'mechanical_drill', 'industrial drill module: andesite casing, brass collar, spiral steel drill bit')
item(G, 'matter_harvester', 'mining module with a wide brass intake funnel and copper pipes, slower gentler cousin of a drill')
item(G, 'body_blueprint', 'rolled blue engineering blueprint of a small robot drone, white line drawing')
item(G, 'core_mk1', 'small round power core: andesite shell, glowing cyan center, cog teeth around the rim')
item(G, 'core_mk2', 'larger power core: brass shell, bright white-cyan glowing center, two rings of cog teeth')
item(G, 'solar_core_mk1', 'small round power core with a gold shell and a warm yellow center, thin solar vanes around the rim')
item(G, 'solar_core_mk2', 'larger gold power core with a bright yellow center and two rings of solar vanes')
item(G, 'solar_core_mk3', 'heavy gold and steel power core with a white-gold center and overlapping solar vanes')
item(G, 'solar_core_mk4', 'dark gold power core with a blazing white center, solar vanes spread like a corona')
item(G, 'thruster_mk1', 'small copper rocket thruster nozzle with an andesite mount')
item(G, 'thruster_mk2', 'larger brass rocket thruster with a flared nozzle and a faint blue exhaust glow')
item(G, 'storage_mk1', 'small andesite storage pod with a hatch and brass latches')
item(G, 'storage_mk2', 'larger brass storage pod with two hatches and copper bands')
item(G, 'dust_compressor_mk1', 'squat andesite pressure canister with one brass band, dust compressed inside')
item(G, 'dust_compressor_mk2', 'heavier steel pressure canister with two bright bands and a small gauge')
item(G, 'dust_compressor_mk3', 'dense dark pressure canister with three glowing cyan bands')
item(G, 'hull_plating_mk1', 'single riveted andesite armour plate with a brass edge')
item(G, 'hull_plating_mk2', 'two overlapping riveted steel armour plates')
item(G, 'hull_plating_mk3', 'thick dark layered armour plate with cyan seams')
item(G, 'afterburner', 'short flared brass nozzle with an orange glow in its throat')
item(G, 'uplink_module', 'squat andesite box with a small brass dish on top and one cyan signal lamp')
item(G, 'toxic_air_filter', 'small brass respirator housing with a slotted grille and a green-tinted glass eye')
item(G, 'filter_cartridge', 'short pale canister with a pleated paper filter visible at one end')
item(G, 'wreck_finder', 'small brass compass with an amber needle in a dark casing')
item(G, 'relic_scanner', 'a long dark antenna with a dish and one amber lamp')
item(G, 'schematic', 'a rolled sheet of old blue plans, frayed at one edge')
item(G, 'runaway_thruster', 'a scorched oversized thruster bell, cracked, with a faint orange glow inside')
item(G, 'ark_cell', 'heavy pale cylinder battery with a small green lamp, old and scuffed')
item(G, 'cargo_hold', 'a battered square cargo container with rust at its corners')
item(G, 'cutting_torch', 'a long industrial cutting torch with a blue flame tip')
item(G, 'minds_eye', 'a single round dark lens in a brass ring, a faint blue point at its centre')
item(G, 'seed_vault', 'a sealed frosted steel canister with a small green seedling stamped on it')
item(G, 'sensor_card', 'a flat dark card with a cyan circuit line and a brass contact strip')
item(G, 'feed_card', 'a flat dark card with a small camera lens printed on it and a brass contact strip',
     notes='Placeholder: the Sensor Card texture copied.')
item(G, 'probe_casing', 'a narrow dark capsule shell with fins, empty')
item(G, 'launcher_coil', 'a heavy ring of copper windings on a dark core')
item(G, 'data_core', 'small dark crystal block in a scarred metal cage, faint cyan glow')
item(G, 'data_shard', 'jagged dark crystal shard with a faint cyan edge')
item(G, 'relic_scrap', 'twisted piece of old rusted hull metal')
item(G, 'shield_cell', 'squat dark canister with a band of cold blue light round its middle')
item(G, 'ore_prospector', 'stubby brass probe with a dark grip and a pale teal crystal set in its tip')
item(G, 'tractor_beam', 'short brass emitter with a ring of coils and a faint cyan glow at its tip')
item(G, 'rcs_jets', 'small square brass block with four tiny nozzles pointing out of its corners')
item(G, 'ion_drive', 'slim andesite drive with a violet glow at a narrow nozzle')
item(G, 'mining_laser', 'long andesite barrel on a brass mount with a red glow at the muzzle')
item(G, 'repair_arm', 'jointed brass arm ending in a small welding tip with a cyan spark')
item(G, 'ion_shield_upgrade', 'small brass ring with a cyan coil set in it and four copper contact pins')
item(G, 'compact_gyro', 'tiny brass gimbal ring with a small steel flywheel and one cyan pin light')
item(G, 'gyro_stabiliser', 'squat brass gimbal ring with a spinning steel flywheel in its middle')
item(G, 'ion_shielding', 'thin brass cage around a glowing cyan coil, with a copper earth strap')
item(G, 'signal_mapper', 'small brass slate with a glowing cyan grid and three bright dots on it')
item(G, 'range_module', 'short brass mast with a cyan antenna tip and two thin rings round it, giving off faint waves')
item(G, 'storm_scanner', 'small brass dish on a stubby mast with a cyan lightning-shaped needle')
item(G, 'deflector', 'small dished steel emitter with a cyan ring and a faint shield glow')
item(G, 'landing_module', 'stubby andesite landing strut with a brass foot and a small downward vent')
item(G, 'running_lights', 'short brass strip set with three small round lamps, the middle one lit')
item(G, 'brass_trim', 'decorative curved brass trim plate with rivets (cosmetic part)')
item(G, 'cogwheel_crown', 'ring of small brass cogwheels forming a crown (cosmetic part)')
item(G, 'hull_door', 'steel ship door with a square window in the top half, standing upright')
item(G, 'core_mk3', 'heavy power core: steel shell, bright cyan-white center, three rings of cog teeth')
item(G, 'core_mk4', 'dense dark power core with a blazing white-cyan center and rings of cog teeth like a corona')
item(G, 'helper_drone', 'small cargo drone with four rotors and a claw underneath, andesite and brass')
item(G, 'helm', 'ship helm console: brass control panel with two levers and a small cyan screen',
     'Icon of the Helm block; the block itself is the GeckoLib model block/helm.')
item(G, 'cloud_collector', 'wide grey steel intake funnel narrowing to a short brass spout')
item(G, 'gravimeter', 'squat brass-trimmed steel mast with a crossbar on top, a heavy pendulum weight feeling for mass')
item(G, 'swarm_uplink', 'small brass dish antenna on a steel stalk, turned up toward a sun with a ring of tiny cyan sails round it',
     'Placeholder: a recoloured Signal Mapper icon (swarm-hud-module, 2026-12-09).')
item(G, 'mag_boots', 'one heavy grey robot boot with a violet electromagnet pad on its sole and a brass ankle band')
item(G, 'cortex', 'square computer chip: dark green board with a glowing pale-cyan core and pins on every side',
     'The AI\'s own chip; crafted onto a CC: Tweaked pocket computer as the Cortex upgrade.')
item(G, 'hud_link', 'small square chip in a dark steel-blue frame with a glowing cyan core and a bright cyan visor bar along its top edge',
     'Placeholder: a recoloured Cortex icon with a visor bar (hud-link-item, 2026-12-14). Fitted in the core, it completes the HUD.')
item(G, 'hud_link_mk2', 'small square chip in a dark plum frame with a glowing magenta core and a bright magenta visor bar along its top edge, a second thin bar under it',
     'Placeholder: the HUD Link icon recoloured magenta (hud-link-mk2, 2026-12-15). Fitted in the core, it completes the HUD and draws AR.')
item(G, 'survey_probe', 'dark round probe face with a violet-white ring round a black centre, brass corner bolts',
     'A probe payload that marks the black holes near where it lands.')

# ---------- items: body sections ----------
G = 'Body sections'
sections = {
    'drone_hull': 'small round drone hull: andesite casing, cyan eye light, cog detail',
    'rotor_arm': 'thin andesite drone arm ending in a small spinning rotor',
    'rotor_arm_mk2': 'reinforced brass drone arm with a larger ducted rotor',
    'sensor_dome': 'small glass sensor dome on an andesite base, cyan glow inside',
    'tool_claw': 'small mechanical claw with three copper fingers',
    'mech_torso': 'robot mech torso: andesite chest plate, brass trims, glowing cyan core window',
    'mech_pelvis': 'robot mech hip piece, andesite with brass joints',
    'mech_head': 'robot mech head with a visor slit glowing cyan',
    'mech_upper_arm': 'robot upper arm segment, andesite with a brass shoulder joint',
    'mech_forearm': 'robot forearm segment, andesite with a cog at the elbow',
    'mech_forearm_mk2': 'heavier robot forearm, brass plating and copper pistons',
    'mech_hand': 'robot hand with three thick fingers, copper and andesite',
    'mech_thigh': 'robot thigh segment, andesite with a brass knee cap',
    'mech_shin': 'robot shin segment, andesite with a piston',
    'mech_shin_mk2': 'heavier robot shin, brass armor and twin pistons',
    'mech_foot': 'flat robot foot with small thruster vents',
    'ship_keel': 'starship keel spine, long andesite beam with brass ribs',
    'ship_bow': 'pointed starship bow section, brass nose with a cyan window strip',
    'ship_bridge': 'starship bridge module with a wide cyan glass canopy',
    'ship_cargo_bay': 'boxy starship cargo bay with large hatch doors',
    'ship_dorsal_spine': 'starship dorsal spine with antennas and pipes',
    'ship_engine_nacelle': 'starship engine nacelle, copper nozzle and blue glow',
    'ship_engine_nacelle_mk2': 'larger brass starship engine nacelle with twin nozzles',
    'ship_hardpoint': 'starship hardpoint mount, square brass socket for tools',
    'ship_hull_segment': 'starship hull segment, andesite plating panel',
    'ship_hull_segment_mk2': 'reinforced starship hull segment, brass plating panel',
    'ship_rcs_cluster': 'cluster of four tiny maneuvering thruster nozzles',
    'ship_sensor_mast': 'tall thin sensor mast with a cyan beacon on top',
    'ship_ventral_fin': 'downward starship fin, andesite with brass edge',
    'ship_wing': 'short starship wing with copper heat fins',
}
for k, v in sections.items():
    item(G, k, v + ' (item icon of a body part)')
# The Shuttle, the Titan and the Colossus are drawn as one whole model each (entity/shuttle, entity/titan, the Colossus the Mech's at scale 5); their sections are
# items that show or hide parts of it, so they need icons but no models of their own.
whole = {
    'shuttle_nose': 'rounded shuttle nose cone, pale hull plates with a dark tip',
    'shuttle_windshield': 'shuttle cockpit windshield, wide dark cyan glass in a pale frame',
    'shuttle_dome': 'small round shuttle roof dome, pale plating',
    'shuttle_hull': 'shuttle hull section, pale plating with thin seams',
    'shuttle_ridge': 'shuttle dorsal ridge, a raised pale fin along the back',
    'shuttle_strut': 'shuttle landing strut, a folded steel leg with a flat foot',
    'shuttle_nacelle': 'shuttle engine nacelle, a pale pod with a glowing nozzle',
    'shuttle_aft': 'shuttle aft section with two engine bells',
    'colossus_torso': 'huge robot torso, thick rust-red plating, brass trims, a big glowing cyan core window',
    'colossus_pelvis': 'huge robot hip block, rust-red plating with heavy brass joints',
    'colossus_head': 'huge robot head with a wide visor slit glowing cyan and sensor lenses on top',
    'colossus_hand': 'huge robot hand, thick rust-red fingers with a tool socket in the palm',
    'colossus_back_frame': 'heavy robot back frame, a rust-red rack with two cargo pods and a thruster bell',
    'titan_saucer': 'wide flat disc-shaped hull section of a huge starship, grey plating with window rows',
    'titan_neck': 'thick connecting neck section of a huge starship',
    'titan_bridge': 'raised bridge dome of a huge starship with lit windows',
    'titan_deflector': 'round glowing dish set in a starship hull',
    'titan_nacelle': 'long engine nacelle of a huge starship with a glowing blue strip',
    'titan_pylon': 'angled pylon strut that holds an engine nacelle',
    'titan_bay_door': 'large hangar bay door with horizontal panels',
    'titan_sensor_array': 'sensor array panel with small lit lenses',
}
for k, v in whole.items():
    item(G, k, v + ' (item icon of a body part)',
         "Icon only: this section is part of the %s's one whole model." % ('Shuttle' if k.startswith('shuttle') else 'Colossus' if k.startswith('colossus') else 'Titan'))

# ---------- items: raw materials and intermediates ----------
G = 'Materials'
mats = {
    'plate': 'flat square grey metal plate with four rivets in the corners',
    'motor': 'small cylindrical electric motor with copper windings and a short shaft',
    'circuit': 'small green circuit board with gold traces and a black chip',
    'power_cell': 'small steel battery can with a terminal cap and a glowing cyan charge band',
    'superconductor': 'short frosted pale-blue bar wound with cyan coils, a few sparkles round it',
    'raw_ice_shards': 'pile of pale cyan ice shards, sharp crystal edges',
    'carbon_flakes': 'handful of dark grey-violet carbon flakes',
    'silicon_grit': 'pile of sandy tan silicon grit granules',
    'metallic_grains': 'pile of shiny silver-grey metal grains',
    'crushed_cryo_ice': 'crushed frosty blue ice powder in a small heap',
    'coolant_frame_plate': 'square metal plate with frosty blue coolant channels',
    'fine_carbon_powder': 'small heap of fine black carbon powder',
    'carbon_paste': 'blob of thick glossy black paste',
    'carbon_composite_plate': 'woven dark carbon-fiber plate with a sheen',
    'silicon_carbide_slurry': 'blob of grey-green gritty slurry',
    'silicon_carbide_coating': 'thin dark grey-green ceramic coating sheet',
    'thermal_shielding_tile': 'black ceramic heat shield tile with a white edge',
    'high_purity_graphite': 'glossy dark graphite ingot',
    'carbon_thread': 'spool of black carbon thread',
    'pure_silicon_dust': 'small heap of bright silver-white silicon dust',
    'quartz_wafer': 'thin round translucent quartz wafer disk',
    'wafer_mould': 'shallow grey metal casting tray with a round hollow in its middle',
    'doped_silicon_ingot': 'silicon ingot with faint blue-violet doping streaks',
    'high_efficiency_solar_cell': 'square dark blue solar cell with a silver grid',
    'advanced_sensor_unit': 'small electronic sensor box with a lens and a green status light',
    'refined_metal_nodule': 'smooth round polished metal nodule',
    'micro_alloy_sheet': 'thin flexible shiny alloy sheet, slightly curled',
    'high_output_solar_sail': 'folded gold-and-blue solar sail panel',
    'zero_g_precision_frame': 'precise square metal frame with graphite struts',
    'dyson_swarm_satellite_payload': 'compact satellite with folded solar panels on a frame',
    'dyson_shell_truss_module': 'heavy triangular truss segment with heat tiles',
    'rcs_thruster': 'small maneuvering thruster block with a nozzle and propellant line',
    'reaction_wheel_gyroscope': 'gyroscope with a spinning brass wheel inside a frame',
    'atmospheric_catalyst_core': 'glowing green-blue crystal core inside a metal cage',
    'void_alloy': 'dark violet-black metal ingot with a faint purple shimmer',
    'exotic_matter': 'a small near-black sphere of matter with a swirling core and a bright teal-to-violet rim, as if bent light',
}
for k, v in mats.items():
    item(G, k, v)
G = 'Unfinished (Sequenced Assembly)'
for k in ['zero_g_precision_frame', 'dyson_swarm_satellite_payload', 'dyson_shell_truss_module', 'rcs_thruster',
          'reaction_wheel_gyroscope', 'atmospheric_catalyst_core', 'high_output_solar_sail']:
    item(G, 'incomplete_' + k, 'half-built ' + mats[k] + ', parts missing, exposed frame',
         'Create convention: the finished icon with pieces missing. Generate from the finished icon (img2img) to keep them matched.')
item(G, 'incomplete_quantum_receiver', 'half-built receiver dish on a brass mount, panels missing, exposed frame',
     'Create convention: the finished block icon with pieces missing.')

G = 'Fluid buckets'
fluids = {
    'purified_water': ('clear light-blue water', '#A8DCFF'),
    'oxygen_gas': ('pale blue gas swirls', '#B4C8FF'),
    'hydrogen_gas': ('pale pink gas swirls', '#FFC8C8'),
    'nebulite_propellant': ('glowing orange propellant', '#FF9638'),
    'coolant_fluid': ('cyan coolant', '#78DCE6'),
    'liquid_silicon': ('glowing silver-white molten silicon', '#D0D8EE'),
    'bio_nutrient_slurry': ('thick green bio-nutrient slurry', '#6FA83A'),
}
for k, (d, c) in fluids.items():
    item(G, k + '_bucket', 'vanilla-style iron bucket filled with ' + d,
         'Keep the vanilla bucket shape; only the contents change. Fluid tint in code: ' + c + '.')

# ---------- blocks ----------
G = 'Blocks'
def block(asset, rel, desc, tile='yes', notes='', phase='now', model=''):
    add(G, asset, rel, '16x16', tile, 'RD image', (BLOCK if tile == 'yes' else BLOCK_FACE) + desc,
        (notes + ' ' + model).strip(), phase, model)

for k, (d, c) in {'silicate': ('sandy tan porous space rock', '#D9B38C'),
                  'ice': ('pale cyan frozen space rock with frost cracks', '#9FE2FF'),
                  'carbon': ('dark grey-violet sooty space rock', '#6E6A80'),
                  'metallic': ('silver-grey metallic space rock with shiny flecks', '#B8C2CC')}.items():
    block('asteroid_' + k, 'block/asteroid_%s.png' % k, d,
          notes='Dust kind color ' + c + '. Worlds have huge surfaces of it: it must tile without visible seams or repeats.')
block('scaffold', 'block/scaffold.png', 'light andesite metal scaffold grid with open gaps')
block('backup_core', 'block/backup_core.png', 'brass machine casing with a glowing cyan core window in the center',
      tile='no', notes='All six faces use this one texture now (cube_all).')
block('vessel_sensor', 'block/vessel_sensor.png', 'dark violet-grey sensor block with an orange-red ring in the middle',
      tile='no', notes='Placeholder: the Tether Anchor texture hue-shifted (the ring to orange-red, the casing to violet-grey). All six faces use it.')
block('tether_anchor', 'block/tether_anchor.png', 'heavy andesite anchor block with a brass ring in the middle',
      tile='no', notes='All six faces use this one texture now.')
block('sky_sensor', 'block/sky_sensor.png', 'blue-grey steel sensor block with a cyan glass lens ring in the middle',
      tile='no', notes='Placeholder: the Tether Anchor texture hue-shifted (the ring to cyan, the casing to blue steel). All six faces use it.')
block('hull_camera', 'block/hull_camera.png', 'small camera lens: a cyan glass lens in a dark steel ring, seen head on',
      tile='no', notes='Placeholder: the Sky Sensor texture copied; the model shows its middle 6 x 6 as the lens, hull plating round it.')
block('video_screen', 'block/video_screen.png', 'dark blue-black glass screen face with faint scanlines, no border',
      tile='yes', notes='Placeholder: plain dark scanlines, no border, so joined screens look like one face; the other faces are hull plating.')
block('survey_scanner', 'block/survey_scanner.png', 'dark green-grey sensor block with a lime-green ring in the middle',
      tile='no', notes='Placeholder: the Tether Anchor texture hue-shifted (the ring to lime green, the casing to dark green-grey). All six faces use it.')
block('matter_extractor_front', 'block/matter_extractor_front.png', 'heavy dark-violet machine face with a round iris intake in its middle, rimmed in brass, a teal glow deep inside', tile='no',
      notes='Placeholder: drawn by hand, a brass-rimmed frame round a teal ring. The face toward the casing it stands in front of.')
block('matter_extractor_side', 'block/matter_extractor_side.png', 'dark-violet riveted machine casing with a brass band across it', tile='no',
      notes='Placeholder: drawn by hand, the frame with a brass band.')
block('matter_extractor_top', 'block/matter_extractor_top.png', 'top plate of the dark-violet machine with a vent grille', tile='no',
      notes='Placeholder: drawn by hand, the frame with vent slots.')
block('station_anchor_side', 'block/station_anchor_side.png', 'small brass station core casing, a warmer cousin of the Station Core', tile='no',
      notes='Placeholder: the Station Core side with its colours swapped toward brass.')
block('station_anchor_top', 'block/station_anchor_top.png', 'top of the small brass station core', tile='no',
      notes='Placeholder: the Station Core top with its colours swapped toward brass.')
block('station_anchor_bottom', 'block/station_anchor_bottom.png', 'bottom of the small brass station core', tile='no',
      notes='Placeholder: the Station Core bottom with its colours swapped toward brass.')
block('reaction_wheel_gyroscope_side', 'block/reaction_wheel_gyroscope_side.png', 'andesite casing with a brass band round its middle', tile='no')
block('reaction_wheel_gyroscope_end', 'block/reaction_wheel_gyroscope_end.png', 'andesite casing with a brass wheel and a cyan hub', tile='no')
block('airship_envelope', 'block/airship_envelope.png', 'pale patched canvas with a stitched seam')
block('gondola_hull', 'block/gondola_hull.png', 'dark oiled planks with brass rivets at the corners')
block('bio_engine_side', 'block/bio_engine_side.png', 'brass engine casing with green glass tubes', tile='no')
block('bio_engine_back', 'block/bio_engine_back.png', 'brass plate with a shaft hole in the middle', tile='no')
block('bio_engine_nozzle', 'block/bio_engine_nozzle.png', 'dark nozzle with a green glow in its throat', tile='no')
block('relay', 'block/relay.png', 'dark andesite casing with a small unlit signal dish in the center', tile='no')
block('relay_lit', 'block/relay_lit.png', 'the same andesite casing with the signal dish glowing cyan', tile='no')
block('charging_pad_top', 'block/charging_pad_top.png', 'dark metal plate seen from above with a square copper charging coil glowing cyan and brass corner rivets', tile='no')
block('charging_pad_side', 'block/charging_pad_side.png', 'dark metal casing, the lower half of the block, with a thin glowing cyan band', tile='no')
block('heater_side', 'block/heater_side.png', 'steel heater casing with a dark slotted grille and corner rivets, cold', tile='no')
block('heater_side_heated', 'block/heater_side_heated.png', 'the same steel heater casing, its grille glowing orange', tile='no')
block('heater_side_superheated', 'block/heater_side_superheated.png', 'the same steel heater casing, its grille glowing bright cyan', tile='no')
block('heater_top', 'block/heater_top.png', 'dark steel plate seen from above with a checkered vent grate in the middle', tile='no')
block('fabricator_side', 'block/fabricator_side.png', 'steel machine casing with a plum panel and a thin glowing cyan output slot, corner rivets', tile='no')
block('fabricator_top', 'block/fabricator_top.png', 'steel plate seen from above with a three by three grid of dark crafting cells, each lit cyan in the middle', tile='no')
block('blueprint_printer_side', 'block/blueprint_printer_side.png', 'steel machine casing tinted blueprint blue, a pale grid panel with a thin glowing cyan print head slot, corner rivets', tile='no')
block('blueprint_printer_top', 'block/blueprint_printer_top.png', 'blue steel plate seen from above, a schematic sheet clamped under glass with white grid lines', tile='no')
block('dust_tank', 'block/dust_tank.png', 'riveted steel tank face with a round glass window showing grey and ochre dust swirling inside, a brass band across it', tile='no')
block('light_alloy_plating', 'block/light_alloy_plating.png', 'pale silver-blue hull plate, two panels with a thin seam across the middle, small cyan corner rivets', tile='yes')
block('hull_plating', 'block/hull_plating.png', 'steel grey hull plate, two panels with a dark seam across the middle, brass rivets down both edges', tile='yes')
block('armored_plating', 'block/armored_plating.png', 'heavy dark plum-grey armor plate with a cross brace and big brass bolts at the corners and edges', tile='yes')
block('plum_hull_plating', 'block/plum_hull_plating.png', 'the Hull Plate recoloured plum: two panels with a dark seam, rivets down both edges', tile='yes')
block('cyan_hull_plating', 'block/cyan_hull_plating.png', 'the Hull Plate recoloured teal cyan', tile='yes')
block('pale_hull_plating', 'block/pale_hull_plating.png', 'the Hull Plate recoloured pale grey-white, like an ark panel', tile='yes')
block('dark_hull_plating', 'block/dark_hull_plating.png', 'the Hull Plate recoloured near-black', tile='yes')
block('hazard_plating', 'block/hazard_plating.png', 'a hull plate painted in diagonal yellow and black hazard stripes, dark steel rim', tile='yes')
block('viewport', 'block/viewport.png', 'steel-framed ship window, clear glass with two pale cyan streaks, small brass rivets at the corners; cutout, transparent centre', tile='yes')
block('viewport_pane_top', 'block/viewport_pane_top.png', 'the edge of a thin viewport: steel frame seen end on', tile='yes')
block('deck_grating', 'block/deck_grating.png', 'open steel deck grating, a grid of narrow bars in a dark frame, holes transparent; cutout', tile='yes')
block('hull_door_bottom', 'block/hull_door_bottom.png', 'lower half of a steel ship door: framed panel with a brass latch and a diagonal tread pattern near the foot', tile='no')
block('hull_door_top', 'block/hull_door_top.png', 'upper half of the same door: framed panel with a square window cut through (transparent) and a cyan strip below it', tile='no')
block('hull_hatch', 'block/hull_hatch.png', 'a square steel hatch: framed, a dark X brace, a small cyan handle near one edge', tile='no')
block('sliding_hatch', 'block/sliding_hatch.png', 'a sliding steel door panel: horizontal ribs, a thin cyan seam down the middle, hazard stripes on the two side edges', tile='yes')
block('iris_hatch', 'block/iris_hatch.png', 'a shut steel iris seen face on: eight curved blades meeting at the middle, in two tones, dark rim, brass corner rivets', tile='no')
block('iris_blade', 'block/iris_blade.png', 'one iris blade, drawn stretched along the blade: steel with a cyan lip at the inner edge and a seam along one side', tile='no')
block('hull_frame', 'block/hull_frame.png', 'side of a steel I-beam running up the block: flanges at both edges, a row of brass rivets down the web', tile='yes')
block('hull_frame_end', 'block/hull_frame_end.png', 'the end of the same steel I-beam: an I profile on dark steel', tile='yes')
block('hull_truss', 'block/hull_truss.png', 'an open steel lattice: a square frame with an X of struts, brass rivets at the corners; cutout, open between the struts', tile='yes')
block('gravity_generator_face', 'block/gravity_generator_face.png', 'the emitter face of a gravity generator: a dark steel ring around a deep violet lens, unlit, four brass clamps at the edges', tile='no')
block('gravity_generator_face_lit', 'block/gravity_generator_face_lit.png', 'the same emitter face running: the violet lens glowing bright with a soft pale-violet ring around it', tile='no')
block('gravity_generator_side', 'block/gravity_generator_side.png', 'side of a heavy steel machine casing with a band of violet coil windings across the middle', tile='no')
block('gravity_generator_back', 'block/gravity_generator_back.png', 'the plain steel back plate of the same casing, four bolts, where it is fixed to a floor or wall', tile='no')
block('artificial_mass', 'block/artificial_mass.png', 'a heavy dark steel cube casing with a dense core seen through a round violet-black window, unlit, brass corner clamps', tile='no')
block('artificial_mass_lit', 'block/artificial_mass_lit.png', 'the same casing running: the window glows deep violet with a pale ring, as if something very heavy sits inside', tile='no')
block('hull_lamp', 'block/hull_lamp.png', 'a ship lamp, dark: steel frame with brass corner rivets around a dim plum-grey glass panel', tile='yes')
block('hull_lamp_on', 'block/hull_lamp_on.png', 'the same ship lamp lit: the panel glows pale cyan-white', tile='yes')
block('wired_hull_plate', 'block/wired_hull_plate.png', 'a dark hull plate with a copper wire laid in a groove across the middle and a lit dot at each end (a placeholder: dark_hull_plating with the wire drawn on)', tile='yes')
block('wired_conduit', 'block/wired_conduit.png', 'dark hull plating with a copper wire crossed on it, bright at the middle: it is wrapped on the post and the arms of the conduit (a placeholder: dark_hull_plating with the wire drawn on)', tile='yes')
block('storage_link_cable', 'block/storage_link_cable.png', 'a dark steel braided cable, cyan strands crossing diagonally over a steel base, edged in darker steel: it is wrapped on the post and the arms of the Storage Link Cable (a placeholder drawn by hand with PIL)', tile='yes')
block('hull_battery', 'block/hull_battery.png', 'a dark hull block with a recessed frame holding three upright brass cells and a green charge bar along its foot, the same on every face (a placeholder: dark_hull_plating with the cells drawn on)', tile='no')
block('jump_drive', 'block/jump_drive.png', 'a dark hull block with a recessed square frame round a violet ring and a white-hot core, the same on every face (a placeholder: dark_hull_plating with the ring drawn on)', tile='no')
block('light_strip', 'block/light_strip.png', 'a thin ship light panel, dark: steel plate with a dim band across the middle', tile='yes')
block('light_strip_on', 'block/light_strip_on.png', 'the same light panel lit: the band glows pale cyan-white', tile='yes')
block('pylon_stone', 'block/pylon_stone.png', 'pale grey stone banded with thin lines of cold blue metal, the body of a tall pylon')
block('shield_pylon', 'block/shield_pylon.png', 'pale grey stone with a shaft socket at its middle and a ring of cold blue metal', tile='no')
block('paint_fugitive_rust', 'block/paint_fugitive_rust.png', 'pitted rust brown metal plates, a hull paint')
block('paint_ark_white', 'block/paint_ark_white.png', 'clean pale panels with thin seams, a hull paint')
block('paint_mind_black', 'block/paint_mind_black.png', 'near black casing with thin blue lines, a hull paint')
block('paint_hazard_stripes', 'block/paint_hazard_stripes.png', 'diagonal yellow and black hazard stripes, a hull paint')
block('cargo_railgun', 'block/cargo_railgun.png', 'blue-grey steel housing with two long copper rails and a square muzzle')
block('railgun_catcher', 'block/railgun_catcher.png', 'amber-grey steel housing with a wide padded square throat')
block('probe_capsule', 'block/probe_capsule.png', 'scorched pale metal plating of a landing pod')
block('probe_launcher', 'block/probe_launcher.png', 'dark steel housing with a round barrel mouth at the centre')
block('relic_hull', 'block/relic_hull.png', 'pitted grey ship hull plate, old rivets, scorched and streaked with rust, plain')
block('relic_seat', 'block/relic_seat.png', 'worn brown seat cushion, cracked, with a grey metal frame')
block('relic_casing', 'block/relic_casing.png', 'smooth black machine casing with thin dim blue lines')
block('relic_array', 'block/relic_array.png', 'dark grid of small dead sensor lenses, faint teal')
block('engine_assembly', 'block/engine_assembly.png', 'heavy grey engine housing with a scorched copper turbine ring in the middle',
      notes='Placeholder drawn by script until RD art (heavy-part-blocks).')
block('reactor_housing', 'block/reactor_housing.png', 'thick dark green reactor casing with a dim glowing core slot, warning stripes',
      notes='Placeholder drawn by script until RD art (heavy-part-blocks).')
block('cargo_crane', 'block/cargo_crane.png', 'yellow steel crane lattice with diagonal struts, heavy and dented',
      notes='Placeholder drawn by script until RD art (heavy-part-blocks).')
block('relic_smashed_instruments', 'block/relic_smashed_instruments.png', 'a console of cracked dials and dead screens, glass scattered')
block('relic_pod_cradle', 'block/relic_pod_cradle.png', 'an empty escape-pod cradle: clamps open, a dark round socket')
block('relic_cargo_rack', 'block/relic_cargo_rack.png', 'a metal cargo rack, a few crates strapped, most shelves bare')
block('relic_crossed_chart', 'block/relic_crossed_chart.png', 'a pale star chart on a panel, worlds circled and crossed out in red')
block('wreck_nav_light', 'block/wreck_nav_light.png', 'a green nav lens in a scorched housing, blinking: two frames, dim and lit')
block('wreck_emergency_light', 'block/wreck_emergency_light.png', 'a red emergency lens behind a cracked grille, glowing steady')
block('wreck_sparks', 'block/wreck_sparks.png', 'a torn panel with burnt cables, a few bright yellow sparks')
block('relic_locker', 'block/relic_locker.png', 'rust orange metal locker door with a heavy latch')
block('relic_core', 'block/relic_core.png', 'dark housing with a faintly glowing cyan crystal core in the middle')
block('monolith_stone', 'block/monolith_stone.png', 'smooth black stone with a faint vertical grain, plain, the body of a tall monolith')
block('data_monolith', 'block/data_monolith.png', 'smooth black glassy stone with faint carved lines of data running up it', tile='no')
block('data_monolith_lit', 'block/data_monolith_lit.png', 'the same black stone with its carved lines glowing soft violet', tile='no')
block('electrolyzer_side', 'block/electrolyzer_side.png', 'machine side: copper tank with glass window showing bubbling water',
      tile='no', model='Wants a real model: RD 3D blocky, Minecraft Java export. Leave the shaft hole on both ends (Create draws the turning shaft).')
block('electrolyzer_end', 'block/electrolyzer_end.png', 'machine end face: andesite casing with a shaft hole in the middle', tile='no')
block('spinner_side', 'block/spinner_side.png', 'machine side: brass casing with a spinning spool of black thread visible',
      tile='no', model='Wants a real model: RD 3D blocky, Minecraft Java export. Leave the shaft hole on both ends; the spool could spin later (GeckoLib).')
block('spinner_end', 'block/spinner_end.png', 'machine end face: brass casing with a shaft hole in the middle', tile='no')
ores = {'coal': 'black coal lumps', 'copper': 'orange and green copper veins', 'gold': 'bright gold flecks',
        'iron': 'pale tan iron ore flecks', 'lead': 'dull blue-grey lead nuggets', 'lithium': 'pale pink-white lithium crystals',
        'nickel': 'pale yellow-green nickel grains', 'platinum': 'bright silver-white platinum flecks',
        'quartz': 'white quartz crystals', 'redstone': 'glowing red redstone specks',
        'void_alloy': 'dark violet crystals with a faint glow', 'zinc': 'pale blue-green zinc flecks'}
for k, d in ores.items():
    block('asteroid_%s_ore' % k, 'block/asteroid_%s_ore.png' % k, 'dark grey asteroid rock with embedded ' + d,
          notes='An ore inside asteroid rock: it tiles like the rock around it.')
for k, d in {'silicate': 'sandy tan', 'ice': 'pale cyan', 'carbon': 'dark grey-violet', 'metallic': 'silver-grey'}.items():
    block('rich_asteroid_' + k, 'block/rich_asteroid_%s.png' % k,
          d + ' space rock packed with bright crystal clusters of the same colour',
          notes='A rich vein: a denser, brighter cousin of asteroid_%s.' % k)
for k, d in (('silicate', 'pale grey-white'), ('ice', 'icy blue'), ('carbon', 'violet'), ('metallic', 'amber orange')):
    block('crystal_' + k, 'block/crystal_%s.png' % k, 'a small cluster of glowing ' + d + ' crystal spikes on a clear background', tile='no',
          notes='Drawn as a cross (two crossed planes), like an amethyst cluster; the item uses the same texture flat.')
block('dense_core', 'block/dense_core.png', 'very dark violet-black compressed rock with a faint glowing violet seam, heavy and smooth',
      notes='The heavy heart of a big asteroid; it glows a little.')
faces = [
    ('chemical_thruster_side', 'steel thruster casing with copper fuel lines'),
    ('chemical_thruster_back', 'steel back plate with a fuel pipe inlet and four bolts'),
    ('chemical_thruster_nozzle', 'dark round thruster bell seen end on, an orange glow in its throat'),
    ('ion_thruster_side', 'slim andesite thruster casing with a violet coil band'),
    ('ion_thruster_back', 'andesite back plate with a cable socket'),
    ('ion_thruster_nozzle', 'narrow ion nozzle seen end on with a violet glow'),
    ('rcs_thruster_side', 'small grey steel casing crossed by two brass braces, a brass rivet in the middle'),
    ('rcs_thruster_back', 'small grey steel back plate crossed by two brass braces'),
    ('rcs_thruster_nozzle', 'small dark square jet nozzle seen end on, set in a grey steel plate with brass corners'),
    ('cloud_siphon_side', 'brass casing with a small dust gauge window'),
    ('cloud_siphon_end', 'wide intake grille with a faint cyan glow behind it'),
    ('docking_clamp_face', 'docking clamp face: square steel collar with four yellow and black clamp jaws'),
    ('docking_clamp_side', 'steel casing with a yellow and black hazard band'),
    ('docking_clamp_back', 'plain steel back plate with four bolts'),
    ('repair_bay', 'repair bay controller: orange-tinted steel panel with a wrench emblem and a small status light (a placeholder: the docking clamp face, tinted)'),
    ('repair_bay_frame', 'repair bay frame: orange-tinted open steel girder (a placeholder: the scaffold, tinted)'),
    ('asteroid_tug_face', 'asteroid tug face: rust-tinted steel collar with heavy grapple jaws'),
    ('asteroid_tug_side', 'rust-tinted steel casing with a hazard band'),
    ('asteroid_tug_back', 'rust-tinted steel back plate with four bolts'),
    ('mag_clamp_face', 'mag clamp face: steel rim round a flat blue-grey electromagnet pad with copper coil ends'),
    ('mag_clamp_side', 'steel casing with a copper coil band'),
    ('mag_clamp_back', 'steel back plate with a cable socket and four bolts'),
    ('holo_projector_top', 'dark plate with a round cyan glowing lens array'),
    ('holo_projector_side', 'dark steel casing with a thin cyan strip'),
    ('holo_projector_bottom', 'plain dark steel base plate'),
    ('kinetic_drive_base_side', 'andesite casing with a brass gear housing'),
    ('kinetic_drive_base_end', 'andesite casing with a shaft hole in the middle'),
    ('launch_controller_front', 'control panel with a small screen and a red launch button'),
    ('launch_controller_side', 'steel casing with a cable conduit'),
    ('launch_controller_top', 'steel top plate with vents'),
    ('magnetic_barrel_nozzle', 'end of a magnetic launch barrel: copper rings around a dark bore'),
    ('payload_chamber', 'steel chamber casing with a hatch and copper coil bands'),
    ('quantum_receiver_side', 'brass mount casing with cable ribs'),
    ('quantum_receiver_end', 'receiver mount face with a cyan energy focus'),
    ('solar_tracker_side', 'brass mount casing under a solar panel, gold-lit seams'),
    ('solar_tracker_end', 'top of a solar tracker: dark blue photovoltaic cells in a brass frame'),
    ('solar_tracker_mk2_side', 'brighter brass casing under a wide gold-edged solar sail'),
    ('solar_panel_top', 'flat solar panel face: dark blue cells in a grey grid with a light frame'),
    ('solar_panel_side', 'thin grey metal panel frame, half a block high'),
    ('solar_panel_bottom', 'underside of a solar panel: plain grey plate'),
    ('swarm_dish_top', 'top of a swarm dish: a shallow silver receiving dish with a gold focus at its middle, catching beamed light'),
    ('swarm_dish_side', 'thin steel dish mount, half a block high, with a faint gold seam'),
    ('swarm_dish_bottom', 'underside of a swarm dish: plain steel plate with a ring of bolts'),
    ('greenhouse_top', 'top of a greenhouse: pale glass panes in a grey steel cross frame, green leaves seen through it'),
    ('greenhouse_side', 'side of a greenhouse: pale glass in a grey steel frame over a planted bed, green leaves above a strip of dark soil'),
    ('greenhouse_bottom', 'underside of a greenhouse: plain grey steel plate with a round blue water inlet'),
    ('steam_turbine_side', 'copper boiler casing with rivets and a small pressure gauge'),
    ('steam_turbine_end', 'turbine face: a copper vent ring round the shaft, a faint orange glow'),
    ('solar_tracker_mk2_end', 'top of a stronger solar tracker: a gold-framed high-output sail of fine cells'),
    ('station_core_side', 'steel station core casing with a glowing cyan band and corner rivets'),
    ('station_core_top', 'top of the station core: a round cyan-lit hub'),
    ('station_core_bottom', 'bottom of the station core: plain steel with a ring of bolts'),
]
for k, d in faces:
    block(k, 'block/%s.png' % k, d, tile='no',
          notes='The Uplink Seat uses these faces too.' if k.startswith('station_core') else
          'Placeholder until the owner\'s sun_track model (the solar tracker array, art drop 2).' if k.startswith('solar_tracker') else '')
block('helm_particle', 'block/helm_particle.png', 'dark mossy green-grey speckled metal, plain', tile='no',
      notes='Only the break and walk particles of the Helm block (its body is the GeckoLib model block/helm).')
for n, d in [(1, 'one short thin dark crack'), (2, 'a branching dark crack across the face'),
             (3, 'many dark cracks spread over the whole face, about to break')]:
    block('wear_crack_%d' % n, 'block/wear_crack_%d.png' % n, d + ', on a transparent background', tile='no',
          notes='Wear stage %d of 3: an overlay drawn over the worn block\'s own texture (cutout), so everything but the cracks stays transparent.' % n)
# Act III slice (ruined_earth, the Atmospheric Portal, the Spire): placeholders exist, so they are ordinary rows now.
block('ashen_slag', 'block/ashen_slag.png', 'grey-black ashen slag ground with cinders', phase='11',
      notes='The whole ruined Earth surface: it must tile without visible seams. The Spire turns it into soil.')
block('portal_frame', 'block/portal_frame.png', 'brass and andesite portal frame block with a pale-blue inlay', tile='no',
      phase='11', notes='Built into a flat rectangle (up to 32 x 32 inside) around the Atmospheric Portal.')
block('atmospheric_portal', 'block/atmospheric_portal.png', 'swirling pale-blue atmosphere, translucent', tile='no', phase='11',
      notes='The portal pane: drawn translucent on a thin plate. Still static; an animated strip (like the Nether portal) can come later.')
block('terraforming_spire', 'block/terraforming_spire.png', 'terraforming machine face: green-lit brass column with a glowing emitter',
      tile='no', phase='12', notes='The single-block Spire of the Act III slice; the multiblock with its 3D model is a future row.')

# ---------- HUD and GUI (larger, mixed sizes) ----------
G = 'HUD & GUI'
for k, d in {'energy_full': 'full segment', 'energy_half': 'half-filled segment', 'energy_empty': 'empty segment',
             'energy_empty_warning': 'empty segment flashing red warning'}.items():
    add(G, k, 'gui/sprites/hud/%s.png' % k, '90x9', 'no', 'RD image',
        'pixel art HUD energy bar, 90x9, ten cyan battery cells in a row, ' + d + ', transparent background',
        'Replaces the hunger bar slot. Must stay exactly 90x9.')
for k, (d, c) in {'metallic': ('silver-grey metal grains', '#B8C2CC'), 'silicate': ('sandy tan rock grit', '#D9B38C'),
                  'ice': ('pale cyan ice shards', '#9FE3FF'), 'carbon': ('dark grey-violet soot flakes', '#6E6A80')}.items():
    add(G, 'dust_icon_' + k, 'gui/sprites/hud/dust_%s.png' % k, '9x9', 'no', 'RD image',
        'tiny pixel art icon, 9x9, a small pile of ' + d + ' (' + c + '), dark 1px outline, transparent background',
        'Beside the dust amounts in the HUD meter, the Replicator prices and the Dust Sensor panel. Must stay 9x9; it reads at a glance, so keep the shape simple and distinct from the other three kinds (placeholders: diamond, block, cross, disc).')
add(G, 'dust_icon_comet', 'gui/sprites/hud/dust_comet.png', '9x9', 'no', 'RD image',
    'tiny pixel art icon, 9x9, a small pale violet comet (#E6B8FF) with a short fading tail, dark 1px outline, transparent background',
    'Beside the Comet Dust amount in the HUD meter (its row shows only while some is held), the Replicator prices and the Dust Sensor. Placeholder drawn by script (`comet-dust`, 2026-12-19).')
gui = [
    ('kit_panel', 'gui/sprites/kit/panel.png', '72x72',
     'pixel art sci-fi GUI frame, steel rim with corner badges, blue circuit band, plain dark plum middle, 9-slice friendly',
     "The owner's GUI kit 2 (2026-11-03), nine-slice with a 24 px border. A brass version is coming from RD: same size and border."),
    ('kit_button', 'gui/sprites/kit/button.png', '70x20',
     'pixel art GUI button bar, rounded steel ends, cyan studs top and bottom, dark circuit middle',
     'Kit 2, nine-slice (6 px ends, 4 px top and bottom); hover and disabled are tints of it.'),
    ('kit_slot', 'gui/sprites/kit/slot.png', '18x18', 'pixel art item slot, steel rim, plain dark plum inside', 'Kit 2.'),
    ('kit_slot_lit', 'gui/sprites/kit/slot_lit.png', '18x18', 'pixel art item slot, steel rim, lit blue inside', 'Kit 2: a selected slot.'),
    ('kit3_thin_panel', 'gui/sprites/kit/thin_panel.png', '12x12',
     'pixel art thin GUI frame, 1px dark outline, 1px andesite grey rim, small brass rivet in each corner, fully transparent middle, 9-slice friendly',
     "Kit 3 of the UI redo (2026-12-02, row n1202k-ui-art-kit), nine-slice with a 4 px border; the middle stays transparent (the code fills it, see-through). Placeholder drawn to the style guide."),
    ('module_wheel', 'gui/sprites/hud/module_wheel.png', '128x128',
     'pixel art radial selection wheel, six segments, dark translucent metal with cyan highlight', 'Same: code change needed.'),
    ('milestone_toast_icon', 'gui/sprites/toast/milestone.png', '16x16',
     'pixel art icon of a glowing AI core with a data spark', 'Toast shows no icon now; code change needed.'),
    ('ai_core_glyph', 'gui/sprites/icon/ai_core.png', '16x16',
     'pixel art glyph of a glowing AI core, cyan ring round a bright eye, brass mounting ticks',
     "The Replicator's mark: its Codex page (the page's sprite) and its JEI category. Placeholder drawn by script until RD art."),
    ('mod_logo', 'src/main/resources/logo.png', '500x100',
     'pixel art game logo banner: "VOID RECLAIMER" on one line in rusted metal letters with cyan and magenta neon, over stars',
     'neoforge.mods.toml logoFile, drawn unblurred (logoBlur false) in the mod list.'),
]
for asset, rel, size, prompt, notes in gui:
    add(G, asset, rel, size, 'no', 'RD image', prompt, notes, 'optional')

G = 'Holo-displays'
add(G, 'holo_panel', 'holo/panel.png', '16x16', 'no', 'RD image',
    'pixel art translucent hologram panel, faint scanlines, white and light grey, 16x16',
    'Tinted in code, so keep it white and grey. HoloTexturesTest checks the texel the globe marks sample: it must stay opaque white.')
add(G, 'holo_glow', 'holo/glow.png', '16x16', 'no', 'RD image',
    'pixel art soft round glow, white fading to transparent, 16x16',
    'Tinted in code, so keep it white.')

G = 'Sky'
add(G, 'sun', 'environment/sun.png', '64x64', 'no', 'RD image',
    'pixel art distant pale star on transparent background, soft glow, small bright core',
    'Deep space draws vanilla\'s sun texture now (DeepSpaceEffects). A custom one needs a one-line code change.', 'optional')

# ---------- 3D models (GeckoLib), redo with RD's blocky 3D mode ----------
G = 'Body models (GeckoLib)'
RIG_NOTE = ('RD 3D style rd_lowpoly__blocky -> export .bbmodel -> in Blockbench convert to a GeckoLib model and export '
            '.geo.json. Keep the bone names and pivots listed here (they are the socket contract with the chassis JSON), '
            'keep the texture size, then repaint or regenerate the _accent mask.')
def in_kit(kind, name):
    # its source is a spec of the model kit (tools/art/models): change the spec, not the files
    return os.path.exists('tools/art/models/specs/%s/%s.js' % (kind, name))
def geo_bones(path):
    import json
    g = json.load(open(path))['minecraft:geometry'][0]
    return g['description'].get('texture_width'), [b['name'] for b in g['bones']]
desc = dict(sections)
desc.update({k: v.replace(ITEM, '') for k, v in [(r['asset'], r['prompt']) for r in rows if r['group'] == 'Tools & modules']})
rig_desc = {
    'drone': 'complete small hovering robot drone: round andesite hull, four rotor arms, sensor dome on top, small claw underneath',
    'mech': 'complete humanoid robot mech: andesite and brass plating, cyan visor, piston limbs, Create mod style',
    'ship': 'complete small starship: keel spine, pointed bow, bridge canopy, engine nacelles, short wings, Create mod style',
}
for sub in ['body', 'first_person', 'section', 'module']:
    for f in sorted(os.listdir(A + '/geo/' + sub)):
        name = f.replace('.geo.json', '')
        path = A + '/geo/%s/%s' % (sub, f)
        tex, bones = geo_bones(path)
        if sub == 'body':
            prompt = rig_desc[name] + '; boxy Minecraft-style model'
            note = 'Full rig: every socket is a bone named after the chassis socket id. ' + RIG_NOTE
        elif sub == 'first_person':
            prompt = 'first-person view of the ' + name + "'s arms/front: " + rig_desc[name] + '; boxy Minecraft-style model'
            note = 'Shown in first person (5b). ' + RIG_NOTE
        else:
            prompt = desc.get(name, name) + '; single body part, boxy Minecraft-style model'
            note = RIG_NOTE
        rows.append(dict(group=G, asset=name + ' (' + sub.replace('_', ' ') + ')', file='', size='%sx%s tex' % (tex, tex),
                         tileable='no', method='model kit' if in_kit('module', name) else 'RD 3D blocky', phase='now',
                         status='made in code (model kit)' if in_kit('module', name)
                         else 'RD art (promoted)' if 'entity/body/%s.png' % name in promoted else 'art drop 1 (redo optional)',
                         model=path, prompt=prompt,
                         notes=note + ' Bones: ' + ', '.join(bones)))
anims = {}
import json
for f in sorted(os.listdir(A + '/animations/body')):
    anims[f.split('.')[0]] = list(json.load(open(A + '/animations/body/' + f))['animations'].keys())
anim_desc = {'idle': 'gentle hover bob, cogs turning slowly', 'thrust': 'leaning into thrust, cogs spinning fast',
             'brake': 'pitching back to brake', 'low_power': 'drooping, cogs winding down', 'module_work': 'tool arm working, cogs spinning',
             'rotor_spin': 'rotors spinning'}
for rig, names in anims.items():
    for n in names:
        short = n.split('.')[-1]
        rows.append(dict(group='Body animations', asset=n, file='', size='-', tileable='no', method='RD 3D animate',
                         status='art drop 1 (redo optional)', phase='now', model=A + '/animations/body/%s.animation.json' % rig,
                         prompt='%s: %s' % (rig, anim_desc.get(short, short)),
                         notes='Animate the RD model by prompt, export with the .bbmodel, then keep this exact animation name and our bone names (RD auto-rigs its own bones, so retarget in Blockbench).'))

# ---------- entity skins (GeckoLib) ----------
G = 'Body skins (GeckoLib)'
for f in sorted(os.listdir(T + 'entity/body')):
    rel = 'entity/body/' + f
    name = f[:-4]
    accent = name.endswith('_accent')
    if in_kit('module', name[:-7] if accent else name):
        add(G, name, rel, size_of(rel), 'no', 'model kit', 'painted by the model kit with its model', 'Change the spec in tools/art/models/specs/module, not the picture.')
        rows[-1]['status'] = 'made in code (model kit)'
        continue
    add(G, name, rel, size_of(rel), 'no', 'Blockbench (paint mask)' if accent else 'comes with the RD 3D model',
        ('accent mask: white where the player\'s accent color shows, transparent elsewhere' if accent else
         'the texture atlas exported with the RD 3D model of this part'),
        ('Paint over the base texture in Blockbench: RD does not make masks. Tinted in code, so keep it white/greyscale.' if accent else
         'RD exports a texture atlas with the model. Set its size to this one (or tell me if it changes).'))

# ---------- models that are missing ----------
G = 'Missing module models'
import re
# every module item made by module(...) or tool(...): the tools are modules too, and draw nothing without a model
modules = re.findall(r'DeferredItem<ModuleItem>\s+\w+\s*=\s*\w+\(\s*"([a-z0-9_]+)"', open('src/main/java/com/voidreclaimer/registry/ModItems.java').read())
for m in modules:
    if os.path.exists(A + '/geo/module/%s.geo.json' % m):
        continue  # already modelled: listed under Body models
    rows.append(dict(group=G, asset=m, file=T + 'entity/body/%s.png' % m, size='64x64 tex', tileable='no',
                     method='RD 3D blocky', status='missing', phase='now (5b)', model=A + '/geo/module/%s.geo.json' % m,
                     prompt=desc.get(m, m) + '; small module that mounts on a robot body, boxy Minecraft-style model',
                     notes='Not drawn on the body until it has a model. Bones like thruster_mk1: '
                           '<id> (root), <id>_mount (attach point), then its own parts. Cores and storage may stay hidden inside the body. '
                           + RIG_NOTE))

# ---------- whole models (GeckoLib entities and blocks) ----------
G = 'Entity and block models (GeckoLib)'
whole_models = {
    'entity/titan': ('Titan frame: the whole capital ship as one model', 'In use (the Titan body); its sections show or hide parts of it.'),
    'entity/shuttle': ('Shuttle frame: the whole shuttle as one model', 'In use (the Shuttle body).'),
    'entity/mining_probe': ('small mining probe drone with thrusters', 'In use: the Drone body wears it; holo-displays show it.'),
    'entity/cargo_crate': ("the Cargo Railgun's crate: an eight-sided dark iron shell in copper bands, brass corner shoes, a hatch with a cyan lamp", 'In use (a crate out in the world).'),
    'entity/debris_rock': ("a debris storm's rock, stubby: a broken lump of dark cool stone with one pale fresh break", 'In use (every other rock of a debris storm).'),
    'entity/debris_rock_long': ("a debris storm's rock, long: a split shard of dark cool stone, blunt at one end and pointed at the other", 'In use (every other rock of a debris storm).'),
    'entity/helper_drone': ('the helper drone: a small courier with four ducted fans, a brass cradle, a two-finger claw and a tank', 'In use (the Helper Drone).'),
    'entity/mass_driver': ('long electromagnetic launch rail with copper coils and brass rings', "In use: the launch complex's Mass Driver."),
    'entity/station': ('space station hub with docking arms', 'Not used yet.'),
    'entity/mech_suit': ("humanoid mech suit, the owner's re-rig of the Mech", 'Not used yet (a later Mech body).'),
    'entity/starship': ('Test Starship: a placeholder for checking RD models in game',
                        'Placeholder: swap in any RD model to test it (PROGRESS.md, "Test Starship").'),
    'entity/spire_tower': ("the Terraforming Spire's tower: buttressed foot, ribbed iron column, turning brass collars, copper coils, a crown of petals round a cyan emitter",
                           'In use: drawn over the 5 x 5 tower, 24 blocks tall.'),
    'block/helm': ("the pilot's station: a padded seat on a brass slew ring, a flight stick, a throttle and two small consoles",
                   'In use (the Helm block, which turns to face the pilot).'),
}
for key, (prompt, note) in whole_models.items():
    sub, name = key.split('/')
    path = A + '/geo/%s.geo.json' % key
    if not os.path.exists(path):
        continue
    g = json.load(open(path))['minecraft:geometry'][0]['description']
    anim = A + '/animations/%s.animation.json' % key
    names = [n.split('.')[-1] for n in json.load(open(anim))['animations']] if os.path.exists(anim) else []
    rel = '%s/%s.png' % (sub, name)
    if in_kit('entity', name):
        add(G, '%s (%s)' % (name, sub), rel, '%sx%s tex' % (g.get('texture_width'), g.get('texture_height')), 'no', 'model kit', prompt,
            note + ' Change the spec in tools/art/models/specs/entity, not the files. Animations: %s.' % (', '.join(names) or 'none'))
        rows[-1].update(status='made in code (model kit)', model=path)
        continue
    rows.append(dict(group=G, asset='%s (%s)' % (name, sub), file=full(rel),
                     size='%sx%s tex' % (g.get('texture_width'), g.get('texture_height')), tileable='no',
                     method='RD 3D blocky + animate (GeckoLib)', status=status(rel), phase='now', model=path,
                     prompt=prompt + '; boxy Minecraft-style model',
                     notes=note + ' Promote with --promote-as %s. Animations: %s.' % (key, ', '.join(names) or 'none')))

# ---------- future phases ----------
G = 'Future phases'
fut = [
    ('7b', 'space_thruster', 'block model', 'block/space_thruster_*.png', 'RD 3D blocky -> Minecraft Java',
     'Create-style space thruster block: andesite casing, copper bell nozzle on one face, shaft input on the back',
     'Kinetic block: Create draws the turning shaft itself, so leave a shaft hole. Static block model: Java export. '
     'The Chemical and Ion Thrusters are plain cubes with face textures for now (rows under Blocks).'),
    ('9', 'quantum_receiver_dish', 'animated block', 'block/quantum_receiver_*.png', 'RD 3D blocky + animate (GeckoLib)',
     'large receiver dish on a brass mount, cyan energy focus at the center', 'Turns to track the beam; bigger than one block.'),
    ('9', 'power_beam', 'effect texture', 'environment/power_beam.png', 'RD image (VFX animation)',
     'vertical beam of soft cyan-white light, fading at the edges, 16x64 strip', 'Drawn from the Dyson swarm to the receiver.'),
    ('9', 'dyson_swarm_sprites', 'sky textures', 'environment/dyson_{swarm,lattice,shell}.png', 'RD image',
     'tiny satellites / lattice segments / shell panels around a sun, pixel art, transparent',
     'DysonSky draws these procedurally now; textures optional.'),
    ('11', 'ruined_earth sky', 'sky textures', 'environment/ruined_*.png', 'RD image',
     'smoggy brown-orange sky, three eras: choked, clearing, healed', 'Three-era sky.'),
    ('11', 'atmospheric_portal_animation', 'animated surface', 'block/atmospheric_portal.png', 'RD image (VFX animation)',
     'swirling pale-blue atmosphere surface', 'Animated version of the pane: a vertical strip of 16x16 frames, like the nether '
                                              'portal (RD sprite-sheet output, restacked).'),
    ('11', 'acid_drizzle', 'weather texture', 'environment/acid_rain.png', 'RD image',
     'sickly yellow-green rain streaks, vanilla rain layout 64x256', 'Weather replacement texture.'),
    ('11', 'drop_pod', 'animated entity', 'entity/drop_pod.png', 'RD 3D blocky + animate (GeckoLib)',
     'scorched landing pod, brass ribs and heat shield underside', 'Animations: fall, land, open.'),
    ('11', 'industrial_mech', 'body or entity', 'entity/industrial_mech.png', 'RD 3D blocky + animate (GeckoLib)',
     'heavy industrial mech, copper and andesite, hazard stripes', 'Defined in the design doc; if it is a body chassis it follows the socket contract.'),
    ('11', 'planetary_grid_hud', 'GUI', 'gui/planetary_grid.png', 'RD image',
     'pixel art 4x4 planetary sector map, dark screen with cyan grid lines', '256x256 GUI sprite.'),
    ('13', 'data_monolith', 'block model', 'block/data_monolith_*.png', 'RD 3D blocky',
     'tall black monolith with faint cyan circuit lines and an output drawer', 'Design not settled in the doc yet.'),
    ('14', 'restoration_hud', 'GUI', 'gui/restoration.png', 'RD image',
     'pixel art planet restoration progress panel, green and blue', '256x256 GUI sprite.'),
]
for phase, asset, kind, rel, method, prompt, notes in fut:
    rows.append(dict(group=G, asset=asset, file=T + rel, size='16x16' if kind.startswith('block') else '-',
                     tileable='yes' if asset == 'asteroid ores' else 'no',
                     method=method, status='missing (future)', phase=phase, model=kind, prompt=prompt, notes=notes))

# ---------- write CSV ----------
os.makedirs('docs/art', exist_ok=True)
cols = ['group', 'asset', 'status', 'phase', 'method', 'size', 'tileable', 'file', 'model', 'prompt', 'notes']
with open('docs/art/assets.csv', 'w', newline='') as f:
    w = csv.DictWriter(f, fieldnames=cols, lineterminator='\n')
    w.writeheader()
    for r in rows:
        w.writerow({c: r.get(c, '') for c in cols})

# ---------- markdown tables ----------
def esc(s):
    return str(s).replace('|', '\\|')
out = []
order = []
for r in rows:
    if r['group'] not in order:
        order.append(r['group'])
for g in order:
    rs = [r for r in rows if r['group'] == g]
    out.append('### %s (%d)\n' % (g, len(rs)))
    if g == 'Body skins (GeckoLib)':
        out.append('The ones marked art drop 1 came from it and are UV-mapped to their models. If you regenerate a model with RD 3D, its base '
                   'texture comes with it. The `_accent` masks are painted by hand in Blockbench (white where the accent '
                   'color shows). A model made in code (`tools/art/models`) paints both itself. Sizes: 128x128 for the Ship rig and ship parts, 64x64 for the rest. Full list in `assets.csv`.\n')
        continue
    if g == 'Future phases':
        out.append('| Phase | Asset | What | Method | Prompt idea | Notes |\n|---|---|---|---|---|---|')
        for r in rs:
            out.append('| %s | %s | %s | %s | %s | %s |' % (r['phase'], r['asset'], r['model'], r['method'], esc(r['prompt']), esc(r['notes'])))
    elif g in ('Body models (GeckoLib)', 'Missing module models'):
        out.append('| Model | File | Texture | Status | Prompt | Bones to keep |\n|---|---|---|---|---|---|')
        for r in rs:
            bones = r['notes'].split('Bones: ')[-1] if 'Bones: ' in r['notes'] else '`<id>`, `<id>_mount`, own parts'
            out.append('| %s | `%s` | %s | %s | %s | %s |' % (r['asset'], r['model'].replace(A + '/', ''), r['size'], r['status'],
                                                           esc(r['prompt']), esc(bones)))
    elif g == 'Body animations':
        out.append('| Animation (exact name) | File | Prompt |\n|---|---|---|')
        for r in rs:
            out.append('| `%s` | `%s` | %s |' % (r['asset'], r['model'].replace(A + '/', ''), esc(r['prompt'])))
    else:
        out.append('| Asset | File | Size | Tile | Status | Subject (prompt suffix) | Notes |\n|---|---|---|---|---|---|---|')
        for r in rs:
            p = r['prompt']
            for pre in (ITEM, BLOCK, BLOCK_FACE):
                p = p.replace(pre, '')
            out.append('| %s | `%s` | %s | %s | %s | %s | %s |' % (r['asset'], r['file'].replace(T, ''), r['size'], r['tileable'],
                                                              r['status'], esc(p), esc(r['notes'])))
    out.append('')
header = open('tools/art/assets_header.md').read()
counts = ['## Counts (generated)', '',
          '| Group | Rows | Placeholder | Missing | Art drop 1 | RD art | Owner art | Made in code |', '|---|---|---|---|---|---|---|---|']
for g in order:
    rs = [r['status'] for r in rows if r['group'] == g]
    counts.append('| %s | %d | %d | %d | %d | %d | %d | %d |' % (
        g, len(rs), rs.count('placeholder'), sum('missing' in st for st in rs), sum(st.startswith('art drop') for st in rs),
        rs.count('RD art (promoted)'), rs.count('owner art'), rs.count('made in code (model kit)')))
open('docs/art/ASSETS.md', 'w').write(header + '\n' + '\n'.join(counts) + '\n\n' + '\n'.join(out) + '\n')
from collections import Counter
print(len(rows), Counter(r['status'] for r in rows))
