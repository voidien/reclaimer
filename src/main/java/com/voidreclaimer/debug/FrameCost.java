package com.voidreclaimer.debug;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Consumer;

/**
 * Times our own client code over a number of frames, for {@code /vrclient framecost}: every render stage, HUD layer, block entity and
 * entity renderer, screen, camera and screen handler, client tick handler and common tick handler of ours that runs on the client,
 * each one's mean and worst microseconds a frame, its calls a frame and its share of the frame, the largest first. Read only: it changes
 * no save, sends nothing and changes no rule.
 *
 * <p>A covered path calls {@link #start()} first and {@link #end} last. With no measurement running, {@link #start()} reads one volatile
 * field and returns, and {@link #end} returns at once: nothing is timed and nothing is kept. Only the client's own thread is timed (the
 * one that renders and runs the client's ticks), so a handler that also runs on the integrated server's thread (ZeroGravity, VoidBoundary
 * and the other common tick handlers) is counted for the client only. A frame runs from one {@code RenderFrameEvent.Pre} to the next, so it holds the client ticks run before the next
 * frame is drawn: a tick handler's calls a frame are below 1 when the game draws more than 20 frames a second. Paths may run inside one
 * another (the body's layer inside the body), so each one's time includes those inside it, and "ours" counts only the outermost, never a
 * nanosecond twice. The client side lives in {@code client/debug/FrameCostClient}; this class has no game classes, so it is unit tested.
 */
public final class FrameCost {
    /** Frames a measurement runs when none are given: five seconds at 60 frames a second. */
    public static final int DEFAULT_FRAMES = 300;
    /** The most frames one measurement may run: a minute at 60 frames a second. */
    public static final int MAX_FRAMES = 3600;
    /** What {@link #start()} returns when nothing is timed. */
    static final long OFF = Long.MIN_VALUE;

    // Render stages (RenderLevelStageEvent), drawn in the world.
    public static final String AR_STAGE = "render/ar/ArRenderer stage";
    public static final String AR_PICK_TICK = "render/ar/ArPicker tick";
    /** The AR layers' meshes built again in a frame as their shapes changed, inside {@link #AR_STAGE} (the {@code ar-cache-rebuilds} PR). */
    public static final String AR_BUILD = "render/ar/ArRenderer builds in stage";
    /** Their uploads to the graphics card alone, inside {@link #AR_BUILD}: what a rebuild costs beyond writing the vertices. */
    public static final String AR_UPLOAD = "render/ar/ArRenderer uploads in stage";
    public static final String BLACK_HOLE_FAR_STAGE = "render/BlackHoleFar stage";
    public static final String CLOUD_SCANNER_STAGE = "render/CloudScannerRenderer stage";
    public static final String DEBUG_BLACK_HOLE_STAGE = "render/DebugBlackHole stage";
    public static final String RUNNER_BOT_STAGE = "render/RunnerBotRenderer stage";
    public static final String HELPER_LINKS_STAGE = "render/HelperLinksRenderer stage";
    public static final String CARVE_GHOST_STAGE = "render/CarveGhost stage";
    public static final String DOME_GHOST_STAGE = "render/DomeGhost stage";
    public static final String PLATE_SHAPE_GHOST_STAGE = "render/PlateShapeGhost stage";
    public static final String REPAIR_BAY_OUTLINE_STAGE = "render/RepairBayOutline stage";
    public static final String ORBIT_PATH_STAGE = "render/OrbitPathRenderer stage";
    public static final String DRIFT_LINE_STAGE = "render/DriftLineRenderer stage";
    public static final String RELIC_BEACON_STAGE = "render/RelicBeaconRenderer stage";
    public static final String SPACE_SPECKS_STAGE = "render/SpaceSpecksRenderer stage";
    public static final String LAUNCH_CLIMB_STAGE = "render/LaunchClimb stage";
    public static final String STATION_PREVIEW_STAGE = "render/StationPreviewRenderer stage";
    public static final String WEAR_GHOST_STAGE = "render/WearGhostRenderer stage";
    public static final String NANITE_STAGE = "input/ClientNaniteController stage";
    public static final String PHOTO_DEBUG_STAGE = "camera/PhotoDebug stage";
    /** The camera benchmark's frame start ({@code /vrclient camtest}): the three rows below run inside it, five times a second. */
    public static final String CAMERA_BENCH_FRAME_START = "render/camera/CameraBench frame start";
    /** Its real picture: a second render of the loaded world, 160 by 90, CPU time (the GPU's is in {@code camtest stats}). */
    public static final String CAMERA_BENCH_REAL = "render/camera/real";
    /** Its sensor picture: blocks, things and vessels projected as dots, drawn and uploaded. */
    public static final String CAMERA_BENCH_SENSOR = "render/camera/sensor";
    /** Its stylized sensor picture: a coarser sample as depth bands on scan lines, at half size. */
    public static final String CAMERA_BENCH_STYLIZED = "render/camera/stylized";
    /**
     * A real camera picture's fog at its range (the benchmark's {@code camtest range}, a ship camera's own range;
     * {@code client/render/camera/RealPicture}): checked each time the game sets up fog, once a frame and once a real picture.
     */
    public static final String CAMERA_FOG = "render/camera/RealPicture fog";
    /**
     * The ship cameras' feeds at the frame's start ({@code client/render/camera/CameraFeeds}, {@code cam-feeds}): which screens are
     * watched, which feeds are live under the cap, and the one feed drawn this frame; the row below runs inside it.
     */
    public static final String CAMERA_FEEDS_FRAME_START = "render/camera/CameraFeeds frame start";
    /** A live feed's picture: a second render of the loaded world from a Hull Camera, 160 by 90, CPU time; one a frame at most by default. */
    public static final String CAMERA_FEED = "render/camera/feed";
    /**
     * A ship camera's SENSOR picture ({@code cam-stylized}): its blocks, things and nearby vessels' own blocks sampled, drawn as depth
     * bands at 80 by 45 and uploaded, CPU time; one a frame at most, for a screen not fed live.
     */
    public static final String CAMERA_SENSOR = "render/camera/sensor feed";
    /**
     * The stages of one {@link #CAMERA_SENSOR} update, inside it ({@code sensor-feed-budget}): the world's blocks and things sampled, the
     * nearby vessels' own blocks, the picture drawn on the CPU, and its upload to the graphics card.
     */
    public static final String CAMERA_SENSOR_WORLD = "render/camera/sensor feed world";
    public static final String CAMERA_SENSOR_VESSELS = "render/camera/sensor feed vessels";
    public static final String CAMERA_SENSOR_DRAW = "render/camera/sensor feed draw";
    public static final String CAMERA_SENSOR_UPLOAD = "render/camera/sensor feed upload";

