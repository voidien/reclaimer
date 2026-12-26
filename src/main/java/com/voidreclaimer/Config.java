package com.voidreclaimer;

import com.voidreclaimer.link.ShellPrices;
import com.voidreclaimer.marks.ar.ArLimits;
import com.voidreclaimer.ship.DockingApproach;
import com.voidreclaimer.ship.PositionHold;
import net.neoforged.neoforge.common.ModConfigSpec;

/**
 * Common config, read on both logical sides (the void boundary push runs client-side for the local player).
 */
public final class Config {
    private static final ModConfigSpec.Builder BUILDER = new ModConfigSpec.Builder();

    /** On/off switches for whole features, by name. Recipes read them through {@code machine.ConfigCondition}. */
    public static final java.util.Map<String, ModConfigSpec.BooleanValue> TOGGLES = new java.util.LinkedHashMap<>();

    public static final ModConfigSpec.IntValue SPAWN_X;
    public static final ModConfigSpec.IntValue SPAWN_Y;
    public static final ModConfigSpec.IntValue SPAWN_Z;
    public static final ModConfigSpec.DoubleValue SPAWN_SPREAD;

    public static final ModConfigSpec.DoubleValue HELM_SPEED_CAP;
    public static final ModConfigSpec.DoubleValue HELM_CHARGE;
    public static final ModConfigSpec.DoubleValue HELM_CHARGE_FE;
    public static final ModConfigSpec.IntValue HELM_FE_BUFFER;
    public static final ModConfigSpec.DoubleValue HELM_MATCH_RANGE;
    public static final ModConfigSpec.DoubleValue MAG_CLAMP_RANGE;
    public static final ModConfigSpec.IntValue CAMERA_DEFAULT_RANGE;
    public static final ModConfigSpec.IntValue CAMERA_RANGE_LIMIT;
    public static final ModConfigSpec.IntValue CAMERA_WALL_PINS;
    public static final ModConfigSpec.DoubleValue MAG_CLAMP_CLOSE_SPEED;
    public static final ModConfigSpec.DoubleValue MAG_CLAMP_PULL;
    public static final ModConfigSpec.IntValue MAG_CLAMP_FE_BUFFER;
    public static final ModConfigSpec.IntValue MAG_CLAMP_PULL_FE;
    public static final ModConfigSpec.DoubleValue HELM_HOLD_CLOSING;
    public static final ModConfigSpec.DoubleValue HELM_HOLD_TOP_SPEED;
    public static final ModConfigSpec.DoubleValue HELM_HOLD_BRAKING;
    public static final ModConfigSpec.DoubleValue HELM_HOLD_ARRIVED;
    public static final ModConfigSpec.DoubleValue HELM_HOLD_DAMPING;
    public static final ModConfigSpec.IntValue HELM_SCRIPT_TIMEOUT;
    public static final ModConfigSpec.DoubleValue DOCKING_RANGE;
    public static final ModConfigSpec.BooleanValue DISCOVERY_ENABLED;
    public static final ModConfigSpec.DoubleValue DISCOVERY_RATE_SCALE;
    public static final ModConfigSpec.BooleanValue WEATHER_ENABLED;
    public static final ModConfigSpec.DoubleValue WEATHER_ROCK_DAMAGE;
    public static final ModConfigSpec.DoubleValue WEATHER_GAP_MIN_HOURS;
    public static final ModConfigSpec.DoubleValue WEATHER_GAP_MAX_HOURS;
    public static final ModConfigSpec.IntValue WEATHER_FLARE_WARNING_PER_TIER;
    public static final ModConfigSpec.DoubleValue CRASH_SAFE_SPEED;
    public static final ModConfigSpec.DoubleValue CRASH_AT_TOP_SPEED;
    public static final ModConfigSpec.BooleanValue CRASH_WEARS_FIRST;
    public static final ModConfigSpec.DoubleValue GFORCE_HELD_LIMIT;
    public static final ModConfigSpec.DoubleValue GFORCE_INSTANT_LIMIT;
    public static final ModConfigSpec.DoubleValue GFORCE_RISE_SECONDS;
    public static final ModConfigSpec.DoubleValue GFORCE_FALL_SECONDS;
    public static final ModConfigSpec.DoubleValue GFORCE_HELD_HARM;
    public static final ModConfigSpec.DoubleValue GFORCE_WEAR_PER_HARM;
    public static final ModConfigSpec.DoubleValue GFORCE_MODULE_ROOM_FLOOR;
    public static final ModConfigSpec.BooleanValue CRASH_BREAKS_BLOCKS;
    public static final ModConfigSpec.IntValue CRASH_MOST_BLOCKS;
    public static final ModConfigSpec.DoubleValue CRASH_MORE_PAST;
    public static final ModConfigSpec.DoubleValue BODY_TURN_FACTOR;
    public static final ModConfigSpec.DoubleValue BODY_TURN_SLOWEST;
    public static final ModConfigSpec.DoubleValue BODY_TURN_FASTEST;
    public static final ModConfigSpec.DoubleValue BOUNDARY_MARGIN;
    public static final ModConfigSpec.DoubleValue BOUNDARY_PUSH;

    public static final ModConfigSpec.DoubleValue ENERGY_CAPACITY;
    public static final ModConfigSpec.DoubleValue ENERGY_IDLE_DRAIN;
    public static final ModConfigSpec.DoubleValue ENERGY_SUN_CHARGE;
    public static final ModConfigSpec.DoubleValue ENERGY_EMERGENCY_CHARGE;
    public static final ModConfigSpec.DoubleValue ENERGY_RESERVE_FRACTION;
    public static final ModConfigSpec.DoubleValue ENERGY_RESTART_FRACTION;

    public static final ModConfigSpec.DoubleValue THRUST_ENERGY_COST;
    public static final ModConfigSpec.DoubleValue BRAKE_ENERGY_COST;
    public static final ModConfigSpec.DoubleValue SPEED_CHECK_TOLERANCE;
    public static final ModConfigSpec.DoubleValue HOVER_WEIGHT_FACTOR;
    public static final ModConfigSpec.DoubleValue ROCK_ORBIT_TOP_SHARE;
    public static final ModConfigSpec.DoubleValue ROCK_ORBIT_EASE_SECONDS;
    public static final ModConfigSpec.DoubleValue SHIP_FRAME_RANGE;
    public static final ModConfigSpec.DoubleValue INTERIOR_SPEED_LIMIT;
    public static final ModConfigSpec.DoubleValue DAMPENER_PICK_RANGE;
    public static final ModConfigSpec.DoubleValue FLIGHT_ROLL_RATE;

    public static final ModConfigSpec.DoubleValue DUST_CAPACITY;
    public static final ModConfigSpec.DoubleValue DUST_TANK_CAPACITY;
    public static final ModConfigSpec.DoubleValue DUST_TRICKLE;
    public static final ModConfigSpec.DoubleValue DUST_SCOOP;
    public static final ModConfigSpec.DoubleValue INTAKE_SCOOP;
    public static final ModConfigSpec.DoubleValue DUST_COLLECTOR_TURTLE_SCOOP;
    public static final ModConfigSpec.IntValue DUST_COLLECTOR_TURTLE_FUEL;
    public static final ModConfigSpec.DoubleValue DUST_SPILL_RADIUS;
    public static final ModConfigSpec.DoubleValue DUST_SPILL_RICHNESS;
    public static final ModConfigSpec.DoubleValue CLOUD_DRAG;
    public static final ModConfigSpec.DoubleValue EARTH_WIND_SPEED;
    public static final ModConfigSpec.DoubleValue EARTH_WIND_VESSEL_MASS;
    public static final ModConfigSpec.DoubleValue LASER_REACH;
    public static final ModConfigSpec.DoubleValue LASER_ENERGY;
    public static final ModConfigSpec.DoubleValue TRACTOR_REACH;
    public static final ModConfigSpec.DoubleValue TRACTOR_ENERGY;
    public static final ModConfigSpec.DoubleValue TRACTOR_MOST_MASS;
    public static final ModConfigSpec.DoubleValue REPAIR_ARM_ENERGY;
    public static final ModConfigSpec.DoubleValue REPAIR_ARM_REACH;
    public static final ModConfigSpec.DoubleValue LINK_SEAT_RANGE;
    public static final ModConfigSpec.DoubleValue LINK_FOLLOW_DISTANCE;
    public static final ModConfigSpec.DoubleValue LINK_DOCK_REACH;
    public static final ModConfigSpec.DoubleValue LINK_DOCK_MOST_SPEED;
    public static final ModConfigSpec.DoubleValue LINK_RELAY_RANGE;
    public static final ModConfigSpec.DoubleValue RANGE_MODULE_RANGE;
    public static final ModConfigSpec.DoubleValue RANGE_MODULE_ENERGY;
    public static final ModConfigSpec.IntValue LINK_RELAY_FE_PER_TICK;
    public static final ModConfigSpec.IntValue LINK_RELAY_FE_BUFFER;
    public static final ModConfigSpec.IntValue RELAY_MODEM_MESSAGE_FE;
    public static final ModConfigSpec.DoubleValue LINK_DYSON_TIER_1_RANGE;
    public static final ModConfigSpec.DoubleValue LINK_DYSON_TIER_2_RANGE;
    public static final ModConfigSpec.DoubleValue LINK_DYSON_TIER_3_RANGE;
    public static final ModConfigSpec.DoubleValue LINK_DYSON_TIER_4_RANGE;
    public static final ModConfigSpec.DoubleValue LINK_STATIC_BAND;
    public static final ModConfigSpec.IntValue LINK_SIGNAL_GRACE;
    public static final ModConfigSpec.EnumValue<ShellPrices> LINK_SHELL_PRICES;
    public static final ModConfigSpec.DoubleValue LINK_STATION_RANGE;
    public static final ModConfigSpec.DoubleValue LINK_STATION_STATIC_BAND;
    public static final ModConfigSpec.DoubleValue LINK_SEAT_CHARGE;
    public static final ModConfigSpec.DoubleValue LINK_STATION_CHARGE;
    public static final ModConfigSpec.DoubleValue STATION_RANGE;
    public static final ModConfigSpec.DoubleValue HELPER_SPEED;
    public static final ModConfigSpec.IntValue HELPER_CARRY;
    public static final ModConfigSpec.IntValue HELPER_FLUID_CARRY;
    public static final ModConfigSpec.DoubleValue HELPER_REACH;
    public static final ModConfigSpec.DoubleValue HELPER_SHIP_SPEED;
    public static final ModConfigSpec.IntValue HELPER_PAUSE;
    public static final ModConfigSpec.IntValue HELPER_MINE_RADIUS;
    public static final ModConfigSpec.IntValue HELPER_DIG_TICKS;
    public static final ModConfigSpec.IntValue HELPER_REPAIR_TICKS;
    public static final ModConfigSpec.DoubleValue HELPER_TANK;
    public static final ModConfigSpec.DoubleValue HELPER_COLLECT_RATE;
    public static final ModConfigSpec.DoubleValue HELPER_OWNER_RANGE;
    public static final ModConfigSpec.IntValue HELPER_SEARCH_NODES;
    public static final ModConfigSpec.IntValue HELPER_BLOCKED_RETRY;
    public static final ModConfigSpec.DoubleValue HELPER_BATTERY_CAPACITY;
    public static final ModConfigSpec.DoubleValue HELPER_FLIGHT_DRAIN;
    public static final ModConfigSpec.DoubleValue HELPER_WORK_DRAIN;
    public static final ModConfigSpec.DoubleValue HELPER_SUN_CHARGE;
    public static final ModConfigSpec.DoubleValue HELPER_CORE_CHARGE;
    public static final ModConfigSpec.DoubleValue HELPER_CORE_RANGE;
    public static final ModConfigSpec.DoubleValue HELPER_PAD_CHARGE;
    public static final ModConfigSpec.DoubleValue HELPER_PAD_RANGE;
    public static final ModConfigSpec.IntValue HELPER_PAD_FE_PER_TICK;
    public static final ModConfigSpec.IntValue HELPER_PAD_FE_BUFFER;
    public static final ModConfigSpec.DoubleValue PAD_BODY_CHARGE;
    public static final ModConfigSpec.DoubleValue PAD_BODY_FE;
    public static final ModConfigSpec.DoubleValue HELPER_HOME_BELOW;
    public static final ModConfigSpec.DoubleValue HELPER_HOME_FULL;
    public static final ModConfigSpec.DoubleValue HELPER_HOME_RANGE;
    public static final ModConfigSpec.DoubleValue HELPER_WATCH_RANGE;
    public static final ModConfigSpec.DoubleValue HELPER_BATTERY_LOW;
    public static final ModConfigSpec.DoubleValue HELPER_FLAT_POWER;
    public static final ModConfigSpec.IntValue STATION_REPLICATOR_SPEED;
    public static final ModConfigSpec.IntValue STATION_MAX_BLOCKS;
    public static final ModConfigSpec.IntValue STATION_LOADED_CHUNKS;
    public static final ModConfigSpec.IntValue REPAIR_BAY_MAX_SIDE;
    public static final ModConfigSpec.IntValue REPAIR_BAY_LET_GO_TICKS;
    public static final ModConfigSpec.DoubleValue REPAIR_BAY_CAPTURE_SPEED;
    public static final ModConfigSpec.IntValue REPAIR_BAY_BLOCKS_PER_SECOND;
    public static final ModConfigSpec.IntValue REPAIR_BAY_FE_PER_BLOCK;
    public static final ModConfigSpec.IntValue REPAIR_BAY_FE_BUFFER;
    public static final ModConfigSpec.IntValue HANGAR_MAX_SIDE;
    public static final ModConfigSpec.DoubleValue HANGAR_REACH;
    public static final ModConfigSpec.DoubleValue HANGAR_CAPTURE_SPEED;
    public static final ModConfigSpec.DoubleValue HANGAR_ALIGN_DEGREES;
    public static final ModConfigSpec.DoubleValue HANGAR_DRAW_SPEED;
    public static final ModConfigSpec.DoubleValue HANGAR_PUSH_SPEED;
    public static final ModConfigSpec.IntValue HANGAR_LET_GO_TICKS;
    public static final ModConfigSpec.IntValue ANCHOR_MAX_BLOCKS;
    public static final ModConfigSpec.DoubleValue ANCHOR_REPLICATOR_SPEED;
    public static final ModConfigSpec.DoubleValue ANCHOR_DRONE_CHARGE_SHARE;
    public static final ModConfigSpec.DoubleValue ANCHOR_SEAT_SHARE;
    public static final ModConfigSpec.IntValue ANCHOR_FE_BUFFER;
    public static final ModConfigSpec.IntValue ANCHOR_FE_UPKEEP;
    public static final ModConfigSpec.DoubleValue ANCHOR_OVER_DRAIN;
    public static final ModConfigSpec.DoubleValue ANCHOR_FE_PER_ENERGY;
    public static final ModConfigSpec.DoubleValue ANCHOR_PUT_BACK_SECONDS;
    public static final ModConfigSpec.DoubleValue ANCHOR_SHORT_FALL_SPEED;
    public static final ModConfigSpec.DoubleValue ANCHOR_LOW_RESERVE;
    public static final ModConfigSpec.IntValue ANCHOR_CHEST_SLOTS;
    public static final ModConfigSpec.IntValue ANCHOR_CHEST_MAX_SLOTS;
    public static final ModConfigSpec.IntValue ANCHOR_CHEST_BLOCKS_PER_SLOT;
    public static final ModConfigSpec.IntValue CORE_CHEST_SLOTS;
    public static final ModConfigSpec.IntValue CORE_CHEST_MAX_SLOTS;
    public static final ModConfigSpec.IntValue CORE_CHEST_BLOCKS_PER_SLOT;
    public static final ModConfigSpec.DoubleValue CLOUD_SPEED_PENALTY;
    public static final ModConfigSpec.DoubleValue PULSE_ENERGY_COST;
    public static final ModConfigSpec.IntValue PULSE_COOLDOWN_SECONDS;
    public static final ModConfigSpec.DoubleValue PULSE_RANGE;
    public static final ModConfigSpec.DoubleValue HUM_RANGE;
    public static final ModConfigSpec.IntValue VESSEL_SENSOR_RANGE;
    public static final ModConfigSpec.BooleanValue HUD_NEEDS_LINK;
    public static final ModConfigSpec.IntValue VESSEL_SENSOR_FE_BUFFER;
    public static final ModConfigSpec.IntValue VESSEL_SENSOR_FE_PER_SCAN;
    public static final ModConfigSpec.IntValue VESSEL_SENSOR_CHECK_TICKS;
    public static final ModConfigSpec.IntValue VESSEL_SENSOR_RAY_RANGE;
    public static final ModConfigSpec.IntValue VESSEL_SENSOR_FE_PER_RAY;
    public static final ModConfigSpec.BooleanValue STARTER_DUST_ENABLED;
    public static final ModConfigSpec.DoubleValue STARTER_METALLIC;
    public static final ModConfigSpec.DoubleValue STARTER_SILICATE;
    public static final ModConfigSpec.DoubleValue STARTER_ICE;
    public static final ModConfigSpec.DoubleValue STARTER_CARBON;

    public static final ModConfigSpec.DoubleValue REPLICATOR_ENERGY;
    public static final ModConfigSpec.DoubleValue REPLICATOR_TANK_RANGE;
    public static final ModConfigSpec.DoubleValue SALVAGE_REFUND;
    public static final ModConfigSpec.IntValue SALVAGE_TURTLE_FUEL;
    public static final ModConfigSpec.DoubleValue RECYCLER_SHARE;
    public static final ModConfigSpec.IntValue RECYCLER_ENERGY;
    public static final ModConfigSpec.IntValue RECYCLER_TICKS;
    public static final ModConfigSpec.DoubleValue NANITE_ENERGY;
    public static final ModConfigSpec.DoubleValue PRINT_REACH;
    public static final ModConfigSpec.IntValue PRINT_CELLS;

    public static final ModConfigSpec.BooleanValue WEAR_ENABLED;
    public static final ModConfigSpec.BooleanValue BLOCK_WEAR_ENABLED;
    public static final ModConfigSpec.DoubleValue BLOCK_WEAR_SOFTER_PER_STAGE;
    public static final ModConfigSpec.DoubleValue BLOCK_WEAR_CRASH_STEP;
    public static final ModConfigSpec.DoubleValue BLOCK_WEAR_WEATHER_CHANCE;
    public static final ModConfigSpec.DoubleValue BLOCK_WEAR_REPAIR_SHARE;
    public static final ModConfigSpec.IntValue BLOCK_WEAR_MOST_GHOSTS;
    public static final ModConfigSpec.DoubleValue BLOCK_WEAR_G_LIMIT;
    public static final ModConfigSpec.DoubleValue BLOCK_WEAR_G_WEARS;
    public static final ModConfigSpec.DoubleValue WEAR_PER_THRUST_MINUTE;
    public static final ModConfigSpec.DoubleValue WEAR_PER_TOOL_USE;
    public static final ModConfigSpec.DoubleValue REPAIR_COST_FRACTION;

    public static final ModConfigSpec.DoubleValue TETHER_LENGTH;
    public static final ModConfigSpec.DoubleValue RECALL_SPEED_FACTOR;
    public static final ModConfigSpec.DoubleValue RECALL_PULL_RANGE;
    public static final ModConfigSpec.DoubleValue RECALL_PULL_ENERGY;
    public static final ModConfigSpec.DoubleValue RECALL_TELEPORT_ENERGY;
    public static final ModConfigSpec.IntValue RECALL_TELEPORT_COOLDOWN;

    public static final ModConfigSpec.IntValue CORE_SUN_TICKS;

    /** The setting of a config choice, in lower case, or the empty string for an unknown name. Before the config has loaded, its default. */
    public static String choice(String key) {
        if (!"shellPrices".equals(key)) {
            return "";
        }
        ShellPrices value;
        try {
            value = LINK_SHELL_PRICES.get();
        } catch (IllegalStateException e) {
            value = LINK_SHELL_PRICES.getDefault();
        }
        return value.name().toLowerCase(java.util.Locale.ROOT);
    }

    /** Whether a feature toggle is on. Before the config has loaded (or for an unknown name) the feature counts as on. */
    public static boolean isEnabled(String key) {
        ModConfigSpec.BooleanValue value = TOGGLES.get(key);
        if (value == null) {
            return true;
        }
        try {
            return value.get();
        } catch (IllegalStateException e) {
            return value.getDefault();
        }
    }

    private static void toggle(String key, String comment) {
        toggle(key, comment, true);
    }

    private static void toggle(String key, String comment, boolean on) {
        TOGGLES.put(key, BUILDER.comment(comment, "Recipes read this when they load: restart or /reload after changing it.").define(key, on));
    }

