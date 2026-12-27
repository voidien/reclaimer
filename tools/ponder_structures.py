#!/usr/bin/env python3
"""Writes the structures Ponder scenes are built from, into assets/void_reclaimer/ponder/.

A structure is plain data here, so a scene's layout can be read and changed without a game. Run it from the repo root
after changing one. Each has a 5 x 5 base plate at y 0, which the scene shows with showBasePlate, and its parts above that.
A rig is a structure a GameTest also runs for real: see gametest/Rigs.
"""
import gzip
import os
import struct

DATA_VERSION = 3955  # Minecraft 1.21.1
OUT = 'src/main/resources/assets/void_reclaimer/ponder'
BASE = {'Name': 'minecraft:smooth_stone'}
SHAFT = {'Name': 'create:shaft', 'Properties': {'axis': 'x', 'waterlogged': 'false'}}
MOTOR = {'Name': 'create:creative_motor', 'Properties': {'facing': 'east', 'waterlogged': 'false'}}
PIPE = {'Name': 'create:fluid_pipe', 'Properties': {'north': 'true', 'south': 'true', 'east': 'false', 'west': 'false',
                                                    'up': 'false', 'down': 'false', 'waterlogged': 'false'}}
TANK = {'Name': 'create:fluid_tank', 'Properties': {'bottom': 'true', 'top': 'true', 'shape': 'window'}}
HOPPER_DOWN = {'Name': 'minecraft:hopper', 'Properties': {'enabled': 'true', 'facing': 'down'}}
HOPPER_SOUTH = {'Name': 'minecraft:hopper', 'Properties': {'enabled': 'true', 'facing': 'south'}}
CHEST = {'Name': 'minecraft:chest', 'Properties': {'facing': 'north', 'type': 'single', 'waterlogged': 'false'}}
GLASS = {'Name': 'minecraft:glass'}
DEPLOYER = {'Name': 'create:deployer', 'Properties': {'axis_along_first': 'true', 'facing': 'down', 'waterlogged': 'false'}}
MOTOR_DOWN = {'Name': 'create:creative_motor', 'Properties': {'facing': 'down', 'waterlogged': 'false'}}
PRESS = {'Name': 'create:mechanical_press', 'Properties': {'facing': 'east'}}
MIXER = {'Name': 'create:mechanical_mixer'}
WHEEL = {'Name': 'create:crushing_wheel', 'Properties': {'axis': 'z'}}
MOTOR_NORTH = {'Name': 'create:creative_motor', 'Properties': {'facing': 'north', 'waterlogged': 'false'}}
# A burner's default state, blaze=none, is the empty one: it has no block entity and takes no fuel.
BURNER = {'Name': 'create:blaze_burner', 'Properties': {'blaze': 'smouldering', 'facing': 'north', 'waterlogged': 'false'}}
COG_UP = {'Name': 'create:cogwheel', 'Properties': {'axis': 'y', 'waterlogged': 'false'}}
BASIN = {'Name': 'create:basin', 'Properties': {'facing': 'down'}}
LEVER = {'Name': 'minecraft:lever', 'Properties': {'face': 'floor', 'facing': 'north', 'powered': 'false'}}
MOTOR_SOUTH = {'Name': 'create:creative_motor', 'Properties': {'facing': 'south', 'waterlogged': 'false'}}
# A cogwheel turning a Mechanical Pump beside it: a pump meshes as a small cogwheel does, along its own axis.
COG_Z = {'Name': 'create:cogwheel', 'Properties': {'axis': 'z', 'waterlogged': 'false'}}
SHAFT_Z = {'Name': 'create:shaft', 'Properties': {'axis': 'z', 'waterlogged': 'false'}}


def pump(facing):
    # A Mechanical Pump pushes the way it faces.
    return {'Name': 'create:mechanical_pump', 'Properties': {'facing': facing, 'waterlogged': 'false'}}


def pipe(*sides):
    # A Fluid Pipe joined on the named sides.
    return {'Name': 'create:fluid_pipe', 'Properties': {side: str(side in sides).lower() for side in ('north', 'south', 'east', 'west', 'up', 'down')}
            | {'waterlogged': 'false'}}


def belt(part):
    return {'Name': 'create:belt', 'Properties': {'casing': 'false', 'facing': 'east', 'part': part, 'slope': 'horizontal', 'waterlogged': 'false'}}


def machine(name):
    return {'Name': 'void_reclaimer:' + name, 'Properties': {'axis': 'x'}}


