package com.voidreclaimer.debug.showcase.blocks;

import java.util.Set;

/**
 * Which gallery of the blocks hall shows a block, from its id's path alone, so a block added later always lands somewhere: what no rule
 * names goes to {@link Gallery#OTHER}. Pure, so it can be unit tested. Blocks without an item (the Helm's top, a Spire's column, a launch
 * pad, the portal, a probe in flight, a wreck's relic core) are technical and left out by the hall, not here.
 */
public final class BlockCategories {
    /** The blocks hall's galleries, one exhibit each: a fixed set, the hall's own layout. */
    public enum Gallery {
        HULL, ASTEROID, ORES, MACHINES, EARTH, RELIC, OTHER
    }

    private static final Set<String> HULL = Set.of("viewport", "viewport_pane", "wall_shelf", "tool_hooks", "deck_grating", "deck_grating_slab", "hull_frame", "hull_truss", "brass_trim_strip", "copper_trim_strip", "marking", "engine_housing", "engine_bell", "intake", "strapped_fuel_tank", "hull_vent", "hull_grille", "hull_pipe", "deck_railing", "hull_rungs", "antenna_mast", "landing_leg", "radiator_panel", "grab_rail", "cable_tray", "antenna_dish", "container_latch", "cargo_net", "cargo_crate", "dock_strut", "tool_rack", "parts_shelf", "cable_reel", "bunk", "crew_locker", "galley_counter", "table", "stool", "wall_screen", "floating_clutter", "plant_tray", "suit_rack", "poster", "medicine_cabinet", "porthole", "bridge_console", "registry_plate",
            "hull_door", "hull_hatch", "sliding_hatch", "pressure_door", "blast_door", "hangar_door", "airlock_panel", "air_vent", "hull_link", "iris_hatch", "hull_lamp", "light_strip", "nav_light", "alarm_light", "alarm_panel");
    /** Every other block with a block entity, shown alone and idle. */
    private static final Set<String> MACHINES = Set.of("chemical_thruster", "ion_thruster", "reaction_wheel_gyroscope", "rcs_thruster", "helm",
            "station_core", "docking_clamp", "hangar_cradle", "asteroid_tug", "mag_clamp", "uplink_seat", "crew_station", "cargo_railgun", "railgun_catcher", "probe_launcher", "heater", "fabricator",
            "charging_pad", "relay", "holo_projector", "backup_core", "electrolyzer", "spinner", "cloud_siphon", "quantum_receiver",
            "launch_controller", "blueprint_printer", "powered_press", "recycler");
    private static final Set<String> EARTH = Set.of("ashen_slag", "portal_frame", "monolith_stone", "pylon_stone", "airship_envelope",
            "gondola_hull", "airship_propeller", "bio_engine", "terraforming_spire", "data_monolith", "shield_pylon");
    /**
     * Blocks that change the world when placed: a Data Monolith and a Shield Pylon note themselves in their level's list and draw ghosts,
     * a Station Core joins the station list (and speeds the Replicator near it), a Relay writes its row in the relay list. The hall shows
     * these in glow item frames.
     */
    private static final Set<String> FRAMED = Set.of("data_monolith", "shield_pylon", "station_core", "relay");

    private BlockCategories() {}

    public static Gallery of(String path) {
        if (HULL.contains(path) || path.startsWith("tube_") || path.startsWith("wide_tube_") || path.endsWith("plating") || path.endsWith("plating_slab") || path.endsWith("plating_stairs")) {
            return Gallery.HULL;
        }
        if (path.startsWith("asteroid_") && path.endsWith("_ore")) {
            return Gallery.ORES;
        }
        if (path.startsWith("asteroid_") || path.startsWith("rich_asteroid_")) {
            return Gallery.ASTEROID;
        }
        if (path.startsWith("relic_")) {
            return Gallery.RELIC;
        }
        if (EARTH.contains(path)) {
            return Gallery.EARTH;
        }
        if (MACHINES.contains(path)) {
            return Gallery.MACHINES;
        }
        return Gallery.OTHER;
    }

    /** Whether the hall shows the block in a glow item frame, because placing it would change the world. */
    public static boolean framed(String path) {
        return FRAMED.contains(path);
    }
}