    public static final ModConfigSpec.DoubleValue ELECTROLYZER_STRESS;
    public static final ModConfigSpec.DoubleValue SPINNER_STRESS;
    public static final ModConfigSpec.DoubleValue SIPHON_STRESS;
    public static final ModConfigSpec.DoubleValue SIPHON_RATE;
    public static final ModConfigSpec.DoubleValue SIPHON_MIN_DENSITY;
    public static final ModConfigSpec.IntValue SIPHON_FE_PER_TICK;
    public static final ModConfigSpec.IntValue SIPHON_FE_BUFFER;
    public static final ModConfigSpec.IntValue MACHINE_MIN_RPM;
    public static final ModConfigSpec.DoubleValue MASS_DRIVER_STRESS;
    public static final ModConfigSpec.IntValue MASS_DRIVER_MIN_RPM;
    public static final ModConfigSpec.IntValue MASS_DRIVER_FAST_RPM;
    public static final ModConfigSpec.IntValue MASS_DRIVER_SLOW_TICKS;
    public static final ModConfigSpec.IntValue MASS_DRIVER_FAST_TICKS;
    public static final ModConfigSpec.IntValue RECEIVER_RPM;
    public static final ModConfigSpec.DoubleValue RECEIVER_MAX_STRESS;
    public static final ModConfigSpec.IntValue SOLAR_TRACKER_RPM;
    public static final ModConfigSpec.IntValue SUN_SHADE_REACH;
    public static final ModConfigSpec.DoubleValue SOLAR_TRACKER_STRESS;
    public static final ModConfigSpec.IntValue SOLAR_TRACKER_MK2_RPM;
    public static final ModConfigSpec.IntValue STEAM_TURBINE_RPM;
    public static final ModConfigSpec.IntValue SOLAR_PANEL_FE_PER_TICK;
    public static final ModConfigSpec.IntValue SOLAR_PANEL_BUFFER;
    public static final ModConfigSpec.IntValue PRESS_ENERGY;
    public static final ModConfigSpec.IntValue PRESS_TICKS;
    public static final ModConfigSpec.IntValue PRESS_ITEMS_PER_DUST;
    public static final ModConfigSpec.IntValue GREENHOUSE_OXYGEN;
    public static final ModConfigSpec.IntValue GREENHOUSE_WATER;
    public static final ModConfigSpec.IntValue GREENHOUSE_TANK;
    public static final ModConfigSpec.DoubleValue GREENHOUSE_EARTH_RUINED;
    public static final ModConfigSpec.DoubleValue GREENHOUSE_EARTH_HEALING;
    public static final ModConfigSpec.DoubleValue STEAM_TURBINE_STRESS;
    public static final ModConfigSpec.IntValue STEAM_TURBINE_TANK;
    public static final ModConfigSpec.IntValue STEAM_TURBINE_WATER;
    public static final ModConfigSpec.IntValue STEAM_TURBINE_FUEL_TICKS;
    public static final ModConfigSpec.DoubleValue SOLAR_TRACKER_MK2_STRESS;
    public static final ModConfigSpec.IntValue HEATER_FUEL_TICKS;
    public static final ModConfigSpec.IntValue HEATER_FE_PER_TICK;
    public static final ModConfigSpec.IntValue HEATER_FE_BUFFER;
    public static final ModConfigSpec.IntValue FABRICATOR_CRAFT_TICKS;
    public static final ModConfigSpec.DoubleValue FABRICATOR_ENERGY;
    public static final ModConfigSpec.IntValue FABRICATOR_QUEUE;
    public static final ModConfigSpec.IntValue FABRICATOR_FE_PER_TICK;
    public static final ModConfigSpec.IntValue FABRICATOR_FE_BUFFER;
    public static final ModConfigSpec.IntValue SHIP_LIGHT_FE_PER_TICK;
    public static final ModConfigSpec.IntValue SHIP_LIGHT_FE_BUFFER;
    public static final ModConfigSpec.IntValue ALARM_SECONDS;
    public static final ModConfigSpec.IntValue STRAPPED_TANK_CAPACITY;
    public static final ModConfigSpec.IntValue ROOM_AIR_PER_BLOCK;
    public static final ModConfigSpec.IntValue AIR_VENT_RATE;
    public static final ModConfigSpec.IntValue WIRED_PLATE_FE_BUFFER;
    public static final ModConfigSpec.IntValue WIRED_PLATE_FE_PER_STEP;
    public static final ModConfigSpec.IntValue HULL_BATTERY_FE_CAPACITY;
    public static final ModConfigSpec.IntValue HULL_BATTERY_FE_PER_TICK;
    public static final ModConfigSpec.IntValue GRAVITY_FE_BASE;
    public static final ModConfigSpec.DoubleValue GRAVITY_FE_PER_RADIUS_SQUARED;
    public static final ModConfigSpec.IntValue GRAVITY_FE_BUFFER;
    public static final ModConfigSpec.IntValue MASS_FE_BASE;
    public static final ModConfigSpec.IntValue MASS_FE_PER_MASS;
    public static final ModConfigSpec.IntValue MASS_FE_BUFFER;
    public static final ModConfigSpec.DoubleValue MASS_KILOGRAMS;
    public static final ModConfigSpec.IntValue GRAVITY_MAX_RADIUS;
    public static final ModConfigSpec.IntValue GRAVITY_STAND_ANGLE;
    public static final ModConfigSpec.IntValue NATURAL_GRAVITY_MIN_BLOCKS;
    public static final ModConfigSpec.DoubleValue NATURAL_GRAVITY_STRENGTH;
    public static final ModConfigSpec.DoubleValue NATURAL_GRAVITY_REACH;
    public static final ModConfigSpec.BooleanValue HOLD_BODIES;
    public static final ModConfigSpec.DoubleValue BOOTS_ENERGY_COST;
    public static final ModConfigSpec.DoubleValue BOOTS_DRAW_REACH;
    public static final ModConfigSpec.DoubleValue DENSE_CORE_RADIUS;
    public static final ModConfigSpec.DoubleValue DENSE_CORE_STRENGTH;
    public static final ModConfigSpec.DoubleValue SPIN_GRAVITY_THRESHOLD;
    public static final ModConfigSpec.DoubleValue SPIN_HOLD_SHARE;
    public static final ModConfigSpec.DoubleValue HOLD_LET_GO_SLACK;
    public static final ModConfigSpec.IntValue ITEM_SLEEP_AFTER_TICKS;
    public static final ModConfigSpec.IntValue ITEM_SLEEP_WAKE_EVERY;
    public static final ModConfigSpec.BooleanValue SHIP_PRECISION;
    public static final ModConfigSpec.BooleanValue SHIP_KEEP_MOVING;
    public static final ModConfigSpec.BooleanValue SHIP_RESUME_SPEEDS;
    public static final ModConfigSpec.BooleanValue SHIP_CATCH_UP_ORBITS;
    public static final ModConfigSpec.IntValue SHIP_CATCH_UP_WAIT_TICKS;
    public static final ModConfigSpec.IntValue SHIP_CATCH_UP_MAX_TICKS;
    public static final ModConfigSpec.DoubleValue SHIP_CLOUD_DRAG;
    public static final ModConfigSpec.DoubleValue SHIP_SPEED_LIMIT;
    public static final ModConfigSpec.BooleanValue SHIP_SWEEP;
    public static final ModConfigSpec.IntValue SHIP_CLICK_REWIND_TICKS;
    public static final ModConfigSpec.IntValue FABRICATOR_FE_SPEED;
    public static final ModConfigSpec.IntValue FABRICATOR_FE_PER_ENERGY;
    public static final ModConfigSpec.BooleanValue FABRICATOR_STORAGE;
    public static final ModConfigSpec.IntValue FABRICATOR_STORAGE_SLOTS;
    public static final ModConfigSpec.IntValue FABRICATOR_CABLE_BLOCKS;
    public static final ModConfigSpec.BooleanValue FABRICATOR_SORT_STORAGE;
    public static final ModConfigSpec.IntValue FABRICATOR_STOCK_ORDERS;
    public static final ModConfigSpec.IntValue FABRICATOR_STOCK_TICKS;
    public static final ModConfigSpec.IntValue FABRICATOR_PATTERNS;
    public static final ModConfigSpec.IntValue FABRICATOR_BODY_DUST_RANGE;
    public static final ModConfigSpec.IntValue MACHINE_CYCLE_TICKS;
    public static final ModConfigSpec.IntValue ELECTROLYZER_TANK;
    public static final ModConfigSpec.IntValue ELECTROLYZER_WATER;
    public static final ModConfigSpec.IntValue ELECTROLYZER_OXYGEN;
    public static final ModConfigSpec.IntValue ELECTROLYZER_HYDROGEN;
    public static final ModConfigSpec.IntValue SPINNER_THREADS;
    public static final ModConfigSpec.IntValue CASTING_AMOUNT;

    public static final ModConfigSpec.BooleanValue ASTEROID_FRACTURES;
    public static final ModConfigSpec.IntValue ASTEROID_FRACTURE_HOLES;
    public static final ModConfigSpec.IntValue ASTEROID_PIECE_BLOCKS;
    public static final ModConfigSpec.IntValue ASTEROID_MOST_PIECES;
    public static final ModConfigSpec.IntValue ASTEROID_FAR_ROCK_GONE;
    public static final ModConfigSpec.IntValue TUG_MOST_BLOCKS;
    public static final ModConfigSpec.BooleanValue DRIFT;
    public static final ModConfigSpec.DoubleValue DRIFT_SHARE;
    public static final ModConfigSpec.IntValue DRIFT_MOST_NEAR;
    public static final ModConfigSpec.IntValue DRIFT_CLEAR_OF_SPAWN;
    public static final ModConfigSpec.IntValue DRIFT_APPROACH;
    public static final ModConfigSpec.DoubleValue DRIFT_SLOWEST;
    public static final ModConfigSpec.DoubleValue DRIFT_FASTEST;
    public static final ModConfigSpec.DoubleValue DRIFT_MOST_TUMBLE;
    public static final ModConfigSpec.DoubleValue DRILL_ENERGY;
    public static final ModConfigSpec.DoubleValue DRILL_DUST_YIELD;
    public static final ModConfigSpec.DoubleValue CRYSTAL_SHARE;
    public static final ModConfigSpec.DoubleValue HOLLOW_SHARE;
    public static final ModConfigSpec.DoubleValue ICE_CACHE_SHARE;
    public static final ModConfigSpec.DoubleValue RICH_ROCK_DUST;
    public static final ModConfigSpec.IntValue VEIN_RICHER_FROM;
    public static final ModConfigSpec.IntValue VEIN_RICHER_DOUBLE_AT;
    public static final ModConfigSpec.DoubleValue VEIN_RICHER_MOST;
    public static final ModConfigSpec.DoubleValue MACHINE_ORE_SHARE;
    public static final ModConfigSpec.IntValue PROSPECTOR_RANGE;
    public static final ModConfigSpec.IntValue PROSPECTOR_TURTLE_FUEL;
    public static final ModConfigSpec.IntValue SURVEY_LIMIT;
    public static final ModConfigSpec.IntValue SURVEY_COOLDOWN;
    public static final ModConfigSpec.BooleanValue BLACK_HOLES;
    public static final ModConfigSpec.IntValue BLACK_HOLE_REGION;
    public static final ModConfigSpec.IntValue BLACK_HOLE_EXTRACTOR_BUFFER;
    public static final ModConfigSpec.IntValue BLACK_HOLE_EXTRACTOR_ENERGY;
    public static final ModConfigSpec.DoubleValue BLACK_HOLE_EXTRACTOR_ORBIT_SHARE;
    public static final ModConfigSpec.DoubleValue BLACK_HOLE_EXTRACTOR_HELD_SHARE;
    public static final ModConfigSpec.DoubleValue BLACK_HOLE_CLEARANCE;
    public static final ModConfigSpec.DoubleValue BLACK_HOLE_RING_SHARE;
    public static final ModConfigSpec.IntValue BLACK_HOLE_HEIGHT_RANGE;
    public static final ModConfigSpec.DoubleValue BLACK_HOLE_TEARS;
    public static final ModConfigSpec.DoubleValue BLACK_HOLE_TEAR_HARDNESS;
    public static final ModConfigSpec.DoubleValue BLACK_HOLE_DAMPENER_HOLD;
    public static final ModConfigSpec.DoubleValue BLACK_HOLE_BODY_WEAR;
    public static final ModConfigSpec.DoubleValue BLACK_HOLE_ROCK_TEARS;
    public static final ModConfigSpec.IntValue BLACK_HOLE_ORBIT_ENTER_SECONDS;
    public static final ModConfigSpec.IntValue BLACK_HOLE_ORBIT_LEAVE_SECONDS;
    public static final ModConfigSpec.IntValue GRAVIMETER_RANGE;
    public static final ModConfigSpec.IntValue GRAVIMETER_MARK_RANGE;
    public static final ModConfigSpec.DoubleValue GRAVIMETER_ENERGY;
    public static final ModConfigSpec.DoubleValue ORBITAL_COMPUTER_ENERGY;
    public static final ModConfigSpec.IntValue SURVEY_PROBE_RANGE;
    public static final ModConfigSpec.IntValue RELIC_REGION;
    public static final ModConfigSpec.DoubleValue RELIC_CLEARANCE;
    public static final ModConfigSpec.IntValue RELIC_HEIGHT_RANGE;
    public static final ModConfigSpec.DoubleValue RAILGUN_RANGE_SHARE;
    public static final ModConfigSpec.IntValue RAILGUN_FE_BUFFER;
    public static final ModConfigSpec.IntValue RAILGUN_SHOT_FE;
    public static final ModConfigSpec.IntValue RAILGUN_CATCH_FE;
    public static final ModConfigSpec.IntValue RAILGUN_RELOAD_SECONDS;
    public static final ModConfigSpec.DoubleValue RAILGUN_SPEED;
    public static final ModConfigSpec.DoubleValue RAILGUN_HAZARD_CHANCE;
    public static final ModConfigSpec.LongValue RAILGUN_RELAY_LIFE_TICKS;
    public static final ModConfigSpec.LongValue RAILGUN_RELAY_WARN_TICKS;
    public static final ModConfigSpec.DoubleValue PROBE_BASE_RANGE;
    public static final ModConfigSpec.DoubleValue PROBE_RANGE_PER_COIL;
    public static final ModConfigSpec.DoubleValue PROBE_SLOWEST;
    public static final ModConfigSpec.DoubleValue PROBE_FASTEST;
    public static final ModConfigSpec.IntValue PROBE_FE_BUFFER;
    public static final ModConfigSpec.IntValue PROBE_FE_BASE;
    public static final ModConfigSpec.IntValue PROBE_FE_PER_THOUSAND;
    public static final ModConfigSpec.IntValue PROBE_MIN_RPM;
    public static final ModConfigSpec.DoubleValue PROBE_STRESS;
    public static final ModConfigSpec.IntValue PROBE_UNFOLD_SECONDS;
    public static final ModConfigSpec.IntValue PROBE_LOAD_SECONDS;
    public static final ModConfigSpec.IntValue RELIC_BEACON_RANGE;
    public static final ModConfigSpec.DoubleValue RELIC_EYE_ENERGY;
    public static final ModConfigSpec.DoubleValue SEED_VAULT_RANGE;
    public static final ModConfigSpec.IntValue RELIC_DECODE_SECONDS;
    public static final ModConfigSpec.IntValue RELIC_SHARDS_A_LOG;
    public static final ModConfigSpec.IntValue RELIC_EARTH_REGION;
    public static final ModConfigSpec.IntValue RELIC_SCAN_RANGE;
    public static final ModConfigSpec.DoubleValue RELIC_SCAN_ENERGY;
    public static final ModConfigSpec.IntValue RELIC_SCAN_COOLDOWN;
    public static final ModConfigSpec.DoubleValue RELIC_LIT_SHARE;
    public static final ModConfigSpec.DoubleValue RELIC_GRAVEYARD_SHARE;
    public static final ModConfigSpec.DoubleValue RELIC_GRAVEYARD_MIN_DISTANCE;
    public static final ModConfigSpec.BooleanValue COLLECTOR_ENABLED;
    public static final ModConfigSpec.DoubleValue COLLECTOR_YIELD;

    public static final ModConfigSpec.DoubleValue CHEMICAL_THRUST;
    public static final ModConfigSpec.DoubleValue THRUSTER_STRESS;
    public static final ModConfigSpec.IntValue THRUSTER_TANK;
    public static final ModConfigSpec.DoubleValue ION_THRUST;
    public static final ModConfigSpec.IntValue ION_FE_PER_TICK;
    public static final ModConfigSpec.IntValue ION_FE_BUFFER;
    public static final ModConfigSpec.DoubleValue ION_AIR_THRUST;
    public static final ModConfigSpec.DoubleValue GYRO_TURN;
    public static final ModConfigSpec.DoubleValue GYRO_TURN_MASS;
    public static final ModConfigSpec.DoubleValue HELM_KEY_RATE;
    public static final ModConfigSpec.IntValue GYRO_FE_PER_TICK;
    public static final ModConfigSpec.IntValue GYRO_FE_BUFFER;
    public static final ModConfigSpec.DoubleValue BIO_ENGINE_THRUST;
    public static final ModConfigSpec.DoubleValue AIRSHIP_PROPELLER_FACTOR;
    public static final ModConfigSpec.DoubleValue AIRSHIP_PROPELLER_STRESS;
    public static final ModConfigSpec.DoubleValue BODY_PUSH_MASS;
    public static final ModConfigSpec.DoubleValue BODY_PUSH_MOST;
    public static final ModConfigSpec.DoubleValue BODY_PUSH_SPIN;
    public static final ModConfigSpec.DoubleValue BODY_LAND_SPEED;
    public static final ModConfigSpec.DoubleValue MOB_PUSH_MASS;
    public static final ModConfigSpec.DoubleValue RCS_THRUST;
    public static final ModConfigSpec.IntValue RCS_FE_PER_TICK;
    public static final ModConfigSpec.IntValue RCS_FE_BUFFER;

    public static final ModConfigSpec.IntValue HOLO_REFRESH_TICKS;
    public static final ModConfigSpec.IntValue HOLO_SOURCE_RANGE;
    public static final ModConfigSpec.IntValue HOLO_MAP_RADIUS;
    public static final ModConfigSpec.IntValue HOLO_MAP_REFRESH_TICKS;
    public static final ModConfigSpec.BooleanValue EARTH_ACID_DRIZZLE;
    public static final ModConfigSpec.IntValue LIGHTNING_EVERY;
    public static final ModConfigSpec.IntValue LIGHTNING_REACH;
    public static final ModConfigSpec.IntValue LIGHTNING_SEEK;
    public static final ModConfigSpec.IntValue LIGHTNING_ROD_REACH;
    public static final ModConfigSpec.IntValue LIGHTNING_MONOLITH_REACH;
    public static final ModConfigSpec.IntValue LIGHTNING_WEAR_STRUCK;
    public static final ModConfigSpec.IntValue LIGHTNING_WEAR_TOUCHING;
    public static final ModConfigSpec.DoubleValue LIGHTNING_BODY_SECTION;
    public static final ModConfigSpec.DoubleValue LIGHTNING_BODY_ENERGY;
    public static final ModConfigSpec.IntValue MONOLITH_FE_PER_TICK;
    public static final ModConfigSpec.IntValue MONOLITH_FE_BUFFER;
    public static final ModConfigSpec.IntValue MONOLITH_LOGS;
    public static final ModConfigSpec.DoubleValue MONOLITH_TRUST_PER_SECTOR;
    public static final ModConfigSpec.DoubleValue MONOLITH_TRUST_PER_DAY;
    public static final ModConfigSpec.IntValue MONOLITH_HOUSES_FEWEST;
    public static final ModConfigSpec.IntValue MONOLITH_HOUSES_MOST;
    public static final ModConfigSpec.IntValue MONOLITH_BUILD_TICKS;
    public static final ModConfigSpec.IntValue MONOLITH_HOUSE_GAP_TICKS;
    public static final ModConfigSpec.DoubleValue MONOLITH_WATCH_RANGE;
    public static final ModConfigSpec.IntValue MONOLITH_VILLAGER_RETURN_TICKS;
    public static final ModConfigSpec.IntValue MONOLITH_TRIBUTE_TICKS;
    public static final ModConfigSpec.IntValue MONOLITH_TRIBUTE_FEWEST;
    public static final ModConfigSpec.IntValue MONOLITH_TRIBUTE_MOST;
    public static final ModConfigSpec.IntValue MONOLITH_ALLOY_TRUST;
    public static final ModConfigSpec.DoubleValue MONOLITH_ROCKS_A_DAY;
    public static final ModConfigSpec.DoubleValue EARTH_THIN_AIR;
    public static final ModConfigSpec.IntValue EARTH_ARRIVAL_HEIGHT;
    public static final ModConfigSpec.IntValue EARTH_ARRIVAL_EDGE;
    public static final ModConfigSpec.IntValue EARTH_BELT_FLOOR;
    public static final ModConfigSpec.DoubleValue EARTH_BELT_ROCKS;
    public static final ModConfigSpec.DoubleValue EARTH_BELT_LEFT;
    public static final ModConfigSpec.DoubleValue PYLON_STRESS;
    public static final ModConfigSpec.DoubleValue PYLON_SWARM_SHARE;
    public static final ModConfigSpec.IntValue PYLON_SWARM_FE;
    public static final ModConfigSpec.IntValue PYLON_CELLS;
    public static final ModConfigSpec.IntValue PYLON_SLURRY;
    public static final ModConfigSpec.IntValue PYLON_CHARGE_TICKS;
    public static final ModConfigSpec.IntValue PYLON_MIN_RPM;
    public static final ModConfigSpec.IntValue SHIELD_GATHER_TICKS;
    public static final ModConfigSpec.IntValue SPIRE_PULSE_TICKS;
    public static final ModConfigSpec.IntValue SPIRE_CATALYSTS;
    public static final ModConfigSpec.IntValue SPIRE_WATER;
    public static final ModConfigSpec.IntValue SPIRE_OXYGEN;
    public static final ModConfigSpec.IntValue SPIRE_SLURRY;
    public static final ModConfigSpec.IntValue SPIRE_TANK;
    public static final ModConfigSpec.IntValue SPIRE_CHARGE_TICKS;
    public static final ModConfigSpec.IntValue SPIRE_MIN_RPM;
    public static final ModConfigSpec.DoubleValue SPIRE_STRESS;

    public static final ModConfigSpec.LongValue DYSON_LATTICE_START;
    public static final ModConfigSpec.LongValue DYSON_SHELL_TOTAL;
    public static final ModConfigSpec.LongValue DYSON_SATELLITE_LIFE_TICKS;
    public static final ModConfigSpec.DoubleValue DYSON_DISH_FE_PER_SATELLITE;
    public static final ModConfigSpec.IntValue DYSON_DISH_BUFFER;
    public static final ModConfigSpec.DoubleValue DYSON_DERELICT_SHARE;
    public static final ModConfigSpec.IntValue DYSON_DERELICTS_PER_WEAR;
    public static final ModConfigSpec.DoubleValue DYSON_EARTH_LIGHT_BONUS;
    public static final ModConfigSpec.DoubleValue DYSON_SWARM_SOLAR_BONUS;
    public static final ModConfigSpec.DoubleValue DYSON_SWARM_RANGE_BONUS;
    public static final ModConfigSpec.DoubleValue DYSON_MAPPING_BLOCKS_PER_SATELLITE;
    // The Blueprint Printer (the owner's answers of 2026-11-15: a printer block that fills a schematic from linked storage for FE a block).
    // Placeholder numbers, a default taken alone (Running page row n1115b-printer-numbers).
    public static final ModConfigSpec.IntValue PRINTER_FE_PER_BLOCK;
    public static final ModConfigSpec.IntValue PRINTER_FE_BUFFER;
    public static final ModConfigSpec.DoubleValue PRINTER_RANGE;
    public static final ModConfigSpec.IntValue PRINTER_TICKS;
    public static final ModConfigSpec.DoubleValue JUMP_LEAST_RANGE;
    public static final ModConfigSpec.DoubleValue JUMP_FE_PER_MASS_BLOCK;
    public static final ModConfigSpec.LongValue JUMP_CHARGE_RATE;
    public static final ModConfigSpec.LongValue JUMP_BUFFER;
    public static final ModConfigSpec.IntValue JUMP_MOST_MARKS;
    public static final ModConfigSpec.DoubleValue JUMP_KNOWN_REACH;
    public static final ModConfigSpec.IntValue JUMP_SPOOL_TICKS;
    public static final ModConfigSpec.IntValue JUMP_FAR_END_TICKS;
    public static final ModConfigSpec.IntValue JUMP_CONFIRM_TICKS;
    public static final ModConfigSpec.IntValue JUMP_FAR_CHUNKS;
    public static final ModConfigSpec.DoubleValue JUMP_CLEAR_REACH;
    public static final ModConfigSpec.DoubleValue JUMP_CLEAR_MARGIN;
    public static final ModConfigSpec.IntValue CC_HUD_LINES;
    public static final ModConfigSpec.IntValue CC_HUD_GAUGES;
    public static final ModConfigSpec.IntValue CC_HUD_RATE;
    public static final ModConfigSpec.IntValue CC_HUD_WAYPOINTS;
    public static final ModConfigSpec.IntValue CC_AR_SHAPES;
    public static final ModConfigSpec.IntValue CC_AR_TRIANGLES;
    public static final ModConfigSpec.IntValue CC_AR_GROUPS;
    public static final ModConfigSpec.IntValue CC_AR_RATE;
    public static final ModConfigSpec.IntValue CC_AR_DISTANCE;