STRUCTURES = {
    # A pipe from a tank moves nothing by itself (i094): a Mechanical Pump on each side, both pushing north, from the water tank in and from
    # the machine out to the gas tank. A cogwheel over each pump, a shaft between them over the machine, and their own motor at the line's
    # end over the water tank. The showcase's exhibit is built from this.
    'electrolyzer': {(2, 1, 2): machine('electrolyzer'), (1, 1, 2): SHAFT, (0, 1, 2): MOTOR,
                     (2, 1, 3): pump('north'), (2, 1, 4): TANK, (2, 1, 1): pump('north'), (2, 1, 0): TANK,
                     (2, 2, 3): COG_Z, (2, 2, 2): SHAFT_Z, (2, 2, 1): COG_Z, (2, 2, 4): MOTOR_NORTH},
    'spinner': {(2, 2, 2): machine('spinner'), (1, 2, 2): SHAFT, (0, 2, 2): MOTOR, (0, 1, 2): BASE,
                (2, 3, 2): HOPPER_DOWN, (2, 4, 2): CHEST, (2, 1, 2): HOPPER_SOUTH, (2, 1, 3): CHEST},
    'cloud_siphon': {(2, 2, 2): machine('cloud_siphon'), (1, 2, 2): SHAFT, (0, 2, 2): MOTOR, (0, 1, 2): BASE,
                     (2, 1, 2): HOPPER_SOUTH, (2, 1, 3): CHEST},
    # A pump from the tank, turned by a cogwheel and its own motor beside it (i098). The showcase's exhibit is built from this.
    'chemical_thruster': {(3, 1, 2): {'Name': 'void_reclaimer:chemical_thruster', 'Properties': {'facing': 'east'}},
                          (2, 1, 2): MOTOR, (3, 1, 1): pump('south'), (3, 1, 0): TANK, (3, 2, 2): LEVER,
                          (2, 1, 1): COG_Z, (2, 1, 0): MOTOR_SOUTH},
    # The mixer_heated rig with our Heater where the Blaze Burner stands: the scene lights it as it explains.
    'heater': {(1, 5, 2): MOTOR_DOWN, (1, 4, 2): COG_UP, (2, 4, 2): MIXER, (2, 2, 2): BASIN,
               (2, 1, 2): {'Name': 'void_reclaimer:heater', 'Properties': {'blaze': 'none'}}},
    # A Swarm Dish feeding the Charging Pad it touches, and a block the scene puts over it to show it in the dark.
    'swarm_dish': {(2, 1, 2): {'Name': 'void_reclaimer:swarm_dish'}, (3, 1, 2): {'Name': 'void_reclaimer:charging_pad'},
                   (2, 3, 2): BASE},
    # A Receiver turning an Encased Fan down a shaft: the fan faces the camera, so its blades show the rotation.
    'quantum_receiver': {(3, 1, 2): machine('quantum_receiver'), (2, 1, 2): SHAFT,
                         (1, 1, 2): {'Name': 'create:encased_fan', 'Properties': {'facing': 'west', 'waterlogged': 'false'}}},
    # A launcher facing east, so a blind shot goes east, turned from the west by a motor down a shaft along its facing.
    'probe_launcher': {(0, 1, 2): MOTOR, (1, 1, 2): SHAFT,
                       (2, 1, 2): {'Name': 'void_reclaimer:probe_launcher', 'Properties': {'facing': 'east'}}},
    # An Uplink Seat in one corner and a Relay in the other, dark, for the scene to light: the seat's signal goes on from it.
    'relay': {(0, 1, 4): {'Name': 'void_reclaimer:uplink_seat', 'Properties': {'facing': 'north'}}, (3, 1, 1): {'Name': 'void_reclaimer:relay', 'Properties': {'lit': 'false'}}},
    'charging_pad': {(2, 1, 2): {'Name': 'void_reclaimer:charging_pad'}},
    # A lit Gravity Generator on the floor and, above it, a small vessel: a deck of casing, two lit Artificial Mass blocks on it and a lever
    # between them, which the scene shows last.
    'artificial_mass': dict([((x, 4, z), {'Name': 'create:andesite_casing'}) for x in range(1, 4) for z in range(1, 4)]
                            + [((2, 1, 2), {'Name': 'void_reclaimer:gravity_generator', 'Properties': {'facing': 'up', 'lit': 'true', 'powered': 'false'}}),
                               ((1, 5, 2), {'Name': 'void_reclaimer:artificial_mass', 'Properties': {'lit': 'true', 'powered': 'false'}}),
                               ((3, 5, 2), {'Name': 'void_reclaimer:artificial_mass', 'Properties': {'lit': 'true', 'powered': 'false'}}),
                               ((2, 5, 2), LEVER)]),
    # A row of three Solar Panels with a Charging Pad touching the last, which the scene shows one at a time.
    'solar_panel': {(1, 1, 2): {'Name': 'void_reclaimer:solar_panel'}, (2, 1, 2): {'Name': 'void_reclaimer:solar_panel'},
                    (3, 1, 2): {'Name': 'void_reclaimer:solar_panel'}, (4, 1, 2): {'Name': 'void_reclaimer:charging_pad'}},
    # The chest a Helper Drone takes from, the one it brings to, and a Charging Pad it flies to when low.
    'helper_drone': {(1, 1, 1): CHEST, (3, 1, 3): CHEST, (3, 1, 1): {'Name': 'void_reclaimer:charging_pad'}},
    'backup_core': {(2, 1, 2): {'Name': 'void_reclaimer:backup_core'}},
    # A Steam Turbine with a shaft out of each end and a hopper on top, which the scene shows when it feeds the fuel.
    'steam_turbine': {(2, 1, 2): machine('steam_turbine'), (1, 1, 2): SHAFT, (3, 1, 2): SHAFT, (2, 2, 2): HOPPER_DOWN},
    # A Fabricator with a chest touching it on the east, a Solar Panel on the west (each on a block of stone), and below it a hopper into a chest
    # (the Spinner's layout): the scene shows the chest, the output's hopper and the panel one at a time.
    'fabricator': {(2, 2, 2): {'Name': 'void_reclaimer:fabricator'}, (3, 1, 2): BASE, (3, 2, 2): dict(CHEST, Properties=dict(CHEST['Properties'], facing='south')),
                   (1, 1, 2): BASE, (1, 2, 2): {'Name': 'void_reclaimer:solar_panel'}, (2, 1, 2): HOPPER_SOUTH, (2, 1, 3): CHEST},
    # A seat, and a lit Relay in the far corner for the line about range.
    'uplink_seat': {(1, 1, 3): {'Name': 'void_reclaimer:uplink_seat', 'Properties': {'facing': 'north'}}, (4, 1, 0): {'Name': 'void_reclaimer:relay', 'Properties': {'lit': 'true'}}},
    # A Cargo Railgun with a lever beside it, and its Catcher across the plate: the scene links them and fires.
    'cargo_railgun': {(0, 1, 2): {'Name': 'void_reclaimer:cargo_railgun'}, (0, 1, 1): LEVER, (4, 1, 2): {'Name': 'void_reclaimer:railgun_catcher'}},
    # The three ship parts on Forge Energy, side by side, the thrusters' nozzles to the camera.
    'ship_parts': {(3, 1, 2): {'Name': 'void_reclaimer:ion_thruster', 'Properties': {'facing': 'west'}},
                   (2, 1, 1): {'Name': 'void_reclaimer:rcs_thruster', 'Properties': {'facing': 'west'}},
                   (1, 1, 3): {'Name': 'void_reclaimer:reaction_wheel_gyroscope'}},
    # The Chemical Thruster's layout with a Bio Engine in it.
    'bio_engine': {(3, 1, 2): {'Name': 'void_reclaimer:bio_engine', 'Properties': {'facing': 'east'}},
                   (2, 1, 2): MOTOR, (3, 1, 1): pump('south'), (3, 1, 0): TANK, (3, 2, 2): LEVER,
                   (2, 1, 1): COG_Z, (2, 1, 0): MOTOR_SOUTH},
    # A Solar Tracker on a casing stand, its shaft along x turning a Mechanical Press over a Depot, and a stone block over it that the scene
    # shows last, to put it in the dark.
    'solar_tracker': {(1, 1, 2): {'Name': 'create:andesite_casing'}, (1, 2, 2): machine('solar_tracker'), (2, 2, 2): SHAFT,
                      (3, 2, 2): PRESS, (3, 1, 2): {'Name': 'create:depot'}, (1, 3, 2): {'Name': 'minecraft:stone'}},
    # A Solar Tracker Mk II on a casing stand, its shaft along x straight into a Create Crafts & Additions Alternator.
    'solar_tracker_mk2': {(1, 1, 2): {'Name': 'create:andesite_casing'}, (1, 2, 2): machine('solar_tracker_mk2'),
                          (2, 1, 2): {'Name': 'create:andesite_casing'},
                          (2, 2, 2): {'Name': 'createaddition:alternator', 'Properties': {'facing': 'east', 'waterlogged': 'false'}}},
    # A Holo Projector, and an Electrolyzer beside it for the readout of the device beside it.
    'holo_projector': {(2, 1, 2): {'Name': 'void_reclaimer:holo_projector', 'Properties': {'facing': 'north'}},
                       (3, 1, 2): machine('electrolyzer')},
    # A Spire tower as SpireTower lays it out: the Spire in the middle of the near edge facing in, the base's outer ring of Scaffold, and a
    # pillar on each corner, nine high with the base.
    'terraforming_spire': dict([((2, 1, 0), {'Name': 'void_reclaimer:terraforming_spire', 'Properties': {'facing': 'south'}})]
                               + [((x, 1, z), {'Name': 'void_reclaimer:scaffold'}) for x in range(5) for z in range(5)
                                  if (x in (0, 4) or z in (0, 4)) and (x, z) != (2, 0)]
                               + [((x, y, z), {'Name': 'void_reclaimer:scaffold'}) for x in (0, 4) for z in (0, 4) for y in range(2, 10)]),
    # A small station: a Station Core in a ring of casing, a Docking Clamp facing out east with a lever on it, and a two-block ship off to the
    # east, which the scene slides in to touch the clamp's face.
    'station': {(0, 1, 1): {'Name': 'create:andesite_casing'}, (0, 1, 2): {'Name': 'create:andesite_casing'}, (0, 1, 3): {'Name': 'create:andesite_casing'},
                (1, 1, 1): {'Name': 'create:andesite_casing'}, (1, 1, 3): {'Name': 'create:andesite_casing'},
                (2, 1, 1): {'Name': 'create:andesite_casing'}, (2, 1, 3): {'Name': 'create:andesite_casing'},
                (1, 1, 2): {'Name': 'void_reclaimer:station_core', 'Properties': {'facing': 'west'}},
                (2, 1, 2): {'Name': 'void_reclaimer:docking_clamp', 'Properties': {'facing': 'east'}}, (2, 2, 2): LEVER,
                (4, 1, 2): {'Name': 'create:brass_casing'}, (4, 1, 3): {'Name': 'create:brass_casing'}},
    # A Docking Clamp facing east with a tank and a pump behind it, turned from above, and a Hull Battery on a Wired Conduit beside it; at its
    # face a small vessel, a deck with a tank, a battery, a Helm and a thruster, which the scene brings in from the east.
    'dock_fill': dict([((0, 1, 2), TANK), ((1, 1, 2), pump('east')), ((1, 2, 2), {'Name': 'create:cogwheel', 'Properties': {'axis': 'x', 'waterlogged': 'false'}}),
                       ((0, 2, 2), MOTOR), ((2, 1, 2), {'Name': 'void_reclaimer:docking_clamp', 'Properties': {'facing': 'east'}}),
                       ((2, 1, 0), {'Name': 'void_reclaimer:hull_battery'}),
                       ((2, 1, 1), {'Name': 'void_reclaimer:wired_conduit', 'Properties': {
                           side: str(side in ('north', 'south')).lower() for side in ('north', 'south', 'east', 'west', 'up', 'down')}})]
                      + [((x, 1, z), {'Name': 'void_reclaimer:steel_hull_plating'}) for x in range(3, 5) for z in range(2, 4)]
                      + [((3, 2, 2), TANK), ((4, 2, 2), {'Name': 'void_reclaimer:hull_battery'}),
                         ((3, 2, 3), {'Name': 'void_reclaimer:helm', 'Properties': {'facing': 'west'}}),
                         ((4, 2, 3), {'Name': 'void_reclaimer:ion_thruster', 'Properties': {'facing': 'east'}})]),
    # A pad of nine Hangar Cradles on the floor, a comparator west of it that points away to a Hull Lamp, a lever north of it, and over it a small
    # ship, a deck with a Helm facing west and two Ion Thrusters astern, which the scene brings down onto the pad's top.
    'hangar_cradle': dict([((x, 1, z), {'Name': 'void_reclaimer:hangar_cradle', 'Properties': {
                               'facing': 'up', 'light': 'empty', 'north': str(z > 1).lower(), 'south': str(z < 3).lower(),
                               'west': str(x > 2).lower(), 'east': str(x < 4).lower()}}) for x in range(2, 5) for z in range(1, 4)]
                          + [((1, 1, 2), {'Name': 'minecraft:comparator', 'Properties': {'facing': 'east', 'mode': 'compare', 'powered': 'false'}}),
                             ((0, 1, 2), {'Name': 'void_reclaimer:hull_lamp', 'Properties': {'lit': 'false', 'powered': 'false', 'color': 'white'}}),
                             ((3, 1, 0), LEVER)]
                          + [((x, 5, z), {'Name': 'void_reclaimer:steel_hull_plating'}) for x, z in ((2, 2), (3, 1), (3, 2), (3, 3), (4, 2))]
                          + [((4, 5, z), {'Name': 'void_reclaimer:ion_thruster', 'Properties': {'facing': 'east'}}) for z in (1, 3)]
                          + [((3, 6, 2), {'Name': 'void_reclaimer:helm', 'Properties': {'facing': 'west'}})]),
    # A small vessel with a Mag Clamp facing east and a lever over the plate behind it, floating, and a wreck's hull two blocks before the clamp's face.
    'mag_clamp': dict([((0, 2, z), {'Name': 'void_reclaimer:steel_hull_plating'}) for z in range(1, 4)]
                      + [((1, 2, 2), {'Name': 'void_reclaimer:mag_clamp', 'Properties': {'facing': 'east'}}), ((0, 3, 2), LEVER),
                         ((0, 3, 3), {'Name': 'void_reclaimer:helm', 'Properties': {'facing': 'east'}})]
                      + [((4, 2, z), {'Name': 'void_reclaimer:pale_hull_plating'}) for z in range(1, 4)]
                      + [((4, 3, 2), {'Name': 'void_reclaimer:pale_hull_plating'})]),
    # A Repair Bay's frame along the edges of a box of five, its block on the front edge with a chest on it and a Dust Tank behind it, and a small ship inside.
    'repair_bay': dict([((x, y, z), {'Name': 'void_reclaimer:repair_bay_frame'}) for x in range(5) for y in range(1, 6) for z in range(5)
                        if (x in (0, 4)) + (y in (1, 5)) + (z in (0, 4)) >= 2]
                       + [((2, 1, 0), {'Name': 'void_reclaimer:repair_bay'}), ((2, 2, 0), CHEST), ((2, 1, 1), {'Name': 'void_reclaimer:dust_tank'})]
                       + [((x, 3, z), {'Name': 'void_reclaimer:steel_hull_plating'}) for x, z in ((1, 2), (2, 1), (2, 2), (2, 3), (3, 2))]
                       + [((3, 3, z), {'Name': 'void_reclaimer:ion_thruster', 'Properties': {'facing': 'east'}}) for z in (1, 3)]
                       + [((2, 4, 2), {'Name': 'void_reclaimer:helm', 'Properties': {'facing': 'west'}})]),
    # A small vessel on a plate of 7 by 7: a deck with a Helm at its west end, a Jump Drive behind it and two Ion Thrusters astern.
    'jump_drive': dict([((x, 2, z), {'Name': 'void_reclaimer:steel_hull_plating'}) for x in range(4, 6) for z in range(2, 5)]
                       + [((6, 2, 3), {'Name': 'void_reclaimer:steel_hull_plating'}), ((5, 3, 3), {'Name': 'void_reclaimer:jump_drive'}),
                          ((4, 3, 3), {'Name': 'void_reclaimer:helm', 'Properties': {'facing': 'west'}})]
                       + [((6, 2, z), {'Name': 'void_reclaimer:ion_thruster', 'Properties': {'facing': 'east'}}) for z in (2, 4)]),
    # The Matter Extractor in the middle of its casing's north face, Portal Frame at the corners, and a battery with a conduit to its open side.
    'matter_extractor': dict([((x, y, z), {'Name': 'void_reclaimer:' + ('portal_frame' if x != 2 and y != 2 and z != 2 else 'scaffold')})
                              for x in range(1, 4) for y in range(1, 4) for z in range(1, 4)]
                             + [((2, 2, 1), {'Name': 'void_reclaimer:matter_extractor', 'Properties': {'facing': 'south'}}),
                                ((2, 1, 0), {'Name': 'void_reclaimer:hull_battery'}),
                                ((2, 2, 0), {'Name': 'void_reclaimer:wired_conduit', 'Properties': {
                                    side: str(side in ('down', 'south')).lower() for side in ('north', 'south', 'east', 'west', 'up', 'down')}})]),
    # A lit Gravity Generator standing on the floor, a Solar Panel west of it to power it and a lever east of it to switch it off.
    'gravity_generator': {(2, 1, 2): {'Name': 'void_reclaimer:gravity_generator', 'Properties': {'facing': 'up', 'lit': 'true', 'powered': 'false'}},
                          (1, 1, 2): {'Name': 'void_reclaimer:solar_panel'}, (3, 1, 2): LEVER},
    # A small vessel, a deck of casing with a Helm, and an Asteroid Tug at its bow facing west onto a rock of six asteroid blocks, one high so the tug shows over it.
    'asteroid_tug': dict([((x, 1, z), {'Name': 'create:andesite_casing'}) for x in range(3, 5) for z in range(1, 4)]
                         + [((4, 2, 2), {'Name': 'void_reclaimer:helm', 'Properties': {'facing': 'west'}}),
                            ((2, 1, 2), {'Name': 'void_reclaimer:asteroid_tug', 'Properties': {'facing': 'west'}})]
                         + [((x, y, z), {'Name': 'void_reclaimer:asteroid_' + ('silicate', 'metallic', 'ice', 'carbon')[(x + y + z) % 4]})
                            for x in range(0, 2) for y in range(1, 2) for z in range(1, 4)]),
    # A Station Anchor facing west in a ring of casing, a Solar Panel on it, and a two-block vessel off to the east, which the scene slides in
    # to bump the platform.
    'station_anchor': dict([((x, 1, z), {'Name': 'create:andesite_casing'}) for x in range(0, 3) for z in range(1, 4) if (x, z) != (1, 2)]
                           + [((1, 1, 2), {'Name': 'void_reclaimer:station_anchor', 'Properties': {'facing': 'west'}}),
                              ((1, 2, 2), {'Name': 'void_reclaimer:solar_panel'}),
                              ((4, 1, 2), {'Name': 'create:brass_casing'}), ((4, 1, 3), {'Name': 'create:brass_casing'})]),
    # A run of five Wired Hull Plates along x: a Solar Panel on the far end, a Hull Battery on the middle, two Hull Lamps on the near end (dark, for
    # the scene to light), and a stone over the panel that the scene shows to put it in the dark.
    'hull_battery': dict([((x, 1, 2), {'Name': 'void_reclaimer:wired_hull_plate', 'Properties': {'waterlogged': 'false'}}) for x in range(0, 5)]
                         + [((x, 2, 2), {'Name': 'void_reclaimer:hull_lamp', 'Properties': {'lit': 'false', 'powered': 'false', 'color': 'white'}})
                            for x in range(0, 2)]
                         + [((2, 2, 2), {'Name': 'void_reclaimer:hull_battery'}), ((4, 2, 2), {'Name': 'void_reclaimer:solar_panel'}),
                            ((4, 3, 2), {'Name': 'minecraft:stone'})]),
    # A wall of casing across x 2 framing a three-by-three Iris Hatch lying across x, and a lever on the wall's west face beside it.
    'iris_hatch': dict([((2, y, z), {'Name': 'create:andesite_casing'}) for y in range(1, 5) for z in range(0, 5)
                        if not (y < 4 and 1 <= z <= 3)]
                       + [((2, y, z), {'Name': 'void_reclaimer:iris_hatch', 'Properties': {'axis': 'x', 'open': 'false', 'powered': 'false'}})
                          for y in range(1, 4) for z in range(1, 4)]
                       + [((1, 2, 0), {'Name': 'minecraft:lever', 'Properties': {'face': 'wall', 'facing': 'west', 'powered': 'false'}})]),
    # A wall of casing across x 2 with a door of four Sliding Hatches in it, two wide and two high, lying across x and sliding south into
    # the two casing columns beside them, and a lever on the wall's west face beside the door.
    'sliding_hatch': dict([((2, y, z), {'Name': 'create:andesite_casing'}) for y in range(1, 4) for z in range(0, 5)
                           if not (y < 3 and z in (1, 2))]
                          + [((2, y, z), {'Name': 'void_reclaimer:sliding_hatch', 'Properties': {'axis': 'x', 'slide': 'south', 'open': 'false',
                                                                                                   'powered': 'false'}})
                             for y in range(1, 3) for z in range(1, 3)]
                          + [((1, 2, 0), {'Name': 'minecraft:lever', 'Properties': {'face': 'wall', 'facing': 'west', 'powered': 'false'}})]),
    # A small ship: a deck of casing, a Helm on it facing north, two Ion Thrusters at the stern and a Gyroscope under the deck's middle.
    'helm': dict([((x, 1, z), {'Name': 'create:andesite_casing'}) for x in range(1, 4) for z in range(1, 4) if (x, z) != (2, 3)]
                 + [((2, 1, 3), {'Name': 'void_reclaimer:reaction_wheel_gyroscope'}),
                    ((2, 2, 2), {'Name': 'void_reclaimer:helm', 'Properties': {'facing': 'north'}}),
                    ((1, 1, 4), {'Name': 'void_reclaimer:ion_thruster', 'Properties': {'facing': 'south'}}),
                    ((3, 1, 4), {'Name': 'void_reclaimer:ion_thruster', 'Properties': {'facing': 'south'}})]),
    # The ship cameras (cam-help): a Hull Camera on the west face of a casing block, looking west, and four Video Screens on a wall facing
    # north, both toward Ponder's camera (which looks from the north-west), joined by the scene into one 2 by 2 picture (their join is
    # saved data the scene sets).
    'camera_feed': dict([((1, 1, 3), {'Name': 'create:andesite_casing'}),
                         ((0, 1, 3), {'Name': 'void_reclaimer:hull_camera', 'Properties': {'facing': 'west'}})]
                        + [((x, y, 1), {'Name': 'void_reclaimer:video_screen', 'Properties': {'facing': 'north', 'face': 'wall'}})
                           for x in (2, 3) for y in (1, 2)]),
    # A Blueprint Printer with a chest beside it and a lever on it, and the vessel it prints: the helm's small ship, which the scene shows a
    # block at a time, the deck first.
    'blueprint_printer': dict([((0, 1, 2), {'Name': 'void_reclaimer:blueprint_printer'}), ((0, 1, 3), CHEST), ((0, 2, 2), LEVER)]
                              + [((x, 1, z), {'Name': 'create:andesite_casing'}) for x in range(2, 5) for z in range(1, 4)]
                              + [((3, 2, 2), {'Name': 'void_reclaimer:helm', 'Properties': {'facing': 'north'}}),
                                 ((2, 1, 4), {'Name': 'void_reclaimer:ion_thruster', 'Properties': {'facing': 'south'}}),
                                 ((4, 1, 4), {'Name': 'void_reclaimer:ion_thruster', 'Properties': {'facing': 'south'}})]),
    # An Airship Propeller on a small gondola of casing: its motor drives it through a Clutch with a lever on top, the propeller's blades
    # facing west, to Ponder's camera (it pushes its vessel east, away from its blades, as RuinedEarthShipGameTests' bench measured), clear
    # of the deck and the plate.
    'airship_propeller': dict([((x, 1, z), {'Name': 'create:andesite_casing'}) for x in range(2, 4) for z in range(1, 4)]
                              + [((3, 2, 2), {'Name': 'create:creative_motor', 'Properties': {'facing': 'west', 'waterlogged': 'false'}}),
                                 ((2, 2, 2), {'Name': 'create:clutch', 'Properties': {'axis': 'x', 'powered': 'false'}}),
                                 ((2, 3, 2), LEVER),
                                 ((1, 2, 2), {'Name': 'void_reclaimer:airship_propeller', 'Properties': {'facing': 'west', 'reversed': 'false'}})]),
    # The one-pass line the showcase's assembly exhibit builds from the Zero-G Precision Frame's recipe (AssemblyExhibit.layout), which the
    # factory_run_assembly GameTest runs: a machine for each step of both loops (deploy Graphite, deploy a Sheet, press, twice) over a belt
    # two longer, a Depot at its end, and the belt's motor south of its start, so 64 RPM runs it east under the machines.
    'assembly_line': dict([((0, 1, 3), MOTOR_NORTH), ((0, 1, 2), belt('start'))]
                          + [((x, 1, 2), belt('middle')) for x in range(1, 7)]
                          + [((7, 1, 2), belt('end')), ((8, 1, 2), {'Name': 'create:depot'}), ((0, 3, 2), MOTOR)]
                          + [((x, 3, 2), PRESS if x % 3 == 0 else DEPLOYER) for x in range(1, 7)]),
    # The payload line of the 11-23 playtest (docs/progress/playtest-belt-line.md): one belt 20 long under 14 stations in the order of the
    # Zero-G Precision Frame's recipe and then the Swarm Satellite Payload's, each twice over. A Spout turns no shaft, so a Solar Tracker
    # stands in the row after each Spout. At the head stand THREE trackers (x 0 to 2): the first eight machines, six Deployers at 64 SU and
    # two Presses at 128 SU at 16 RPM, ask 640 SU, and one tracker gives 256 (replay finding 70, 2026-11-26; PayloadLineGameTests runs it).
    # The belt has a tracker of its own in front of its start (z 0, turning about z), and a tracker turns one way only: on the belt's
    # shaft it would run the belt west, so two small cogwheels (z 1) turn it round (replay finding 71). They stand on the camera's side of
    # the belt, where the row of machines above does not hide them. At the belt's end a funnel over it,
    # against a Scaffold block standing for the launch ring, one block above the belt.
    'payload_line': dict([((0, 1, 1), COG_Z), ((1, 1, 1), COG_Z), ((1, 1, 0), {'Name': 'void_reclaimer:solar_tracker', 'Properties': {'axis': 'z'}}),
                          ((0, 1, 2), belt('start'))]
                         + [((x, 1, 2), belt('middle')) for x in range(1, 19)]
                         + [((19, 1, 2), belt('end')),
                            ((19, 2, 2), {'Name': 'create:andesite_belt_funnel',
                                          'Properties': {'facing': 'west', 'powered': 'false', 'shape': 'pulling', 'waterlogged': 'false'}}),
                            ((20, 2, 2), {'Name': 'void_reclaimer:scaffold'})]
                         + [((x, 3, 2), machine('solar_tracker')) for x in (0, 1, 2, 12, 17)]
                         + [((x, 3, 2), PRESS if (x - 2) % 3 == 0 else DEPLOYER) for x in range(3, 9)]
                         + [((x, 3, 2), DEPLOYER) for x in (9, 10, 14, 15)]
                         + [((x, 3, 2), {'Name': 'create:spout'}) for x in (11, 16)]
                         + [((x, 3, 2), PRESS) for x in (13, 18)]),
    # The truss line of the 11-23 playtest's fifth and sixth legs (docs/progress/playtest-truss-line.md, playtest-after-lattice.md): the
    # Dyson Shell Truss Module's recipe three times over, Deployer (Tile), Deployer (sheet), Spout, Press, with a Solar Tracker in the row
    # at its head and after each Spout, on a belt of its own (z 5), ending at a funnel against a Scaffold block standing for the launch
    # ring. The Zero-G Precision Frames come from a second belt (z 0), the one-pass line with a tracker for its motor: Ponder's camera
    # looks from the low z side, so it stands in front, five blocks clear, and hides nothing of the truss line. Behind the truss line
    # (z 6) and one block above it, a Fluid Tank, a Mechanical Pump with its cogwheel and tracker, and a pipe run with a branch forward
    # and down into each Spout: no pipe stands over a tracker, which would cost it light.
    'truss_line': dict([((0, 1, 6), MOTOR_NORTH), ((0, 1, 5), belt('start'))]
                       + [((x, 1, 5), belt('middle')) for x in range(1, 16)]
                       + [((16, 1, 5), belt('end')),
                          ((16, 2, 5), {'Name': 'create:andesite_belt_funnel',
                                        'Properties': {'facing': 'west', 'powered': 'false', 'shape': 'pulling', 'waterlogged': 'false'}}),
                          ((17, 2, 5), {'Name': 'void_reclaimer:scaffold'})]
                       + [((x, 3, 5), machine('solar_tracker')) for x in (0, 4, 9, 14)]
                       + [((x, 3, 5), DEPLOYER) for x in (1, 2, 6, 7, 11, 12)]
                       + [((x, 3, 5), {'Name': 'create:spout'}) for x in (3, 8, 13)]
                       + [((x, 3, 5), PRESS) for x in (5, 10, 15)]
                       # The Frame belt.
                       + [((0, 1, 1), MOTOR_NORTH), ((0, 1, 0), belt('start'))]
                       + [((x, 1, 0), belt('middle')) for x in range(1, 7)]
                       + [((7, 1, 0), belt('end')), ((8, 1, 0), {'Name': 'create:depot'}), ((0, 3, 0), machine('solar_tracker'))]
                       + [((x, 3, 0), PRESS if x % 3 == 0 else DEPLOYER) for x in range(1, 7)]
                       # The Coolant feed.
                       + [((0, 4, 6), TANK), ((1, 4, 6), pump('east')),
                          ((1, 5, 6), {'Name': 'create:cogwheel', 'Properties': {'axis': 'x', 'waterlogged': 'false'}}),
                          ((2, 5, 6), machine('solar_tracker'))]
                       + [((x, 4, 6), pipe('west', 'east', 'north') if x in (3, 8) else pipe('west', 'north') if x == 13 else pipe('west', 'east'))
                          for x in range(2, 14)]
                       + [((x, 4, 5), pipe('south', 'down')) for x in (3, 8, 13)]),
    # A belt's end, three ways (the replay of 2026-11-27, findings 78 and 81; the owner's answer of that day, row n1127a-belt-end-catch;
    # BeltEndCatchGameTests runs each for real, built in code). A three-block belt running east from a motor behind its start. The scene
    # first shows the chest past the end (3, 1, 2), then sets a funnel there with the second chest (4, 1, 2) behind it, then hides both
    # and shows the catch that works: a funnel over the belt's last block, mouth back along the belt, on a chest one block up past the end
    # (shape retracted, as the game sets it there: the replay's own funnel reads so).
    'belt_end': {(0, 1, 3): MOTOR_NORTH, (0, 1, 2): belt('start'), (1, 1, 2): belt('middle'), (2, 1, 2): belt('end'),
                 (3, 1, 2): CHEST, (4, 1, 2): CHEST,
                 (2, 2, 2): {'Name': 'create:andesite_belt_funnel',
                             'Properties': {'facing': 'west', 'powered': 'false', 'shape': 'retracted', 'waterlogged': 'false'}},
                 (3, 2, 2): CHEST},
    # Rigs: a GameTest runs each of these for real (gametest/Rigs), so a scene can show what a test proved. Add new ones at the end.
    'press': {(0, 3, 2): MOTOR, (1, 3, 2): SHAFT, (2, 3, 2): PRESS,
              (2, 1, 2): {'Name': 'create:depot'}},
    # The space at (2, 1, 2) is for the catalyst, which a test or a scene puts there; the glass keeps its fluid in.
    'fan': {(0, 1, 2): MOTOR, (1, 1, 2): {'Name': 'create:encased_fan', 'Properties': {'facing': 'east', 'waterlogged': 'false'}},
            (3, 1, 2): {'Name': 'create:depot'}, (2, 1, 1): GLASS, (2, 1, 3): GLASS, (2, 2, 2): GLASS},
    # The fan line that worked on a Solar Tracker (the replay of 2026-11-24, finding 28): the fan against the tracker's end with no shaft between,
    # the Heater two blocks out in the fan's line and the Depot one block under the air's path between them. The tracker turns at +16, so a fan on
    # its positive end (east here) pushes and one on its negative end pulls: the fan stands on the west end, facing west, and the air runs in
    # from the west toward it (FanLineGameTests ran the first draft of this line on the east end and the fan pushed). Smooth stone under the
    # machines so none floats. Deep space's sun turns the tracker in a GameTest as it does in play.
    'fan_line': {(4, 1, 2): BASE, (4, 2, 2): machine('solar_tracker'), (3, 1, 2): BASE,
                 (3, 2, 2): {'Name': 'create:encased_fan', 'Properties': {'facing': 'west', 'waterlogged': 'false'}},
                 (2, 1, 2): {'Name': 'create:depot'}, (1, 1, 2): BASE,
                 (1, 2, 2): {'Name': 'void_reclaimer:heater', 'Properties': {'blaze': 'none'}}},
    # A Mixer has no shaft: it meshes like a cogwheel, so one stands beside it.
    'mixer': {(1, 4, 2): MOTOR_DOWN, (1, 3, 2): COG_UP, (2, 3, 2): MIXER, (2, 1, 2): BASIN},
    'mixer_heated': {(1, 5, 2): MOTOR_DOWN, (1, 4, 2): COG_UP, (2, 4, 2): MIXER, (2, 2, 2): BASIN, (2, 1, 2): BURNER},
    'compactor': {(0, 3, 2): MOTOR, (1, 3, 2): SHAFT, (2, 3, 2): PRESS, (2, 1, 2): BASIN},
    'millstone': {(2, 1, 2): {'Name': 'create:creative_motor', 'Properties': {'facing': 'up', 'waterlogged': 'false'}}, (2, 2, 2): {'Name': 'create:millstone'}},
    # Each wheel has its own motor, turning opposite ways; Create puts a controller in the gap between them.
    'crusher': {(1, 2, 2): WHEEL, (3, 2, 2): WHEEL, (1, 2, 3): MOTOR_NORTH, (3, 2, 3): MOTOR_NORTH, (2, 1, 2): {'Name': 'create:depot'}},
    # The same two wheels on ONE Solar Tracker (the replay of 2026-11-25, row n1125b-tracker-one-way: the tracker turns one way, and the wheels
    # must turn opposite ways). Cogwheels flip the direction at every mesh, so a row of small cogs between two wheels two blocks apart leaves them
    # turning the same way. The way round is one large cogwheel: the tracker turns the wheel on the east and a small cog behind it (z 3), which meshes
    # with the small cog above it, which meshes with the one beside that, which meshes diagonally with the large cogwheel behind the west wheel:
    # three meshes, so that wheel turns the other way, at half the speed (a large cog turns at half a small one's). The east wheel has to be the
    # driven one: CrusherLineGameTests found the controller facing up, the crushed item thrown out of the gap, with the wheels the other way round.
    'crusher_line': {(1, 2, 2): WHEEL, (3, 2, 2): WHEEL, (2, 1, 2): {'Name': 'create:depot'},
                     (3, 2, 3): COG_Z, (3, 3, 3): COG_Z, (2, 3, 3): COG_Z,
                     (1, 2, 3): {'Name': 'create:large_cogwheel', 'Properties': {'axis': 'z', 'waterlogged': 'false'}},
                     (3, 2, 4): {'Name': 'void_reclaimer:solar_tracker', 'Properties': {'axis': 'z'}}, (3, 1, 4): BASE},
    # A Spout stands two blocks over what it fills: the Depot under the gap (2, 2, 2) is the one it casts into.
    'wafer_cast': {(2, 1, 2): {'Name': 'create:depot'}, (2, 3, 2): {'Name': 'create:spout'}},
    'deployer': {(0, 3, 2): MOTOR, (1, 3, 2): SHAFT, (2, 3, 2): DEPLOYER, (2, 1, 2): {'Name': 'create:depot'}},
    # A belt sets itself up when it is placed, so it needs no block entity data. The block at its end stops an item under the Spout.
    # Its motor stands south of the belt's start facing north, so a positive speed runs the belt east, under the machines.
    'assembly': {(0, 1, 3): MOTOR_NORTH,
                 (0, 1, 2): belt('start'), (1, 1, 2): belt('middle'), (2, 1, 2): belt('middle'), (3, 1, 2): belt('end'), (4, 1, 2): BASE,
                 (0, 3, 2): MOTOR, (1, 3, 2): DEPLOYER, (2, 3, 2): PRESS, (3, 3, 2): {'Name': 'create:spout'}},
    # What powers a Launch Controller (the owner's row t1126d-launch-power-scene; LaunchPowerGameTests runs it). A Solar Tracker Mk II turns
    # at 32 RPM and gives 2,048 SU, and the controller wants 64 RPM or more at 32 SU per RPM (2,048 SU at 64): a Large Cogwheel on the Mk II's
    # shaft (z 1), a small one diagonal to it (one up, one across) turns twice as fast the other way, and the controller stands on that
    # small cog's line (z 2), facing south, the way the launch complex's controller does. The tracker's output runs along z.
    'launch_power': {(3, 1, 0): BASE, (3, 2, 0): {'Name': 'void_reclaimer:solar_tracker_mk2', 'Properties': {'axis': 'z'}},
                     (3, 2, 1): {'Name': 'create:large_cogwheel', 'Properties': {'axis': 'z', 'waterlogged': 'false'}},
                     (4, 3, 1): COG_Z,
                     (4, 3, 2): {'Name': 'void_reclaimer:launch_controller', 'Properties': {'facing': 'south'}}},
}