    // The skies (DimensionSpecialEffects).
    public static final String DEEP_SPACE_SKY = "render/DeepSpaceEffects sky";
    /**
     * The Dyson swarm and shell inside the deep-space sky, timed apart (inside {@link #DEEP_SPACE_SKY}), so their cost is one number in one
     * run rather than the sky line less the same line at tier 0 (n1202b-dyson-sky-own-line).
     */
    public static final String DYSON_SKY = "render/DysonSky in DeepSpaceEffects sky";
    public static final String RUINED_EARTH_SKY = "render/RuinedEarthEffects sky";
    /** The Dyson swarm and shell inside Ruined Earth's sky, timed apart to set against the deep-space sky (inside {@link #RUINED_EARTH_SKY}). */
    public static final String DYSON_EARTH_SKY = "render/DysonSky in RuinedEarthEffects sky";

    // Block entity renderers.
    public static final String AIRSHIP_PROPELLER = "render/AirshipPropellerRenderer";
    public static final String FLOATING_CLUTTER = "render/FloatingClutterRenderer";
    public static final String THRUSTER_PLUME = "render/ThrusterPlumeRenderer";
    public static final String GRAVITY_PREVIEW = "render/GravityPreviewRenderer";
    public static final String HELM = "render/HelmRenderer";
    public static final String HOLO_PROJECTOR = "render/holo/HoloProjectorRenderer";
    /** The ship holograms drawn from their meshes on the graphics card, after the block entities. */
    public static final String HOLO_GPU = "render/holo/HoloGpuDraws";
    public static final String ENGINE_BELL = "render/EngineBellRenderer";
    public static final String IRIS_HATCH = "render/IrisHatchRenderer";
    public static final String REGISTRY_PLATE = "render/RegistryPlateRenderer";
    public static final String LAUNCH_COMPLEX = "render/LaunchComplexRenderer";
    public static final String MACHINE_ROTOR = "render/MachineRotorRenderer";
    public static final String MONOLITH_GHOST = "render/MonolithGhostRenderer";
    public static final String HULL_LINK = "render/HullLinkRenderer";
    public static final String STORAGE_LABEL = "render/StorageLabelRenderer";
    public static final String SOLAR_WING = "render/SolarWingRenderer";
    public static final String SLIDING_HATCH = "render/SlidingHatchRenderer";
    public static final String HANGAR_DOOR = "render/HangarDoorRenderer";
    public static final String SPIRE_TOWER = "render/SpireTowerRenderer";
    public static final String SHELF = "render/ShelfRenderer";
    public static final String TABLE = "render/TableRenderer";
    public static final String SUIT_RACK = "render/SuitRackRenderer";
    public static final String VIDEO_SCREEN = "render/VideoScreenRenderer";
    public static final String POWERED_PRESS = "render/PoweredPressRenderer";
    public static final String RECYCLER = "render/RecyclerRenderer";

    // Entity renderers, the body and its layer.
    public static final String BODY_HOST = "render/body/BodyHostRenderer";
    public static final String BODY = "render/body/BodyRenderer";
    public static final String BODY_PARTS_LAYER = "render/body/BodyPartsLayer per bone";
    /** Body parts drawn from their meshes on the graphics card, once the entities are drawn (the dev switch {@code /vrclient bodygpu}). */
    public static final String BODY_GPU = "render/body/BodyGpuParts";
    public static final String BODY_PLAYER = "render/body/BodyRenderEvents player";
    public static final String BODY_CAMERA_DISTANCE = "render/body/BodyRenderEvents camera distance";
    public static final String CARGO_CRATE = "render/CargoCrateRenderer";
    public static final String DEBRIS_ROCK = "render/DebrisRockRenderer";
    public static final String HELPER_DRONE = "render/HelperDroneRenderer";
    public static final String HELD_BEFORE_LIVING = "hold/HeldClient before each living";
    public static final String HELD_AFTER_LIVING = "hold/HeldClient after each living";

    // The camera, fog and the hand.
    public static final String CAMERA_SETTLE_ANGLES = "camera/CameraSettle angles";
    public static final String FLIGHT_CAMERA_ANGLES = "camera/FlightCamera angles";
    public static final String HELD_CAMERA_ANGLES = "camera/HeldCamera angles";
    public static final String ORBIT_CAMERA_ANGLES = "camera/OrbitCamera angles";
    public static final String PHOTO_MODE_ANGLES = "camera/PhotoMode angles";
    public static final String SHIP_CAMERA_ANGLES = "camera/ShipCamera angles";
    public static final String CAMERA_SWAY_ANGLES = "render/CameraSway angles";
    public static final String ORBIT_CAMERA_TURN = "camera/OrbitCamera turn";
    public static final String PILOT_TURN = "input/ClientPilotController turn";
    public static final String PACE_FOV = "camera/PaceFov fov modifier";
    public static final String PHOTO_MODE_FOV = "camera/PhotoMode fov";
    public static final String HELM_VIEW_FOV = "camera/HelmView fov";
    public static final String HELM_VIEW_FOG = "camera/HelmView fog";
    public static final String HELM_VIEW_TICK = "camera/HelmView tick";
    public static final String HUD_FOV = "hud/HudFov fov";
    public static final String RUINED_EARTH_FOG_COLOUR = "render/RuinedEarthFog fog colour";
    public static final String RUINED_EARTH_FOG = "render/RuinedEarthFog fog";
    public static final String COCKPIT_HAND = "camera/FirstPersonCockpit hand";
    public static final String FIRST_PERSON_ARM = "render/FirstPersonArm";
    public static final String DEBUG_LOOK_FRAME_END = "camera/DebugLookClient frame end";
    public static final String PHOTO_SCRIPT_FRAME_END = "camera/PhotoScript frame end";
    public static final String FRAME_CLOCK_FRAME_START = "render/FrameClock frame start";

