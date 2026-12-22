package com.voidreclaimer;

import java.util.List;
import net.neoforged.neoforge.common.ModConfigSpec;

/** Client-only presentation settings (motion effects, the HUD, sounds). Registered from {@link VoidReclaimerClient}. */
public final class ClientConfig {
    private static final ModConfigSpec.Builder BUILDER = new ModConfigSpec.Builder();

    public static final ModConfigSpec.EnumValue<com.voidreclaimer.client.hud.HudMode> HUD_MODE;
    public static final ModConfigSpec.EnumValue<com.voidreclaimer.client.hud.WorldMarks> WORLD_MARKS;
    public static final ModConfigSpec.BooleanValue SPECKS_ENABLED;
    public static final ModConfigSpec.DoubleValue SPECKS_DENSITY;
    public static final ModConfigSpec.BooleanValue SWAY_ENABLED;
    public static final ModConfigSpec.DoubleValue SWAY_STRENGTH;
    public static final ModConfigSpec.BooleanValue CRASH_SHAKE;
    public static final ModConfigSpec.DoubleValue CRASH_SHAKE_STRENGTH;
    public static final ModConfigSpec.DoubleValue THRUSTER_VOLUME;
    public static final ModConfigSpec.DoubleValue AMBIENCE_VOLUME;
    public static final ModConfigSpec.BooleanValue CLOUD_SCANNER;
    public static final ModConfigSpec.BooleanValue SIGNAL_MAP;
    public static final ModConfigSpec.BooleanValue PROSPECTOR_PING;
    public static final ModConfigSpec.DoubleValue HELM_LOW_SUPPLY;
    public static final ModConfigSpec.DoubleValue SIGNAL_WARN_BELOW;
    public static final ModConfigSpec.DoubleValue HELM_FAR_OUT_NOTE;
    public static final ModConfigSpec.DoubleValue HELM_FAR_OUT_WARNING;
    public static final ModConfigSpec.BooleanValue COCKPIT_CAMERA;
    public static final ModConfigSpec.IntValue BODY_MIN_LIGHT;
    public static final ModConfigSpec.BooleanValue PINNED_OBJECTIVE;
    public static final ModConfigSpec.BooleanValue RECIPE_TOASTS;
    public static final ModConfigSpec.BooleanValue SHIP_VIEW_ROLL;
    public static final ModConfigSpec.BooleanValue FREE_FLIGHT_TURN;
    public static final ModConfigSpec.BooleanValue CRAFT_MOUSE_TURN;
    public static final ModConfigSpec.DoubleValue ORBIT_SENSITIVITY;
    public static final ModConfigSpec.BooleanValue ORBIT_INVERT_Y;
    public static final ModConfigSpec.BooleanValue REDUCE_FLASHING;
    public static final ModConfigSpec.IntValue HUD_SCALE;
    public static final ModConfigSpec.ConfigValue<List<? extends String>> HUD_CLUSTER_SCALES;
    public static final ModConfigSpec.IntValue PLATE_OPACITY;
    public static final ModConfigSpec.IntValue SCREEN_OPACITY;
    public static final ModConfigSpec.ConfigValue<List<? extends String>> HIDDEN_LAYERS;
    public static final ModConfigSpec.BooleanValue GOGGLES_AT_HELM;
    public static final ModConfigSpec.BooleanValue KIT_VANILLA_SCREENS;
    public static final ModConfigSpec.BooleanValue BLACK_HOLE_FULL_LOOK;
    public static final ModConfigSpec.BooleanValue SPEED_LIMIT_NEAR_VESSELS;
    public static final ModConfigSpec.EnumValue<com.voidreclaimer.client.render.BlackHoleQuality> BLACK_HOLE_QUALITY;
    public static final ModConfigSpec.IntValue CAMERA_FEED_RATE;
    public static final ModConfigSpec.IntValue CAMERA_LIVE_FEEDS;
    public static final ModConfigSpec.IntValue CAMERA_FEEDS_PER_FRAME;