def text(value):
    data = value.encode()
    return struct.pack('>H', len(data)) + data


def tagged(key, value):
    if isinstance(value, int):
        return b'\x03' + text(key) + struct.pack('>i', value)
    if isinstance(value, str):
        return b'\x08' + text(key) + text(value)
    if isinstance(value, dict):
        return b'\x0a' + text(key) + compound(value)
    if value and isinstance(value[0], int):
        return b'\x09' + text(key) + b'\x03' + struct.pack('>i', len(value)) + b''.join(struct.pack('>i', i) for i in value)
    return b'\x09' + text(key) + b'\x0a' + struct.pack('>i', len(value)) + b''.join(compound(i) for i in value)


def compound(items):
    return b''.join(tagged(key, value) for key, value in items.items()) + b'\x00'


def launch_complex():
    """The Launch Complex: a 15 x 15 ring of Scaffold with its controller in the middle of the near side facing in, and a motor at its back."""
    parts = {(7, 1, 0): {'Name': 'create:creative_motor', 'Properties': {'facing': 'south', 'waterlogged': 'false'}},
             (7, 1, 1): {'Name': 'void_reclaimer:launch_controller', 'Properties': {'facing': 'south'}}}
    for x in range(15):
        for z in range(1, 16):
            if (x in (0, 14) or z in (1, 15)) and (x, z) != (7, 1):
                parts[(x, 1, z)] = {'Name': 'void_reclaimer:scaffold'}
    return parts