    // The HUD around its layers, and screens.
    public static final String HUD_KEEP_OUT_START = "hud/HudKeepOut hud start";
    public static final String MARK_LABELS_START = "hud/MarkLabels hud start";
    public static final String LAYER_CENSUS_END = "debug/LayerCensus hud end";
    public static final String LAYER_CENSUS_BEFORE_LAYER = "debug/LayerCensus before each layer";
    public static final String ACTION_BAR_BEFORE_LAYER = "hud/ActionBarClearance before each layer";
    public static final String ACTION_BAR_HUD_START = "hud/ActionBarClearance hud start";
    public static final String GOGGLES_CLAIM_BEFORE_LAYER = "hud/GogglesClaim before each layer";
    public static final String GOGGLES_CLAIM_AFTER_LAYER = "hud/GogglesClaim after each layer";
    public static final String GOGGLES_FIT_BEFORE_LAYER = "hud/GogglesFit before each layer";
    public static final String GOGGLES_FIT_AFTER_LAYER = "hud/GogglesFit after each layer";
    public static final String HIDDEN_LAYERS_BEFORE_LAYER = "hud/HiddenLayers before each layer";
    public static final String CHAT_CLEARANCE = "hud/ChatClearance chat";
    public static final String TOP_CENTRE_BOSS_BAR = "hud/TopCentreLayer boss bar";
    public static final String GOGGLES_CLAIM_TOOLTIP_COLOUR = "hud/GogglesClaim tooltip colour";
    public static final String TOOLTIP_WIDTH = "TooltipWidth tooltip";
    public static final String TANK_TOOLTIPS_TOOLTIP = "TankTooltips tooltip";
    public static final String ARCHIVE_TOOLTIPS_TOOLTIP = "ArchiveTooltips tooltip";
    public static final String KEPT_UNREAD_TOOLTIPS_TOOLTIP = "KeptUnreadTooltips tooltip";
    public static final String ISSUED_PART_TOOLTIPS_TOOLTIP = "IssuedPartTooltips tooltip";
    public static final String ORBITAL_COMPUTER_TOOLTIPS_TOOLTIP = "OrbitalComputerTooltips tooltip";
    public static final String BLOCK_ITEM_TOOLTIPS_TOOLTIP = "registry/BlockItemTooltips tooltip";
    public static final String MASS_TOOLTIPS_TOOLTIP = "MassTooltips tooltip";
    public static final String CLIENT_NANITE_CONTROLLER_TOOLTIP = "input/ClientNaniteController tooltip";
    public static final String GUI_DEBUG_SCREEN = "debug/GuiDebug screen";
    public static final String DEATH_SCREEN_CORES_SCREEN = "screen/DeathScreenCores screen";
    public static final String BODY_CONTAINER_BACKGROUND = "input/ClientBodyController container background";
    /** The give-only veil over a body's locked slots that still hold items, on a vanilla container screen in kit 3 (its foreground). */
    public static final String BODY_CONTAINER_FOREGROUND = "input/ClientBodyController container foreground";
    /**
     * Kit 3's panel and wells drawn in place of a vanilla container screen's background ({@code client/screen/VanillaKit}, the vanilla
     * screens restyle): every kit mixin's drawing is timed under it, so the restyle's cost is one row.
     */
    public static final String VANILLA_KIT = "screen/VanillaKit panel and wells";
    /**
     * A kitted vanilla screen's whole {@code renderLabels} with the label funnel on ({@code AbstractContainerScreenKitMixin}), vanilla's own
     * drawing of the labels included.
     */
    public static final String VANILLA_KIT_LABELS = "screen/VanillaKit labels";

    // Our screens: each one's whole render while it is open, the vanilla drawing it calls (background, slots, items) included.
    public static final String PHOTO_MODE_SCREEN = "camera/PhotoModeScreen render";
    public static final String ARTIFICIAL_MASS_SCREEN = "screen/ArtificialMassScreen render";
    public static final String REPAIR_BAY_SCREEN = "screen/RepairBayScreen render";
    public static final String ASSEMBLY_SCREEN = "screen/AssemblyScreen render";
    public static final String BACKUP_CORE_SCREEN = "screen/BackupCoreScreen render";
    public static final String BODY_INVENTORY_SCREEN = "screen/BodyInventoryScreen render";
    public static final String CONTROL_SCREEN = "screen/ControlScreen render";
    public static final String FABRICATOR_SCREEN = "screen/FabricatorScreen render";
    public static final String GRAVITY_GENERATOR_SCREEN = "screen/GravityGeneratorScreen render";
    public static final String JUMP_LIST_SCREEN = "screen/JumpListScreen render";
    public static final String HUD_SETTINGS_SCREEN = "screen/HudSettingsScreen render";
    public static final String WAKER_CONTROLLER_TICK = "input/ClientWakerController tick";
    public static final String RUNNER_SCREEN = "screen/RunnerScreen render";
    public static final String MATTER_EXTRACTOR_SCREEN = "screen/MatterExtractorScreen render";
    public static final String MODULE_WHEEL_SCREEN = "screen/ModuleWheelScreen render";
    public static final String MONOLITH_SCREEN = "screen/MonolithScreen render";
    public static final String PROBE_SCREEN = "screen/ProbeScreen render";
    public static final String REPLICATOR_SCREEN = "screen/ReplicatorScreen render";
    public static final String CARVE_WHEEL_SCREEN = "screen/CarveWheelScreen render";
    public static final String DOME_WHEEL_SCREEN = "screen/DomeWheelScreen render";
    public static final String VESSEL_LOG_SCREEN = "screen/VesselLogScreen render";
    public static final String TARGET_LABEL_SCREEN = "screen/TargetLabelScreen render";
    public static final String MARKING_WHEEL_SCREEN = "screen/MarkingWheelScreen render";
    public static final String SHAPE_WHEEL_SCREEN = "screen/ShapeWheelScreen render";
    public static final String SHELL_PICKER_SCREEN = "screen/ShellPickerScreen render";
    public static final String STATION_ANCHOR_SCREEN = "screen/StationAnchorScreen render";
    public static final String STATION_CORE_SCREEN = "screen/StationCoreScreen render";

    // Our screens' ticks (a container screen's containerTick), once a client tick while the screen is open: their buttons' state, their
    // own checks and whatever they look up for the next frame.
    public static final String PHOTO_MODE_SCREEN_TICK = "camera/PhotoModeScreen tick";
    public static final String BACKUP_CORE_SCREEN_TICK = "screen/BackupCoreScreen tick";
    public static final String CONTROL_SCREEN_TICK = "screen/ControlScreen tick";
    /** The test client's mute counting down (vrclient-mute). */
    public static final String MUTE_TICK = "debug/Mute tick";
    public static final String BODY_INVENTORY_SCREEN_TICK = "screen/BodyInventoryScreen container tick";
    public static final String FABRICATOR_SCREEN_TICK = "screen/FabricatorScreen container tick";
    public static final String MODULE_WHEEL_SCREEN_TICK = "screen/ModuleWheelScreen tick";
    public static final String PROBE_SCREEN_TICK = "screen/ProbeScreen container tick";
    public static final String REPLICATOR_SCREEN_TICK = "screen/ReplicatorScreen tick";
    public static final String CARVE_WHEEL_SCREEN_TICK = "screen/CarveWheelScreen tick";
    public static final String MARKING_WHEEL_SCREEN_TICK = "screen/MarkingWheelScreen tick";
    public static final String DOME_WHEEL_SCREEN_TICK = "screen/DomeWheelScreen tick";
    public static final String SHAPE_WHEEL_SCREEN_TICK = "screen/ShapeWheelScreen tick";
    public static final String SHELL_PICKER_SCREEN_TICK = "screen/ShellPickerScreen tick";
    /**
     * The Replicator's background call ({@code Screen.renderBackground}), timed inside {@link #REPLICATOR_SCREEN}'s render, so that row
     * includes it and "ours" counts it once. It is Kit's backdrop (no blur since the UI redo, row n1202k-ui-backdrop), and then
     * NeoForge's {@code ScreenEvent.BackgroundRendered}, so every mod's listener of that event runs in it: JEI draws its whole
     * ingredient-list overlay there on the Replicator (our JEI plugin gives it the screen). The one row of ours that is mostly not our
     * code: less {@link #REPLICATOR_BACKDROP}, what is left is those listeners. CPU time, as every row.
     */
    public static final String REPLICATOR_BACKGROUND =
            "screen/ReplicatorScreen background (Kit's backdrop, no blur, then every mod's BackgroundRendered listener, JEI's overlay)";
    /** Kit's backdrop behind the Replicator alone ({@code renderMenuBackground}: the light tint), inside {@link #REPLICATOR_BACKGROUND}. */
    public static final String REPLICATOR_BACKDROP = "screen/ReplicatorScreen backdrop (Kit's tint)";