    static {
        BUILDER.comment("Where new and respawning players appear in void_reclaimer:deep_space.").push("spawn");
        SPAWN_X = BUILDER.defineInRange("x", 0, -29_000_000, 29_000_000);
        SPAWN_Y = BUILDER.defineInRange("y", 64, -2000, 2000);
        SPAWN_Z = BUILDER.defineInRange("z", 0, -29_000_000, 29_000_000);
        SPAWN_SPREAD = BUILDER.comment("Blocks apart that players arriving at the spawn are placed when another player stands there, on rings round it, so two bodies never start inside each other. 0 puts everyone on the spawn itself.")
                .defineInRange("spread", 8.0, 0.0, 64.0);
        BUILDER.pop();

        BUILDER.comment("How big bodies turn with weight. The view turns at once and the body follows.").push("bodyTurning");
        BODY_TURN_FACTOR = BUILDER
                .comment("Degrees a second for each unit of the body's turn rate per unit of its mass. Higher turns faster. At the default a Colossus takes about 3 s for a half turn.")
                .defineInRange("factor", com.voidreclaimer.body.BodyHeading.TURN_FACTOR, 1.0, 100_000.0);
        BODY_TURN_SLOWEST = BUILDER.comment("Degrees a second for a body with nothing to help it turn.")
                .defineInRange("slowest", com.voidreclaimer.body.BodyHeading.SLOWEST_TURN, 0.1, 720.0);
        BODY_TURN_FASTEST = BUILDER.comment("Degrees a second for the lightest big body.")
                .defineInRange("fastest", com.voidreclaimer.body.BodyHeading.FASTEST_TURN, 0.1, 720.0);
        BUILDER.pop();

        BUILDER.comment("Soft push-back near the top and bottom of deep space.").push("boundary");
        BOUNDARY_MARGIN = BUILDER
                .comment("Distance in blocks from the build limit where the push-back starts.")
                .defineInRange("margin", 96.0, 8.0, 512.0);
        BOUNDARY_PUSH = BUILDER
                .comment("Acceleration in blocks/tick^2 at the build limit; it scales up linearly from 0 at the margin.")
                .defineInRange("push", 0.04, 0.001, 1.0);
        BUILDER.pop();

        BUILDER.comment("The AI's internal energy (shown in place of the hunger bar). Rates are per second.").push("energy");
        ENERGY_CAPACITY = BUILDER
                .comment("Energy capacity before the body is applied (the installed core sets the real capacity).")
                .defineInRange("capacity", 100.0, 1.0, 100_000.0);
        ENERGY_IDLE_DRAIN = BUILDER
                .comment("Passive drain while above the emergency reserve.")
                .defineInRange("idleDrain", 0.2, 0.0, 1000.0);
        ENERGY_SUN_CHARGE = BUILDER
                .comment("Charge under full, unobstructed sunlight. Deep space's distant sun gives about 2/3 of this.")
                .defineInRange("sunCharge", 1.5, 0.0, 1000.0);
        ENERGY_EMERGENCY_CHARGE = BUILDER
                .comment("Always-on trickle charge while below the emergency reserve, even in darkness.")
                .defineInRange("emergencyCharge", 0.1, 0.0, 1000.0);
        ENERGY_RESERVE_FRACTION = BUILDER
                .comment("Fraction of capacity below which idle drain stops and the emergency trickle starts.")
                .defineInRange("reserveFraction", 0.10, 0.0, 1.0);
        ENERGY_RESTART_FRACTION = BUILDER
                .comment("Fraction of capacity needed to leave low power mode after hitting zero.")
                .defineInRange("restartFraction", 0.05, 0.0, 1.0);
        BUILDER.pop();

        BUILDER.comment("Thruster flight. Handling (mass, thrust, top speed) comes from the body's parts.").push("flight");
        THRUST_ENERGY_COST = BUILDER.comment("Energy per second while any thruster fires.").defineInRange("thrustEnergyCost", 2.0, 0.0, 1000.0);
        BRAKE_ENERGY_COST = BUILDER.comment("Energy per second while the dampener, or the speed limit near vessels, is braking.").defineInRange("brakeEnergyCost", 1.0, 0.0, 1000.0);
        SPEED_CHECK_TOLERANCE = BUILDER
                .comment("Server speed check: movement over one second may exceed top speed by this factor before it is corrected.")
                .defineInRange("speedCheckTolerance", 1.5, 1.0, 10.0);
        HOVER_WEIGHT_FACTOR = BUILDER
                .comment("Ruined Earth: weight the thrusters must cancel = the body's gravity times this (vanilla gravity is 0.08 blocks/tick²). "
                        + "Thrust over mass of a Drone, a Mech or a Colossus, fully fitted, is over 0.015, so 0.12 (weight 0.0096) lets each of them hover.")
                .defineInRange("hoverWeightFactor", 0.12, 0.0, 4.0);
        // The owner's answer of 2026-12-11 on n1211w-q-rock-top-share: 1.2, a fifth over the circle's speed.
        ROCK_ORBIT_TOP_SHARE = BUILDER
                .comment("In a big rock's natural gravity a flying body's top speed rises, where it is slower, to this share of the speed of a circle round the rock "
                        + "where it is, under the pull a flying body feels (the field's times hoverWeightFactor). At 1 a body at its top just holds that circle; "
                        + "over 1 leaves room for a faster low pass. 0 leaves every top speed as it is.")
                .defineInRange("rockOrbitTopShare", 1.2, 0.0, 4.0);
        ROCK_ORBIT_EASE_SECONDS = BUILDER
                .comment("Past the edge of a big rock's field, the seconds the raised top speed (rockOrbitTopShare) takes to ease off to the body's own, "
                        + "nineteen twentieths of it gone by then: fast at first, gently at the end. 0 drops it at once.")
                .defineInRange("rockOrbitEaseSeconds", 0.75, 0.0, 5.0);
        SHIP_FRAME_RANGE = BUILDER
                .comment("A body flies relative to the vessel it was last on while it stays this close to it, in blocks: the dampener stops it at the vessel's speed. "
                        + "Further off, or at 0, the dampener stops it dead. No more than 64, as far as a body keeps track of vessels.")
                .defineInRange("shipFrameRange", 48.0, 0.0, 64.0);
        // The owner's answer of 2026-12-13 (n1213a-q-interior-speed): automatic inside a vessel's or station's bounds, 4 b/s from it.
        INTERIOR_SPEED_LIMIT = BUILDER
                .comment("Inside the bounds of the vessel or station a body flies relative to (shipFrameRange), its thrust takes it no faster than this "
                        + "from that vessel, in blocks a second, and a body arriving faster is braked down to it at the dampener's rate. Pushes, jumps and "
                        + "the vessel's own motion are not held back. Each player can turn it off with a key. 0 turns it off for everyone.")
                .defineInRange("interiorSpeedLimit", 4.0, 0.0, 100.0);
        DAMPENER_PICK_RANGE = BUILDER
                .comment("How far off a vessel may be, in blocks, for the body's dampener frame key (away from a Helm) to pick it as the frame, "
                        + "and how close the body must stay for a picked vessel to stay the frame. No more than 64, as far as a body keeps track of vessels.")
                .defineInRange("dampenerPickRange", 64.0, 0.0, 64.0);
        FLIGHT_ROLL_RATE = BUILDER
                .comment("How fast the roll keys roll a flying body about its view, in degrees a second. A big body rolls no faster than it turns, "
                        + "so its Gyro Stabilisers speed its roll up to this. (Was rollRate, 90, until 2026-11-11.)")
                .defineInRange("rollSpeed", com.voidreclaimer.flight.FlightPhysics.ROLL_SPEED, 1.0, 720.0);
        BUILDER.pop();

        BUILDER.comment("Dust a new body starts with: enough for the Dust Sensor, Scaffold, Thruster Mk I and Rotor Arm. Granted once, when a player first wakes up.").push("starter");
        STARTER_DUST_ENABLED = BUILDER.define("enabled", true);
        STARTER_METALLIC = BUILDER.defineInRange("metallic", 25.0, 0.0, 1_000_000.0);
        STARTER_SILICATE = BUILDER.defineInRange("silicate", 30.0, 0.0, 1_000_000.0);
        STARTER_ICE = BUILDER.defineInRange("ice", 0.0, 0.0, 1_000_000.0);
        STARTER_CARBON = BUILDER.defineInRange("carbon", 5.0, 0.0, 1_000_000.0);
        BUILDER.pop();

        BUILDER.comment("Cosmic dust. Cloud placement and shape are fixed by the world seed and not configurable.").push("dust");
        DUST_CAPACITY = BUILDER.comment("Starter storage per dust kind.").defineInRange("capacity", 200.0, 1.0, 1_000_000.0);
        // Five starter bodies' worth: a store for dust beyond the body's own, and for Fabricator jobs nobody is there to pay (the owner's answer of 2026-11-14).
        DUST_TANK_CAPACITY = BUILDER.comment("The most of each dust kind a Dust Tank holds. A tank already holding more keeps it, and takes no more of that kind.")
                .defineInRange("tankCapacity", 1000.0, 1.0, 1_000_000_000.0);
        DUST_TRICKLE = BUILDER
                .comment("Dust per second collected at full density while not moving.")
                .defineInRange("trickle", 0.1, 0.0, 1000.0);
        DUST_SCOOP = BUILDER
                .comment("Dust per block travelled at full density (flying through a cloud scoops dust).")
                .defineInRange("scoop", 0.1, 0.0, 1000.0);
        // An Intake on a ship (the owner's answer of 2026-12-25: "More than a body"): twice what a body gathers over the same way.
        INTAKE_SCOOP = BUILDER
                .comment("Dust an Intake on a vessel scoops into a tank beside it per block flown mouth first, at full density; less in a thinner cloud.")
                .defineInRange("intakeScoop", 0.2, 0.0, 1000.0);
        // The Dust Collecting Turtle (CC track, item 3; the owner's answer of 2026-11-16, Running page row n1116d-numbers: ".4 dust and 1 fuel"): an
        // attack takes a turtle about 0.4 seconds, so 0.4 at full density is a dust a second, as much as a body flying at 10 blocks a second (1).
        DUST_COLLECTOR_TURTLE_SCOOP = BUILDER
                .comment("Dust a Dust Collecting Turtle's attack scoops into the Dust Tank it faces, at full density; less in a thinner cloud.")
                .defineInRange("dustCollectorTurtleScoop", 0.4, 0.0, 1000.0);
        DUST_COLLECTOR_TURTLE_FUEL = BUILDER
                .comment("Turtle fuel one scoop of a Dust Collecting Turtle costs. 0 makes it free; so does CC's need_fuel set to false.")
                .defineInRange("dustCollectorTurtleFuel", 1, 0, 100_000);
        // A broken Dust Tank's dust spills as a puff about 6 blocks across (the owner's answer of 2026-11-14). At a cloud's rates a full tank
        // would take some 1,700 passes to gather, so a puff is far richer: 10 dust a second of each kind held still, 10 a block flying.
        DUST_SPILL_RADIUS = BUILDER
                .comment("How far a broken Dust Tank's dust spills from where it stood, in blocks.")
                .defineInRange("spillRadius", 3.0, 0.5, 64.0);
        DUST_SPILL_RICHNESS = BUILDER
                .comment("How many times faster a body gathers each kind of dust in a broken Dust Tank's spill than in a cloud at full density.")
                .defineInRange("spillRichness", 100.0, 0.0, 1_000_000.0);
        CLOUD_DRAG = BUILDER
                .comment("Fraction of velocity lost per tick at full density (applies with the dampener off too).")
                .defineInRange("drag", 0.04, 0.0, 1.0);
        CLOUD_SPEED_PENALTY = BUILDER
                .comment("Top speed reduction at full density (0.6 = 60% slower in the densest core).")
                .defineInRange("speedPenalty", 0.6, 0.0, 0.95);
        BUILDER.pop();

        BUILDER.comment("Helper drones.").push("helper");
        HELPER_SPEED = BUILDER.comment("Flight speed in blocks per tick.").defineInRange("speed", 0.35, 0.05, 2.0);
        HELPER_CARRY = BUILDER.comment("Items a drone carries per trip.").defineInRange("carry", 16, 1, 64);
        // The owner's answer of 2026-12-21 (row n1221d-ferry-fluid-carry).
        HELPER_FLUID_CARRY = BUILDER.comment("Millibuckets of fluid a ferrying drone carries per trip, when its source gave it no items. 0: drones carry no fluid.")
                .defineInRange("fluidCarry", 5_000, 0, 1_000_000);
        HELPER_REACH = BUILDER.comment("How close to its hover point a drone must be to load or unload.").defineInRange("reach", 1.5, 0.5, 4.0);
        HELPER_SHIP_SPEED = BUILDER.comment("The fastest a vessel may go, in blocks a second, for a drone to fly to a chest on it. A drone following one goes with it on top of its own speed. A faster vessel (or one that is not loaded) is waited for: the drone holds still and says why.")
                .defineInRange("vesselSpeed", 10.0, 0.0, 100.0);
        HELPER_PAUSE = BUILDER.comment("Ticks a drone waits when there is nothing to take or no room to give.").defineInRange("pause", 40, 1, 1200);
        HELPER_MINE_RADIUS = BUILDER.comment("How far from its mine point a mining drone looks for asteroid rock, in blocks.").defineInRange("mineRadius", 8, 1, 32);
        HELPER_DIG_TICKS = BUILDER.comment("Ticks a mining drone digs one asteroid block.").defineInRange("digTicks", 40, 1, 1200);
        HELPER_REPAIR_TICKS = BUILDER.comment("Ticks a repair drone works on a block before it mends it a stage or puts it back.").defineInRange("repairTicks", 20, 1, 1200);
        HELPER_TANK = BUILDER.comment("Dust a collecting drone holds before bringing it to its owner.").defineInRange("tank", 50.0, 0.1, 10000.0);
        HELPER_COLLECT_RATE = BUILDER.comment("A collecting drone gathers this many times what a still body would in the same cloud.").defineInRange("collectRate", 1.0, 0.01, 100.0);
        HELPER_OWNER_RANGE = BUILDER.comment("How far a collecting drone will fly to its owner, in blocks.").defineInRange("ownerRange", 96.0, 8.0, 512.0);
        HELPER_SEARCH_NODES = BUILDER.comment("Cells one search for a way round blocks may look at. More finds ways round bigger walls and costs more when a drone is stuck.").defineInRange("searchNodes", 2048, 64, 65536);
        HELPER_BLOCKED_RETRY = BUILDER.comment("Ticks a drone with no way to its target holds still before it looks again.").defineInRange("blockedRetry", 100, 10, 12000);
        HELPER_BATTERY_CAPACITY = BUILDER.comment("Charge a drone's battery holds. Flying at full speed spends flightDrain a tick.").defineInRange("batteryCapacity", 2400.0, 1.0, 1000000.0);
        HELPER_FLIGHT_DRAIN = BUILDER.comment("Charge spent per tick of flight at full speed. A drone holding still spends none.").defineInRange("flightDrain", 1.0, 0.0, 100.0);
        HELPER_WORK_DRAIN = BUILDER.comment("Charge spent per tick of digging or gathering at full power.").defineInRange("workDrain", 0.5, 0.0, 100.0);
        HELPER_SUN_CHARGE = BUILDER.comment("Charge gained per tick in full sunlight. Deep space's open sun is about 2/3 of full.").defineInRange("sunCharge", 1.2, 0.0, 100.0);
        HELPER_CORE_CHARGE = BUILDER.comment("Charge gained per tick within coreRange of a Station Core, on top of sunlight.").defineInRange("coreCharge", 4.0, 0.0, 1000.0);
        HELPER_CORE_RANGE = BUILDER.comment("How close to a Station Core a drone charges from it, in blocks.").defineInRange("coreRange", 32.0, 1.0, 256.0);
        HELPER_PAD_CHARGE = BUILDER.comment("Charge gained per tick within padRange of a Charging Pad with power, on top of sunlight and a Station Core.").defineInRange("padCharge", 3.0, 0.0, 1000.0);
        HELPER_PAD_RANGE = BUILDER.comment("How close to a Charging Pad a drone charges from it, in blocks.").defineInRange("padRange", 8.0, 1.0, 256.0);
        HELPER_PAD_FE_PER_TICK = BUILDER.comment("Forge Energy a Charging Pad uses per tick for each drone it charges. An idle pad uses none.").defineInRange("padFePerTick", 10, 0, 1_000_000);
        HELPER_PAD_FE_BUFFER = BUILDER.comment("Forge Energy a Charging Pad holds.").defineInRange("padFeBuffer", 6000, 1, 100_000_000);
        PAD_BODY_CHARGE = BUILDER.comment("Energy per second a Charging Pad with power gives a body standing on it, a player's or a parked one. It makes up what sunlight does not give, to this rate, and never adds to a sun as strong. 0: a pad charges only drones.")
                .defineInRange("padBodyCharge", 6.0, 0.0, 1000.0);
        PAD_BODY_FE = BUILDER.comment("Forge Energy a Charging Pad uses for each unit of energy it gives a body. 0: it charges bodies for free.").defineInRange("padBodyFePerEnergy", 10.0, 0.0, 1_000_000.0);
        HELPER_HOME_BELOW = BUILDER.comment("Share of a full battery below which a drone leaves its job for a Station Core or a Charging Pad, if one is in homeRange.").defineInRange("homeBelow", 0.2, 0.0, 1.0);
        HELPER_HOME_FULL = BUILDER.comment("Share of a full battery at which a drone that went to charge goes back to its job.").defineInRange("homeFull", 0.9, 0.0, 1.0);
        HELPER_HOME_RANGE = BUILDER.comment("How far a low drone looks for somewhere to charge, in blocks.").defineInRange("homeRange", 128.0, 0.0, 4096.0);
        HELPER_WATCH_RANGE = BUILDER.comment("How far round its Charging Pad a watch drone watches for rocks on course (debris, and drifting rocks coming), and how near a player must be to hear it without the relay network, in blocks.").defineInRange("watchRange", 64.0, 8.0, 512.0);
        HELPER_BATTERY_LOW = BUILDER.comment("Share of a full battery below which a drone's speed and work start to fade.").defineInRange("batteryLow", 0.1, 0.01, 1.0);
        HELPER_FLAT_POWER = BUILDER.comment("Share of full speed and work a flat battery still gives, so a drone is never stranded.").defineInRange("flatPower", 0.25, 0.05, 1.0);
        BUILDER.pop();

        BUILDER.comment("Remote control. The ranges are first guesses, all placeholders.").push("link");
        LASER_REACH = BUILDER.comment("How far a Mining Laser reaches, in blocks.").defineInRange("laserReach", 16.0, 1.0, 64.0);
        LASER_ENERGY = BUILDER.comment("Energy a Mining Laser uses for each block it breaks.").defineInRange("laserEnergy", 1.5, 0.0, 1000.0);
        TRACTOR_REACH = BUILDER.comment("How far a Tractor Beam reaches, in blocks.").defineInRange("tractorReach", 16.0, 1.0, 128.0);
        TRACTOR_ENERGY = BUILDER.comment("Energy a Tractor Beam uses: each second it draws items, and each tug on a vessel.").defineInRange("tractorEnergy", 2.0, 0.0, 1000.0);
        TRACTOR_MOST_MASS = BUILDER.comment("The heaviest vessel a Tractor Beam can drag.").defineInRange("tractorMostMass", 200.0, 0.0, 100_000_000.0);
        REPAIR_ARM_ENERGY = BUILDER.comment("Energy one use of a Repair Arm costs the body using it.").defineInRange("repairArmEnergy", 20.0, 0.0, 100_000.0);
        REPAIR_ARM_REACH = BUILDER.comment("How far a Repair Arm reaches to a shell, in blocks.").defineInRange("repairArmReach", 16.0, 1.0, 256.0);
        LINK_SEAT_RANGE = BUILDER.comment("Blocks a seat reaches with no Dyson tier.").defineInRange("seatRange", 1024.0, 1.0, 100_000_000.0);
        LINK_FOLLOW_DISTANCE = BUILDER.comment("Blocks from its owner a shell told to follow keeps, and at which one told to come back stops.").defineInRange("followDistance", 24.0, 2.0, 1024.0);
        // Placeholder numbers (the Modular Body page, row n1119k-body-how, said "a few blocks" and "speeds matched").
        LINK_DOCK_REACH = BUILDER.comment("Blocks between a body and its parked frame, box to box, for the body to dock into it.").defineInRange("dockReach", 2.0, 0.0, 64.0);
        LINK_DOCK_MOST_SPEED = BUILDER.comment("Blocks a second a body may move against its parked frame and still dock into it.").defineInRange("dockMostSpeed", 1.0, 0.0, 100.0);
        LINK_RELAY_RANGE = BUILDER.comment("Blocks a relay reaches with no Dyson tier.").defineInRange("relayRange", 2048.0, 1.0, 100_000_000.0);
        // A placeholder number (the owner's answer of 2026-11-16, the Antenna page, row ar1116-range-module, gave no range): a seat's reach, no Dyson tier added.
        RANGE_MODULE_RANGE = BUILDER.comment("Blocks a body wearing a Range Module passes the signal on, like a relay that moves with it. The Dyson tiers add nothing to it.")
                .defineInRange("rangeModuleRange", 1024.0, 1.0, 100_000_000.0);
        RANGE_MODULE_ENERGY = BUILDER.comment("Energy a Range Module drains a second while it is fitted. In low power it passes nothing on.").defineInRange("rangeModuleEnergy", 0.5, 0.0, 100.0);
        LINK_RELAY_FE_PER_TICK = BUILDER.comment("Forge Energy a Relay uses each tick. Without it the relay goes dark.")
                .defineInRange("relayFePerTick", 20, 0, 1_000_000);
        LINK_RELAY_FE_BUFFER = BUILDER.comment("Forge Energy a Relay holds.").defineInRange("relayFeBuffer", 2000, 1, 100_000_000);
        // The Relay modem's cost (CC track, item 4; the owner's answer of 2026-11-16, Running page row n1116m-cost: "a few FE from the sender's buffer").
        RELAY_MODEM_MESSAGE_FE = BUILDER
                .comment("Forge Energy a message sent from a Relay's modem (transmit, rednet.send) takes from that Relay's buffer. A Relay with less than this, "
                        + "and one more tick of its own upkeep, left sends nothing. 0 makes messages free.")
                .defineInRange("relayModemMessageFe", 5, 0, 1_000_000);
        LINK_DYSON_TIER_1_RANGE = BUILDER.comment("Blocks Dyson tier 1 adds to every seat and relay.").defineInRange("dysonTier1Range", 2048.0, 0.0, 100_000_000.0);
        LINK_DYSON_TIER_2_RANGE = BUILDER.comment("Blocks Dyson tier 2 adds on top of tier 1.").defineInRange("dysonTier2Range", 16_384.0, 0.0, 100_000_000.0);
        LINK_DYSON_TIER_3_RANGE = BUILDER.comment("Blocks Dyson tier 3 adds on top of tier 2.").defineInRange("dysonTier3Range", 262_144.0, 0.0, 100_000_000.0);
        LINK_DYSON_TIER_4_RANGE = BUILDER.comment("Blocks Dyson tier 4 adds on top of tier 3: near the whole galaxy.").defineInRange("dysonTier4Range", 20_000_000.0, 0.0, 100_000_000.0);
        LINK_STATIC_BAND = BUILDER.comment("The outer share of a range that carries static: strength falls from full to nothing across it.")
                .defineInRange("staticBand", 0.25, 0.0, 1.0);
        LINK_STATION_RANGE = BUILDER.comment("A seat at a station multiplies its range by this.").defineInRange("stationRange", 1.5, 1.0, 16.0);
        LINK_SHELL_PRICES = BUILDER.comment("How dear Remote Shells are: CHEAP (well under the parts inside), REDUCED (3/4 of them), PARTS (what they cost), PREMIUM (5/4).",
                "Recipes read this when they load: restart or /reload after changing it.").defineEnum("shellPrices", ShellPrices.PARTS);
        LINK_SIGNAL_GRACE = BUILDER.comment("Seconds a link stands after its signal is lost, with a countdown; a signal back in time keeps it.").defineInRange("signalGrace", 5, 0, 60);
        LINK_STATION_STATIC_BAND = BUILDER.comment("staticBand for a seat at a station, across its whole network, so static starts later.")
                .defineInRange("stationStaticBand", 0.1, 0.0, 1.0);
        LINK_SEAT_CHARGE = BUILDER.comment("Energy per second an Uplink Seat gives the main body while the mind is away.")
                .defineInRange("seatCharge", 0.5, 0.0, 1000.0);
        LINK_STATION_CHARGE = BUILDER.comment("A seat within station range of a Station Core charges this many times faster (1 = no bonus).")
                .defineInRange("stationCharge", 2.0, 1.0, 100.0);
        BUILDER.pop();

        BUILDER.comment("Space weather. Each kind is a datapack file in void_reclaimer/space_weather.").push("weather");
        WEATHER_ENABLED = BUILDER.comment("Whether space weather happens at all: storms, and the kinds that never stop, like Earth's toxic air.").define("enabled", true);
        WEATHER_GAP_MIN_HOURS = BUILDER.comment("The shortest gap between storms in a level, in hours of play there.").defineInRange("gapMinHours", 2.0, 0.01, 1000.0);
        WEATHER_GAP_MAX_HOURS = BUILDER.comment("The longest gap between storms in a level, in hours of play there.").defineInRange("gapMaxHours", 3.0, 0.01, 1000.0);
        WEATHER_ROCK_DAMAGE = BUILDER.comment("The share of a body's health one debris rock takes.").defineInRange("rockDamage", 0.04, 0.0, 1.0);
        WEATHER_FLARE_WARNING_PER_TIER = BUILDER.comment("Seconds the Dyson swarm adds to the warning of weather tagged #void_reclaimer:swarm_watched (the solar flare), for each Dyson tier reached.")
                .defineInRange("flareWarningPerTier", 15, 0, 3600);
        BUILDER.pop();

        BUILDER.comment("Discoveries: what happens now and then in deep space. Each is a datapack file in void_reclaimer/discovery.").push("discovery");
        DISCOVERY_ENABLED = BUILDER.comment("Whether discoveries come by themselves at all. Off ends the ones under way.")
                .define("enabled", true);
        DISCOVERY_RATE_SCALE = BUILDER.comment("Multiplies every discovery's gap between runs: 2 makes them come half as often, 0.5 twice as often, 0 never by themselves.")
                .defineInRange("rateScale", 1.0, 0.0, 1000.0);
        BUILDER.pop();

        BUILDER.comment("Crashes: a body flying into something.").push("crash");
        CRASH_SAFE_SPEED = BUILDER.comment("Blocks a second along what is hit. Under this a hit breaks no blocks, a body's or a vessel's. A body is harmed from gforce.instantLimit's speed instead (5 blocks a second at 62.5 g), or from this one when that is 0.")
                .defineInRange("safeSpeed", 5.0, 0.0, 1000.0);
        CRASH_AT_TOP_SPEED = BUILDER.comment("The share of a body's health under its plating that a head-on hit at its top speed takes. It grows with the square of the speed over the one a body is harmed from (gforce.instantLimit). At 1 such a hit takes all of it, once wearsFirst has worn the body's sections to half.")
                .defineInRange("atTopSpeed", 0.5, 0.0, 100.0);
        CRASH_WEARS_FIRST = BUILDER.comment("Whether a crash wears a body's sections and modules before it takes health, as G-force does: its frame first, then its other sections and its modules in a random order, each down to half its condition (gforce.wearPerHarm). Off, a crash takes health at once. A debris rock always takes health.")
                .define("wearsFirst", true);
        CRASH_BREAKS_BLOCKS = BUILDER.comment("Whether a big body breaks the blocks it hits, the weak ones first.").define("breaksBlocks", true);
        CRASH_MOST_BLOCKS = BUILDER.comment("The most blocks one hit can break.").defineInRange("mostBlocks", 32, 0, 1024);
        CRASH_MORE_PAST = BUILDER.comment("Past this speed, in blocks a second, a vessel's hit breaks more than mostBlocks, in step with its speed: twice as fast, twice as many. The owner's 150.")
                .defineInRange("morePast", 150.0, 1.0, 10_000.0);
        BUILDER.pop();

        BUILDER.comment("G-force: what a body, a mob or a helper drone feels, read like an accelerometer (1 g is vanilla's gravity). It builds up and cools down like heat. Measured and shown by /void_reclaimer debug gforce. Over a limit it harms a player's body: its frame wears first, then its other sections and its modules in a random order each tick, each down to half its condition, then its health.").push("gforce");
        GFORCE_HELD_LIMIT = BUILDER.comment("The load a body can hold, in g. The load follows the reading slowly (riseSeconds, fallSeconds), so a short burst stays under it.")
                .defineInRange("heldLimit", 10.0, 0.0, 10_000.0);
        GFORCE_INSTANT_LIMIT = BUILDER.comment("The most a body can take at once, in one tick, in g. A crash counts the speed it lost as if spent over a twentieth of a tick, so 62.5 g is a hit at 5 blocks a second. A move or a crash over it harms a body, growing with the square of how far over it is, to crash.atTopSpeed at a stop from its top speed. At 0 a move never harms a body, and a crash harms it from crash.safeSpeed.")
                .defineInRange("instantLimit", 62.5, 0.0, 10_000.0);
        GFORCE_RISE_SECONDS = BUILDER.comment("Seconds the load takes to climb about two thirds of the way to a higher steady reading.").defineInRange("riseSeconds", 2.0, 0.0, 600.0);
        GFORCE_FALL_SECONDS = BUILDER.comment("Seconds the load takes to fall about two thirds of the way to a lower reading.").defineInRange("fallSeconds", 3.0, 0.0, 600.0);
        GFORCE_HELD_HARM = BUILDER.comment("The share of a body's health under its plating that a load at twice heldLimit takes each second, in step with how far over the limit it is: a load 10% over takes a tenth of this.")
                .defineInRange("heldHarm", 0.5, 0.0, 100.0);
        GFORCE_WEAR_PER_HARM = BUILDER.comment("The wear a section takes for each share of health it spares the body: at 1, harm that would take a tenth of the body's health takes a tenth of its frame's condition instead. Wear stops at half a section's condition, where a section starts to lose its effect; harm past that goes to health. At 0, or with wear.enabled off, nothing wears and all harm goes to health.")
                .defineInRange("wearPerHarm", 1.0, 0.0, 100.0);
        GFORCE_MODULE_ROOM_FLOOR = BUILDER.comment("The least share of a section's room a module has to spare the body G-force harm. A module has the share its mass is of its section's, up to all of it, so a light one such as a Running Light does not soak harm up like armour; this is the share left to the lightest. 1 gives every module a section's room, as before.")
                .defineInRange("moduleRoomFloor", 0.05, 0.01, 1.0);
        BUILDER.pop();

        // The owner's picks on the Antenna and Mag Clamp page (2026-11-16): a gentle pull from 4 blocks, under 1 block a second, on FE.
        BUILDER.comment("The Mag Clamp (ship/MagClampBlockEntity) and its pull (ship/MagClampPull).").push("magClamp");
        MAG_CLAMP_RANGE = BUILDER.comment("How far in front of its face, in blocks, a Mag Clamp that is on reaches for another vessel to pull in. 0 turns the pull off: it only locks to what touches it.")
                .defineInRange("range", 4.0, 0.0, 16.0);
        MAG_CLAMP_CLOSE_SPEED = BUILDER.comment("The most speed, in blocks a second, a Mag Clamp's pull brings the two vessels together at.")
                .defineInRange("closeSpeed", 0.8, 0.05, 10.0);
        MAG_CLAMP_PULL = BUILDER.comment("How fast a Mag Clamp's pull raises the speed the two vessels close at, in blocks a second each second. Each takes its share by mass: a light vessel pulled to a heavy one does the moving.")
                .defineInRange("pull", 1.0, 0.0, 100.0);
        MAG_CLAMP_FE_BUFFER = BUILDER.comment("Forge Energy a Mag Clamp holds.").defineInRange("feBuffer", 4000, 1, 100_000_000);
        MAG_CLAMP_PULL_FE = BUILDER.comment("Forge Energy a Mag Clamp's pull takes each tick it pulls. Holding a vessel it locked to takes none. 0 makes the pull free.")
                .defineInRange("pullFePerTick", 10, 0, 1_000_000);
        BUILDER.pop();
        BUILDER.comment("The Helm.").push("ship");
        HELM_CHARGE = BUILDER.comment("Energy per second a Helm with power gives the body of whoever sits in it, and a Bunk aboard a vessel the body of whoever lies in it. It makes up what sunlight does not give, to this rate, and never adds to a sun as strong. 0: they charge no one.")
                .defineInRange("helmCharge", 3.0, 0.0, 1000.0);
        HELM_CHARGE_FE = BUILDER.comment("Forge Energy a Helm or a Bunk uses for each unit of energy it gives a body. 0: it charges for free.").defineInRange("helmChargeFePerEnergy", 10.0, 0.0, 1_000_000.0);
        HELM_FE_BUFFER = BUILDER.comment("Forge Energy a Helm holds to charge its pilot, and a Bunk whoever lies in it. Flying uses none of it.").defineInRange("helmFeBuffer", 1000, 1, 100_000_000);
        HELM_SPEED_CAP = BUILDER.comment("Top speed of a vessel flown from a Helm, in blocks a second. Keys stop adding speed here and the thrusters hold it down. A vessel on redstone has no cap.")
                .defineInRange("helmSpeedCap", 100.0, 1.0, 10_000.0);
        HELM_SCRIPT_TIMEOUT = BUILDER.comment("The dead man's switch of a computer flying a Helm, in ticks (20 a second): a script that sets nothing (setInput, setDampener, setRcsLock, or an autopilot command given or ended) for this long has lost the Helm, which then holds the vessel or lets it coast as setOnScriptLoss says. 0 turns the switch off: the last input stands for as long as the computer is on.")
                .defineInRange("helmScriptTimeout", 100, 0, 72_000);
        HELM_MATCH_RANGE = BUILDER.comment("How far from another vessel, in blocks between the hulls, a Helm can start matching speed with it. The match is kept to one and a half times this. 0 turns matching off.")
                .defineInRange("helmMatchRange", 128.0, 0.0, 512.0);
        HELM_HOLD_CLOSING = BUILDER.comment("How fast a Helm's holdPosition and approachDock (a computer's autopilot) close on their spot: the speed asked for each block of distance left, in blocks a second. 1 closes four blocks at 4 blocks a second and half a block at a half. Higher arrives sooner and overshoots more easily; a vessel with weak thrusters is held below this whatever it says.")
                .defineInRange("helmHoldClosing", PositionHold.Rules.DEFAULT.closing(), 0.05, 10.0);
        HELM_HOLD_TOP_SPEED = BUILDER.comment("The most speed a Helm's holdPosition and approachDock ever ask for, in blocks a second. helmSpeedCap still holds above it.")
                .defineInRange("helmHoldTopSpeed", PositionHold.Rules.DEFAULT.topSpeed(), 0.1, 1_000.0);
        HELM_HOLD_BRAKING = BUILDER.comment("The share of its thrusters' braking a Helm's holdPosition and approachDock count on when they pick a speed to come in at, 0.05 to 1: the rest is in hand. 1 comes in as fast as the thrusters could just stop from, with nothing to spare.")
                .defineInRange("helmHoldBraking", PositionHold.Rules.DEFAULT.braking(), 0.05, 1.0);
        HELM_HOLD_ARRIVED = BUILDER.comment("How near its spot, in blocks along each of the vessel's axes, a Helm's holdPosition and approachDock count as there and ask for no more speed. Smaller holds tighter and may never rest; larger lets the vessel sit that far off.")
                .defineInRange("helmHoldArrived", PositionHold.Rules.DEFAULT.arrived(), 0.001, 1.0);
        HELM_HOLD_DAMPING = BUILDER.comment("How gently a Helm's holdPosition and approachDock close on an axis with weak thrusters: for each block left, no faster than that axis's weaker thrust (blocks a second each second) over this number. 4 keeps the hold from swinging past its spot; lower closes faster and can swing, higher is slower and steadier.")
                .defineInRange("helmHoldDamping", PositionHold.Rules.DEFAULT.damping(), 0.5, 64.0);
        DOCKING_RANGE = BUILDER.comment("How far from a free Docking Clamp on another vessel, in blocks from the hull, a Helm starts docking mode: the HUD's target and rows and CC's getApproach().")
                .defineInRange("dockingRange", DockingApproach.DEFAULT_RANGE, 1.0, 512.0);
        BUILDER.pop();

        // The owner's numbers (cam-range, 2026-12-16): "64 default up to 96".
        BUILDER.comment("The Hull Camera (shipcam/HullCameraBlockEntity): how far each camera sees, in blocks. A computer sets a camera's own range with setRange, up to the limit.").push("hullCamera");
        CAMERA_DEFAULT_RANGE = BUILDER.comment("How far a camera sees, in blocks, until a computer sets its own range. Never more than cameraRangeLimit.")
                .defineInRange("cameraDefaultRange", 64, 1, 512);
        CAMERA_RANGE_LIMIT = BUILDER.comment("The most range a computer may give a camera, in blocks. Lowering it shortens every camera set above it.")
                .defineInRange("cameraRangeLimit", 96, 1, 512);
        // A default taken alone (cam-card-wall, 2026-12-18), a question for the owner: n1218h-cw-cap.
        CAMERA_WALL_PINS = BUILDER.comment("The most camera panels one player may pin on walls with a Feed Card and a HUD Link Mk II. Lowering it keeps the panels already pinned.")
                .defineInRange("wallPinsMost", 8, 1, com.voidreclaimer.shipcam.WallPins.MOST_SENT);
        BUILDER.pop();

        BUILDER.comment("Stations.").push("station");
        STATION_RANGE = BUILDER.comment("Within this many blocks of a Station Core the body counts as being at the station.")
                .defineInRange("range", 8.0, 1.0, 64.0);
        STATION_REPLICATOR_SPEED = BUILDER.comment("Replicator progress per tick while at a station (1 = no bonus).")
                .defineInRange("replicatorSpeed", 2, 1, 10);
        STATION_MAX_BLOCKS = BUILDER.comment("Most blocks a Station Core will assemble into one station.")
                .defineInRange("maxBlocks", 50_000, 2, 1_000_000);
        // The owner's answer of 2026-12-21 (row n1221b-away-loading): a Station Core keeps its station loaded, with a cap.
        STATION_LOADED_CHUNKS = BUILDER.comment("Most chunks one Station Core keeps loaded with nobody near: the one it stands in (and the station it is aboard), then, nearest first, two for each of its tank drones (its collect point and where it is) and miners (its mine point and where it is) and one for each ferry between Cored stations (where it is), while they fit. 0: none, a station unloads as it did.")
                .defineInRange("loadedChunks", 9, 0, 64);
        ANCHOR_MAX_BLOCKS = BUILDER.comment("Most blocks a Station Anchor, the small starter station core, will assemble into one station. Placeholder.")
                .defineInRange("anchorMaxBlocks", 2_000, 2, 1_000_000);
        ANCHOR_REPLICATOR_SPEED = BUILDER.comment("Replicator progress per tick near a Station Anchor (1 = no bonus; a fraction is spread over ticks). Placeholder.")
                .defineInRange("anchorReplicatorSpeed", 1.5, 1.0, 10.0);
        ANCHOR_DRONE_CHARGE_SHARE = BUILDER.comment("The share of a Station Core's Helper Drone charging (helper.coreCharge) a Station Anchor gives, 0 to 1.")
                .defineInRange("anchorDroneChargeShare", 0.5, 0.0, 1.0);
        ANCHOR_SEAT_SHARE = BUILDER.comment("The share of a Station Core's Uplink Seat perks (link.stationRange, stationStaticBand, stationCharge) a Station Anchor gives, 0 to 1.")
                .defineInRange("anchorSeatShare", 0.25, 0.0, 1.0);
        ANCHOR_FE_BUFFER = BUILDER.comment("Forge Energy a Station Anchor's reserve holds. It holds its station still only while it has charge. Placeholder.")
                .defineInRange("anchorFeBuffer", 100_000, 1, 100_000_000);
        ANCHOR_FE_UPKEEP = BUILDER.comment("Forge Energy a Station Anchor uses each tick it holds its station. 0 holds for free. Placeholder.")
                .defineInRange("anchorFeUpkeep", 10, 0, 1_000_000);
        ANCHOR_OVER_DRAIN = BUILDER.comment("How much more a holding Station Anchor uses for a station over station.anchorMaxBlocks: the upkeep times one plus this times the share over (at twice the limit and 4, five times). Placeholder.")
                .defineInRange("anchorOverDrain", 4.0, 0.0, 1_000.0);
        ANCHOR_FE_PER_ENERGY = BUILDER.comment("Forge Energy a Station Anchor pays to stop its station, for each unit of the motion's energy (half the station's mass times its speed in blocks a second, squared, and the same of its turning): a hit twice as fast costs four times as much. Placeholder.")
                .defineInRange("anchorFePerEnergy", 10.0, 0.0, 1_000_000.0);
        ANCHOR_PUT_BACK_SECONDS = BUILDER.comment("About how long a Station Anchor takes to put its station back where it holds it after a hit, in seconds: each step it sends the station a share of the way left, paid for like a stop. 0 puts nothing back. Placeholder until play says.")
                .defineInRange("anchorPutBackSeconds", 1.0, 0.0, 60.0);
        ANCHOR_SHORT_FALL_SPEED = BUILDER.comment("The fastest a station falls toward a black hole whose pull reaches it while its Station Anchor holds but cannot pay a whole stop, in blocks a second: while any charge comes in, the hold brakes the rest of the fall (the owner's answer n1129d-bh5-anchor-empty). An Anchor with no charge at all holds nothing. Placeholder.")
                .defineInRange("anchorShortFallSpeed", 1.0, 0.0, 1_000.0);
        ANCHOR_LOW_RESERVE = BUILDER.comment("The share of its reserve below which a holding Station Anchor warns its owner with a toast, once each time it falls that low; its screen's reserve bar turns amber there too. 0 never warns. Placeholder.")
                .defineInRange("anchorLowReserve", 0.25, 0.0, 1.0);
        ANCHOR_CHEST_SLOTS = BUILDER.comment("Slots in a Station Anchor's chest before its station has grown (the owner's answer of 2026-11-06: it starts small, 1 to 5). Placeholder.")
                .defineInRange("anchorChestSlots", 3, 1, 128);
        ANCHOR_CHEST_MAX_SLOTS = BUILDER.comment("The most slots a Station Anchor's chest grows to. Lowering it loses nothing: what sits in a closed slot can still be taken out.")
                .defineInRange("anchorChestMaxSlots", 128, 1, 128);
        ANCHOR_CHEST_BLOCKS_PER_SLOT = BUILDER.comment("Blocks of station for each slot a Station Anchor's chest gains (16: the most slots at 2,000 blocks). Placeholder.")
                .defineInRange("anchorChestBlocksPerSlot", 16, 1, 100_000);
        CORE_CHEST_SLOTS = BUILDER.comment("Slots in a Station Core's chest before its station has grown (the owner's note of 2026-11-12). A Core placed before keeps all it holds: a closed slot can still be emptied.")
                .defineInRange("coreChestSlots", 16, 1, 512);
        CORE_CHEST_MAX_SLOTS = BUILDER.comment("The most slots a Station Core's chest grows to (the owner's note of 2026-11-12). Lowering it loses nothing: what sits in a closed slot can still be taken out.")
                .defineInRange("coreChestMaxSlots", 512, 1, 512);
        CORE_CHEST_BLOCKS_PER_SLOT = BUILDER.comment("Blocks of station for each slot a Station Core's chest gains (16, the owner's answer of 2026-11-12: the most slots at 7,936 blocks).")
                .defineInRange("coreChestBlocksPerSlot", 16, 1, 100_000);
        BUILDER.pop();

        BUILDER.comment("The Repair Bay (station/RepairBayBlockEntity): a Repair Bay block and Repair Bay Frame along the 12 edges of a box.").push("repairBay");
        REPAIR_BAY_MAX_SIDE = BUILDER.comment("The most blocks a side of a Repair Bay's box, counting the frame (the owner's answer of 2026-12-18: 256). The least is 3.")
                .defineInRange("maxSide", 256, 3, 256);
        REPAIR_BAY_LET_GO_TICKS = BUILDER.comment("Ticks in a row a held vessel's pilot (or a Helm script) must thrust before the Repair Bay lets it go, so a stray tap of a key does not.")
                .defineInRange("letGoTicks", 5, 1, 200);
        REPAIR_BAY_CAPTURE_SPEED = BUILDER.comment("The fastest, in blocks a second, a vessel wholly inside a Repair Bay's box may move for the bay to take hold of it (the owner's answer of 2026-12-19: 7). A faster one is not held until it slows, so the bay is a dock, not a free brake.")
                .defineInRange("captureSpeed", 7.0, 0.0, 1_000.0);
        REPAIR_BAY_BLOCKS_PER_SECOND = BUILDER.comment("Blocks a Repair Bay puts back or mends a second on the vessel it holds (the owner's answer of 2026-12-18: 8).")
                .defineInRange("blocksPerSecond", 8, 1, 200);
        REPAIR_BAY_FE_PER_BLOCK = BUILDER.comment("Forge Energy a Repair Bay spends on each block it puts back or mends, for a box up to 32 blocks on its longest side; a bigger box costs more in step with that side (8 times as much at 256).")
                .defineInRange("fePerBlock", 200, 0, 1_000_000);
        REPAIR_BAY_FE_BUFFER = BUILDER.comment("Forge Energy a Repair Bay holds. What it lacks for a block it draws from the batteries touching it.")
                .defineInRange("feBuffer", 16_000, 1, 100_000_000);
        BUILDER.pop();

        BUILDER.comment("The Hangar Cradle (station/HangarCradleBlockEntity): cradles side by side are one pad, which draws in a small vessel over it and holds it docked.").push("hangar");
        HANGAR_MAX_SIDE = BUILDER.comment("The most cradles a side of a pad. A vessel must fit the pad whole, so this is also the longest vessel a hangar takes.")
                .defineInRange("maxSide", 16, 1, 32);
        HANGAR_REACH = BUILDER.comment("How far off the pad, in blocks, a vessel over it may be and still be drawn in.")
                .defineInRange("reach", 4.0, 0.5, 32.0);
        HANGAR_CAPTURE_SPEED = BUILDER.comment("The fastest, in blocks a second, a vessel may move past the pad and still be drawn in, its turning counted at its ends.")
                .defineInRange("captureSpeed", 2.0, 0.1, 100.0);
        HANGAR_ALIGN_DEGREES = BUILDER.comment("How far, in degrees, a vessel may lie from level and from a quarter turn of its carrier and still be drawn in; it is turned true on the way.")
                .defineInRange("alignDegrees", 15.0, 1.0, 40.0);
        HANGAR_DRAW_SPEED = BUILDER.comment("How fast, in blocks a second, a pad draws a vessel in.")
                .defineInRange("drawSpeed", 1.5, 0.3, 20.0);
        HANGAR_PUSH_SPEED = BUILDER.comment("How fast, in blocks a second, a vessel let go is pushed off the pad, on top of its carrier's own speed.")
                .defineInRange("pushSpeed", 1.0, 0.0, 20.0);
        HANGAR_LET_GO_TICKS = BUILDER.comment("Ticks in a row the pilot of a parked vessel, or of one being drawn in, must hold a flight key before the pad lets it go, so a stray tap does not.")
                .defineInRange("letGoTicks", 5, 1, 200);
        BUILDER.pop();

        BUILDER.comment("Ruined Earth.").push("earth");
        MONOLITH_FE_PER_TICK = BUILDER.comment("Forge Energy a Data Monolith uses each tick. Without it the Monolith goes dark.")
                .defineInRange("monolithFePerTick", 40, 0, 1_000_000);
        MONOLITH_FE_BUFFER = BUILDER.comment("Forge Energy a Data Monolith holds.").defineInRange("monolithFeBuffer", 8000, 1, 100_000_000);
        MONOLITH_LOGS = BUILDER.comment("Logs a player needs in the Codex's Journal to set a Data Monolith. None are used up.").defineInRange("monolithLogs", 6, 0, 1000);
        MONOLITH_TRUST_PER_SECTOR = BUILDER.comment("Trust out of 100 from each healed sector of the planet.").defineInRange("monolithTrustPerSector", 5.0, 0.0, 100.0);
        MONOLITH_TRUST_PER_DAY = BUILDER.comment("Trust out of 100 from each Minecraft day a Data Monolith has stood.").defineInRange("monolithTrustPerDay", 1.0, 0.0, 100.0);
        MONOLITH_HOUSES_FEWEST = BUILDER.comment("Houses a village may hold at no trust.").defineInRange("monolithHousesFewest", 3, 0, 64);
        MONOLITH_HOUSES_MOST = BUILDER.comment("Houses a village may hold at full trust.").defineInRange("monolithHousesMost", 8, 0, 64);
        MONOLITH_BUILD_TICKS = BUILDER.comment("Ticks between blocks of a house going up while someone is near enough to watch.").defineInRange("monolithBuildTicks", 12, 1, 12_000);
        MONOLITH_HOUSE_GAP_TICKS = BUILDER.comment("Ticks from one house to the next. A village that nobody has seen for a long time catches up, a house at a time.").defineInRange("monolithHouseGapTicks", 6000, 1, 10_000_000);
        MONOLITH_VILLAGER_RETURN_TICKS = BUILDER.comment("Ticks after a villager dies before another comes.").defineInRange("monolithVillagerReturnTicks", 24_000, 1, 10_000_000);
        MONOLITH_TRIBUTE_TICKS = BUILDER.comment("Ticks from one tribute to the next: a Minecraft day.").defineInRange("monolithTributeTicks", 24_000, 1, 10_000_000);
        MONOLITH_TRIBUTE_FEWEST = BUILDER.comment("Shares of a tribute from a village at no trust. The tribute/village loot table is rolled once a share.").defineInRange("monolithTributeFewest", 1, 0, 64);
        MONOLITH_TRIBUTE_MOST = BUILDER.comment("Shares of a tribute from a village at full trust.").defineInRange("monolithTributeMost", 6, 0, 64);
        MONOLITH_ALLOY_TRUST = BUILDER.comment("Trust out of 100 a village needs before it gives Void Alloy.").defineInRange("monolithAlloyTrust", 60, 0, 101);
        MONOLITH_ROCKS_A_DAY = BUILDER.comment("Rocks from the debris belt that fall on a village in a Minecraft day. They break a little of a house, and the villagers mend it.").defineInRange("monolithRocksADay", 0.25, 0.0, 100.0);
        MONOLITH_WATCH_RANGE = BUILDER.comment("With nobody this near, in blocks, villagers finish a house at once.").defineInRange("monolithWatchRange", 96.0, 0.0, 1024.0);
        EARTH_WIND_SPEED = BUILDER
                .comment("Top speed of the wind over ruined Earth, in blocks per second; it drifts vessels and the flying body (the dampener holds). 0 switches it off.")
                .defineInRange("windSpeed", 1.5, 0.0, 20.0);
        EARTH_WIND_VESSEL_MASS = BUILDER
                .comment("A vessel up to this mass, in the units vessels are weighed in (a stone block is 2), drifts with the full wind over ruined Earth; a heavier one feels the wind's pull fall with its mass (twice this mass, half the pull), so a light hull drifts and a heavy vessel barely. A very large number gives every vessel the full pull, as before 2026-11-14.")
                .defineInRange("windVesselMass", 20.0, 0.001, 1.0E9);
        EARTH_ARRIVAL_HEIGHT = BUILDER.comment("How high a body comes out of the portal, above the debris belt.").defineInRange("arrivalHeight", 300, -64, 319);
        EARTH_ARRIVAL_EDGE = BUILDER.comment("How far in from the far edge of the planet a body comes out of the portal, the gate being in the middle.").defineInRange("arrivalEdge", 48, 0, 512);
        EARTH_BELT_FLOOR = BUILDER.comment("The bottom of the debris belt around Earth.").defineInRange("beltFloor", 180, -64, 320);
        SHIELD_GATHER_TICKS = BUILDER.comment("Ticks villagers stay gathered at their Monolith after the Climate Shield goes up.").defineInRange("shieldGatherTicks", 12_000, 0, 10_000_000);
        PYLON_SLURRY = BUILDER.comment("Millibuckets of Bio-Nutrient Slurry each pylon takes before it can charge.").defineInRange("pylonSlurry", 32_000, 0, 100_000_000);
        PYLON_CELLS = BUILDER.comment("Shield Cells each pylon takes before it can charge.").defineInRange("pylonCells", 64, 0, 100_000);
        PYLON_CHARGE_TICKS = BUILDER.comment("Ticks a pylon charges for at 64 RPM, shorter when faster: 48,000 is a Minecraft day at a Quantum Receiver's 128 RPM.").defineInRange("pylonChargeTicks", 48_000, 1, 100_000_000);
        PYLON_MIN_RPM = BUILDER.comment("Slowest shaft that charges a pylon.").defineInRange("pylonMinRpm", 64, 0, 256);
        PYLON_STRESS = BUILDER.comment("Stress a Climate Shield pylon needs, in SU per RPM. At a Quantum Receiver's 128 RPM, 512 is 65,536 SU, so four pylons on one Receiver need the whole of a complete shell (262,144 SU) and the Dyson Sphere matters to the end. It was 128 until 2026-11-12, which four pylons met with a quarter of a shell; a world keeps what its config file says.").defineInRange("pylonStress", 512.0, 0.0, 8192.0);
        PYLON_SWARM_SHARE = BUILDER.comment("The most of a Climate Shield pylon's stress the Dyson swarm can carry, fed to the pylon as Forge Energy (from a Swarm Dish, through cables or touching it); trusses carry the rest, so the shell still matters. 0.25 is the owner's quarter (2026-12-06).")
                .defineInRange("pylonSwarmShare", 0.25, 0.0, 1.0);
        PYLON_SWARM_FE = BUILDER.comment("Forge Energy a tick a pylon takes to carry all of pylonSwarmShare; less carries a like part of it, more is not taken. 0 makes the swarm carry nothing.")
                .defineInRange("pylonSwarmFe", 256, 0, 1_000_000);
        EARTH_BELT_LEFT = BUILDER.comment("The share of the debris belt's rocks left however many sectors are healed. Only the Climate Shield ends them.").defineInRange("beltLeft", 0.15, 0.0, 1.0);
        EARTH_BELT_ROCKS = BUILDER.comment("Rocks a second at a body in the belt over a ruined planet. It thins as sectors are restored.").defineInRange("beltRocks", 0.5, 0.0, 20.0);
        EARTH_THIN_AIR = BUILDER.comment("How much of its full pressure Earth's air has over a ruined planet. It rises to all of it as sectors are restored, which is what lifts balloons and turns propellers. 1 keeps the air full from the start.").defineInRange("thinAir", 0.5, 0.0, 1.0);
        EARTH_ACID_DRIZZLE = BUILDER.comment("Acid Drizzle falls on ruined Earth outside restored sectors, and slowly wears body sections under the open sky.")
                .define("acidDrizzle", true);
        // The Lightning Calls page, all as recommended (the owner, 2026-11-19): a strike every 20 s round each player at full ruin, the highest
        // thing within 16 of a random spot within 64, a rod for 32 and a raised Monolith for 48, two wear stages struck and one touching.
        LIGHTNING_EVERY = BUILDER.comment("While a Thunderstorm lasts on ruined Earth, about one strike every this many seconds round each player in an untouched sector; fewer as the sector heals, none in a healed one.")
                .defineInRange("lightningEvery", 20, 1, 3600);
        LIGHTNING_REACH = BUILDER.comment("How far from a player, in blocks, a strike's random spot may be.").defineInRange("lightningReach", 64, 0, 256);
        LIGHTNING_SEEK = BUILDER.comment("How far round its random spot, in blocks, a strike looks for the highest thing to hit: a vessel's top, a tall build, the ground.")
                .defineInRange("lightningSeek", 16, 0, 64);
        LIGHTNING_ROD_REACH = BUILDER.comment("A lightning rod (#void_reclaimer:lightning_rods), on the ground or aboard a vessel, takes any strike that would land within this many blocks of it, harmlessly.")
                .defineInRange("lightningRodReach", 32, 0, 128);
        LIGHTNING_MONOLITH_REACH = BUILDER.comment("A raised Monolith or Shield pylon takes any strike that would land within this many blocks of it, harmlessly.")
                .defineInRange("lightningMonolithReach", 48, 0, 256);
        LIGHTNING_WEAR_STRUCK = BUILDER.comment("Wear stages a strike gives the block it hits, through block wear: a block without wear takes none.").defineInRange("lightningWearStruck", 2, 0, 8);
        LIGHTNING_WEAR_TOUCHING = BUILDER.comment("Wear stages a strike gives each block touching the one it hits.").defineInRange("lightningWearTouching", 1, 0, 8);
        LIGHTNING_BODY_SECTION = BUILDER.comment("The share of its condition that a body's section loses when lightning strikes it in flight, less by its wear resistance; never below a tenth.")
                .defineInRange("lightningBodySection", 0.1, 0.0, 1.0);
        LIGHTNING_BODY_ENERGY = BUILDER.comment("The share of a full energy store that a body loses when lightning strikes it in flight; never below a tenth.")
                .defineInRange("lightningBodyEnergy", 0.25, 0.0, 1.0);
        BUILDER.pop();

        BUILDER.comment("Dust Sensor and Vessel Sensor.").push("sensor");
        PULSE_ENERGY_COST = BUILDER.comment("Energy per sensor pulse.").defineInRange("pulseEnergyCost", 5.0, 0.0, 1000.0);
        PULSE_COOLDOWN_SECONDS = BUILDER.comment("Seconds between pulses.").defineInRange("pulseCooldown", 10, 0, 600);
        PULSE_RANGE = BUILDER.comment("How far a pulse can detect a cloud, in blocks.").defineInRange("pulseRange", 2048.0, 64.0, 16384.0);
        HUM_RANGE = BUILDER.comment("Range of the directional hum, in blocks from a cloud's edge.").defineInRange("humRange", 512.0, 16.0, 4096.0);
        VESSEL_SENSOR_RANGE = BUILDER.comment("How far a Vessel Sensor block reaches, in blocks: the vessels it lists to a computer, and shows a rider with a HUD Link Mk II. A computer gets only vessels the game has loaded; the Mk II also shows those put away, where they were last seen.").defineInRange("vesselSensorRange", 512, 16, 8192);
        VESSEL_SENSOR_FE_BUFFER = BUILDER.comment("Forge Energy a Vessel Sensor holds.").defineInRange("vesselSensorFeBuffer", 4000, 1, 100_000_000);
        VESSEL_SENSOR_FE_PER_SCAN = BUILDER.comment("Forge Energy a Vessel Sensor takes for each scan; without it the scan is refused. 200 is 10 FE/t for a scan a second. 0: scans are free.")
                .defineInRange("vesselSensorFePerScan", 200, 0, 100_000_000);
        VESSEL_SENSOR_CHECK_TICKS = BUILDER.comment("Ticks between a listening Vessel Sensor's checks for vessels coming into or leaving its reach. Each check takes a scan's Forge Energy; 20 is a check a second.")
                .defineInRange("vesselSensorCheckTicks", 20, 1, 1200);
        VESSEL_SENSOR_RAY_RANGE = BUILDER.comment("How far a Vessel Sensor's rangefinder (range() from a computer) reaches, in blocks. Never past vesselSensorRange: a longer one is cut to it.")
                .defineInRange("vesselSensorRayRange", 128, 1, 8192);
        VESSEL_SENSOR_FE_PER_RAY = BUILDER.comment("Forge Energy a Vessel Sensor takes for each rangefinder ray; without it the ray is refused. 0: rays are free.")
                .defineInRange("vesselSensorFePerRay", 20, 0, 100_000_000);
        BUILDER.pop();

        BUILDER.comment("The HUD (docs/design/ui.md, \"HUD Link\"). Sent to the server's players with the rest of this file, so each player's HUD obeys the server's value.").push("hud");
        HUD_NEEDS_LINK = BUILDER.comment("Whether the HUD waits for a HUD Link fitted in the body's core. Until one is, it shows only health, energy, the dust meter, the hints, the danger warnings and each fitted sensor's own display. false: the whole HUD shows from the start.")
                .define("needsLink", true);
        BUILDER.pop();

        BUILDER.comment("Replicator and tools. Recipe costs and times are data-driven (datapack recipes).").push("replicator");
        REPLICATOR_ENERGY = BUILDER.comment("Energy per second while the Replicator is working.").defineInRange("energy", 1.5, 0.0, 1000.0);
        // The owner's answer of 2026-12-21 (row n1221b-tank-to-replicator): 8 blocks.
        REPLICATOR_TANK_RANGE = BUILDER.comment("How near a Dust Tank (or any other dust store block) must be for the Replicator to pay from it, after the body's own store, in blocks. 0: never.")
                .defineInRange("tankRange", 8.0, 0.0, 64.0);
        SALVAGE_REFUND = BUILDER
                .comment("Fraction of a block's Replicator dust cost refunded when the Salvage Tool dismantles it.")
                .defineInRange("salvageRefund", 0.5, 0.0, 1.0);
        // The Salvage Turtle (CC track, item 3; a default taken alone, docs/progress/cc-salvage-turtle.md): a fuel cost, as the drill and the prospector have.
        SALVAGE_TURTLE_FUEL = BUILDER
                .comment("Turtle fuel a Salvage Turtle's dig costs. 0 makes it free; so does CC's need_fuel set to false.")
                .defineInRange("salvageTurtleFuel", 1, 0, 100_000);
        PRINT_REACH = BUILDER.comment("How far the Nanite Swarm reaches when it prints a ghost, in blocks.").defineInRange("printReach", 16.0, 1.0, 64.0);
        PRINT_CELLS = BUILDER.comment("Cells the Nanite Swarm prints a use, at two uses a second.").defineInRange("printCells", 2, 1, 64);
        NANITE_ENERGY = BUILDER.comment("Energy per block built by the Nanite Swarm.").defineInRange("naniteEnergy", 1.0, 0.0, 1000.0);
        BUILDER.pop();

        // The owner's answer of 2026-12-25 (n1226c-recycler-*): three quarters, 60 FE a tick, 2 seconds an item.
        BUILDER.comment("The Recycler: built items back into dust.").push("recycler");
        toggle("recycler", "The Recycler works.");
        RECYCLER_SHARE = BUILDER.comment("Share of what an item is worth in dust, by its cheapest recipe, that the Recycler gives back. Above 0.75, check that no recipe makes an item for less dust than recycling it gives.")
                .defineInRange("share", 0.75, 0.0, 1.0);
        RECYCLER_ENERGY = BUILDER.comment("Forge Energy a Recycler takes each tick it works. It holds enough for 40 items.").defineInRange("energyPerTick", 60, 0, 1_000_000);
        RECYCLER_TICKS = BUILDER.comment("Ticks a Recycler takes for one item (40 = 2 s).").defineInRange("ticks", 40, 1, 72_000);
        BUILDER.pop();

        BUILDER.comment("Tether Anchor: leash and recall.").push("tether");
        TETHER_LENGTH = BUILDER.comment("How far you can drift from a clipped anchor, in blocks.").defineInRange("length", 16.0, 2.0, 256.0);
        RECALL_SPEED_FACTOR = BUILDER
                .comment("Recall pull speed as a multiple of top speed.")
                .defineInRange("recallSpeedFactor", 2.0, 1.0, 10.0);
        RECALL_PULL_RANGE = BUILDER
                .comment("Within this distance recall pulls you in; farther away it teleports.")
                .defineInRange("recallPullRange", 256.0, 8.0, 100_000.0);
        RECALL_PULL_ENERGY = BUILDER.comment("Energy per second while the recall pulls.").defineInRange("recallPullEnergy", 3.0, 0.0, 1000.0);
        RECALL_TELEPORT_ENERGY = BUILDER.comment("Energy for a long-range recall teleport.").defineInRange("recallTeleportEnergy", 25.0, 0.0, 1000.0);
        RECALL_TELEPORT_COOLDOWN = BUILDER.comment("Seconds between recall teleports.").defineInRange("recallTeleportCooldown", 60, 0, 3600);
        BUILDER.pop();

        BUILDER.comment("Body section wear: light and repairable; sections never break. No wear in creative.").push("wear");
        WEAR_ENABLED = BUILDER.comment("Whether sections wear at all.").define("enabled", true);
        WEAR_PER_THRUST_MINUTE = BUILDER.comment("Condition lost per minute of thrust by each section carrying a thruster (1.0 = all of it).")
                .defineInRange("perThrustMinute", 0.012, 0.0, 1.0);
        WEAR_PER_TOOL_USE = BUILDER.comment("Condition lost per tool module use by the section holding the tool.")
                .defineInRange("perToolUse", 0.002, 0.0, 1.0);
        REPAIR_COST_FRACTION = BUILDER.comment("Repairing a section from 0% costs this fraction of its recipe's dust (less when less worn).")
                .defineInRange("repairCostFraction", 0.2, 0.0, 10.0);
        BUILDER.pop();

        BUILDER.comment("Block wear: our hull and vessel blocks wear in stages (worn, damaged, failing) and break past failing (docs/design/plans.md, \"Block wear and repair\"). A body's own wear is the section above.").push("blockWear");
        BLOCK_WEAR_ENABLED = BUILDER.comment("Whether blocks wear at all. Off, nothing wears them and the stages they have stay as they are.").define("enabled", true);
        BLOCK_WEAR_SOFTER_PER_STAGE = BUILDER.comment("How much softer to a crash a block is at each stage of wear, as a share of its own hardness: at 0.25 a failing block (stage 3) is a quarter as hard as a whole one, so it breaks sooner.")
                .defineInRange("softerPerStage", 0.25, 0.0, 0.33);
        BLOCK_WEAR_CRASH_STEP = BUILDER.comment("A crash that would break a block that can wear wears it by one stage instead, and one stage more for each further share of the block's hardness the hit passes it by: at 0.5, for each further half. Worn past failing, it breaks. At 0.5 a whole block wears over speeds about 58% of the way past where the crash first reaches it, and breaks above that.")
                .defineInRange("crashStageStep", 0.5, 0.01, 10.0);
        BLOCK_WEAR_WEATHER_CHANCE = BUILDER.comment("On Ruined Earth, the chance that a block that wears, with nothing over it, wears a stage on each random tick, times how much Acid Drizzle falls there (none over restored ground). A block gets a random tick about once a minute, and only near a player.")
                .defineInRange("weatherChance", 0.05, 0.0, 1.0);
        BLOCK_WEAR_REPAIR_SHARE = BUILDER.comment("What the Nanite Swarm takes to mend a worn block one stage, as a share of what one of the block is worth in dust alone by its cheapest recipe: at 0.2, a fifth, as a body section's repair. Paid from the body's dust, with the Swarm's energy.")
                .defineInRange("repairShare", 0.2, 0.0, 10.0);
        BLOCK_WEAR_MOST_GHOSTS = BUILDER.comment("How many ghosts a vessel keeps at most: the places of blocks a crash, a debris rock or wear broke aboard it, to be put back. Past this the oldest goes first.")
                .defineInRange("mostGhosts", 2048, 0, 65536);
        BLOCK_WEAR_G_LIMIT = BUILDER.comment("The G-force load a vessel's blocks can hold, in g: the most any block is pulled, built up and cooled down as a body's load is (gforce.riseSeconds, fallSeconds), so a crash's one tick barely counts. Over it, blocks wear, the furthest from the centre of mass first (gWearsPerSecond). Set above what flight, docking and the autopilot pull. 0 turns G-force wear off.")
                .defineInRange("gLimit", 5.0, 0.0, 1000.0);
        BLOCK_WEAR_G_WEARS = BUILDER.comment("How many of a vessel's blocks wear a stage each second at twice gLimit, in step with how far over it the load is: 10% over wears a tenth of this. At most 20 a second, and a block worn by G-force waits a second before it wears again, so the wear spreads over its furthest blocks before any breaks.")
                .defineInRange("gWearsPerSecond", 4.0, 0.0, 20.0);
        BUILDER.pop();

        BUILDER.comment("Backup Cores.").push("backupCore");
        CORE_SUN_TICKS = BUILDER
                .comment("Ticks of full sunlight per respawn charge (deep space's distant sun is about 2/3 as fast).")
                .defineInRange("sunTicksPerCharge", 12_000, 20, 1_000_000);
        BUILDER.pop();

        BUILDER.comment("Materials from the four nebulae and the Create chains that process them. Switch off what you don't want.").push("materials");
        toggle("replicatorRawItems", "The Replicator can turn dust into the raw nebula items (Raw Ice Shards, Carbon Flakes, Silicon Grit, Metallic Grains).");
        toggle("craftingTableRecipe", "The vanilla crafting table has its recipe. Off: there is no crafting table in space, the Fabricator crafts, and one found in a wreck still works.", false);
        toggle("iceChain", "Create recipes of the Ice nebula chain (cryo-ice, purified water, propellant, coolant).");
        toggle("shipBlockRecipes", "Create recipes that make vessel and station blocks (Hull Plating by compacting).");
        toggle("carbonChain", "Create recipes of the Carbon nebula chain (powder, paste, composite plate, slurry, tiles, graphite).");
        toggle("siliconChain", "Create recipes of the Silicon nebula chain (silicon dust, liquid silicon, doped ingot, solar cell, sensor unit).");
        toggle("metallicChain", "Create recipes of the Metallic nebula chain (nodules, micro-alloy sheets).");
        toggle("solarSail", "The High-Output Solar Sail Sequenced Assembly recipe.");
        toggle("frame", "The Zero-G Precision Frame Sequenced Assembly recipe (the base of the payloads and machinery below).");
        toggle("dysonPayloads", "The Dyson Swarm Satellite Payload and Dyson Shell Truss Module recipes.");
        toggle("rcsThruster", "The RCS Thruster recipe.");
        toggle("reactionWheel", "The Reaction Wheel Gyroscope recipe.");
        toggle("catalystCore", "The Atmospheric Catalyst Core recipe.");
        toggle("bioSlurry", "The Bio-Nutrient Slurry recipe (mixed in a basin; the Terraforming Spire drinks it).");
        BUILDER.pop();

        BUILDER.comment("Custom Create machines. All amounts are placeholders until the design settles them.").push("machines");
        toggle("electrolyzer", "The Electrolyzer block (water into oxygen and hydrogen) works and the Replicator can make it.");
        toggle("spinner", "The Spinner block (graphite into carbon thread) works and the Replicator can make it.");
        toggle("cloudSiphon", "The Cloud Siphon block (raw items out of a dense dust cloud) works and the Replicator can make it.");
        toggle("fanFreezing", "Encased Fans blowing through powder snow freeze items (Water Bucket into Packed Ice).");
        toggle("spoutCasting", "Spouts can cast Liquid Silicon into a Quartz Wafer on a Depot that holds a Wafer Mould.");
        ELECTROLYZER_STRESS = BUILDER.comment("Stress the Electrolyzer needs, in SU per RPM.").defineInRange("electrolyzerStress", 4.0, 0.0, 1024.0);
        SPINNER_STRESS = BUILDER.comment("Stress the Spinner needs, in SU per RPM.").defineInRange("spinnerStress", 2.0, 0.0, 1024.0);
        SIPHON_STRESS = BUILDER.comment("Stress the Cloud Siphon needs, in SU per RPM.").defineInRange("siphonStress", 4.0, 0.0, 1024.0);
        SIPHON_RATE = BUILDER.comment("Raw items per second a Cloud Siphon makes at full cloud density and 64 RPM.").defineInRange("siphonRate", 0.5, 0.0, 1000.0);
        SIPHON_MIN_DENSITY = BUILDER.comment("Cloud density below which a Cloud Siphon makes nothing (thin dust).").defineInRange("siphonMinDensity", 0.4, 0.0, 1.0);
        SIPHON_FE_PER_TICK = BUILDER.comment("Forge Energy per tick a Cloud Siphon with no shaft needs to run at full power (energy tops a shaft up to full and never costs more than that). 0 turns the energy input off.")
                .defineInRange("siphonFePerTick", 40, 0, 1_000_000);
        SIPHON_FE_BUFFER = BUILDER.comment("Forge Energy a Cloud Siphon can hold (100 ticks of full power by default).")
                .defineInRange("siphonFeBuffer", 4000, 0, 100_000_000);
        MACHINE_MIN_RPM = BUILDER.comment("Slowest rotation at which the Electrolyzer and the Spinner work.").defineInRange("minRpm", 16, 1, 256);
        MACHINE_CYCLE_TICKS = BUILDER.comment("Ticks per cycle at 64 RPM; faster rotation shortens it in proportion.").defineInRange("cycleTicks", 60, 1, 24000);
        ELECTROLYZER_TANK = BUILDER.comment("Capacity in mB of each Electrolyzer tank.").defineInRange("electrolyzerTank", 4000, 250, 100000);
        ELECTROLYZER_WATER = BUILDER.comment("Water in mB used per Electrolyzer cycle.").defineInRange("electrolyzerWater", 250, 1, 10000);
        ELECTROLYZER_OXYGEN = BUILDER.comment("Oxygen Gas in mB made per Electrolyzer cycle.").defineInRange("electrolyzerOxygen", 125, 0, 10000);
        ELECTROLYZER_HYDROGEN = BUILDER.comment("Hydrogen Gas in mB made per Electrolyzer cycle.").defineInRange("electrolyzerHydrogen", 250, 0, 10000);
        SPINNER_THREADS = BUILDER.comment("Carbon Thread made from one High-Purity Graphite.").defineInRange("spinnerThreads", 2, 1, 64);
        CASTING_AMOUNT = BUILDER.comment("Liquid Silicon in mB cast into one Quartz Wafer.").defineInRange("castingAmount", 250, 1, 10000);
        BUILDER.pop();

        BUILDER.comment("Dyson launch and power: the Kinetic Mass Driver and the Sub-Light Quantum Receiver. Placeholder numbers.").push("dysonMachines");
        toggle("massDriver", "The Launch Complex launches payloads into the Dyson Sphere, and the Replicator can make its controller.");
        toggle("quantumReceiver", "The Sub-Light Quantum Receiver turns launched trusses into stress, and its Sequenced Assembly recipe exists.");
        MASS_DRIVER_STRESS = BUILDER.comment("Stress the Kinetic Drive Base needs, in SU per RPM.").defineInRange("massDriverStress", 32.0, 0.0, 4096.0);
        MASS_DRIVER_MIN_RPM = BUILDER.comment("Slowest rotation at which the Mass Driver launches.").defineInRange("massDriverMinRpm", 64, 1, 256);
        MASS_DRIVER_FAST_RPM = BUILDER.comment("Rotation at which the Mass Driver launches at its fastest.").defineInRange("massDriverFastRpm", 256, 1, 256);
        MASS_DRIVER_SLOW_TICKS = BUILDER.comment("Ticks between launches at the minimum speed (400 = 20 s).").defineInRange("massDriverSlowTicks", 400, 1, 24000);
        MASS_DRIVER_FAST_TICKS = BUILDER.comment("Ticks between launches at the fastest speed (60 = 3 s).").defineInRange("massDriverFastTicks", 60, 1, 24000);
        RECEIVER_RPM = BUILDER.comment("Rotation speed the Quantum Receiver outputs.").defineInRange("receiverRpm", 128, 1, 256);
        RECEIVER_MAX_STRESS = BUILDER.comment("Stress in SU the Receiver gives once the shell is complete; before that it is proportional to the trusses launched.")
                .defineInRange("receiverMaxStress", 262_144.0, 0.0, 100_000_000.0);
        BUILDER.pop();

        BUILDER.comment("The Solar Tracker: rotation from sunlight, the first rotation source in space (the owner's answers: 128 SU, tuneable; raised to 256 SU on 2026-11-08).").push("solarTracker");
        toggle("solarTracker", "Solar Trackers (both tiers) turn sunlight into rotation.");
        SOLAR_TRACKER_RPM = BUILDER.comment("Rotation speed a Solar Tracker outputs in any sunlight. At 16 RPM its 256 SU runs two Mechanical Presses; four run an alternator.")
                .defineInRange("solarTrackerRpm", 16, 1, 256);
        SOLAR_TRACKER_STRESS = BUILDER.comment("Stress in SU one Solar Tracker gives in full sun (deep space's sun is full); dimmer light gives less in proportion.")
                .defineInRange("solarTrackerStress", 256.0, 0.0, 1_000_000.0);
        SOLAR_TRACKER_MK2_RPM = BUILDER.comment("Rotation speed a Solar Tracker Mk II outputs in any sunlight.")
                .defineInRange("solarTrackerMk2Rpm", 32, 1, 256);
        SOLAR_TRACKER_MK2_STRESS = BUILDER.comment("Stress in SU one Solar Tracker Mk II gives in full sun: at 32 RPM its 2,048 SU runs one alternator.")
                .defineInRange("solarTrackerMk2Stress", 2048.0, 0.0, 1_000_000.0);
        SUN_SHADE_REACH = BUILDER.comment("How many blocks straight above a tracker, a panel, a Greenhouse or a Backup Core a block shades it from. A lone block farther up costs nothing; a wide cover still does. 0 lets every single step of shade off.")
                .defineInRange("sunShadeReach", 8, 0, 512);
        BUILDER.pop();

        BUILDER.comment("The Solar Panel: Forge Energy from sunlight, with no rotation (the owner's answers of 2026-11-08).").push("solarPanel");
        toggle("solarPanel", "Solar Panels turn sunlight into Forge Energy.");
        SOLAR_PANEL_FE_PER_TICK = BUILDER.comment("Forge Energy a Solar Panel makes each tick in full sun (deep space's sun is full); dimmer light makes less in proportion.")
                .defineInRange("solarPanelFePerTick", 10, 0, 1_000_000);
        SOLAR_PANEL_BUFFER = BUILDER.comment("Forge Energy one Solar Panel holds before it has somewhere to push it.").defineInRange("solarPanelBuffer", 4000, 1, 100_000_000);
        BUILDER.pop();

        BUILDER.comment("The Powered Press: Create's pressing recipes, four things at once, by Forge Energy and a little dust.").push("press");
        toggle("poweredPress", "The Powered Press works.");
        PRESS_ENERGY = BUILDER.comment("Forge Energy a Powered Press takes each tick it works. It holds enough for 40 strokes.").defineInRange("energyPerTick", 120, 0, 1_000_000);
        PRESS_TICKS = BUILDER.comment("Ticks one stroke of a Powered Press takes, however many of its four pads are full.").defineInRange("ticks", 40, 1, 72_000);
        PRESS_ITEMS_PER_DUST = BUILDER.comment("Things a Powered Press presses for one Metallic dust; with 0 it needs no dust.").defineInRange("itemsPerDust", 4, 0, 100_000);
        BUILDER.pop();

        BUILDER.comment("The Greenhouse: oxygen for the Spires from water and sunlight, with nothing else to run it (the Oxygen Calls page, 2026-11-19).")
                .push("greenhouse");
        toggle("greenhouse", "Greenhouses turn water and sunlight into oxygen.");
        GREENHOUSE_OXYGEN = BUILDER.comment("Millibuckets of oxygen a Greenhouse makes each second in full sun (deep space's sun is full); dimmer light makes less in proportion.")
                .defineInRange("greenhouseOxygen", 25, 0, 100_000);
        GREENHOUSE_WATER = BUILDER.comment("Millibuckets of water a Greenhouse uses each second in full sun, less in proportion as it makes less; short of it, it makes nothing.")
                .defineInRange("greenhouseWater", 25, 0, 100_000);
        GREENHOUSE_TANK = BUILDER.comment("Capacity in mB of each of a Greenhouse's two tanks, water and oxygen.").defineInRange("greenhouseTank", 8000, 250, 1_000_000);
        GREENHOUSE_EARTH_RUINED = BUILDER.comment("Share of its output a Greenhouse makes on Ruined Earth while no sector is restored (the ruined sky).")
                .defineInRange("greenhouseEarthRuined", 0.25, 0.0, 1.0);
        GREENHOUSE_EARTH_HEALING = BUILDER.comment("Share of its output a Greenhouse makes on Ruined Earth while it heals (some sectors restored); all of it once every sector is.")
                .defineInRange("greenhouseEarthHealing", 0.5, 0.0, 1.0);
        BUILDER.pop();

        BUILDER.comment("The Steam Turbine: rotation from melted ice and burnt fuel (the owner's answers of 2026-11-08). Placeholder numbers.").push("steamTurbine");
        toggle("steamTurbine", "The Steam Turbine turns while it boils water.");
        STEAM_TURBINE_RPM = BUILDER.comment("Rotation speed a Steam Turbine outputs while it boils.").defineInRange("steamTurbineRpm", 64, 1, 256);
        STEAM_TURBINE_STRESS = BUILDER.comment("Stress in SU a Steam Turbine gives while it boils.").defineInRange("steamTurbineStress", 4096.0, 0.0, 1_000_000.0);
        STEAM_TURBINE_TANK = BUILDER.comment("Water in mB a Steam Turbine's tank holds; an ice item melts only when it fits.").defineInRange("steamTurbineTank", 16_000, 1, 1_000_000);
        STEAM_TURBINE_WATER = BUILDER.comment("Water in mB a Steam Turbine boils each tick it turns (10 = an ice block every 5 s).").defineInRange("steamTurbineWater", 10, 1, 100_000);
        STEAM_TURBINE_FUEL_TICKS = BUILDER.comment("Ticks one piece of fuel (#void_reclaimer:heater_fuel) keeps a Steam Turbine boiling (400 = 20 s).").defineInRange("steamTurbineFuelTicks", 400, 1, 1_000_000);
        BUILDER.pop();

        BUILDER.comment("The Heater: Create's Basin heat without a Blaze. Heated on fuel (#void_reclaimer:heater_fuel, Carbon Flakes), superheated on Forge Energy. Placeholder numbers.").push("heater");
        HEATER_FUEL_TICKS = BUILDER.comment("Ticks one piece of fuel keeps a Heater heated (1,600 = 80 s, what a Blaze Burner gets from coal).").defineInRange("fuelTicks", 1600, 1, 1_000_000);
        HEATER_FE_PER_TICK = BUILDER.comment("Forge Energy a Heater uses per tick to stay superheated. Without that much it falls back to its fuel, and what little power it holds is used up for nothing.").defineInRange("fePerTick", 40, 1, 1_000_000);
        HEATER_FE_BUFFER = BUILDER.comment("Forge Energy a Heater holds.").defineInRange("feBuffer", 8000, 1, 100_000_000);
        BUILDER.pop();

        BUILDER.comment("The Fabricator: crafting recipes from what the body carries, on body energy. Placeholder numbers.").push("fabricator");
        FABRICATOR_CRAFT_TICKS = BUILDER.comment("Ticks one crafting job takes (40 = 2 s).").defineInRange("craftTicks", 40, 1, 24000);
        FABRICATOR_ENERGY = BUILDER.comment("Body energy one crafting job costs, paid when it is queued.").defineInRange("energyPerCraft", 1.0, 0.0, 1000.0);
        FABRICATOR_QUEUE = BUILDER.comment("Jobs one Fabricator can hold in its queue, the one it works on included. At most nine, the cells its screen shows.").defineInRange("queueSize", 8, 1, 9);
        FABRICATOR_FE_PER_TICK = BUILDER.comment("Forge Energy a Fabricator uses each tick it works on power (the owner's answer of 2026-11-04). 0: it never uses any.").defineInRange("fePerTick", 50, 0, 1_000_000);
        FABRICATOR_FE_BUFFER = BUILDER.comment("Forge Energy a Fabricator holds.").defineInRange("feBuffer", 8000, 1, 100_000_000);
        FABRICATOR_FE_SPEED = BUILDER.comment("How many times as fast a Fabricator works while it has power.").defineInRange("feSpeed", 4, 1, 64);
        FABRICATOR_FE_PER_ENERGY = BUILDER.comment("Forge Energy a computer's job, or a standing order's, costs for each unit of energy its recipe costs a body (a plain crafting recipe costs one unit; the Fabricator's own recipes say). Taken from the Fabricator's buffer when the job is queued, and what the buffer lacks is drawn from the batteries touching it. 0: such jobs cost no Forge Energy.").defineInRange("fePerEnergy", 100, 0, 1_000_000);
        FABRICATOR_STORAGE = BUILDER.comment("Whether a Fabricator pays a job from the containers touching it (chests, barrels, vaults, a vessel's storage) after what the body carries. Off: only the body pays.").define("storageLinks", true);
        FABRICATOR_STORAGE_SLOTS = BUILDER.comment("Most container slots a Fabricator looks through when it pays a job from the storage touching it.").defineInRange("storageSlots", 2048, 1, 100_000);
        FABRICATOR_SORT_STORAGE = BUILDER.comment("Whether what is put into a Fabricator's storage, by a player or by the Fabricator, is sorted: to the containers a Storage Label says are for it, then to those that already hold the item. Off: labels are not read, and it goes into the nearest container with room.").define("sortStorage", true);
        FABRICATOR_CABLE_BLOCKS = BUILDER.comment("Most Storage Link Cables one run carries a Fabricator's storage link along (b1116-storage-cable): the containers touching any cable of the run, counted out from the Fabricator, count as touching it. The cables past this many are left out, nearest kept. A vessel or station's own Fabricator needs none: every container aboard counts.").defineInRange("cableBlocks", 64, 1, 512);
        FABRICATOR_STOCK_ORDERS = BUILDER.comment("Standing orders one Fabricator can hold: each keeps so many of what a recipe makes in the storage touching it, and queues a job when there are fewer. 0: no Fabricator auto-crafts.").defineInRange("stockOrders", 16, 0, 256);
        FABRICATOR_STOCK_TICKS = BUILDER.comment("Ticks between the checks of a Fabricator's standing orders (20 = once a second).").defineInRange("stockTicks", 20, 1, 1200);
        FABRICATOR_PATTERNS = BUILDER.comment("Patterns one Fabricator can save: recipes it may plan a whole tree of crafts from. Kept on the block and sent to the screen. 0: none can be saved.").defineInRange("patterns", 64, 0, 512);
        FABRICATOR_BODY_DUST_RANGE = BUILDER.comment("How close the player who placed a Fabricator must stand, in blocks, for a job nobody queued by hand (a computer's or a standing order's) to take its dust from the body they wear or the shell they are in. Only the player who placed it; Dust Tanks pay first. 0: a Fabricator never takes dust from a player.").defineInRange("bodyDustRange", 8, 0, 64);
        BUILDER.pop();

        BUILDER.comment("Bodies held in a frame (space/hold), a vessel's or the world's own: moved by the mod among the frame's blocks in its own coordinates, so they stand on walls and ceilings, walk round an asteroid, and ride a vessel exactly.").push("gravity");
        HOLD_BODIES = BUILDER.comment("Whether a Gravity Generator's field holds bodies in its frame, its vessel's or (on an asteroid or any world block) the world's own, so they walk on floors, walls and ceilings, round an asteroid, and ride a vessel exactly. Off: a field only pulls.")
                .define("holdBodies", true);
        BOOTS_ENERGY_COST = BUILDER.comment("Energy per second a body's Mag Boots use while they hold it to a magnetic block (#void_reclaimer:magnetic) where no field does. 0: they use none.")
                .defineInRange("bootsEnergyCost", 0.25, 0.0, 1000.0);
        BOOTS_DRAW_REACH = BUILDER.comment("How far under a Drone's feet, in blocks, its Mag Boots reach a magnetic block and draw the body gently down onto it. A bigger body reaches further, by its size: a Mech two and a half times as far. 0: no pull-in, boots take hold only a third of a block from the surface.")
                .defineInRange("bootsDrawReach", 1.25, 0.0, 16.0);
        DENSE_CORE_RADIUS = BUILDER.comment("How far a Dense Core's own field reaches, in blocks: the small free field of the block from the middle of a big asteroid, wherever it stands. 0: it makes none.")
                .defineInRange("denseCoreRadius", 8.0, 0.0, 64.0);
        DENSE_CORE_STRENGTH = BUILDER.comment("How hard a Dense Core's own field pulls toward the block, as a share of normal gravity. 0: it makes none.")
                .defineInRange("denseCoreStrength", 0.25, 0.0, 1.0);
        SPIN_GRAVITY_THRESHOLD = BUILDER.comment("Spin gravity: a vessel turning faster than this, in radians a second, throws the loose things inside its bounds outward from its axis, harder the faster it turns and the further out they are, up to normal gravity. 0.25 is about one turn in 25 seconds, more than a vessel turns to steer. 1000: no vessel is ever that fast, so it is off.")
                .defineInRange("spinThreshold", 0.25, 0.0, 1000.0);
        SPIN_HOLD_SHARE = BUILDER.comment("Spin gravity: a spinning vessel takes a body into its frame, to stand on its rim, only where its pull is at least this share of normal gravity. Under it the pull only pushes, so a vessel that is merely steering does not take hold of its crew. 0.25 is a quarter of normal gravity, so only a fast ring holds.")
                .defineInRange("spinHoldShare", 0.25, 0.0, 1.0);
        HOLD_LET_GO_SLACK = BUILDER.comment("Just after a field lets a player go, its client still places it by its own copy of the vessel, which lags the server's. Its first moves, back along the way the vessel carried it, are spared vanilla's \"moved too quickly\" check once: this is how far off that line, in blocks, one may be. Larger forgives more lag on a turning vessel; smaller lets a modified client gain less. 0: none off the line.")
                .defineInRange("letGoSlack", 4.0, 0.0, 10.0);
        ITEM_SLEEP_AFTER_TICKS = BUILDER.comment("A loose item still this many ticks in a row in zero-G sleeps (space/ItemSleep): it takes a full tick only once every itemSleepWakeEvery ticks, until anything moves it or a vessel comes near. Items in #void_reclaimer:stays_awake never sleep.")
                .defineInRange("itemSleepAfterTicks", 40, 1, 72_000);
        ITEM_SLEEP_WAKE_EVERY = BUILDER.comment("A sleeping loose item takes a full tick (its move, drag and merge) once every this many ticks; its other ticks only count its age and pickup delay. 1: sleeping items tick fully every tick.")
                .defineInRange("itemSleepWakeEvery", 20, 1, 1_200);
        BUILDER.pop();

        BUILDER.comment("The vessel layer (ship/motion): our own fixes on top of Sable's physics, through its public API only.").push("ships");
        SHIP_PRECISION = BUILDER.comment("Whether vessels keep their exact place far from the world's origin. Sable's physics keeps a vessel's place in single precision, so far out a slow vessel's move is rounded away (measured: 315,000 blocks out, nothing under 8 blocks a second moved); with this on, the mod keeps the true place and puts the vessel there.")
                .define("precisionCorrection", true);
        SHIP_KEEP_MOVING = BUILDER.comment("Whether a slow vessel keeps moving. Sable stops a vessel slower than about a tenth of a block or a radian a second after two seconds; with this on, one that was going steadily gets its speed back, so a gently spinning ring or a drifting rock goes on.")
                .define("keepMoving", true);
        SHIP_RESUME_SPEEDS = BUILDER.comment("Whether a vessel that comes back moves as it did when it went. Sable wakes a vessel whose chunks load again, or one in a world just opened, with about 90% of its speed, so an orbit sinks a little each time; with this on, it gets back the speeds it had.")
                .define("resumeSpeeds", true);
        SHIP_CATCH_UP_ORBITS = BUILDER.comment("Whether a vessel back after time away in a black hole's reach is moved on by that time, as if it had flown on loaded: round its orbit or out in a straight line, taken by the edge or torn by the inner band if its path crossed them, and stopped where its path meets something, to crash there. Off: it wakes where it was.")
                .define("catchUpOrbits", true);
        SHIP_CATCH_UP_WAIT_TICKS = BUILDER.comment("How many ticks a vessel being caught up waits for its landing to load and tick, for what is in and round its hull to load, and for the bodies held in it to be held again. Past that it wakes where it was.")
                .defineInRange("catchUpWaitTicks", 100, 1, 1200);
        SHIP_CATCH_UP_MAX_TICKS = BUILDER.comment("The most time away a vessel is caught up by, in ticks (24,000 is a Minecraft day). A vessel away longer is moved on by this much. 0: no catch-up.")
                .defineInRange("catchUpMaxTicks", 24_000, 0, 2_400_000);
        SHIP_CLOUD_DRAG = BUILDER.comment("How much dust clouds slow vessels and asteroid fragments, as a share of how they slow a body (dust.drag): 1 the same, 0 not at all. A vessel is slowed by the density at its centre of mass.")
                .defineInRange("cloudDrag", 1.0, 0.0, 10.0);
        SHIP_SPEED_LIMIT = BUILDER.comment("The fastest any vessel goes, in blocks a second, flown or not (the owner's 200). Faster, it is cut back after each physics step, its direction and spin kept. With sweepFastShips off, lower in practice: a vessel is then held to 5/6 of a block a physics step, so a thin vessel can't pass through a thin wall (the log says so).")
                .defineInRange("speedLimit", 200.0, 1.0, 10_000.0);
        SHIP_SWEEP = BUILDER.comment("Whether fast vessels' paths are swept before each physics step. Sable checks for contacts once a step, so a vessel going more than about a block a step can pass straight through a thin wall; with this on, one that would meet something is put there and Sable's own contact stops it. Off, the speed limit follows Sable's steps a tick instead.")
                .define("sweepFastShips", true);
        SHIP_CLICK_REWIND_TICKS = BUILDER.comment("How many ticks back a click on a block aboard a moving vessel may have been aimed. The server checks a click's reach against where the vessel is when the click arrives; at speed the vessel has moved on since the player saw it (10 blocks a tick at 200 blocks a second), so a click it refuses is checked again against the vessel's place in each of these last ticks. 0: only where it is now, as vanilla.")
                .defineInRange("clickRewindTicks", 10, 0, com.voidreclaimer.ship.motion.ShipHistory.KEPT - 1);
        BUILDER.pop();

        BUILDER.comment("The air in closed rooms, for plants and machines; a body needs none.").push("roomAir");
        ROOM_AIR_PER_BLOCK = BUILDER.comment("Millibuckets of oxygen and carbon dioxide together that fill one block of a closed room: at 100 a room of 200 blocks takes 20 buckets. A room that holds more than a lower number allows keeps it and takes no more.")
                .defineInRange("fullPerBlock", 100, 1, 100_000);
        AIR_VENT_RATE = BUILDER.comment("Millibuckets a tick an Air Vent moves between its room and a tank right behind it. Through a pipe the pump sets the speed.")
                .defineInRange("ventRate", 20, 1, 100_000);
        BUILDER.pop();

        BUILDER.comment("Vessel and station blocks. Placeholder numbers.").push("shipBlocks");
        SHIP_LIGHT_FE_PER_TICK = BUILDER.comment("Forge Energy a Hull Lamp or Light Strip uses each tick it shines; without it the light is dark (the owner's answer of 2026-11-04: powered only). 0: lights shine for free once switched on.")
                .defineInRange("lightFePerTick", 1, 0, 100_000);
        SHIP_LIGHT_FE_BUFFER = BUILDER.comment("Forge Energy one light holds. Touching lights share it, so one cable lights a row: a light hands on half of what it has more than its neighbour each step, so a row fed at one end stays lit for about the square root of (buffer / (use x 10)) lights, 20 at 4,000 and 1 FE/t.").defineInRange("lightFeBuffer", 4000, 10, 100_000_000);
        ALARM_SECONDS = BUILDER.comment("Seconds a vessel's Alarm Lights go round after it last took damage. 0: only an Alarm Panel or a redstone signal sets them off.").defineInRange("alarmSeconds", 10, 0, 600);
        STRAPPED_TANK_CAPACITY = BUILDER.comment("Millibuckets one block of a Strapped Fuel Tank holds; a tank holds as much for each of its blocks. 8000 is what a block of Create's Fluid Tank holds. A tank that holds more than a lower number allows keeps it, and takes no more until it is under.")
                .defineInRange("strappedTankCapacity", 8000, 1, 1_000_000);
        WIRED_PLATE_FE_BUFFER = BUILDER.comment("Forge Energy one Wired Hull Plate holds. Touching plates even it out, so a run of plates carries power down a hull from one cable (i007).")
                .defineInRange("wiredPlateFeBuffer", 2000, 10, 100_000_000);
        WIRED_PLATE_FE_PER_STEP = BUILDER.comment("The most Forge Energy a Wired Hull Plate hands on to each touching block in one step (4 ticks): 500 is 125 FE/t a block, so one cable of any size feeds a whole hull of lights and a few Relays.")
                .defineInRange("wiredPlateFePerStep", 500, 1, 100_000_000);
        HULL_BATTERY_FE_CAPACITY = BUILDER.comment("Forge Energy one Hull Battery holds (i099). A placeholder number: 100,000 runs a Hull Lamp for over an hour.")
                .defineInRange("hullBatteryFeCapacity", 100_000, 100, 100_000_000);
        HULL_BATTERY_FE_PER_TICK = BUILDER.comment("The most Forge Energy a Hull Battery takes in from one source, or hands to each touching block, in a tick. With wired plates and other batteries it evens out by how full each is, at most this much a tick.")
                .defineInRange("hullBatteryFePerTick", 1_000, 1, 100_000_000);
        GRAVITY_FE_BASE = BUILDER.comment("Forge Energy a Gravity Generator uses each tick it runs, whatever its field (the owner's answer of 2026-11-04: FE, more for a bigger field).")
                .defineInRange("gravityFeBase", 5, 0, 1_000_000);
        GRAVITY_FE_PER_RADIUS_SQUARED = BUILDER.comment("More Forge Energy a tick for each square block of its radius, times its strength: 0.1 makes a full-strength field of 16 cost 26 more, and one of 64 cost 410 more.")
                .defineInRange("gravityFePerRadiusSquared", 0.1, 0.0, 1000.0);
        GRAVITY_FE_BUFFER = BUILDER.comment("Forge Energy a Gravity Generator holds.").defineInRange("gravityFeBuffer", 20_000, 1, 100_000_000);
        MASS_FE_BASE = BUILDER.comment("Forge Energy an Artificial Mass block uses each tick it runs, whatever its mass is set to (the owner's answer of 2026-11-10: a base plus more by the mass set; dearer to run since the answer of 2026-11-11, it was 5).")
                .defineInRange("massFeBase", 10, 0, 1_000_000);
        MASS_FE_PER_MASS = BUILDER.comment("More Forge Energy a tick for an Artificial Mass block set to full mass, and that share of it for less: 80 makes a full block cost 90 a tick with the base of 10 (it was 40 until 2026-11-11).")
                .defineInRange("massFePerMass", 80, 0, 1_000_000);
        MASS_FE_BUFFER = BUILDER.comment("Forge Energy an Artificial Mass block holds.").defineInRange("massFeBuffer", 20_000, 1, 100_000_000);
        MASS_KILOGRAMS = BUILDER.comment("What an Artificial Mass block set to full mass weighs to gravity fields, in the kilograms vessels are weighed in: a field pushes its vessel by this much weight at the block. It adds nothing to the vessel's own mass. 0: fields push no vessel.")
                .defineInRange("massKilograms", 10.0, 0.0, 1.0E9);
        GRAVITY_MAX_RADIUS = BUILDER.comment("The largest radius a Gravity Generator's field may have, in blocks.").defineInRange("gravityMaxRadius", 64, 1, 256);
        GRAVITY_STAND_ANGLE = BUILDER.comment("How far from straight down, in degrees, a field's pull may be and still let bodies and mobs stand and walk as on a planet. Any other pull holds them to a surface: standing is always world-upright on Sable.")
                .defineInRange("gravityStandAngle", 30, 0, 89);
        NATURAL_GRAVITY_MIN_BLOCKS = BUILDER.comment("An asteroid of about this many blocks or more has gravity of its own, pulling toward its middle with no generator and no power (the owner's answer of 2026-11-10: only big rocks). Counted from its shape as generated: about 500 is a rock 10 blocks across.")
                .defineInRange("naturalGravityMinBlocks", 500, 1, 100_000_000);
        NATURAL_GRAVITY_STRENGTH = BUILDER.comment("How hard a big asteroid pulls, as a share of normal gravity (weak by the owner's answer). 0 turns natural gravity off.")
                .defineInRange("naturalGravityStrength", 0.2, 0.0, 1.0);
        NATURAL_GRAVITY_REACH = BUILDER.comment("How far a big asteroid's gravity reaches from its middle, as a multiple of the furthest its rock reaches (never over 384 blocks): 1.5 pulls out to half its size above its highest point.")
                .defineInRange("naturalGravityReach", 1.5, 1.0, 4.0);
        BUILDER.pop();

        BUILDER.comment("The Cloud Collector module: raw items out of dust clouds while flying.").push("collector");
        COLLECTOR_ENABLED = BUILDER.comment("Whether installed collector modules produce items.").define("enabled", true);
        COLLECTOR_YIELD = BUILDER.comment("Multiplier on every collector module's yield (items per dust gathered).")
                .defineInRange("yield", 1.0, 0.0, 100.0);
        BUILDER.pop();

        BUILDER.comment("Mining asteroids with the Mechanical Drill and the Matter Harvester.").push("asteroids");
        ASTEROID_FRACTURES = BUILDER.comment("Whether too much drilling in one place splits a rock.").define("fractures", true);
        ASTEROID_FRACTURE_HOLES = BUILDER.comment("Blocks drilled within a 32-block cube before a piece breaks off.").defineInRange("fractureHoles", 48, 1, 100_000);
        ASTEROID_PIECE_BLOCKS = BUILDER.comment("The most blocks in a piece that breaks off.").defineInRange("pieceBlocks", 48, 8, 4096);
        ASTEROID_MOST_PIECES = BUILDER.comment("The most loose pieces in a level at once: past this rocks stop splitting, so vessels stay few.").defineInRange("mostPieces", 12, 0, 1024);
        // The owner's answer of 2026-11-26 (n1126i-far-rocks-pile-up): only rock, 512 past.
        ASTEROID_FAR_ROCK_GONE = BUILDER.comment("A vessel of nothing but asteroid rock is removed once its middle is this many blocks past the top or bottom of the world, where a piece that broke off would drift for good. 0 removes none.").defineInRange("farRockGone", 512, 0, 1_000_000);
        // The owner's answers: "up to about 500 blocks, then test bigger" (2026-11-02), then 8,000 once the bench towed 8,000 cheaply (2026-11-13).
        TUG_MOST_BLOCKS = BUILDER.comment("The most blocks of rock an Asteroid Tug can grab: a bigger rock stays where it is.").defineInRange("tugMostBlocks", 8_000, 1, 100_000);
        // The Drifting Asteroids Calls page, all as recommended (the owner, 2026-11-19): one small rock in four, at most 12 round a player, none
        // within 1,000 blocks of the spawn, lifted on a player's first approach within 96, at 0.2 to 1 block a second and up to a turn a minute.
        DRIFT = BUILDER.comment("Whether small asteroids drift: a chosen small rock, still as it was generated, is lifted into a vessel of its own when a player first comes near it.")
                .define("drift", true);
        DRIFT_SHARE = BUILDER.comment("The share of small rocks (3 to 8 blocks in radius) that drift, each chosen by its own seed, so the same ones in every world of a seed.")
                .defineInRange("driftShare", 0.25, 0.0, 1.0);
        DRIFT_MOST_NEAR = BUILDER.comment("No rock starts drifting near a player who already has this many drifting rocks loaded within 256 blocks.")
                .defineInRange("driftMostNear", 12, 0, 256);
        DRIFT_CLEAR_OF_SPAWN = BUILDER.comment("No rock within this many blocks of the spawn starts drifting.").defineInRange("driftClearOfSpawn", 1_000, 0, 30_000_000);
        DRIFT_APPROACH = BUILDER.comment("How near, in blocks, a player comes to a chosen rock's middle before it starts drifting.").defineInRange("driftApproach", 96, 16, 512);
        DRIFT_SLOWEST = BUILDER.comment("The slowest push a drifting rock is given, in blocks a second.").defineInRange("driftSlowest", 0.2, 0.0, 10.0);
        DRIFT_FASTEST = BUILDER.comment("The fastest push a drifting rock is given, in blocks a second. Below driftSlowest, driftSlowest is used.")
                .defineInRange("driftFastest", 1.0, 0.0, 10.0);
        DRIFT_MOST_TUMBLE = BUILDER.comment("The fastest a drifting rock tumbles, in turns a minute.").defineInRange("driftMostTumble", 1.0, 0.0, 60.0);
        DRILL_ENERGY = BUILDER.comment("Energy per asteroid block broken by either tool.").defineInRange("drillEnergy", 0.5, 0.0, 100.0);
        DRILL_DUST_YIELD = BUILDER.comment("Dust refunded per block ground (asteroid rock by a drill or laser, ore and rich rock by any tool that grinds them), times the yield of the block's rock_dust entry, of the kind it names. A block with no entry gives none.")
                .defineInRange("drillDustYield", 1.0, 0.0, 1000.0);
        CRYSTAL_SHARE = BUILDER.comment("The share of empty cells against a new asteroid's rock that grow a glowing crystal cluster of its kind. Rocks already made keep what they have; 0 grows none.")
                .defineInRange("crystalShare", 0.004, 0.0, 1.0);
        HOLLOW_SHARE = BUILDER.comment("The share of new giant asteroids that are hollow: a cavern inside, entered through a crack, a crystal geode or, in an ice giant, an ice cave. Giants already made keep what they have; 0 makes none.")
                .defineInRange("hollowShare", 0.25, 0.0, 1.0);
        ICE_CACHE_SHARE = BUILDER.comment("The share of new ice caves in hollow giants that hold a frozen-in cache: an Old Locker set into the far wall, its loot from the loot table void_reclaimer:asteroid/ice_cave_cache. Caves already made keep what they have; 0 makes none.")
                .defineInRange("iceCacheShare", 1.0, 0.0, 1.0);
        RICH_ROCK_DUST = BUILDER.comment("How many times the dust of plain rock a block of rich rock gives when ground.")
                .defineInRange("richRockDust", 5.0, 1.0, 1000.0);
        // An approved fill-in (the Space Engineers answers, 2026-11-08): veins grow richer the further out. Three times at most is the owner's answer
        // (2026-11-16, n1116v-amount); the distances are a default taken alone.
        VEIN_RICHER_FROM = BUILDER.comment("Blocks from spawn, across, within which asteroid veins fill their own share of the rock. Further out they fill more (a vein's richer_far says how much more). Only rock not yet generated changes.")
                .defineInRange("veinRicherFrom", 2_000, 0, 30_000_000);
        VEIN_RICHER_DOUBLE_AT = BUILDER.comment("Blocks from spawn, across, at which veins fill twice their share, rising in a straight line from veinRicherFrom. No more than veinRicherFrom turns the richer veins off.")
                .defineInRange("veinRicherDoubleAt", 12_000, 0, 30_000_000);
        VEIN_RICHER_MOST = BUILDER.comment("The most times their share veins fill, however far out: by default three times, from 22,000 blocks across.")
                .defineInRange("veinRicherMost", 3.0, 1.0, 10.0);
        MACHINE_ORE_SHARE = BUILDER.comment("The share of an ore block's drop a Create drill gets. The Mining Laser gets all of it, and a crash keeps all of it.")
                .defineInRange("machineOreShare", 0.5, 0.0, 1.0);
        PROSPECTOR_RANGE = BUILDER.comment("How far an Ore Prospector reaches, in blocks, in chunks that are loaded.").defineInRange("prospectorRange", 128, 16, 512);
        // The owner's answer for the Prospecting Turtle, "A cooldown or fuel cost" (2026-11-14): a fuel cost, as the drill has.
        PROSPECTOR_TURTLE_FUEL = BUILDER.comment("Turtle fuel a Prospecting Turtle's scan costs. 0 makes it free; so does CC's need_fuel set to false.")
                .defineInRange("prospectorTurtleFuel", 10, 0, 100_000);
        SURVEY_LIMIT = BUILDER.comment("How many ore blocks a Survey Scanner lists at most, nearest first, within the Ore Prospector's range.").defineInRange("surveyLimit", 64, 1, 512);
        // The owner's answer for the Survey Scanner, "An energy cost or cooldown" (2026-11-14): a cooldown, as the block has no energy meter.
        SURVEY_COOLDOWN = BUILDER.comment("Seconds a Survey Scanner waits after a scan before it scans again. 0 lets it scan at will.")
                .defineInRange("surveyCooldown", 10, 0, 3600);
        BUILDER.pop();

        BUILDER.comment("The Cargo Railgun: fires a crate at a Railgun Catcher.").push("railgun");
        RAILGUN_RANGE_SHARE = BUILDER.comment("How far a railgun reaches, as a share of what a relay reaches at the same Dyson tier.").defineInRange("rangeShare", 0.9, 0.01, 100.0);
        RAILGUN_FE_BUFFER = BUILDER.comment("Forge Energy either end holds.").defineInRange("feBuffer", 50_000, 100, 10_000_000);
        RAILGUN_SHOT_FE = BUILDER.comment("Forge Energy a shot costs.").defineInRange("shotFe", 20_000, 0, 10_000_000);
        RAILGUN_CATCH_FE = BUILDER.comment("Forge Energy a Catcher needs to catch a crate. Short of it the crate comes down beside it.").defineInRange("catchFe", 10_000, 0, 10_000_000);
        RAILGUN_RELOAD_SECONDS = BUILDER.comment("How long a railgun waits between shots.").defineInRange("reloadSeconds", 60, 0, 3_600);
        RAILGUN_SPEED = BUILDER.comment("How fast a crate flies, in blocks a second.").defineInRange("speed", 100.0, 1.0, 100_000.0);
        RAILGUN_HAZARD_CHANCE = BUILDER.comment("The chance each second that a storm at full strength knocks a crate in flight off course.").defineInRange("hazardChance", 0.01, 0.0, 1.0);
        // The owner's answer of 2026-12-07 (n1207b-relay-wear): about 20 hours of play, twice a swarm satellite's life.
        RAILGUN_RELAY_LIFE_TICKS = BUILDER.comment("Game ticks a Cargo Relay lasts once launched (1,440,000 is 20 hours). 0: relays never wear.")
                .defineInRange("relayLifeTicks", 1_440_000L, 0L, 1_000_000_000_000L);
        // The same answer: a warning an hour before a relay fails, on the HUD and to a computer.
        RAILGUN_RELAY_WARN_TICKS = BUILDER.comment("Game ticks before a Cargo Relay fails that every player and the computers at its two ends are warned (72,000 is an hour). 0: no warning.")
                .defineInRange("relayWarnTicks", 72_000L, 0L, 1_000_000_000_000L);
        BUILDER.pop();

        BUILDER.comment("The Probe Launcher: short and slow as built, and only good after many coils.").push("probe");
        PROBE_BASE_RANGE = BUILDER.comment("How far a launcher with no coils fires, in blocks.").defineInRange("baseRange", 250.0, 16.0, 100_000.0);
        PROBE_RANGE_PER_COIL = BUILDER.comment("How much further each coil takes it, in blocks. With all 12 that is 6,250.").defineInRange("rangePerCoil", 500.0, 0.0, 100_000.0);
        PROBE_SLOWEST = BUILDER.comment("Seconds a shot takes for each thousand blocks with no coils.").defineInRange("slowest", 30.0, 0.05, 600.0);
        PROBE_FASTEST = BUILDER.comment("Seconds a shot takes for each thousand blocks with every coil.").defineInRange("fastest", 10.0, 0.05, 600.0);
        PROBE_FE_BUFFER = BUILDER.comment("Forge Energy a launcher holds.").defineInRange("feBuffer", 40_000, 100, 10_000_000);
        PROBE_FE_BASE = BUILDER.comment("Forge Energy any shot costs.").defineInRange("feBase", 2_000, 0, 10_000_000);
        PROBE_FE_PER_THOUSAND = BUILDER.comment("Forge Energy a shot costs for each thousand blocks.").defineInRange("fePerThousand", 5_000, 0, 10_000_000);
        PROBE_MIN_RPM = BUILDER.comment("The slowest shaft a launcher will fire on.").defineInRange("minRpm", 64, 0, 256);
        PROBE_STRESS = BUILDER.comment("Stress a launcher takes on its shaft, per RPM.").defineInRange("stress", 32.0, 0.0, 1_024.0);
        PROBE_UNFOLD_SECONDS = BUILDER.comment("How long a capsule takes to open.").defineInRange("unfoldSeconds", 3, 0, 600);
        PROBE_LOAD_SECONDS = BUILDER.comment("How long a probe keeps its chunk loaded after it opens, to link in.").defineInRange("loadSeconds", 60, 0, 3_600);
        BUILDER.pop();

        BUILDER.comment("Black holes in deep space. They lie where the world seed says, so changing region, clearance or heightRange moves every one, found or not.").push("blackHoles");
        BLACK_HOLES = BUILDER.comment("Whether deep space has black holes.").define("enabled", true);
        BLACK_HOLE_REGION = BUILDER.comment("The square that holds one black hole, in blocks.").defineInRange("region", 20_000, 4_000, 1_000_000);
        BLACK_HOLE_CLEARANCE = BUILDER.comment("No black hole lies this near spawn, across the plane, in blocks.").defineInRange("clearance", 5_000.0, 0.0, 1_000_000.0);
        BLACK_HOLE_RING_SHARE = BUILDER.comment("The share of black holes with a broken ring of the earlier minds round them, picked from the world seed. Only chunks made after a change see it.").defineInRange("ringShare", 0.5, 0.0, 1.0);
        BLACK_HOLE_HEIGHT_RANGE = BUILDER.comment("How far above or below spawn a black hole lies, in blocks, never nearer than 64 to the level's floor or ceiling: the default reaches all of deep space's height.").defineInRange("heightRange", 4_064, 0, 4_064);
        BLACK_HOLE_TEARS = BUILDER.comment("How many tears a black hole's inner band makes in a vessel a second at its edge, a tear breaking one block no harder than tearHardness, the nearest first: fewer the shallower the vessel's deepest block lies, none at the band's outer side. 0 breaks none.").defineInRange("tearsPerSecond", 20.0, 0.0, 1_000.0);
        BLACK_HOLE_TEAR_HARDNESS = BUILDER.comment("How hard a block the inner band breaks for one tear: a harder one costs its hardness over this, so it holds longer and the blocks behind it wait for it. 1.5 is stone's: light alloy and hull plate cost one tear, armored plate over five. 0 makes every block cost one.").defineInRange("tearHardness", 1.5, 0.0, 1_000.0);
        BLACK_HOLE_DAMPENER_HOLD = BUILDER.comment("A body whose inertial dampener is on is held against a black hole's pull weaker than this share of its thrust, its thrusters spending the pull's worth to cancel it; a stronger pull draws it in, dampener or not. 0 holds against none.").defineInRange("dampenerHoldShare", 0.25, 0.0, 1.0);
        BLACK_HOLE_BODY_WEAR = BUILDER.comment("How much a black hole's inner band wears every section and module of a body in it a second at its edge, as a share of a new part's condition: less the shallower the body lies, none at the band's outer side. It can wear a part right out, but thruster modules and the last section that can still move the body keep 1%. 0 wears none.").defineInRange("bodyWearPerSecond", 0.05, 0.0, 1.0);
        BLACK_HOLE_ROCK_TEARS = BUILDER.comment("The chance a second that a block of the world's rock (#void_reclaimer:torn_by_black_holes) at a black hole's inner band's edge breaks to nothing: less the shallower it lies and the harder it is (tearHardness), none at the band's outer side. Only in loaded chunks with a body in reach, at most 16,384 places a second a band, so a big black hole's rock wears slower. 0 breaks none.").defineInRange("rockTearChance", 0.05, 0.0, 1.0);
        BLACK_HOLE_ORBIT_ENTER_SECONDS = BUILDER.comment("A vessel round a black hole counts as in orbit once it has been judged in orbit this many seconds in a row (black holes Phase 5).")
                .defineInRange("orbitEnterSeconds", 5, 1, 600);
        BLACK_HOLE_ORBIT_LEAVE_SECONDS = BUILDER.comment("A vessel in orbit round a black hole stops counting as in orbit once it has been judged out of orbit this many seconds in a row; a closest pass under the edge stops it at once.")
                .defineInRange("orbitLeaveSeconds", 3, 1, 600);
        GRAVIMETER_RANGE = BUILDER.comment("How far off a Gravimeter feels the nearest black hole, its bearing shown at the HUD's edge, in blocks.").defineInRange("gravimeterRange", 30_000, 0, 1_000_000);
        GRAVIMETER_MARK_RANGE = BUILDER.comment("Within this many blocks a Gravimeter's reading becomes a full mark with the kind and the distance, and finds the black hole for good.").defineInRange("gravimeterMarkRange", 5_000, 0, 1_000_000);
        GRAVIMETER_ENERGY = BUILDER.comment("Energy a Gravimeter drains a second while it is fitted.").defineInRange("gravimeterEnergy", 0.2, 0.0, 100.0);
        ORBITAL_COMPUTER_ENERGY = BUILDER.comment("Energy an Orbital Computer drains a second while its readout shows, on top of a fitted Gravimeter's own drain: the orbit of the vessel the body is aboard is known, or, away from a Helm's seat, the body is in a black hole's reach or a big rock's natural gravity.")
                .defineInRange("orbitalComputerEnergy", 0.2, 0.0, 100.0);
        SURVEY_PROBE_RANGE = BUILDER.comment("How far from where it lands a Survey Probe finds every black hole, in blocks.").defineInRange("surveyProbeRange", 10_000, 0, 1_000_000);
        BLACK_HOLE_EXTRACTOR_BUFFER = BUILDER.comment("Forge Energy a Matter Extractor holds.").defineInRange("extractorEnergyBuffer", 100_000, 1_000, 10_000_000);
        BLACK_HOLE_EXTRACTOR_ENERGY = BUILDER.comment("Forge Energy a Matter Extractor draws a tick while it works; with less it works at the share it has, and with none it stops.")
                .defineInRange("extractorEnergyPerTick", 200, 0, 100_000);
        BLACK_HOLE_EXTRACTOR_ORBIT_SHARE = BUILDER.comment("How much of its black hole kind's yield a Matter Extractor earns in orbit at the inner band's edge, alone on that black hole: 1 is what the kind's data says.")
                .defineInRange("extractorOrbitShare", 2.0, 0.0, 10.0);
        BLACK_HOLE_EXTRACTOR_HELD_SHARE = BUILDER.comment("The same for a Matter Extractor on a station its Station Anchor holds still.")
                .defineInRange("extractorHeldShare", 1.0, 0.0, 10.0);
        BUILDER.pop();

        BUILDER.comment("Derelict relics. Changing these moves every wreck not yet generated.").push("relics");
        RELIC_REGION = BUILDER.comment("The square that holds one wreck, in blocks.").defineInRange("region", 2_000, 500, 100_000);
        RELIC_CLEARANCE = BUILDER.comment("No wreck lies this near spawn, in blocks.").defineInRange("clearance", 400.0, 0.0, 100_000.0);
        RELIC_HEIGHT_RANGE = BUILDER.comment("How far above or below spawn a wreck lies, in blocks, never nearer than 64 to the level's floor or ceiling: the default reaches all of deep space's height.").defineInRange("heightRange", 4_064, 0, 4_064);
        RELIC_BEACON_RANGE = BUILDER.comment("How far off a wreck's beacon can be seen, in blocks. About one wreck lies in every 2,000-block square.").defineInRange("beaconRange", 2_500, 0, 20_000);
        RELIC_EYE_ENERGY = BUILDER.comment("Energy a Mind's Eye drains a second while it is fitted.").defineInRange("eyeEnergy", 0.5, 0.0, 100.0);
        SEED_VAULT_RANGE = BUILDER.comment("How near a Spire a Seed Vault must be to speed it up, in blocks.").defineInRange("seedVaultRange", 64.0, 1.0, 512.0);
        RELIC_DECODE_SECONDS = BUILDER.comment("How long a lit Monolith takes to decode a log, in seconds.").defineInRange("decodeSeconds", 300, 1, 36_000);
        RELIC_SHARDS_A_LOG = BUILDER.comment("How many Data Shards of a kind make one log.").defineInRange("shardsALog", 4, 1, 64);
        RELIC_EARTH_REGION = BUILDER.comment("The square that holds one crashed wreck on ruined Earth, in blocks. The planet is 1,024 across.").defineInRange("earthRegion", 512, 200, 2_048);
        RELIC_SCAN_RANGE = BUILDER.comment("How far a Relic Scanner's ping reaches, in blocks.").defineInRange("scanRange", 12_000, 100, 100_000);
        RELIC_SCAN_ENERGY = BUILDER.comment("Energy a Relic Scanner's ping costs.").defineInRange("scanEnergy", 40.0, 0.0, 1_000.0);
        RELIC_SCAN_COOLDOWN = BUILDER.comment("Seconds between a Relic Scanner's pings. Its marks last as long.").defineInRange("scanCooldown", 60, 1, 3_600);
        RELIC_LIT_SHARE = BUILDER.comment("The share of wrecks that keep a few working lights (a nav light's blink, emergency red, sparks), picked from each wreck's seed.").defineInRange("litShare", 0.25, 0.0, 1.0);
        RELIC_GRAVEYARD_SHARE = BUILDER.comment("The share of wreck regions far enough out that hold a graveyard, a lost fleet's hulls round its flagship, in place of a lone wreck: about one in 40.").defineInRange("graveyardShare", 0.025, 0.0, 1.0);
        RELIC_GRAVEYARD_MIN_DISTANCE = BUILDER.comment("No graveyard lies nearer spawn than this, in blocks.").defineInRange("graveyardMinDistance", 20_000.0, 0.0, 1_000_000.0);
        BUILDER.pop();

        BUILDER.comment("Vessel thrusters and physics.").push("ships");
        toggle("chemicalThruster", "The Chemical Thruster pushes vessels.");
        CHEMICAL_THRUST = BUILDER.comment("Force of a Chemical Thruster at full throttle, full spin (64 RPM) and a fuel of thrust 1.")
                .defineInRange("chemicalThrust", 400.0, 0.0, 1_000_000.0);
        THRUSTER_STRESS = BUILDER.comment("Stress a Chemical Thruster needs, in SU per RPM.").defineInRange("thrusterStress", 8.0, 0.0, 1024.0);
        THRUSTER_TANK = BUILDER.comment("mB of fuel a Chemical Thruster holds.").defineInRange("thrusterTank", 4000, 1, 1_000_000);
        toggle("ionThruster", "The Ion Thruster pushes vessels.");
        ION_THRUST = BUILDER.comment("Force of an Ion Thruster at full throttle.").defineInRange("ionThrust", 60.0, 0.0, 1_000_000.0);
        ION_FE_PER_TICK = BUILDER.comment("Forge Energy per tick an Ion Thruster uses at full throttle.").defineInRange("ionFePerTick", 80, 0, 1_000_000);
        ION_FE_BUFFER = BUILDER.comment("Forge Energy an Ion Thruster can hold.").defineInRange("ionFeBuffer", 8000, 1, 100_000_000);
        ION_AIR_THRUST = BUILDER.comment("The share of its force an Ion Thruster keeps in full air (Sable's air pressure 1, a restored Ruined Earth), and of the energy it draws: all of it in space, and in between in thin air. Create Propulsion's thrusters keep a fifth at sea level.").defineInRange("ionAirThrust", 0.2, 0.0, 1.0);
        toggle("gyroscopeTurn", "A placed Reaction Wheel Gyroscope turns vessels.");
        GYRO_TURN = BUILDER.comment("Degrees per second squared one Reaction Wheel Gyroscope changes a very light vessel's spin by. It goes by the vessel's own inertia, so shape doesn't matter.").defineInRange("gyroTurn", 12.0, 0.0, 1000.0);
        GYRO_TURN_MASS = BUILDER.comment("The vessel mass at which a Reaction Wheel Gyroscope gives half of gyroTurn: heavier vessels want more of them.").defineInRange("gyroTurnMass", 1000.0, 1.0, 100_000_000.0);
        GYRO_FE_PER_TICK = BUILDER.comment("Forge Energy per tick a Reaction Wheel Gyroscope uses at full power.").defineInRange("gyroFePerTick", 20, 0, 1_000_000);
        GYRO_FE_BUFFER = BUILDER.comment("Forge Energy a Reaction Wheel Gyroscope can hold: at full power, gyroFeBuffer / gyroFePerTick / 20 seconds of turning.").defineInRange("gyroFeBuffer", 8000, 1, 100_000_000);
        HELM_KEY_RATE = BUILDER.comment("The fastest a held turn key spins a vessel at the Helm, in degrees per second, as the mouse's limit does.").defineInRange("helmKeyRate", 90.0, 1.0, 3600.0);
        toggle("bioEngine", "A placed Bio Engine pushes vessels on ruined Earth.");
        BIO_ENGINE_THRUST = BUILDER.comment("Force of a Bio Engine at full throttle on a fuel worth 1: twice a Chemical Thruster's, as a first guess.").defineInRange("bioEngineThrust", 800.0, 0.0, 1_000_000.0);
        AIRSHIP_PROPELLER_FACTOR = BUILDER.comment("An Airship Propeller's push and airflow, as a share of an Andesite Propeller's.").defineInRange("airshipPropellerFactor", 1.5, 0.0, 1000.0);
        AIRSHIP_PROPELLER_STRESS = BUILDER.comment("Stress an Airship Propeller puts on a shaft, per RPM.").defineInRange("airshipPropellerStress", 4.0, 0.0, 1000.0);
        BODY_PUSH_MASS = BUILDER.comment("What one unit of a body's mass counts for against a vessel's, whose mass goes by its blocks. 0 stops bodies pushing vessels.").defineInRange("bodyPushMass", 10.0, 0.0, 10_000.0);
        BODY_PUSH_MOST = BUILDER.comment("The most of the speed a body and a vessel closed at that one hit can give the vessel. Only light vessels reach it: it stops a hard landing throwing a balloon.").defineInRange("bodyPushMost", 0.25, 0.0, 1.0);
        BODY_PUSH_SPIN = BUILDER.comment("How much of a body's hit on a vessel acts where it lands, and so turns the vessel. The rest goes through the vessel's middle. 1 is all of it.").defineInRange("bodyPushSpin", 0.25, 0.0, 1.0);
        BODY_LAND_SPEED = BUILDER.comment("The slowest landing on a vessel's deck, in blocks a second, that wakes the vessel and pushes it, by the body's mass as a flying body's hit does. A jump in normal gravity lands at about 9. 0 stops landings pushing vessels.").defineInRange("bodyLandSpeed", 10.0, 0.0, 1000.0);
        MOB_PUSH_MASS = BUILDER.comment("What a mob weighs when it lands on a vessel's deck, for each block of its box's volume (width x width x height), in the units of a body's mass: a cow is 1.1 blocks, about a Drone at 1.0. 0 stops mobs pushing vessels.").defineInRange("mobPushMass", 1.0, 0.0, 10_000.0);
        toggle("rcsPush", "A placed RCS Thruster pushes vessels.");
        RCS_THRUST = BUILDER.comment("Force of an RCS Thruster at full throttle.").defineInRange("rcsThrust", 40.0, 0.0, 1_000_000.0);
        RCS_FE_PER_TICK = BUILDER.comment("Forge Energy per tick an RCS Thruster uses at full throttle.").defineInRange("rcsFePerTick", 20, 0, 1_000_000);
        RCS_FE_BUFFER = BUILDER.comment("Forge Energy an RCS Thruster can hold.").defineInRange("rcsFeBuffer", 2000, 1, 100_000_000);
        BUILDER.pop();

        BUILDER.comment("Holo Projector.").push("holo");
        toggle("holoProjector", "The Replicator can make the Holo Projector.");
        HOLO_REFRESH_TICKS = BUILDER.comment("Ticks between refreshes of a projector showing a readout.").defineInRange("refreshTicks", 10, 1, 1200);
        HOLO_SOURCE_RANGE = BUILDER.comment("How far a readout looks for the machine it shows, in blocks.").defineInRange("sourceRange", 8, 1, 32);
        HOLO_MAP_RADIUS = BUILDER.comment("Blocks from the middle of a map hologram to its edge.").defineInRange("mapRadius", 64, 16, 256);
        HOLO_MAP_REFRESH_TICKS = BUILDER.comment("Ticks between new pictures of a map hologram.").defineInRange("mapRefreshTicks", 100, 20, 1200);
        BUILDER.pop();

        BUILDER.comment("Terraforming Spire.").push("terraform");
        SPIRE_PULSE_TICKS = BUILDER.comment("Ticks the Genesis Pulse takes to sweep from the tower to the far edge of its sector.")
                .defineInRange("pulseTicks", 300, 1, 24_000);
        SPIRE_CATALYSTS = BUILDER.comment("Items from #void_reclaimer:spire/catalysts one pulse burns.").defineInRange("catalysts", 1, 0, 64);
        SPIRE_WATER = BUILDER.comment("Millibuckets of Purified Water one pulse burns.").defineInRange("water", 8_000, 0, 1_000_000);
        SPIRE_SLURRY = BUILDER.comment("Millibuckets of Bio-Nutrient Slurry one pulse burns.").defineInRange("slurry", 4_000, 0, 1_000_000);
        SPIRE_OXYGEN = BUILDER.comment("Millibuckets of oxygen (#void_reclaimer:spire/oxygen) one pulse burns.").defineInRange("oxygen", 8_000, 0, 1_000_000);
        SPIRE_TANK = BUILDER.comment("Size of each of the Spire's three tanks, in millibuckets.").defineInRange("tank", 16_000, 1, 1_000_000);
        SPIRE_CHARGE_TICKS = BUILDER.comment("Ticks a pulse charges for at 64 RPM, shorter when faster.").defineInRange("chargeTicks", 400, 1, 24_000);
        SPIRE_MIN_RPM = BUILDER.comment("Slowest shaft that charges a pulse.").defineInRange("minRpm", 32, 0, 256);
        SPIRE_STRESS = BUILDER.comment("Stress the Spire needs, in SU per RPM.").defineInRange("stress", 32.0, 0.0, 1024.0);
        BUILDER.pop();

        BUILDER.comment("Dyson Sphere.").push("dyson");
        DYSON_LATTICE_START = BUILDER.comment("Shell truss modules launched before the structural lattice (skybox tier 3) appears.")
                .defineInRange("latticeStart", com.voidreclaimer.dyson.DysonTiers.DEFAULT_LATTICE_START, 1L, 1_000_000_000L);
        DYSON_SHELL_TOTAL = BUILDER.comment("Shell truss modules that complete the sphere (skybox tier 4). Never below latticeStart.")
                .defineInRange("shellTotal", com.voidreclaimer.dyson.DysonTiers.DEFAULT_SHELL_TOTAL, 1L, 1_000_000_000L);
        // The owner's number (2026-12-06): about 10 hours of play, to be checked in a playtest.
        DYSON_SATELLITE_LIFE_TICKS = BUILDER.comment("Game ticks a launched swarm satellite lasts before it wears out (720,000 is 10 hours). The live count falls; the tier reached stays. 0: satellites never wear.")
                .defineInRange("satelliteLifeTicks", 720_000L, 0L, 1_000_000_000_000L);
        // The owner's numbers (2026-12-06, n1206f-swarm-dish-power): 2 FE a tick per light satellite at tier 1, x1.5 each tier above.
        DYSON_DISH_FE_PER_SATELLITE = BUILDER.comment("Forge Energy a tick each light swarm satellite beams down at Dyson tier 1, half as much again for each tier above (2, 3, 4.5, 6.75), shared evenly among the loaded Swarm Dishes that see the sun.")
                .defineInRange("dishFePerSatellite", 2.0, 0.0, 1_000_000.0);
        DYSON_DISH_BUFFER = BUILDER.comment("Forge Energy a Swarm Dish holds.")
                .defineInRange("dishBuffer", 20_000, 1, Integer.MAX_VALUE);
        // swarm-derelicts: placeholder numbers taken alone (the owner's row n1206g-swarm-derelicts said "some"), to check in a playtest.
        DYSON_DERELICT_SHARE = BUILDER.comment("The share of worn swarm satellites that drift down into deep space as derelicts to salvage, near a player there. 0: none do.")
                .defineInRange("derelictShare", 0.02, 0.0, 1.0);
        DYSON_DERELICTS_PER_WEAR = BUILDER.comment("The most derelicts one worn launch (a minute's launches) comes down as.")
                .defineInRange("derelictsPerWear", 1, 0, 64);
        // The owner's number (2026-12-06, n1206f-swarm-earth-speed): up to +50% at 500 light satellites.
        DYSON_EARTH_LIGHT_BONUS = BUILDER.comment("How much faster a Terraforming Spire charges and a Greenhouse works on Ruined Earth at 500 light swarm satellites (0.5 is +50%), rising evenly from none.")
                .defineInRange("earthLightBonus", 0.5, 0.0, 100.0);
        // The owner's numbers (2026-12-06, n1206f-swarm-bonus-numbers): at 500 live satellites, +25% solar and +16,384 blocks, even from 51.
        DYSON_SWARM_SOLAR_BONUS = BUILDER.comment("At 500 live swarm satellites, the share a Solar Core's charge gains on top of its Dyson tiers (0.25 is +25%), rising evenly from none at 51.")
                .defineInRange("swarmSolarBonus", 0.25, 0.0, 100.0);
        DYSON_SWARM_RANGE_BONUS = BUILDER.comment("At 500 live swarm satellites, the blocks every seat and relay reaches on top of its Dyson tiers, rising evenly from none at 51. A link still needs a Relay block.")
                .defineInRange("swarmRangeBonus", 16_384.0, 0.0, 100_000_000.0);
        // The owner's number (2026-12-06, n1206f-swarm-mapping-reach): 400 blocks per mapping satellite.
        DYSON_MAPPING_BLOCKS_PER_SATELLITE = BUILDER.comment("Blocks round the body each mapping swarm satellite lets the Signal Map show wrecks and black holes at; the map widens to it. 0: the swarm marks nothing.")
                .defineInRange("mappingBlocksPerSatellite", 400.0, 0.0, 1_000_000.0);
        BUILDER.pop();

        BUILDER.comment("Blueprint Printer.").push("blueprint");
        PRINTER_FE_PER_BLOCK = BUILDER.comment("Forge Energy the Blueprint Printer spends on each block it prints.").defineInRange("printerFePerBlock", 500, 0, 1_000_000);
        PRINTER_FE_BUFFER = BUILDER.comment("Forge Energy a Blueprint Printer holds.").defineInRange("printerFeBuffer", 20_000, 1, 100_000_000);
        PRINTER_RANGE = BUILDER.comment("How far from a Blueprint Printer it prints a cell, in blocks.").defineInRange("printerRange", 32.0, 1.0, 256.0);
        PRINTER_TICKS = BUILDER.comment("Ticks between two blocks a Blueprint Printer prints.").defineInRange("printerTicks", 4, 1, 1200);
        BUILDER.pop();

        BUILDER.comment("Jump Drive: how far a vessel jumps and what a jump costs.").push("jump");
        JUMP_LEAST_RANGE = BUILDER.comment("Blocks any jump may go, whatever the Dyson tier. Above it, a jump reaches as far as a Relay does at the Dyson tier reached.")
                .defineInRange("leastRange", 1_000.0, 0.0, 100_000_000.0);
        JUMP_FE_PER_MASS_BLOCK = BUILDER.comment("Forge Energy a jump costs for each unit of mass carried one block, the vessel's and that of every hull joined to it: 10,000 blocks for a mass of 100 is 1,000,000 at 1.")
                .defineInRange("fePerMassBlock", 1.0, 0.0, 1_000_000.0);
        JUMP_CHARGE_RATE = BUILDER.comment("Forge Energy a tick one Jump Drive takes at most. The drives on one vessel charge together.")
                .defineInRange("chargeRate", 200L, 1L, 1_000_000_000L);
        JUMP_BUFFER = BUILDER.comment("Forge Energy one Jump Drive holds. The drives on one vessel pool what they hold.")
                .defineInRange("buffer", 2_000_000L, 1L, 1_000_000_000_000L);
        JUMP_MOST_MARKS = BUILDER.comment("Waypoints one player may keep, each also a place their jump drives can jump to. A new one past the last is refused; marking a name again moves it.")
                .defineInRange("mostMarks", 32, 0, 1_000);
        JUMP_KNOWN_REACH = BUILDER.comment("How near, in blocks, a body of yours (you, or a shell of yours) must come to a station or a Relay for your jump drives to know it as a place.")
                .defineInRange("knownReach", 64.0, 0.0, 100_000.0);
        JUMP_SPOOL_TICKS = BUILDER.comment("Ticks a vessel spools before it jumps, while the far end loads. Its rules are looked at again as it spools.")
                .defineInRange("spoolTicks", 200, 0, 72_000);
        JUMP_FAR_END_TICKS = BUILDER.comment("Ticks past the spool a jump waits for the far end to load and show a clear spot, before it is refused.")
                .defineInRange("farEndTicks", 200, 0, 72_000);
        JUMP_CONFIRM_TICKS = BUILDER.comment("Ticks a pilot has to choose the same place again, once a jump asked whether to take a station along or to break a joint tied to the world.")
                .defineInRange("confirmTicks", 200, 20, 72_000);
        JUMP_FAR_CHUNKS = BUILDER.comment("Chunks each way round a jump's target kept loaded while it spools and just after it arrives: where a clear spot is looked for. A vessel that reaches further, with what is joined to it, keeps more, up to 8.")
                .defineInRange("farChunks", 3, 0, 8);
        JUMP_CLEAR_REACH = BUILDER.comment("Blocks round a jump's target a clear spot is looked for, in the chunks kept loaded there; none, and the jump is refused.")
                .defineInRange("clearReach", 256.0, 0.0, 4_096.0);
        JUMP_CLEAR_MARGIN = BUILDER.comment("Blocks of open space a jumping vessel needs round its hull where it arrives, clear of blocks and of other vessels.")
                .defineInRange("clearMargin", 8.0, 0.0, 256.0);
        BUILDER.pop();

        BUILDER.comment("CC: Tweaked programs drawing on their player's HUD through the HUD Link (the display API's \"hud\"), and in the world through the HUD Link Mk II (its \"world\"). Checked on the server.").push("cc");
        CC_HUD_LINES = BUILDER.comment("Text lines all of one player's computers may show on the HUD together.")
                .defineInRange("hudLines", 16, 0, 64);
        CC_HUD_GAUGES = BUILDER.comment("Gauges all of one player's computers may show on the HUD together.")
                .defineInRange("hudGauges", 8, 0, 32);
        CC_HUD_RATE = BUILDER.comment("Changes to the HUD one computer may make a second; a change past it is refused.")
                .defineInRange("hudRate", 10, 1, 100);
        CC_HUD_WAYPOINTS = BUILDER.comment("Waypoints all of one player's computers may keep together. They count toward jump.mostMarks too.")
                .defineInRange("hudWaypoints", 16, 0, 1_000);
        CC_AR_SHAPES = BUILDER.comment("Shapes one computer may draw in the world (the ar API) over all its groups.")
                .defineInRange("arShapes", 256, 0, ArLimits.MOST_SHAPES);
        CC_AR_TRIANGLES = BUILDER.comment("Triangles one computer's shapes may count together: a box, line or ghost block 12, an arrow 24, a cylinder 64, a sphere 192, text or a ghost item 2, a mesh its own.")
                .defineInRange("arTriangles", 8_192, 0, ArLimits.MOST_TRIANGLES);
        CC_AR_GROUPS = BUILDER.comment("Groups of shapes one computer may keep in the world.")
                .defineInRange("arGroups", 64, 0, ArLimits.MOST_GROUPS);
        CC_AR_RATE = BUILDER.comment("Changes to its shapes in the world one computer may make a second; a change past it is refused.")
                .defineInRange("arRate", 20, 1, 100);
        CC_AR_DISTANCE = BUILDER.comment("Blocks from the player past which a program's shapes in the world are not drawn.")
                .defineInRange("arDistance", 512, 16, 4_096);
        BUILDER.pop();
    }

    public static final ModConfigSpec SPEC = BUILDER.build();

    private Config() {}
}