STRUCTURES['launch_controller'] = launch_complex()


def raised(block, stone, layers):
    """A Monolith-style shape round its block at (2, 1, 2): square layers of stone, each (half width, height), from the block's level up,
    as MonolithShape.cells() lays them out. The shape's file is void_reclaimer:monolith_shape; a scene shows it as built."""
    parts = {(2, 1, 2): block}
    y = 1
    for half, height in layers:
        for _ in range(height):
            for x in range(2 - half, 3 + half):
                for z in range(2 - half, 3 + half):
                    if (x, y, z) != (2, 1, 2):
                        parts[(x, y, z)] = stone
            y += 1
    return parts


STRUCTURES['data_monolith'] = raised({'Name': 'void_reclaimer:data_monolith', 'Properties': {'lit': 'false'}},
                                     {'Name': 'void_reclaimer:monolith_stone'}, [(2, 16), (1, 6), (0, 2)])


def pylon_base():
    """A Shield Pylon's base, the first 8 of its 60 layers: 9 wide round the pylon at (5, 1, 5), facing east, with the shape's four tunnels
    (MonolithShape.open) at the bottom. On the two sides the camera sees, a Quantum Receiver's shaft runs in the west tunnel and a pipe in the
    north one. The pipe's pump stands outside the stone, where a cogwheel has room: a tank on top, the pump under it pushing down, and the pipe
    bending from under the pump into the tunnel."""
    tunnels = {(5 + k, 1, 5) for k in range(-4, 5)} | {(5, 1, 5 + k) for k in range(-4, 5)}
    parts = {(5, 1, 5): {'Name': 'void_reclaimer:shield_pylon', 'Properties': {'facing': 'east'}}}
    for x in range(1, 10):
        for y in range(1, 9):
            for z in range(1, 10):
                if (x, y, z) not in tunnels:
                    parts[(x, y, z)] = {'Name': 'void_reclaimer:pylon_stone'}
    for x in range(1, 5):
        parts[(x, 1, 5)] = SHAFT
    parts[(0, 1, 5)] = machine('quantum_receiver')
    for z in range(1, 5):
        parts[(5, 1, z)] = PIPE
    parts[(5, 1, 0)] = {'Name': 'create:fluid_pipe', 'Properties': {'north': 'false', 'south': 'true', 'east': 'false', 'west': 'false',
                                                                    'up': 'true', 'down': 'false', 'waterlogged': 'false'}}
    parts[(5, 2, 0)] = pump('down')
    parts[(5, 3, 0)] = TANK
    parts[(6, 2, 0)] = COG_UP
    parts[(6, 3, 0)] = MOTOR_DOWN
    return parts