    // Client ticks, and movement input (once a tick).
    public static final String RIDER_TICKS_TICK = "RiderTicks tick";
    public static final String ORBIT_CAMERA_TICK = "camera/OrbitCamera tick";
    public static final String PHOTO_DEBUG_TICK = "camera/PhotoDebug tick";
    public static final String PHOTO_MODE_TICK = "camera/PhotoMode tick";
    public static final String COMMAND_FILE_TICK = "debug/CommandFile tick";
    public static final String CONTROL_HISTORY_TICK = "debug/ControlHistoryClient tick";
    public static final String CAM_CHECK_TICK_START = "debug/CamCheck tick start";
    public static final String CAM_CHECK_TICK_END = "debug/CamCheck tick end";
    public static final String CAM_CHECK_STAGE = "debug/CamCheck stage";
    public static final String PLAYTEST_RECORDER_TICK = "debug/PlaytestRecorder tick";
    public static final String PLAYTEST_RECORDER_FRAME_END = "debug/PlaytestRecorder frame end";
    public static final String GRAVITY_OVERLAY_TICK = "debug/GravityOverlay tick";
    public static final String HOLD_LIFT_TICK = "debug/HoldLiftOverlay tick";
    public static final String TWIN_SHEET_TICK = "debug/TwinSheet tick";
    public static final String TWIN_SHEET_SCREEN = "debug/TwinSheet screen";
    public static final String REPLICATOR_LAG_TICK = "debug/ReplicatorLag tick";
    public static final String POSE_LAG_TICK = "debug/PoseLag tick";
    public static final String ACK_HOLD_TICK = "debug/AckHold tick";
    public static final String BOXED_IN_TICK = "hold/BoxedIn tick";
    public static final String HELD_CLIENT_TICK = "hold/HeldClient tick";
    public static final String HELD_STUCK_TICK = "hold/HeldStuck tick";
    public static final String BLACK_HOLE_MARK_TICK = "hud/BlackHoleMarkLayer tick";
    public static final String CONTACT_TARGET_TICK = "hud/ContactTarget tick";
    public static final String BALANCE_VIEW_TICK = "render/ar/BalanceView tick";
    public static final String BOOT_TICK = "hud/BootLayer tick";
    public static final String G_FORCE_HUD_TICK = "hud/GForceHudLine tick";
    public static final String CLOSING_ALARM_TICK = "hud/ClientClosing tick";
    public static final String RING_STOP_HUD_TICK = "hud/RingStopHudLine tick";
    public static final String ORE_PROSPECTOR_TICK = "hud/OreProspectorLayer tick";
    public static final String PER_TICK_TICK_START = "hud/PerTick tick start";
    public static final String RELIC_SCANNER_TICK = "hud/RelicScannerLayer tick";
    public static final String BODY_CONTROLLER_TICK = "input/ClientBodyController tick";
    public static final String FLIGHT_CONTROLLER_TICK = "input/ClientFlightController tick";
    public static final String FLIGHT_CONTROLLER_INPUT = "input/ClientFlightController movement input";
    public static final String FLIGHT_ROLL_TICK_START = "input/ClientFlightRoll tick start";
    public static final String FLIGHT_ROLL_TICK = "input/ClientFlightRoll tick";
    public static final String G_FORCE_TICK = "input/ClientGForce tick";
    public static final String CLIENT_NANITE_CONTROLLER_TICK = "input/ClientNaniteController tick";
    public static final String INVENTORY_CONTROLLER_TICK = "input/ClientInventoryController tick";
    public static final String LINK_CONTROLLER_TICK = "input/ClientLinkController tick";
    public static final String PILOT_TICK_START = "input/ClientPilotController tick start";
    public static final String PILOT_INPUT = "input/ClientPilotController movement input";
    public static final String REPLICATOR_CONTROLLER_TICK = "input/ClientReplicatorController tick";
    public static final String SENSOR_CONTROLLER_TICK = "input/ClientSensorController tick";
    public static final String HUD_MODES_TICK = "hud/HudModes tick";
    public static final String TETHER_CONTROLLER_TICK = "input/ClientTetherController tick";
    public static final String KEY_MOVES_TICK = "input/KeyMoves tick";
    public static final String ACID_DRIZZLE_TICK = "render/AcidDrizzleClient tick";
    public static final String ACID_DROP_TICK = "render/AcidDropParticle tick";
    public static final String CAMERA_SWAY_TICK = "render/CameraSway tick";
    public static final String DEATH_SCREEN_CORES_TICK = "screen/DeathScreenCores tick";
    public static final String FLIGHT_SOUNDS_TICK = "sound/FlightSounds tick";
    public static final String AMBIENCE_SOUNDS_TICK = "sound/AmbienceSounds tick";
    /** The entity tick of {@code space/ZeroGravity} on the client's own entities. */
    public static final String ZERO_GRAVITY = "space/ZeroGravity on the client";
    /** {@code space/ItemSleep}'s pass over the client's moving ships, waking the items they may reach. */
    public static final String ITEM_SLEEP_SHIPS = "space/ItemSleep ships on the client";