    static {
        BUILDER.comment("Sense of motion in deep space.").push("motion");
        SPECKS_ENABLED = BUILDER
                .comment("Faint space specks around the camera that stream past as you move (purely cosmetic, the same everywhere).")
                .define("specks", true);
        SPECKS_DENSITY = BUILDER.comment("Speck density multiplier.").defineInRange("specksDensity", 1.0, 0.1, 3.0);
        SWAY_ENABLED = BUILDER
                .comment("Slight camera tilt and lag when accelerating or braking. Some players find it uncomfortable.")
                .define("cameraSway", false);
        SWAY_STRENGTH = BUILDER.comment("Camera sway strength multiplier.").defineInRange("cameraSwayStrength", 1.0, 0.0, 3.0);
        CRASH_SHAKE = BUILDER
                .comment("A short camera shake when the vessel you are aboard crashes, harder the harder it hits. Some players find it uncomfortable.")
                .define("crashShake", true);
        CRASH_SHAKE_STRENGTH = BUILDER.comment("Crash shake strength multiplier: 0 turns it off, 2 is twice as strong.").defineInRange("crashShakeStrength", 1.0, 0.0, 2.0);
        BUILDER.pop();

        BUILDER.push("sensor");
        COCKPIT_CAMERA = BUILDER
                .comment("First person in a body with a cockpit: put the camera at the cockpit and hide the hand. Off keeps the player's eyes.")
                .define("cockpitCamera", true);
        CLOUD_SCANNER = BUILDER
                .comment("Dust Sensor scanner view: outline nearby dust clouds in the world (toggle in game with the scanner key).")
                .define("cloudScanner", true);
        SIGNAL_MAP = BUILDER
                .comment("Signal Mapper: show its map on the HUD (toggle in game with the signal map key).")
                .define("signalMap", true);
        SIGNAL_WARN_BELOW = BUILDER
                .comment("Remote link: the signal strength under which the HUD says SIGNAL WEAK, before the link is lost. 0 never warns.")
                .defineInRange("signalWarnBelow", 0.15, 0.0, 1.0);
        HELM_LOW_SUPPLY = BUILDER
                .comment("Helm HUD: the share of a vessel's energy or fuel under which its row turns amber and says LOW.")
                .defineInRange("helmLowSupply", 0.25, 0.0, 1.0);
        HELM_FAR_OUT_NOTE = BUILDER
                .comment("Helm HUD: how far from the world's centre, in blocks, the pilot's rows first say FAR OUT. Out there a vessel's place",
                        "is kept in steps of about 1/16 block, and the steps grow with the distance. 0 never shows it.")
                .defineInRange("helmFarOutNote", 1_000_000.0, 0.0, 30_000_000.0);
        HELM_FAR_OUT_WARNING = BUILDER
                .comment("Helm HUD: how far from the world's centre, in blocks, the row turns into the red TOO FAR OUT (steps of 1/4 block and more).",
                        "0 never shows it.")
                .defineInRange("helmFarOutWarning", 4_000_000.0, 0.0, 30_000_000.0);
        PROSPECTOR_PING = BUILDER
                .comment("Ore Prospector: ping faster as a vein comes closer.")
                .define("prospectorPing", true);
        BUILDER.pop();

        BUILDER.push("hud");
        PINNED_OBJECTIVE = BUILDER
                .comment("Show your next objective at the top left, under the dust meter: its name, how far you have come and a bar. The Codex's Journal lists the next three.")
                .define("pinnedObjective", true);
        RECIPE_TOASTS = BUILDER
                .comment("Show the game's own \"New Recipes Unlocked!\" toast when you pick up something a crafting table could use. Off by default: you build through the Replicator and the Fabricator, and the toast points at a recipe book you do not have.")
                .define("recipeToasts", false);
        REDUCE_FLASHING = BUILDER
                .comment("Steady warnings instead of blinking ones, and still static instead of crawling: the low health bar, the empty energy cells"
                        + " at low power, the lost signal's countdown, the static of a weak link or a storm, and a body's fast Running Lights (steps under a quarter second), which hold their brightest.")
                .define("reduceFlashing", false);
        HUD_SCALE = BUILDER
                .comment("Size of the HUD's top corners (the pinned objective at the top left, the signal bars and map at the top right), as the"
                        + " GUI scale they are drawn at, 1 to 6, whatever the GUI scale is. A corner grows only as far as its quarter of the screen."
                        + " Whole steps keep every pixel sharp. 0 follows the GUI scale. clusterScales can size each corner on its own.")
                .defineInRange("hudScale", 0, 0, 6);
        HUD_CLUSTER_SCALES = BUILDER
                .comment("Each HUD cluster's own size, as \"cluster=size\" with a size from 1 to 6 (the GUI scale it is drawn at): top_left, top_right,"
                        + " bottom_left (the body's cluster) and bottom_right (the vessel's). A cluster with none, or 0, keeps hudScale at the top"
                        + " and the GUI scale at the bottom. A bottom cluster grows only as far as its room beside the hotbar allows.")
                .defineListAllowEmpty("clusterScales", List.of(), () -> "", o -> o instanceof String);
        PLATE_OPACITY = BUILDER
                .comment("How solid the dim plates behind the HUD's groups of readings are, in percent from 0 (none) to 100 (solid), and the box behind"
                        + " the signal map and the planetary grid's backdrop. The bars, the icons, the text and the marks stay solid.")
                .defineInRange("plateOpacityPercent", 50, 0, 100);
        SCREEN_OPACITY = BUILDER
                .comment("How solid our screens' panels are, in percent from 0 (clear) to 100 (solid): the world shows through them, with no blur. The"
                        + " items, the text and the selection stay solid. Screens move to the see-through panels one at a time; the Replicator is the first.")
                .defineInRange("screenOpacityPercent", com.voidreclaimer.client.screen.ScreenOpacity.DEFAULT_PERCENT, 0, 100);
        HUD_MODE = BUILDER
                .comment("How much of the HUD shows, stepped by the HUD mode key (F6): FULL, NO_HINTS (the hint cards go), MINIMAL (the readings to fly by"
                        + " stay: the body's group, the bars, the vessel's lines, the warnings and the marks) or HIDDEN (every layer of this mod but the"
                        + " screen-edge effects). It adds to hiddenLayers.")
                .defineEnum("mode", com.voidreclaimer.client.hud.HudMode.FULL);
        WORLD_MARKS = BUILDER
                .comment("How the marks of things in the world show, stepped by the Cycle World Marks key: NAMES (the marks and their labels),"
                        + " PINS (the marks alone) or OFF (none). It adds to hiddenLayers and the mode.")
                .defineEnum("worldMarks", com.voidreclaimer.client.hud.WorldMarks.NAMES);
        HIDDEN_LAYERS = BUILDER
                .comment("HUD layers to hide, by id; a bare name is ours: dust_meter, toggle_icons, pinned_objective, top_centre, bottom_left, right_of_hotbar,"
                        + " pilot, prograde, docking, held_down, hint, link_static, g_force_edge, flight, falling, planetary_grid, rock_markers, signal_bars, signal_mapper,"
                        + " swarm_status, wreck_finder, black_hole_marks, discovery_marks, gravimeter, relic_scanner, ore_prospector, death_marker, way_home, station_markers,"
                        + " pinned_blocks, dust_sensor, orbit_burn, program_panels, boot. Others by full id, such as minecraft:experience_bar (the capacity bar).")
                .defineListAllowEmpty("hiddenLayers", List.of(), () -> "", o -> o instanceof String);
        GOGGLES_AT_HELM = BUILDER
                .comment("Show Create's goggles readout for the block looked at while seated at a Helm. Off hides it there, since its panel"
                        + " draws over the pilot's speed and exit rows; getting up brings it back either way.")
                .define("gogglesAtHelm", false);
        KIT_VANILLA_SCREENS = BUILDER
                .comment("Draw vanilla's container screens, and other mods' screens built on them, in this mod's look: a dark panel, a well at"
                        + " every slot and light labels. Off keeps vanilla's own art. A screen open when this changes follows it at once.")
                .define("kitVanillaScreens", true);
        BUILDER.pop();

        BUILDER.comment("The cameras: the view at a Helm, the mouse in flight and the orbit camera.").push("camera");
        SHIP_VIEW_ROLL = BUILDER
                .comment("At a Helm, roll the view with the vessel, so its deck stays level on screen as it banks. Off keeps the view upright"
                        + " while the vessel rolls around it.")
                .define("shipViewRoll", true);
        FREE_FLIGHT_TURN = BUILDER
                .comment("In flight, the mouse turns the body about its own axes, as in Space Engineers: the view always moves the way the"
                        + " mouse does on the rolled screen and can loop over the top, and turning while looking up or down rolls it. Off turns"
                        + " about the world's up: the view never rolls by itself, but stops at straight up and down.")
                .define("freeFlightTurn", true);
        CRAFT_MOUSE_TURN = BUILDER
                .comment("In a body that turns with its weight, as a Colossus does, the mouse turns the body itself, as in Space Engineers: the view stays"
                        + " fixed to the body and turns no faster than the body can, and mouse movement past that is dropped. Off lets the"
                        + " view turn freely, with the body following it at its own rate.")
                .define("craftMouseTurn", true);
        ORBIT_SENSITIVITY = BUILDER
                .comment("Orbit camera (the orbit key in third person): how fast the mouse swings the camera round the body, as a multiplier.")
                .defineInRange("orbitSensitivity", 1.0, 0.1, 3.0);
        ORBIT_INVERT_Y = BUILDER.comment("Orbit camera: swap the mouse's up and down.").define("orbitInvertY", false);
        BUILDER.pop();

        BUILDER.comment("Aids to flying a body.").push("flightAids");
        SPEED_LIMIT_NEAR_VESSELS = BUILDER
                .comment("Inside the bounds of the vessel or station the body last touched, thrust takes the body no faster than the world's "
                        + "interiorSpeedLimit from it, and a body arriving faster is braked down to it. The Speed Limit Near Vessels key switches "
                        + "this.")
                .define("speedLimitNearVessels", true);
        BUILDER.pop();

        BUILDER.push("body");
        BODY_MIN_LIGHT = BUILDER
                .comment("Lowest light level (0-15) a body is drawn with, so the dark textures read in deep space. 0 uses only the world light.")
                .defineInRange("minLight", 8, 0, 15);
        BUILDER.pop();

        // The owner's answer of 2026-11-28 (n1128q-bh4-config): an on/off for the full look and quality levels.
        BUILDER.comment("How black holes are drawn.").push("blackHoles");
        BLACK_HOLE_FULL_LOOK = BUILDER.comment("Draw the black holes biggest on screen with their full look: the accretion disk, its bent image and "
                        + "the matter falling in. Off, every black hole is a dark disc in a glowing ring at any distance.")
                .define("fullLook", true);
        BLACK_HOLE_QUALITY = BUILDER.comment("How much of the full look is drawn: HIGH up to four black holes at once with all their detail and "
                        + "infalling matter, MEDIUM two with half the detail and half the matter, LOW one with the least detail and none.")
                .defineEnum("quality", com.voidreclaimer.client.render.BlackHoleQuality.HIGH);
        BUILDER.pop();

        // The owner's calls (n1215m-cam-rate, cam-feedcap, 2026-12-16): five pictures a second, at most four live feeds, one drawn a frame.
        BUILDER.comment("Camera feeds: the live pictures of Hull Cameras on Video Screens your game draws.").push("cameraFeeds");
        CAMERA_FEED_RATE = BUILDER.comment("How many times a second each live camera picture is drawn again.")
                .defineInRange("feedRate", 5, 1, 20);
        CAMERA_LIVE_FEEDS = BUILDER.comment("The most cameras shown live at once, the nearest watched screens first; a screen past them shows its "
                        + "camera's SENSOR picture. 0 shows no live picture.")
                .defineInRange("liveFeeds", 4, 0, 16);
        CAMERA_FEEDS_PER_FRAME = BUILDER.comment("The most camera pictures drawn in one frame, so the live cameras take turns and no frame carries "
                        + "them all.")
                .defineInRange("feedsPerFrame", 1, 1, 4);
        BUILDER.pop();

        BUILDER.push("sound");
        THRUSTER_VOLUME = BUILDER.comment("Volume of the thruster and dampener loops.").defineInRange("thrusterVolume", 1.0, 0.0, 2.0);
        AMBIENCE_VOLUME = BUILDER.comment("Volume of the ambience heard through contact: a vessel's hum aboard, a wreck's electrics against its hull, "
                + "the rock shuddering as it is cut, a launch pad rumbling underfoot. 0 turns it off.").defineInRange("ambienceVolume", 1.0, 0.0, 2.0);
        BUILDER.pop();
    }

    public static final ModConfigSpec SPEC = BUILDER.build();

    private ClientConfig() {}
}