STRUCTURES['shield_pylon'] = pylon_base()


# A plate bigger than its parts need, so what moves in the scene stays over it.
PLATES = {'jump_drive': 7}


def write(name, parts):
    # The base plate is 5 x 5, or what PLATES asks, or as big as the parts need.
    width = max(PLATES.get(name, 5), max(pos[0] for pos in parts) + 1)
    depth = max(PLATES.get(name, 5), max(pos[2] for pos in parts) + 1)
    palette = [BASE]
    blocks = [{'state': 0, 'pos': [x, 0, z]} for x in range(width) for z in range(depth)]
    for pos, block in parts.items():
        if block not in palette:
            palette.append(block)
        blocks.append({'state': palette.index(block), 'pos': list(pos)})
    height = max(pos[1] for pos in parts) + 1
    root = {'DataVersion': DATA_VERSION, 'size': [width, height, depth], 'palette': palette, 'blocks': blocks, 'entities': []}
    os.makedirs(OUT, exist_ok=True)
    with gzip.GzipFile(os.path.join(OUT, name + '.nbt'), 'wb', mtime=0) as file:
        file.write(b'\x0a' + text('') + compound(root))


if __name__ == '__main__':
    for structure, contents in STRUCTURES.items():
        write(structure, contents)
    print(len(STRUCTURES), 'structures written to', OUT)