    // Common handlers of an entity, player or level tick (or a living thing's breath, once a tick), timed when they run on the client's
    // own thread: for the client's player, its entities and its level. Their calls on the integrated server's thread are not counted.
    public static final String DRILLING_ON_CLIENT = "asteroid/Drilling player tick on the client";
    public static final String DRILLING_BREAK_SPEED_ON_CLIENT = "asteroid/Drilling break speed on the client";
    public static final String DRILLING_HARVEST_CHECK_ON_CLIENT = "asteroid/Drilling harvest check on the client";
    public static final String MODULES_BREAK_SPEED_ON_CLIENT = "body/Modules break speed on the client";
    public static final String ZERO_G_MINING_BREAK_SPEED_ON_CLIENT = "space/ZeroGMining break speed on the client";
    public static final String HEAVY_SALVAGE_BREAK_SPEED_ON_CLIENT = "salvage/HeavySalvage break speed on the client";
    public static final String BLACK_HOLE_LOOSE_ON_CLIENT = "blackhole/BlackHoleLoose entity tick on the client";
    public static final String MATTER_EXTRACTORS_ON_CLIENT = "blackhole/MatterExtractors level tick on the client";
    public static final String BODY_HARM_BREATHE_ON_CLIENT = "body/BodyHarm breathe on the client";
    public static final String DUST_SPILLS_LEVEL_START_ON_CLIENT = "dust/DustSpills level tick start on the client";
    public static final String DUST_SPILLS_LEVEL_END_ON_CLIENT = "dust/DustSpills level tick end on the client";
    public static final String ENERGY_TICKER_ON_CLIENT = "energy/EnergyTicker player tick on the client";
    public static final String G_FORCE_METER_ON_CLIENT = "flight/GForceMeter entity tick on the client";
    public static final String SHIP_FRAME_ON_CLIENT = "flight/ShipFrame player tick on the client";
    public static final String HANDLING_EASE_ON_CLIENT = "flight/Handling rock raise ease on the client";
    public static final String HOLDS_ENTITY_TICK_ON_CLIENT = "space/hold/Holds entity tick on the client";
    /**
     * A held player's own move in its ship's frame ({@code space/hold/Holds.travel}), which its client runs from
     * {@code LivingEntityTravelMixin}; the server's held travel of mobs and shells is {@code debug tickcost}'s {@code TickCost.HELD_TRAVEL}.
     */
    public static final String HELD_TRAVEL_ON_CLIENT = "space/hold/Holds.travel on the client";
    public static final String VOID_BOUNDARY_ON_CLIENT = "space/VoidBoundary on the client";

    /** Every path timed by name, as the report names it; the HUD layers join them as they are registered ({@link #layer}). */
    public static final List<String> COVERED = List.of(
            AR_STAGE, AR_BUILD, AR_UPLOAD, AR_PICK_TICK, BLACK_HOLE_FAR_STAGE, CARVE_GHOST_STAGE, DOME_GHOST_STAGE, CLOUD_SCANNER_STAGE, DEBUG_BLACK_HOLE_STAGE, RUNNER_BOT_STAGE, HELPER_LINKS_STAGE, PLATE_SHAPE_GHOST_STAGE, REPAIR_BAY_OUTLINE_STAGE, ORBIT_PATH_STAGE, DRIFT_LINE_STAGE, RELIC_BEACON_STAGE, SPACE_SPECKS_STAGE,
            LAUNCH_CLIMB_STAGE, STATION_PREVIEW_STAGE, WEAR_GHOST_STAGE, NANITE_STAGE, PHOTO_DEBUG_STAGE,
            CAMERA_BENCH_FRAME_START, CAMERA_BENCH_REAL, CAMERA_BENCH_SENSOR, CAMERA_BENCH_STYLIZED, CAMERA_FOG,
            CAMERA_FEEDS_FRAME_START, CAMERA_FEED, CAMERA_SENSOR, CAMERA_SENSOR_WORLD, CAMERA_SENSOR_VESSELS, CAMERA_SENSOR_DRAW,
            CAMERA_SENSOR_UPLOAD,
            DEEP_SPACE_SKY, DYSON_SKY, RUINED_EARTH_SKY, DYSON_EARTH_SKY,
            AIRSHIP_PROPELLER, THRUSTER_PLUME, FLOATING_CLUTTER, GRAVITY_PREVIEW, HELM, HOLO_PROJECTOR, HOLO_GPU, ENGINE_BELL, IRIS_HATCH, REGISTRY_PLATE, LAUNCH_COMPLEX, MACHINE_ROTOR, MONOLITH_GHOST, HULL_LINK, STORAGE_LABEL,
            SLIDING_HATCH, HANGAR_DOOR, SOLAR_WING, SPIRE_TOWER, SHELF, TABLE, SUIT_RACK, VIDEO_SCREEN, POWERED_PRESS, RECYCLER,
            BODY_HOST, BODY, BODY_PARTS_LAYER, BODY_GPU, BODY_PLAYER, BODY_CAMERA_DISTANCE, CARGO_CRATE, DEBRIS_ROCK, HELPER_DRONE,
            HELD_BEFORE_LIVING, HELD_AFTER_LIVING,
            CAMERA_SETTLE_ANGLES, FLIGHT_CAMERA_ANGLES, HELD_CAMERA_ANGLES, ORBIT_CAMERA_ANGLES, PHOTO_MODE_ANGLES, SHIP_CAMERA_ANGLES,
            CAMERA_SWAY_ANGLES, ORBIT_CAMERA_TURN, PILOT_TURN, PACE_FOV, PHOTO_MODE_FOV, HELM_VIEW_FOV, HELM_VIEW_FOG, HELM_VIEW_TICK, HUD_FOV, RUINED_EARTH_FOG_COLOUR, RUINED_EARTH_FOG,
            COCKPIT_HAND, FIRST_PERSON_ARM, DEBUG_LOOK_FRAME_END, PHOTO_SCRIPT_FRAME_END, FRAME_CLOCK_FRAME_START,
            HUD_KEEP_OUT_START, MARK_LABELS_START, LAYER_CENSUS_END, LAYER_CENSUS_BEFORE_LAYER, ACTION_BAR_BEFORE_LAYER, ACTION_BAR_HUD_START,
            GOGGLES_CLAIM_BEFORE_LAYER, GOGGLES_CLAIM_AFTER_LAYER, GOGGLES_FIT_BEFORE_LAYER, GOGGLES_FIT_AFTER_LAYER,
            HIDDEN_LAYERS_BEFORE_LAYER, CHAT_CLEARANCE, TOP_CENTRE_BOSS_BAR, GOGGLES_CLAIM_TOOLTIP_COLOUR, TOOLTIP_WIDTH, GUI_DEBUG_SCREEN,
            TANK_TOOLTIPS_TOOLTIP, ARCHIVE_TOOLTIPS_TOOLTIP, KEPT_UNREAD_TOOLTIPS_TOOLTIP, ISSUED_PART_TOOLTIPS_TOOLTIP, ORBITAL_COMPUTER_TOOLTIPS_TOOLTIP, BLOCK_ITEM_TOOLTIPS_TOOLTIP, MASS_TOOLTIPS_TOOLTIP, CLIENT_NANITE_CONTROLLER_TOOLTIP,
            DEATH_SCREEN_CORES_SCREEN, BODY_CONTAINER_BACKGROUND, BODY_CONTAINER_FOREGROUND, VANILLA_KIT, VANILLA_KIT_LABELS,
            RIDER_TICKS_TICK, ORBIT_CAMERA_TICK, PHOTO_DEBUG_TICK, PHOTO_MODE_TICK, COMMAND_FILE_TICK, CONTROL_HISTORY_TICK, CAM_CHECK_TICK_START, CAM_CHECK_TICK_END, CAM_CHECK_STAGE, PLAYTEST_RECORDER_TICK, PLAYTEST_RECORDER_FRAME_END, GRAVITY_OVERLAY_TICK, HOLD_LIFT_TICK, TWIN_SHEET_TICK, TWIN_SHEET_SCREEN, REPLICATOR_LAG_TICK, POSE_LAG_TICK, ACK_HOLD_TICK, BOXED_IN_TICK,
            HELD_CLIENT_TICK, HELD_STUCK_TICK, BLACK_HOLE_MARK_TICK, CONTACT_TARGET_TICK, BALANCE_VIEW_TICK, BOOT_TICK, G_FORCE_HUD_TICK, CLOSING_ALARM_TICK, RING_STOP_HUD_TICK, ORE_PROSPECTOR_TICK, PER_TICK_TICK_START,
            RELIC_SCANNER_TICK, BODY_CONTROLLER_TICK, FLIGHT_CONTROLLER_TICK, FLIGHT_CONTROLLER_INPUT, FLIGHT_ROLL_TICK_START,
            FLIGHT_ROLL_TICK, G_FORCE_TICK, CLIENT_NANITE_CONTROLLER_TICK, WAKER_CONTROLLER_TICK, INVENTORY_CONTROLLER_TICK, LINK_CONTROLLER_TICK, PILOT_TICK_START, PILOT_INPUT,
            REPLICATOR_CONTROLLER_TICK, SENSOR_CONTROLLER_TICK, HUD_MODES_TICK, TETHER_CONTROLLER_TICK, KEY_MOVES_TICK, ACID_DRIZZLE_TICK, ACID_DROP_TICK,
            CAMERA_SWAY_TICK, DEATH_SCREEN_CORES_TICK, FLIGHT_SOUNDS_TICK, AMBIENCE_SOUNDS_TICK, ZERO_GRAVITY, ITEM_SLEEP_SHIPS,
            PHOTO_MODE_SCREEN, ARTIFICIAL_MASS_SCREEN, ASSEMBLY_SCREEN, BACKUP_CORE_SCREEN, BODY_INVENTORY_SCREEN, CONTROL_SCREEN,
            FABRICATOR_SCREEN, GRAVITY_GENERATOR_SCREEN, HUD_SETTINGS_SCREEN, JUMP_LIST_SCREEN, RUNNER_SCREEN, MATTER_EXTRACTOR_SCREEN, MODULE_WHEEL_SCREEN, MONOLITH_SCREEN,
            PROBE_SCREEN, REPAIR_BAY_SCREEN, REPLICATOR_SCREEN, CARVE_WHEEL_SCREEN, DOME_WHEEL_SCREEN, TARGET_LABEL_SCREEN, VESSEL_LOG_SCREEN, MARKING_WHEEL_SCREEN, SHAPE_WHEEL_SCREEN, SHELL_PICKER_SCREEN, STATION_ANCHOR_SCREEN, STATION_CORE_SCREEN,
            PHOTO_MODE_SCREEN_TICK, BACKUP_CORE_SCREEN_TICK, CONTROL_SCREEN_TICK, MUTE_TICK, BODY_INVENTORY_SCREEN_TICK, FABRICATOR_SCREEN_TICK, MODULE_WHEEL_SCREEN_TICK,
            PROBE_SCREEN_TICK, REPLICATOR_SCREEN_TICK, CARVE_WHEEL_SCREEN_TICK, MARKING_WHEEL_SCREEN_TICK, DOME_WHEEL_SCREEN_TICK, SHAPE_WHEEL_SCREEN_TICK, SHELL_PICKER_SCREEN_TICK, REPLICATOR_BACKGROUND,
            REPLICATOR_BACKDROP,
            DRILLING_ON_CLIENT, BLACK_HOLE_LOOSE_ON_CLIENT, MATTER_EXTRACTORS_ON_CLIENT, BODY_HARM_BREATHE_ON_CLIENT,
            DUST_SPILLS_LEVEL_START_ON_CLIENT, DUST_SPILLS_LEVEL_END_ON_CLIENT, ENERGY_TICKER_ON_CLIENT, G_FORCE_METER_ON_CLIENT,
            SHIP_FRAME_ON_CLIENT, HANDLING_EASE_ON_CLIENT, HOLDS_ENTITY_TICK_ON_CLIENT, HELD_TRAVEL_ON_CLIENT, VOID_BOUNDARY_ON_CLIENT,
            DRILLING_BREAK_SPEED_ON_CLIENT, DRILLING_HARVEST_CHECK_ON_CLIENT, MODULES_BREAK_SPEED_ON_CLIENT, ZERO_G_MINING_BREAK_SPEED_ON_CLIENT, HEAVY_SALVAGE_BREAK_SPEED_ON_CLIENT);

    /** The HUD layers timed, by {@link #layer} name, in the order they were registered. */
    private static final List<String> LAYERS = new CopyOnWriteArrayList<>();

    /** A HUD layer's name in the report: {@code layer} and its id, e.g. "layer void_reclaimer:bottom_left". */
    public static String layer(String id) {
        String name = "layer " + id;
        if (!LAYERS.contains(name)) {
            LAYERS.add(name);
        }
        return name;
    }

    /** Every path covered: {@link #COVERED} and the HUD layers registered so far. */
    public static List<String> covered() {
        List<String> all = new ArrayList<>(COVERED);
        all.addAll(LAYERS);
        return all;
    }

    /**
     * One path's line: microseconds a frame, the mean over every frame measured and the worst single frame, its calls a frame, and its
     * mean as a share of the whole frame's mean (0 to 1).
     */
    public record Row(String name, double meanMicros, double worstMicros, double callsPerFrame, double share) {}

    /** The sums of one measurement, as pure numbers so the report can be unit tested. */
    public static final class Tally {
        /** For each path: {total nanos, nanos this frame, worst frame's nanos, calls}. */
        private final Map<String, long[]> paths = new HashMap<>();
        private int frames;
        private long frameTotal;
        private long frameWorst;
        private long renderTotal;
        private long renderWorst;
        /** The game's drawing of each frame, in nanoseconds, in order: the spread and the hitches a mean hides. */
        private final List<Long> renders = new ArrayList<>();
        private long oursTotal;
        private long oursThisFrame;
        private long oursWorst;

        /** {@code nanos} of one call of {@code path}. */
        public void add(String path, long nanos) {
            long[] sums = paths.computeIfAbsent(path, name -> new long[4]);
            sums[1] += nanos;
            sums[3]++;
        }

        /** {@code nanos} spent in our code with no other path of ours around it: counted once however many paths ran inside it. */
        public void addOurs(long nanos) {
            oursThisFrame += nanos;
        }

        /**
         * Closes a frame: each path's time in it joins its total and may be its worst. {@code frameNanos} is the whole frame's, from one
         * frame's start to the next; {@code renderNanos} is the part the game itself times as drawing it ({@code Minecraft.getFrameTimeNs}).
         */
        public void endFrame(long frameNanos, long renderNanos) {
            for (long[] sums : paths.values()) {
                sums[0] += sums[1];
                sums[2] = Math.max(sums[2], sums[1]);
                sums[1] = 0;
            }
            oursTotal += oursThisFrame;
            oursWorst = Math.max(oursWorst, oursThisFrame);
            oursThisFrame = 0;
            frames++;
            frameTotal += frameNanos;
            frameWorst = Math.max(frameWorst, frameNanos);
            renderTotal += renderNanos;
            renderWorst = Math.max(renderWorst, renderNanos);
            renders.add(renderNanos);
        }

        /** The {@code fraction} (0 to 1) point of the game's drawing of a frame, in nanoseconds, by nearest rank; 0 with no frames. */
        public long renderAt(double fraction) {
            if (renders.isEmpty()) {
                return 0L;
            }
            List<Long> sorted = new ArrayList<>(renders);
            sorted.sort(null);
            int rank = (int) Math.ceil(fraction * sorted.size());
            return sorted.get(Math.max(0, Math.min(sorted.size() - 1, rank - 1)));
        }

        /**
         * The file's last two lines (sable-ab-1217): the drawing's median and 99th percentile, with the frames that took over twice the
         * median, then every frame's drawing in microseconds, in order, so a run's hitches can be counted and two runs paired.
         */
        public List<String> spread() {
            long median = renderAt(0.5);
            long hitches = renders.stream().filter(nanos -> nanos > 2 * median).count();
            StringBuilder each = new StringBuilder("Each frame's drawing, µs, in order:");
            for (long nanos : renders) {
                each.append(' ').append(Math.round(nanos / 1.0E3));
            }
            return List.of(String.format(Locale.ROOT, "The game's drawing of a frame: %.2f ms median, %.2f ms at the 99th percentile, %d of %d frames"
                    + " over twice the median", median / 1.0E6, renderAt(0.99) / 1.0E6, hitches, renders.size()), each.toString());
        }

        public int frames() {
            return frames;
        }

        /** Our time a frame with nothing counted twice, in microseconds: the mean over every frame measured. */
        public double oursMeanMicros() {
            return oursTotal / 1.0E3 / Math.max(1, frames);
        }

        /** The whole frame's mean in nanoseconds. */
        private double frameMean() {
            return frameTotal / (double) Math.max(1, frames);
        }

        /** Every path that ran, the largest mean first, then the worst frame, then by name. */
        public List<Row> rows() {
            List<Row> rows = new ArrayList<>();
            int over = Math.max(1, frames);
            double frame = frameMean();
            paths.forEach((name, sums) -> rows.add(new Row(name, sums[0] / 1.0E3 / over, sums[2] / 1.0E3, sums[3] / (double) over,
                    frame > 0.0 ? sums[0] / (double) over / frame : 0.0)));
            rows.sort(Comparator.comparingDouble(Row::meanMicros).reversed().thenComparing(Comparator.comparingDouble(Row::worstMicros).reversed())
                    .thenComparing(Row::name));
            return rows;
        }

        /** The first line: the frames, the whole frame, the game's own drawing of it, and ours. */
        public String heading() {
            int over = Math.max(1, frames);
            double frame = frameMean();
            double perSecond = frameTotal > 0 ? frames * 1.0E9 / frameTotal : 0.0;
            double oursMean = oursTotal / (double) over;
            return String.format(Locale.ROOT, "Frame cost over %d frames (%.1f a second): the whole frame %.2f ms mean, %.2f ms worst; "
                            + "the game's drawing of it %.2f ms mean, %.2f ms worst; ours %.1f µs mean (%s of the frame), %.1f µs worst, in %d paths",
                    frames, perSecond, frame / 1.0E6, frameWorst / 1.0E6, renderTotal / 1.0E6 / over, renderWorst / 1.0E6, oursMean / 1.0E3,
                    percent(frame > 0.0 ? oursMean / frame : 0.0), oursWorst / 1.0E3, paths.size());
        }

        /** One path's line. */
        public static String line(Row row) {
            return String.format(Locale.ROOT, "%s: %.1f µs mean, %.1f µs worst, %.2f calls a frame, %s of the frame", row.name(), row.meanMicros(),
                    row.worstMicros(), row.callsPerFrame(), percent(row.share()));
        }

        /**
         * The report: the heading, the {@code most} largest paths (all of them when it is below 0), and the covered ones that did not run;
         * in the file (all paths) the drawing's {@link #spread} too.
         */
        public List<String> lines(Collection<String> covered, int most) {
            List<Row> rows = rows();
            List<String> out = new ArrayList<>();
            out.add(heading());
            int shown = most < 0 ? rows.size() : Math.min(most, rows.size());
            for (Row row : rows.subList(0, shown)) {
                out.add("  " + line(row));
            }
            if (shown < rows.size()) {
                out.add(String.format(Locale.ROOT, "  ... and %d more that ran", rows.size() - shown));
            }
            List<String> idle = new ArrayList<>();
            for (String name : covered) {
                if (!paths.containsKey(name)) {
                    idle.add(name);
                }
            }
            if (!idle.isEmpty()) {
                out.add(most < 0 ? "Not run in these frames (" + idle.size() + "): " + String.join(", ", idle)
                        : "Not run in these frames: " + idle.size() + " of the " + covered.size() + " covered");
            }
            if (most < 0 && !renders.isEmpty()) {
                out.addAll(spread());
            }
            return out;
        }

        private static String percent(double share) {
            return String.format(Locale.ROOT, share < 0.001 ? "%.3f%%" : "%.2f%%", share * 100.0);
        }
    }

    /** A measurement: on whose thread, for how many frames, where its report goes. */
    private static final class Run {
        final Thread thread;
        final int frames;
        final Consumer<Tally> report;
        final Tally tally = new Tally();
        /** When the frame being measured began, or 0 before the first. */
        long frameStart;
        /** Paths open now, and when the outermost began. */
        int depth;
        long outerStart;

        Run(Thread thread, int frames, Consumer<Tally> report) {
            this.thread = thread;
            this.frames = frames;
            this.report = report;
        }
    }

    /** The measurement being taken, or null; read by every covered path, so it is the only thing they touch when none runs. */
    private static volatile Run current;
    /** One asked for, which starts with the next frame. Client thread only. */
    private static Run pending;
    /** Calls timed since the game started, for the test that none are timed between measurements. */
    private static long timed;

    private FrameCost() {}

    /** The time to hand to {@link #end}, or {@link #OFF} when no measurement runs on this thread. */
    public static long start() {
        Run run = current;
        if (run == null || Thread.currentThread() != run.thread) {
            return OFF;
        }
        long now = System.nanoTime();
        if (run.depth++ == 0) {
            run.outerStart = now;
        }
        return now;
    }

    /** Adds the time since {@code started} to {@code path}'s, if {@link #start()} gave one. */
    public static void end(String path, long started) {
        if (started == OFF) {
            return;
        }
        Run run = current;
        if (run == null) {
            return;
        }
        long now = System.nanoTime();
        run.tally.add(path, now - started);
        timed++;
        if (run.depth > 0 && --run.depth == 0) {
            run.tally.addOurs(now - run.outerStart);
        }
    }

    /**
     * Starts a measurement of {@code frames} frames (clamped to 1 to {@link #MAX_FRAMES}) on the calling thread, from the next frame;
     * {@code report} gets its sums when it ends. Returns null, or why it can't start: only one runs at a time.
     */
    public static String begin(int frames, Consumer<Tally> report) {
        Run run = current != null ? current : pending;
        if (run != null) {
            return String.format(Locale.ROOT, "A frame cost measurement is already running: %d of %d frames left", run.frames - run.tally.frames(),
                    run.frames);
        }
        pending = new Run(Thread.currentThread(), Math.max(1, Math.min(MAX_FRAMES, frames)), report);
        return null;
    }

    /**
     * A frame begins, at {@code now} (nanoseconds); {@code lastRenderNanos} is the game's own time for drawing the frame before it. Closes
     * that frame, ends the measurement once it has its frames (handing its sums to its report) and starts one asked for. Called first
     * thing in every frame, on the client's thread.
     */
    public static void frame(long now, long lastRenderNanos) {
        Run run = current;
        if (run != null) {
            run.tally.endFrame(now - run.frameStart, lastRenderNanos);
            run.depth = 0;
            run.frameStart = now;
            if (run.tally.frames() >= run.frames) {
                current = null;
                run.report.accept(run.tally);
            }
        }
        if (current == null && pending != null && pending.thread == Thread.currentThread()) {
            current = pending;
            pending = null;
            current.frameStart = now;
        }
    }

    /** Drops a measurement asked for or running, unreported; returns whether there was one. */
    public static boolean cancel() {
        boolean had = current != null || pending != null;
        current = null;
        pending = null;
        return had;
    }

    /** Whether a measurement is asked for or running. */
    public static boolean running() {
        return current != null || pending != null;
    }

    /** Calls timed since the game started. */
    public static long timed() {
        return timed;
    }

    /**
     * Flywheel's backend as read at one moment: its id as Flywheel names it ({@code flywheel:indirect}, {@code flywheel:instancing},
     * {@code flywheel:off}), {@code null} when Flywheel is not loaded, and {@code on}, whether Flywheel says a backend that draws is in use.
     */
    public record FlywheelBackend(String id, boolean on) {
        /** Flywheel not loaded. */
        public static final FlywheelBackend ABSENT = new FlywheelBackend(null, false);
    }

    /**
     * The lines of the report file's head that say what draws the frame besides us: which of the performance mods every check runs with
     * ({@code expected}) are {@code loaded}, naming the missing ones too so an absent mod is never only a gap in a list, then
     * {@link #flywheelLine}. The client reads both and passes them in, so what the head says is tested here.
     */
    public static List<String> drawnBy(List<String> expected, List<String> loaded, FlywheelBackend atStart, FlywheelBackend atEnd) {
        List<String> present = expected.stream().filter(loaded::contains).toList();
        List<String> missing = expected.stream().filter(mod -> !loaded.contains(mod)).toList();
        String mods = "Performance mods loaded: " + (present.isEmpty() ? "none" : String.join(", ", present));
        if (!missing.isEmpty()) {
            mods += "; not loaded: " + String.join(", ", missing)
                    + (missing.contains("sodium") ? " (the client run unpacks it from its wrapper jar: unpackSodium, docs/toolchain.md)" : "");
        }
        return List.of(mods, flywheelLine(atStart, atEnd));
    }

    /**
     * The report file's line naming Flywheel's backend, read when the measurement starts and again when the report is written, with both
     * when they differ. Only our own code is timed, so Create's own kinetic renderers are never a path here under any backend: they count
     * in the frame's whole time. With a backend that draws, our machine rotors are drawn by their Flywheel visual wherever Flywheel can
     * draw (not in a level it does not support, nor a Ponder scene, where {@code render/MachineRotorRenderer} still draws and is timed),
     * and its draw calls and uploads run on the client's thread inside Flywheel's own hooks, so they also count only in the whole frame;
     * the propeller's renderer still runs and is timed, but its blades move to the visual. With it off, or Flywheel not loaded, our
     * renderers draw them and are timed.
     */
    public static String flywheelLine(FlywheelBackend atStart, FlywheelBackend atEnd) {
        if (!Objects.equals(atStart.id(), atEnd.id()) || atStart.on() != atEnd.on()) {
            return "Flywheel backend: " + named(atStart) + " at the run's start, " + named(atEnd) + " at its end (switched during the run,"
                    + " so the rows of our machine rotors and the propeller cover only part of it)";
        }
        if (atEnd.id() == null) {
            return "Flywheel backend: not loaded (our machine rotors and the propeller are drawn by their renderers, timed here;"
                    + " Create's own kinetics count only in the whole frame)";
        }
        return atEnd.on()
                ? "Flywheel backend: " + atEnd.id() + ", at the run's start and end (where Flywheel draws them, our machine rotors and the"
                        + " propeller's blades are drawn by its visuals: their draw calls count in the frame's whole time, not as a path here;"
                        + " /flywheel backend flywheel:off to time our renderers)"
                : "Flywheel backend: " + atEnd.id() + ", at the run's start and end (off: our machine rotors and the propeller are drawn"
                        + " by their renderers, timed here; Create's own kinetics count only in the whole frame)";
    }

    private static String named(FlywheelBackend backend) {
        return backend.id() == null ? "not loaded" : backend.id();
    }
}
