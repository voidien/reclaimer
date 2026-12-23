package com.voidreclaimer.registry;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.body.Bodies;
import com.voidreclaimer.body.BodyData;
import com.voidreclaimer.core.BackupCoreList;
import com.voidreclaimer.core.DeathMarker;
import com.voidreclaimer.tether.RecallState;
import com.voidreclaimer.tether.TetherData;
import com.voidreclaimer.dust.DustData;
import com.voidreclaimer.dust.DustFieldSeed;
import com.voidreclaimer.dust.SensorState;
import com.voidreclaimer.dust.StarterNebula;
import com.voidreclaimer.dyson.DysonSphereData;
import com.voidreclaimer.energy.EnergyData;
import com.voidreclaimer.flight.FlightInput;
import com.voidreclaimer.flight.FlightSettings;
import com.voidreclaimer.flight.FlightTracker;
import com.voidreclaimer.replicator.ReplicatorData;
import java.util.function.Supplier;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

public final class ModAttachments {
    public static final DeferredRegister<AttachmentType<?>> ATTACHMENT_TYPES =
            DeferredRegister.create(NeoForgeRegistries.ATTACHMENT_TYPES, VoidReclaimer.MOD_ID);

    /**
     * A held body's hold, saved with it (held bodies, plan step 1.9): written as the body saves, gone when it is let go. A body loaded
     * with one waits for its ship and is held again where its feet were on it ({@code space.hold.Holds}). Not kept on death, not synced.
     */
    public static final Supplier<AttachmentType<com.voidreclaimer.space.hold.SavedHold>> SAVED_HOLD = ATTACHMENT_TYPES.register("saved_hold",
            () -> AttachmentType.<com.voidreclaimer.space.hold.SavedHold>builder(() -> null).serialize(com.voidreclaimer.space.hold.SavedHold.CODEC).build());

    /** Per-player energy. Persisted, kept on death, and synced only to the owning player. */
    public static final Supplier<AttachmentType<EnergyData>> ENERGY = ATTACHMENT_TYPES.register("energy",
            () -> AttachmentType.builder(EnergyData::createDefault)
                    .serialize(EnergyData.CODEC)
                    .copyOnDeath()
                    .sync((holder, to) -> holder == to, EnergyData.STREAM_CODEC)
                    .build());

    /**
     * The body's last look at the sun, which its charging reads for a second ({@link com.voidreclaimer.energy.SunLook}). Transient,
     * neither saved nor synced: a body that loads or respawns looks on its first tick.
     */
    public static final Supplier<AttachmentType<com.voidreclaimer.energy.SunLook>> SUN_LOOK = ATTACHMENT_TYPES.register("sun_look",
            () -> AttachmentType.builder(() -> com.voidreclaimer.energy.SunLook.NONE).build());

    /**
     * The charge a body takes from a block with Forge Energy ({@link com.voidreclaimer.energy.BodyCharge}): not saved, and synced only to the
     * owning player, whose energy cells carry a mark while it lasts.
     */
    public static final Supplier<AttachmentType<com.voidreclaimer.energy.BodyCharge.Now>> BODY_CHARGE = ATTACHMENT_TYPES.register("body_charge",
            () -> AttachmentType.builder(() -> com.voidreclaimer.energy.BodyCharge.Now.NONE)
                    .sync((holder, to) -> holder == to, com.voidreclaimer.energy.BodyCharge.Now.STREAM_CODEC)
                    .build());

    /** Where a big body points while it flies, on the client that flies it. Not saved: a body that lands points at its view again. */
    public static final Supplier<AttachmentType<com.voidreclaimer.body.BodyTurning.State>> BODY_TURN = ATTACHMENT_TYPES.register("body_turn",
            () -> AttachmentType.builder(() -> com.voidreclaimer.body.BodyTurning.State.NONE).build());

    /**
     * Where the server last heard a big body points while it lags its view, and its view's flight roll while it doesn't, so the server's
     * boxes roll with it. Not saved. Synced to everyone but its own client, which flies it.
     */
    public static final Supplier<AttachmentType<com.voidreclaimer.body.BodyTurning.Heard>> BODY_HEARD = ATTACHMENT_TYPES.register("body_heard",
            () -> AttachmentType.builder(() -> com.voidreclaimer.body.BodyTurning.Heard.NONE)
                    .sync((holder, to) -> holder != to, com.voidreclaimer.body.BodyTurning.Heard.STREAM_CODEC)
                    .build());

    /** Per-player flight toggles. Persisted, kept on death, synced to the owning player. */
    public static final Supplier<AttachmentType<FlightSettings>> FLIGHT_SETTINGS = ATTACHMENT_TYPES.register("flight_settings",
            () -> AttachmentType.builder(() -> FlightSettings.DEFAULT)
                    .serialize(FlightSettings.CODEC)
                    .copyOnDeath()
                    .sync((holder, to) -> holder == to, FlightSettings.STREAM_CODEC)
                    .build());

    /**
     * Thruster keys currently held. Transient: the client sets it locally every tick and sends changes to the server
     * with {@link com.voidreclaimer.network.ThrustInputPayload}.
     */
    public static final Supplier<AttachmentType<FlightInput>> FLIGHT_INPUT = ATTACHMENT_TYPES.register("flight_input",
            () -> AttachmentType.builder(() -> FlightInput.NONE).build());

    /** Server-only, transient: what the last look of a player's Runner found, so that it is said once and its screen can show it. */
    public static final Supplier<AttachmentType<com.voidreclaimer.body.runner.RunnerStatus>> RUNNER_STATUS = ATTACHMENT_TYPES.register("runner_status",
            () -> AttachmentType.builder(() -> com.voidreclaimer.body.runner.RunnerStatus.IDLE).build());

    /** The reason to stand still a Runner last told its player, or idle for none ({@link com.voidreclaimer.body.runner.RunnerStatus#told}). Transient, and the server's alone. */
    public static final Supplier<AttachmentType<com.voidreclaimer.body.runner.RunnerStatus>> RUNNER_TOLD = ATTACHMENT_TYPES.register("runner_told",
            () -> AttachmentType.builder(() -> com.voidreclaimer.body.runner.RunnerStatus.IDLE).build());

    /** The parked body a player was just asked about scrapping ({@link com.voidreclaimer.link.ScrapAsk}). Transient, and the server's alone. */
    public static final Supplier<AttachmentType<com.voidreclaimer.link.ScrapAsk>> SCRAP_ASK = ATTACHMENT_TYPES.register("scrap_ask",
            () -> AttachmentType.builder(() -> com.voidreclaimer.link.ScrapAsk.NONE).build());
    /** Server-only, transient: whether a player holds the use key for its Waker, and what it charges ({@code body/waker/Wakers}). */
    public static final Supplier<AttachmentType<com.voidreclaimer.body.waker.WakerHold>> WAKER_HOLD = ATTACHMENT_TYPES.register("waker_hold",
            () -> AttachmentType.builder(() -> com.voidreclaimer.body.waker.WakerHold.NONE).build());
    /** Transient: when a player's Waker began to charge and stopped, for everyone who sees it, whose clients move the pack by it. */
    public static final Supplier<AttachmentType<com.voidreclaimer.body.waker.WakerCharge>> WAKER_CHARGE = ATTACHMENT_TYPES.register("waker_charge",
            () -> AttachmentType.builder(() -> com.voidreclaimer.body.waker.WakerCharge.NONE)
                    .sync(com.voidreclaimer.body.waker.WakerCharge.STREAM_CODEC)
                    .build());

    /**
     * The thruster keys others see a player firing ({@link com.voidreclaimer.flight.ShownThrust}): its direction keys while its thrusters
     * fire, else none. Transient: the server sets it each tick it changes, and it goes to everyone who can see the player but the player
     * itself, whose own keys are its own; their clients draw its trail and play its thruster sound from it.
     */
    public static final Supplier<AttachmentType<FlightInput>> SHOWN_THRUST = ATTACHMENT_TYPES.register("shown_thrust",
            () -> AttachmentType.builder(() -> FlightInput.NONE)
                    .sync(com.voidreclaimer.flight.ShownThrust::sendsTo, FlightInput.STREAM_CODEC)
                    .build());

    /**
     * A flying body's roll about its look, in degrees, positive to the right (held bodies, plan step 2.10; {@link
     * com.voidreclaimer.flight.FlightAttitude}). Transient, neither saved nor synced: flight runs on the client, which sets it from the roll
     * keys, and a big body's client tells the server its roll (body_heard), so the server's boxes roll with it. A turn the server gives the
     * look (a portal crossing's crew, {@code network.CrewTurnPayload}) is told to the client first, which turns the roll with it
     * ({@link com.voidreclaimer.flight.CarriedRoll}). Thrust goes along the rolled axes ({@link
     * com.voidreclaimer.flight.ThrusterFlight#attitude}).
     */
    public static final Supplier<AttachmentType<Float>> FLIGHT_ROLL = ATTACHMENT_TYPES.register("flight_roll",
            () -> AttachmentType.builder(() -> 0f).build());

    /**
     * Transient, client only: whether the mouse turns this big body itself, no faster than it can turn (client config
     * {@code camera.craftMouseTurn}, {@code client/input/ClientFlightRoll}), so its heading goes straight to its view with no easing
     * ({@link com.voidreclaimer.body.BodyTurning#turn}). Neither saved nor synced: the flying client turns the body and tells the server.
     */
    public static final Supplier<AttachmentType<Boolean>> DIRECT_TURN = ATTACHMENT_TYPES.register("direct_turn",
            () -> AttachmentType.builder(() -> false).build());

    /** Transient: how an Afterburner stands, synced to the owning player, whose top speed depends on it. */
    public static final Supplier<AttachmentType<com.voidreclaimer.flight.AfterburnerState>> AFTERBURNER = ATTACHMENT_TYPES.register("afterburner",
            () -> AttachmentType.builder(() -> com.voidreclaimer.flight.AfterburnerState.COLD)
                    .sync((holder, to) -> holder == to, com.voidreclaimer.flight.AfterburnerState.STREAM_CODEC)
                    .build());

    /**
     * Transient: the server's {@code helper.speed}, a drone body's top speed in blocks a tick, synced to the owning player so its client caps
     * flight alike ({@code flight.DroneSpeed}). 0 until the server sends it, which caps nothing.
     */
    public static final Supplier<AttachmentType<Float>> DRONE_SPEED = ATTACHMENT_TYPES.register("drone_speed",
            () -> AttachmentType.builder(() -> 0f)
                    .sync((holder, to) -> holder == to, net.minecraft.network.codec.ByteBufCodecs.FLOAT)
                    .build());

    /** Seconds left in the air filter a body is burning. Persisted and kept on death, as the body is, so a filter part used is not lost. */
    public static final Supplier<AttachmentType<Integer>> AIR_FILTER_SECONDS = ATTACHMENT_TYPES.register("air_filter_seconds",
            () -> AttachmentType.builder(() -> 0).serialize(com.mojang.serialization.Codec.INT).copyOnDeath().build());

    /** Transient, and each side's own: the ship a body flies relative to, worked out every tick. */
    public static final Supplier<AttachmentType<com.voidreclaimer.flight.ShipFrame>> SHIP_FRAME = ATTACHMENT_TYPES.register("ship_frame",
            () -> AttachmentType.builder(com.voidreclaimer.flight.ShipFrame::new).build());

    /** Server-only, transient: recent positions for the speed check. */
    public static final Supplier<AttachmentType<FlightTracker>> FLIGHT_TRACKER = ATTACHMENT_TYPES.register("flight_tracker",
            () -> AttachmentType.builder(FlightTracker::new).build());

    /** Server-only, transient: the G-force an entity feels (flight/GForceMeter). Never saved: the load cools in seconds. */
    public static final Supplier<AttachmentType<com.voidreclaimer.flight.GForceTrack>> G_FORCE = ATTACHMENT_TYPES.register("g_force",
            () -> AttachmentType.builder(com.voidreclaimer.flight.GForceTrack::new).build());

    /**
     * Dust the player has actually gathered (from clouds and by drilling), per kind, over the whole game. Milestones count this,
     * not the reserve, so a gift of starter dust or a refund never reaches them. Persisted, kept on death, server only.
     */
    public static final Supplier<AttachmentType<DustData>> DUST_COLLECTED = ATTACHMENT_TYPES.register("dust_collected",
            () -> AttachmentType.builder(() -> DustData.EMPTY)
                    .serialize(DustData.CODEC)
                    .copyOnDeath()
                    .build());

    /** Per-player dust reserve. Persisted, kept on death, synced to the owning player. */
    public static final Supplier<AttachmentType<DustData>> DUST = ATTACHMENT_TYPES.register("dust",
            () -> AttachmentType.builder(() -> DustData.EMPTY)
                    .serialize(DustData.CODEC)
                    .copyOnDeath()
                    .sync((holder, to) -> holder == to, DustData.STREAM_CODEC)
                    .build());

    /** Deep space level only: the dust field seed, synced to every client in that level. Recomputed on load. */
    public static final Supplier<AttachmentType<DustFieldSeed>> DUST_FIELD_SEED = ATTACHMENT_TYPES.register("dust_field_seed",
            () -> AttachmentType.builder(() -> new DustFieldSeed(0L))
                    .sync(DustFieldSeed.STREAM_CODEC)
                    .build());

    /**
     * Deep space level only: the world seed its asteroids come from, synced to every client in that level so both sides know where the
     * big rocks are and work out their gravity alike ({@code space.NaturalFields}). Not saved: set again on load.
     */
    public static final Supplier<AttachmentType<Long>> ASTEROID_SEED = ATTACHMENT_TYPES.register("asteroid_seed",
            () -> AttachmentType.builder(() -> 0L)
                    .sync(net.minecraft.network.codec.ByteBufCodecs.VAR_LONG)
                    .build());

    /**
     * The server tick of the last crash that hurt this body ({@code body.BodyCrash}), or {@code CrashRules.NEVER_HURT}: what the
     * {@code crashed} hint condition reads. Server only, not saved, not kept on death.
     */
    public static final Supplier<AttachmentType<Long>> LAST_HURT_BY_CRASH = ATTACHMENT_TYPES.register("last_hurt_by_crash",
            () -> AttachmentType.builder(() -> com.voidreclaimer.body.CrashRules.NEVER_HURT).build());

    /**
     * Deep space level only: how much is left of each big asteroid that has been mined, which scales its gravity
     * ({@code space.NaturalFields}). Saved with the level and synced to every client in it.
     */
    public static final Supplier<AttachmentType<com.voidreclaimer.space.RockWear>> ROCK_WEAR = ATTACHMENT_TYPES.register("rock_wear",
            () -> AttachmentType.builder(() -> com.voidreclaimer.space.RockWear.NONE)
                    .serialize(com.voidreclaimer.space.RockWear.CODEC)
                    .sync(com.voidreclaimer.space.RockWear.STREAM_CODEC)
                    .build());

    /** Deep space level only: whether this world has the starter nebula, fixed on first load. Saved, server-only. */
    public static final Supplier<AttachmentType<StarterNebula.Locked>> STARTER_NEBULA = ATTACHMENT_TYPES.register("starter_nebula",
            () -> AttachmentType.builder(() -> new StarterNebula.Locked(false))
                    .serialize(StarterNebula.Locked.CODEC)
                    .build());

    /** Deep space level only: Dyson Sphere progress. Saved with the level and synced to every client in it. */
    public static final Supplier<AttachmentType<DysonSphereData>> DYSON_SPHERE = ATTACHMENT_TYPES.register("dyson_sphere",
            () -> AttachmentType.builder(DysonSphereData::createDefault)
                    .serialize(DysonSphereData.CODEC)
                    .sync(DysonSphereData.STREAM_CODEC)
                    .build());

    /**
     * Ruined Earth only: a copy of deep space's {@link #DYSON_SPHERE}, kept by {@code dyson/EarthDysonSky} and synced to every client there,
     * so Earth's sky draws the swarm as it is now (the owner's answer n1208g-earth-sky-sync, 2026-12-08). Never saved: deep space keeps the
     * real numbers, and the copy is made again within a second of the level loading.
     */
    public static final Supplier<AttachmentType<DysonSphereData>> EARTH_DYSON_SKY = ATTACHMENT_TYPES.register("earth_dyson_sky",
            () -> AttachmentType.builder(DysonSphereData::createDefault)
                    .sync(DysonSphereData.STREAM_CODEC)
                    .build());

    /** Any level: its stations (names and world positions), refreshed by {@code Stations}; synced to every client in it. Saved with the level, so a
     * station whose chunk is unloaded stays on the list where it was last seen. */
    public static final Supplier<AttachmentType<com.voidreclaimer.station.StationList>> STATIONS = ATTACHMENT_TYPES.register("stations",
            () -> AttachmentType.builder(() -> com.voidreclaimer.station.StationList.EMPTY)
                    .serialize(com.voidreclaimer.station.StationList.CODEC)
                    .sync(com.voidreclaimer.station.StationList.STREAM_CODEC)
                    .build());

    /** A level's Climate Shield pylons, saved with it so that one in an unloaded chunk still counts. The server's alone. */
    public static final Supplier<AttachmentType<com.voidreclaimer.monolith.MonolithList>> PYLONS = ATTACHMENT_TYPES.register("pylons",
            () -> AttachmentType.builder(() -> com.voidreclaimer.monolith.MonolithList.EMPTY)
                    .serialize(com.voidreclaimer.monolith.MonolithList.CODEC)
                    .build());

    /** A level's Data Monoliths, saved with it so that an unloaded one still holds its sector. The server's alone. */
    /** The Charging Pads of a level with power, by their block. Not saved: each says so again when it loads. */
    public static final Supplier<AttachmentType<java.util.Map<net.minecraft.core.BlockPos, com.voidreclaimer.helper.ChargingPads.Seen>>> CHARGING_PADS = ATTACHMENT_TYPES.register("charging_pads",
            () -> AttachmentType.<java.util.Map<net.minecraft.core.BlockPos, com.voidreclaimer.helper.ChargingPads.Seen>>builder(() -> new java.util.HashMap<>()).build());

    /** The logs decoded so far, kept on Earth. */
    public static final Supplier<AttachmentType<com.voidreclaimer.relic.Archive>> ARCHIVE = ATTACHMENT_TYPES.register("archive",
            () -> AttachmentType.builder(() -> com.voidreclaimer.relic.Archive.EMPTY)
                    .serialize(com.voidreclaimer.relic.Archive.CODEC)
                    .build());
    /** The wrecks of a level that have gone dark. */
    /** Where a level's Cargo Crates were last seen. */
    public static final Supplier<AttachmentType<java.util.List<com.voidreclaimer.railgun.CrateList.Row>>> CARGO_CRATES = ATTACHMENT_TYPES.register("cargo_crates",
            () -> AttachmentType.<java.util.List<com.voidreclaimer.railgun.CrateList.Row>>builder(() -> java.util.List.of())
                    .serialize(com.voidreclaimer.railgun.CrateList.Row.CODEC.listOf())
                    .build());
    /** A level's dust spills: broken Dust Tanks' dust, let out where they stood, for a body to gather. */
    public static final Supplier<AttachmentType<java.util.List<com.voidreclaimer.dust.DustSpill>>> DUST_SPILLS = ATTACHMENT_TYPES.register("dust_spills",
            () -> AttachmentType.<java.util.List<com.voidreclaimer.dust.DustSpill>>builder(() -> java.util.List.of())
                    .serialize(com.voidreclaimer.dust.DustSpill.CODEC.listOf())
                    .build());
    /** A level's crates in flight, and those that have arrived and wait for a save. */
    public static final Supplier<AttachmentType<java.util.List<com.voidreclaimer.railgun.RailgunFlight>>> RAILGUN_FLIGHTS = ATTACHMENT_TYPES.register("railgun_flights",
            () -> AttachmentType.<java.util.List<com.voidreclaimer.railgun.RailgunFlight>>builder(() -> java.util.List.of())
                    .serialize(com.voidreclaimer.railgun.RailgunFlight.CODEC.listOf())
                    .build());
    /**
     * Deep space only: the Cargo Relays in orbit ({@code railgun/CargoRelays}), one row each, whichever world they serve. Saved, never synced;
     * a row that can't be read is kept as saved (extensibility rule 9).
     */
    public static final Supplier<AttachmentType<ModCodecs.Kept<com.voidreclaimer.railgun.CargoRelay>>> CARGO_RELAYS = ATTACHMENT_TYPES.register("cargo_relays",
            () -> AttachmentType.<ModCodecs.Kept<com.voidreclaimer.railgun.CargoRelay>>builder(ModCodecs.Kept::none)
                    .serialize(ModCodecs.keepingUnread(com.voidreclaimer.railgun.CargoRelay.CODEC, "a Cargo Relay"))
                    .build());
    /** A level's probes in flight, and those still holding the chunk they landed in. */
    public static final Supplier<AttachmentType<java.util.List<com.voidreclaimer.probe.ProbeFlight>>> PROBE_FLIGHTS = ATTACHMENT_TYPES.register("probe_flights",
            () -> AttachmentType.<java.util.List<com.voidreclaimer.probe.ProbeFlight>>builder(() -> java.util.List.of())
                    .serialize(com.voidreclaimer.probe.ProbeFlight.CODEC.listOf())
                    .build());
    /** What the showcase has built in this world (debug/showcase), on the deep space level. */
    public static final Supplier<AttachmentType<com.voidreclaimer.debug.showcase.ShowcaseState>> SHOWCASE = ATTACHMENT_TYPES.register("showcase",
            () -> AttachmentType.builder(() -> com.voidreclaimer.debug.showcase.ShowcaseState.EMPTY)
                    .serialize(com.voidreclaimer.debug.showcase.ShowcaseState.CODEC)
                    .build());
    /**
     * Deep space only: the derelict satellites that drifted down from the worn swarm and wait for their chunks to load before they are set
     * (swarm-derelicts, {@code dyson/SwarmDerelicts}). Server-only.
     */
    public static final Supplier<AttachmentType<com.voidreclaimer.dyson.DerelictsWaiting>> SWARM_DERELICTS = ATTACHMENT_TYPES.register("swarm_derelicts",
            () -> AttachmentType.builder(() -> com.voidreclaimer.dyson.DerelictsWaiting.NONE)
                    .serialize(com.voidreclaimer.dyson.DerelictsWaiting.CODEC)
                    .build());
    public static final Supplier<AttachmentType<com.voidreclaimer.relic.RelicsCleared>> RELICS_CLEARED = ATTACHMENT_TYPES.register("relics_cleared",
            () -> AttachmentType.builder(() -> com.voidreclaimer.relic.RelicsCleared.NONE)
                    .serialize(com.voidreclaimer.relic.RelicsCleared.CODEC)
                    .build());
    /** The wrecks that have been woken, by region (wreck-locked-room, {@code relic/WreckWake}). Server-only. */
    public static final Supplier<AttachmentType<com.voidreclaimer.relic.WrecksAwake>> WRECKS_AWAKE = ATTACHMENT_TYPES.register("wrecks_awake",
            () -> AttachmentType.builder(() -> com.voidreclaimer.relic.WrecksAwake.NONE)
                    .serialize(com.voidreclaimer.relic.WrecksAwake.CODEC)
                    .build());
    /** On a chunk: whether the lights of a woken wreck that belong in it have been hung ({@code relic/WokenLights}), so one taken down stays down. */
    public static final Supplier<AttachmentType<Boolean>> WOKEN_LIGHTS_HUNG = ATTACHMENT_TYPES.register("woken_lights_hung",
            () -> AttachmentType.builder(() -> false).serialize(com.mojang.serialization.Codec.BOOL).build());
    /** On a level, never saved: the chunks of woken wrecks that have loaded and are still to be looked at for lights. */
    public static final Supplier<AttachmentType<it.unimi.dsi.fastutil.longs.LongSet>> WOKEN_LIGHTS_DUE = ATTACHMENT_TYPES.register("woken_lights_due",
            () -> AttachmentType.<it.unimi.dsi.fastutil.longs.LongSet>builder(() -> new it.unimi.dsi.fastutil.longs.LongOpenHashSet()).build());
    public static final Supplier<AttachmentType<com.voidreclaimer.monolith.MonolithList>> MONOLITHS = ATTACHMENT_TYPES.register("monoliths",
            () -> AttachmentType.builder(() -> com.voidreclaimer.monolith.MonolithList.EMPTY)
                    .serialize(com.voidreclaimer.monolith.MonolithList.CODEC)
                    .build());
    /** Earth's: the assembled Spire towers in loaded chunks and whether each is at work (terraform/SpireList, UI 6.4). Not saved, not synced. */
    public static final Supplier<AttachmentType<com.voidreclaimer.terraform.SpireList>> SPIRES = ATTACHMENT_TYPES.register("spires",
            () -> AttachmentType.builder(() -> com.voidreclaimer.terraform.SpireList.EMPTY).build());
    /** Earth's: which Spire is pulsing over each sector (terraform/SpireClaims), so one in an unloaded chunk still holds it. Saved, not synced. */
    public static final Supplier<AttachmentType<com.voidreclaimer.terraform.SpireClaims>> SPIRE_CLAIMS = ATTACHMENT_TYPES.register("spire_claims",
            () -> AttachmentType.builder(() -> com.voidreclaimer.terraform.SpireClaims.EMPTY)
                    .serialize(com.voidreclaimer.terraform.SpireClaims.CODEC)
                    .build());

    /** The overworld's: dust owed to players by Fabricator jobs that couldn't give it back (fabricator/DustOwed). Saved, not synced. */
    public static final Supplier<AttachmentType<com.voidreclaimer.fabricator.DustOwed>> DUST_OWED = ATTACHMENT_TYPES.register("dust_owed",
            () -> AttachmentType.builder(() -> com.voidreclaimer.fabricator.DustOwed.EMPTY)
                    .serialize(com.voidreclaimer.fabricator.DustOwed.CODEC)
                    .build());

    /** The overworld's: what Station Anchors found while their owners were away, told at login (station/AnchorMissed). Saved, not synced. */
    public static final Supplier<AttachmentType<com.voidreclaimer.station.AnchorMissed>> ANCHOR_MISSED = ATTACHMENT_TYPES.register("anchor_missed",
            () -> AttachmentType.builder(() -> com.voidreclaimer.station.AnchorMissed.EMPTY)
                    .serialize(com.voidreclaimer.station.AnchorMissed.CODEC)
                    .build());

    /** A level's relays, saved with it so that an unloaded relay still counts. The server's alone. */
    public static final Supplier<AttachmentType<com.voidreclaimer.link.RelayList>> RELAYS = ATTACHMENT_TYPES.register("relays",
            () -> AttachmentType.builder(() -> com.voidreclaimer.link.RelayList.EMPTY)
                    .serialize(com.voidreclaimer.link.RelayList.CODEC)
                    .build());

    /** Any level: its Atmospheric Portal panes, kept by the pane block, so ships can be tested against portals. Saved, not synced. */
    public static final Supplier<AttachmentType<com.voidreclaimer.earth.PortalPanes>> PORTAL_PANES = ATTACHMENT_TYPES.register("portal_panes",
            () -> AttachmentType.builder(() -> com.voidreclaimer.earth.PortalPanes.NONE)
                    .serialize(com.voidreclaimer.earth.PortalPanes.CODEC)
                    .build());

    /** A level's weather. Saved with the level and synced to every client in it. */
    public static final Supplier<AttachmentType<com.voidreclaimer.weather.WeatherState>> WEATHER = ATTACHMENT_TYPES.register("weather",
            () -> AttachmentType.builder(() -> com.voidreclaimer.weather.WeatherState.NONE)
                    .serialize(com.voidreclaimer.weather.WeatherState.CODEC)
                    .sync(com.voidreclaimer.weather.WeatherState.STREAM_CODEC)
                    .build());

    /** A level's discoveries as its clients see them: the ones due soon and the runs under way (discovery-hud). Synced, never saved. */
    public static final Supplier<AttachmentType<com.voidreclaimer.discovery.DiscoverySky>> DISCOVERY_SKY = ATTACHMENT_TYPES.register("discovery_sky",
            () -> AttachmentType.builder(() -> com.voidreclaimer.discovery.DiscoverySky.NONE)
                    .sync(com.voidreclaimer.discovery.DiscoverySky.STREAM_CODEC)
                    .build());

    /** Per-player: the milestones whose reward was given (replicator/MilestoneRewards), so none is given twice. Saved, kept on death. */
    public static final Supplier<AttachmentType<com.voidreclaimer.replicator.MilestoneRewards>> MILESTONE_REWARDS = ATTACHMENT_TYPES.register("milestone_rewards",
            () -> AttachmentType.builder(() -> com.voidreclaimer.replicator.MilestoneRewards.NONE)
                    .serialize(com.voidreclaimer.replicator.MilestoneRewards.CODEC)
                    .copyOnDeath()
                    .build());

    /** Per-player: the kinds of discovery found (a comet, a rogue wreck...), for the milestone criterion {@code discovered}. Saved, kept on death. */
    public static final Supplier<AttachmentType<com.voidreclaimer.discovery.DiscoveryFinds>> DISCOVERY_FINDS = ATTACHMENT_TYPES.register("discovery_finds",
            () -> AttachmentType.builder(() -> com.voidreclaimer.discovery.DiscoveryFinds.NONE)
                    .serialize(com.voidreclaimer.discovery.DiscoveryFinds.CODEC)
                    .copyOnDeath()
                    .build());

    /** Ruined Earth level only: whether the Climate Shield is up. Saved with the level and synced to every client in it, for the sky. */
    public static final Supplier<AttachmentType<Boolean>> CLIMATE_SHIELD = ATTACHMENT_TYPES.register("climate_shield",
            () -> AttachmentType.builder(() -> false)
                    .serialize(com.mojang.serialization.Codec.BOOL)
                    .sync(net.minecraft.network.codec.ByteBufCodecs.BOOL)
                    .build());

    /** Ruined Earth level only: the game time the Climate Shield went up. The server's alone. */
    public static final Supplier<AttachmentType<Long>> CLIMATE_SHIELD_AT = ATTACHMENT_TYPES.register("climate_shield_at",
            () -> AttachmentType.builder(() -> 0L).serialize(com.mojang.serialization.Codec.LONG).build());

    /** Ruined Earth level only: which of the three skies is shown. Saved with the level and synced to every client in it. */
    public static final Supplier<AttachmentType<com.voidreclaimer.earth.SkyEra>> EARTH_SKY_ERA = ATTACHMENT_TYPES.register("earth_sky_era",
            () -> AttachmentType.builder(() -> com.voidreclaimer.earth.SkyEra.RUINED)
                    .serialize(com.voidreclaimer.earth.SkyEra.CODEC)
                    .sync(com.voidreclaimer.earth.SkyEra.STREAM_CODEC)
                    .build());

    /** Ruined Earth level only: which sectors are restored. Saved with the level and synced to every client in it. */
    public static final Supplier<AttachmentType<com.voidreclaimer.earth.SectorMap>> EARTH_SECTORS = ATTACHMENT_TYPES.register("earth_sectors",
            () -> AttachmentType.builder(() -> com.voidreclaimer.earth.SectorMap.NONE)
                    .serialize(com.voidreclaimer.earth.SectorMap.CODEC)
                    .sync(com.voidreclaimer.earth.SectorMap.STREAM_CODEC)
                    .build());

    /**
     * Ruined Earth level only: the return gate and where the way back leaves. Saved with the level, and synced to every client in it
     * for the way-home marker (UI 6.4c).
     */
    public static final Supplier<AttachmentType<com.voidreclaimer.earth.PortalLinks>> PORTAL_LINKS = ATTACHMENT_TYPES.register("portal_links",
            () -> AttachmentType.builder(() -> com.voidreclaimer.earth.PortalLinks.NONE)
                    .serialize(com.voidreclaimer.earth.PortalLinks.CODEC)
                    .sync(com.voidreclaimer.earth.PortalLinks.STREAM_CODEC)
                    .build());

    /** Server-only, transient: the keys a seated pilot holds (sent by the client when they change). */
    public static final Supplier<AttachmentType<com.voidreclaimer.ship.PilotInput>> PILOT_INPUT = ATTACHMENT_TYPES.register("pilot_input",
            () -> AttachmentType.builder(() -> com.voidreclaimer.ship.PilotInput.NONE).build());

    /** Server-only, transient: mouse movement at a Helm since the Helm last read it, sent by the client while steering. */
    public static final Supplier<AttachmentType<com.voidreclaimer.ship.PilotMouse>> PILOT_MOUSE = ATTACHMENT_TYPES.register("pilot_mouse",
            () -> AttachmentType.builder(() -> com.voidreclaimer.ship.PilotMouse.NONE).build());

    /** Server-only, transient: sensor pulse cooldown and the pending echo. */
    public static final Supplier<AttachmentType<SensorState>> SENSOR_STATE = ATTACHMENT_TYPES.register("sensor_state",
            () -> AttachmentType.builder(SensorState::new).build());

    /** Per-player Replicator queue, output buffer and milestones. Persisted, kept on death, synced to the owner. */
    public static final Supplier<AttachmentType<ReplicatorData>> REPLICATOR = ATTACHMENT_TYPES.register("replicator",
            () -> AttachmentType.builder(() -> ReplicatorData.EMPTY)
                    .serialize(ReplicatorData.CODEC)
                    .copyOnDeath()
                    .sync(new com.voidreclaimer.replicator.ReplicatorSync())
                    .build());

    /** Per-player tether: anchor, clip and recall state. Persisted, kept on death, synced to the owner. */
    public static final Supplier<AttachmentType<TetherData>> TETHER = ATTACHMENT_TYPES.register("tether",
            () -> AttachmentType.builder(() -> TetherData.NONE)
                    .serialize(TetherData.CODEC)
                    .copyOnDeath()
                    .sync((holder, to) -> holder == to, TetherData.STREAM_CODEC)
                    .build());

    /** Per-player hints seen (docs/design/ui.md, "Hints"). Persisted, kept on death, synced to the owner for the Logs. */
    public static final Supplier<AttachmentType<com.voidreclaimer.hint.HintData>> HINTS = ATTACHMENT_TYPES.register("hints",
            () -> AttachmentType.builder(() -> com.voidreclaimer.hint.HintData.EMPTY)
                    .serialize(com.voidreclaimer.hint.HintData.CODEC)
                    .copyOnDeath()
                    .sync((holder, to) -> holder == to, com.voidreclaimer.hint.HintData.STREAM_CODEC)
                    .build());

    /** Per-player systems that have come online, first time ever (body/OnlineSystems), for the Codex's Journal. Persisted, kept on death, synced to the owner. */
    public static final Supplier<AttachmentType<com.voidreclaimer.body.OnlineSystems>> ONLINE_SYSTEMS = ATTACHMENT_TYPES.register("online_systems",
            () -> AttachmentType.builder(() -> com.voidreclaimer.body.OnlineSystems.EMPTY)
                    .serialize(com.voidreclaimer.body.OnlineSystems.CODEC)
                    .copyOnDeath()
                    .sync((holder, to) -> holder == to, com.voidreclaimer.body.OnlineSystems.STREAM_CODEC)
                    .build());

    /** The Replicator designs unlocked but not yet shown in its list (replicator/NewDesigns). Persisted, kept on death, synced to the owner. */
    public static final Supplier<AttachmentType<com.voidreclaimer.replicator.NewDesigns>> NEW_DESIGNS = ATTACHMENT_TYPES.register("new_designs",
            () -> AttachmentType.builder(() -> com.voidreclaimer.replicator.NewDesigns.EMPTY)
                    .serialize(com.voidreclaimer.replicator.NewDesigns.CODEC)
                    .copyOnDeath()
                    .sync((holder, to) -> holder == to, com.voidreclaimer.replicator.NewDesigns.STREAM_CODEC)
                    .build());

    /** Server-only, transient: the hint card on show, so one shows at a time; a card lost to a logout isn't shown again. */
    public static final Supplier<AttachmentType<com.voidreclaimer.hint.Hints.Showing>> HINT_SHOWING = ATTACHMENT_TYPES.register("hint_showing",
            () -> AttachmentType.builder(() -> com.voidreclaimer.hint.Hints.Showing.NONE).build());

    /** Server-only, transient: recall key hold. */
    public static final Supplier<AttachmentType<RecallState>> RECALL_STATE = ATTACHMENT_TYPES.register("recall_state",
            () -> AttachmentType.builder(RecallState::new).build());

    /** Per-player Backup Cores and the death screen choice. Persisted, kept on death, synced to the owner. */
    public static final Supplier<AttachmentType<BackupCoreList>> BACKUP_CORES = ATTACHMENT_TYPES.register("backup_cores",
            () -> AttachmentType.builder(() -> BackupCoreList.EMPTY)
                    .serialize(BackupCoreList.CODEC)
                    .copyOnDeath()
                    .sync((holder, to) -> holder == to, BackupCoreList.STREAM_CODEC)
                    .build());

    /**
     * The overworld's one ledger of what happened to players while they were away, a section each for the Backup Cores that went
     * (core/CoresGone), the vessel they logged out aboard (blackhole/CrewAway) and the Uplink Seat they were linked from (link/SeatsAway)
     * and where their parked bodies have got to (link/BodiesAway); each read and dropped at that player's login (core/AwayLedger). Saved, not synced.
     */
    public static final Supplier<AttachmentType<com.voidreclaimer.core.AwayLedger>> AWAY_LEDGER = ATTACHMENT_TYPES.register("away_ledger",
            () -> AttachmentType.builder(() -> com.voidreclaimer.core.AwayLedger.EMPTY)
                    .serialize(com.voidreclaimer.core.AwayLedger.CODEC)
                    .build());

    /**
     * Old: kept registered only so a world saved before {@link #AWAY_LEDGER} still reads; its lines are moved into that ledger as the
     * server starts and it is removed (core/AwayLedger#moveOld). The overworld's: the places of Backup Cores that went while their owners
     * were away (core/CoresGone). Saved, not synced.
     */
    public static final Supplier<AttachmentType<com.voidreclaimer.core.CoresGone>> CORES_GONE = ATTACHMENT_TYPES.register("cores_gone",
            () -> AttachmentType.builder(() -> com.voidreclaimer.core.CoresGone.EMPTY)
                    .serialize(com.voidreclaimer.core.CoresGone.CODEC)
                    .build());

    /**
     * Old: kept registered only so a world saved before {@link #AWAY_LEDGER} still reads (moved in and removed as the server starts).
     * The overworld's: the players who logged out aboard a vessel, and whether a black hole took it while they were away; one whose vessel
     * was taken is taken at their next login (blackhole/CrewAway). Saved, not synced.
     */
    public static final Supplier<AttachmentType<com.voidreclaimer.blackhole.CrewAway>> CREW_AWAY = ATTACHMENT_TYPES.register("crew_away",
            () -> AttachmentType.builder(() -> com.voidreclaimer.blackhole.CrewAway.EMPTY)
                    .serialize(com.voidreclaimer.blackhole.CrewAway.CODEC)
                    .build());

    /**
     * Old: kept registered only so a world saved before {@link #AWAY_LEDGER} still reads (moved in and removed as the server starts).
     * The overworld's: the Uplink Seats players were linked from as they logged out, and whether a black hole took each while they were
     * away; a lost one marks the link's seat lost at their next login (link/SeatsAway). Saved, not synced.
     */
    public static final Supplier<AttachmentType<com.voidreclaimer.link.SeatsAway>> SEATS_AWAY = ATTACHMENT_TYPES.register("seats_away",
            () -> AttachmentType.builder(() -> com.voidreclaimer.link.SeatsAway.EMPTY)
                    .serialize(com.voidreclaimer.link.SeatsAway.CODEC)
                    .build());

    /** Per-player last death position, for the HUD marker. Persisted, kept on death, synced to the owner. */
    public static final Supplier<AttachmentType<DeathMarker>> DEATH_MARKER = ATTACHMENT_TYPES.register("death_marker",
            () -> AttachmentType.builder(() -> DeathMarker.NONE)
                    .serialize(DeathMarker.CODEC)
                    .copyOnDeath()
                    .sync((holder, to) -> holder == to, DeathMarker.STREAM_CODEC)
                    .build());

    /**
     * Per-player HUD marks ({@code marks/HudMarks}): the Control Panel's "show on HUD" pins, at most 16 that show, and the player's
     * waypoints ({@code marks/Waypoints}, the Jump Drive's marks among them since 2026-12-14), at most {@code jump.mostMarks}; an entry that
     * can't be read kept as saved. Persisted, kept on death, synced to the owner alone (the pins that show and the waypoints that can be
     * read, never the unread ones).
     */
    public static final Supplier<AttachmentType<com.voidreclaimer.marks.HudMarks>> HUD_MARKS = ATTACHMENT_TYPES.register("hud_marks",
            () -> AttachmentType.builder(() -> com.voidreclaimer.marks.HudMarks.NONE)
                    .serialize(com.voidreclaimer.marks.HudMarks.CODEC)
                    .copyOnDeath()
                    .sync((holder, to) -> holder == to, com.voidreclaimer.marks.HudMarks.STREAM_CODEC)
                    .build());

    /**
     * A player's camera panels pinned on walls with a Feed Card ({@code cam-card-wall}, ship cameras PR 10; {@code shipcam/WallPins}):
     * where each is, which way it faces, its camera and its vessel. A pin that can't be read is kept as saved. Persisted, kept on death,
     * synced to the owner alone: the panels are private.
     */
    public static final Supplier<AttachmentType<com.voidreclaimer.shipcam.WallPins>> WALL_PINS = ATTACHMENT_TYPES.register("wall_pins",
            () -> AttachmentType.builder(() -> com.voidreclaimer.shipcam.WallPins.NONE)
                    .serialize(com.voidreclaimer.shipcam.WallPins.CODEC)
                    .copyOnDeath()
                    .sync((holder, to) -> holder == to, com.voidreclaimer.shipcam.WallPins.STREAM_CODEC)
                    .build());

    /** Per-player modular body. Persisted, kept on death, synced to the owner and to players who see them. Defaults to the starter drone. */
    /** Where the player's mind is: holds the main body while it is in a shell, so it must outlive a death. Server only. */
    public static final Supplier<AttachmentType<com.voidreclaimer.link.LinkState>> LINK = ATTACHMENT_TYPES.register("link",
            () -> AttachmentType.builder(() -> com.voidreclaimer.link.LinkState.NONE)
                    .serialize(com.voidreclaimer.link.LinkState.CODEC)
                    .copyOnDeath()
                    .build());

    /**
     * The free HUD Link for a world from before it ({@link com.voidreclaimer.body.HudLinkGifts}): whether the first login since has looked
     * at the player, and whether a Link is owed for want of room. Saved, kept on death. Server only.
     */
    public static final Supplier<AttachmentType<com.voidreclaimer.body.HudLinkGift>> HUD_LINK_GIFT = ATTACHMENT_TYPES.register("hud_link_gift",
            () -> AttachmentType.builder(() -> com.voidreclaimer.body.HudLinkGift.NOT_LOOKED)
                    .serialize(com.voidreclaimer.body.HudLinkGift.CODEC)
                    .copyOnDeath()
                    .build());

    /** The machines whose screens this player may open from afar (`link/FarScreens`). Saved, kept on death. Server only. */
    public static final Supplier<AttachmentType<com.voidreclaimer.link.FarScreens>> FAR_SCREENS = ATTACHMENT_TYPES.register("far_screens",
            () -> AttachmentType.builder(() -> com.voidreclaimer.link.FarScreens.NONE)
                    .serialize(com.voidreclaimer.link.FarScreens.CODEC)
                    .copyOnDeath()
                    .build());

    /**
     * A block entity's stable id ({@code control/BlockIdentity}): given only the first time something keeps a reference to the block (a pin,
     * a far-list row), so that reference finds the block again after a ship is assembled or taken apart ({@code control/BlockFinder}).
     * Saved with the block entity, not synced. Ours and not api: addons should not rely on it. The default is never read (absent means
     * no id).
     */
    public static final Supplier<AttachmentType<java.util.UUID>> BLOCK_ID = ATTACHMENT_TYPES.register("block_id",
            () -> AttachmentType.<java.util.UUID>builder(() -> com.voidreclaimer.control.BlockIdentity.NONE)
                    .serialize(net.minecraft.core.UUIDUtil.CODEC)
                    .build());

    /**
     * The player who placed a CC computer's block ({@code compat/cc/ComputerPlacers}, the owner's answers {@code n1214e-q-cc-share-who}
     * and {@code n1214e-q-cc-placer-kinds}): set when a real player (never a fake one) places it, so a station's sharing list
     * changes only from a computer its builder or an operator placed. Saved with the block entity, not synced. Ours and not api. The
     * default is never read (absent means placed by nobody known).
     */
    public static final Supplier<AttachmentType<java.util.UUID>> COMPUTER_PLACER = ATTACHMENT_TYPES.register("computer_placer",
            () -> AttachmentType.<java.util.UUID>builder(() -> new java.util.UUID(0L, 0L))
                    .serialize(net.minecraft.core.UUIDUtil.CODEC)
                    .build());

    /**
     * The real player who last placed each turtle by hand, by its CC computer id ({@code compat/cc/TurtlePlacers}): on the overworld, saved
     * with it, not synced. A machine's placing takes a turtle's row away, so a turtle a Deployer placed counts as nobody at a station's
     * sharing list. Ours and not api. Holds no CC class.
     */
    public static final Supplier<AttachmentType<com.voidreclaimer.compat.cc.TurtlePlacers>> TURTLE_PLACERS = ATTACHMENT_TYPES.register("turtle_placers",
            () -> AttachmentType.builder(() -> com.voidreclaimer.compat.cc.TurtlePlacers.NONE)
                    .serialize(com.voidreclaimer.compat.cc.TurtlePlacers.CODEC)
                    .build());

    /**
     * The effects of the body the player wears that no mod can read now (a gone mod's), as saved: put on from a snapshot
     * ({@code BodySnapshot.applyTo}), they wait here and go with the body into its next snapshot, as a shell keeps them (extensibility rule
     * 9; the owner's answer of 2026-11-28, {@code n1128p-snapshot-unread-effects}). Saved, not kept on death: a death ends a body's effects,
     * these too. Absent when there are none. Server only.
     */
    public static final Supplier<AttachmentType<java.util.List<net.minecraft.nbt.CompoundTag>>> UNREAD_EFFECTS = ATTACHMENT_TYPES.register("unread_effects",
            () -> AttachmentType.<java.util.List<net.minecraft.nbt.CompoundTag>>builder(() -> java.util.List.of())
                    .serialize(net.minecraft.nbt.CompoundTag.CODEC.listOf())
                    .build());

    /**
     * Dust that waits in a body, a shell's, a wreck's or the one a player wears: what the reserve had no room for when its player climbed
     * out of it into one with less storage ({@code link.LeftDust}). Saved with the body, and kept on death with it (a new starter body takes
     * it off); absent when there is none, as in every save from before it. Server only.
     */
    public static final Supplier<AttachmentType<DustData>> LEFT_DUST = ATTACHMENT_TYPES.register("left_dust",
            () -> AttachmentType.builder(() -> DustData.EMPTY).serialize(DustData.CODEC).copyOnDeath().build());

    /**
     * The name a name tag gave the body the player wears while it stood parked, so it has it again when it is parked next
     * ({@code link.BodySnapshot}). Absent for a body with none. A parked body's own name is its entity's. Server only.
     */
    public static final Supplier<AttachmentType<net.minecraft.network.chat.Component>> BODY_NAME = ATTACHMENT_TYPES.register("body_name",
            () -> AttachmentType.<net.minecraft.network.chat.Component>builder(() -> net.minecraft.network.chat.Component.empty())
                    .serialize(net.minecraft.network.chat.ComponentSerialization.CODEC).copyOnDeath().build());

    /** How clean the link is, 1 with no static. For the HUD, and not saved: it is worked out again every second. */
    public static final Supplier<AttachmentType<Float>> LINK_SIGNAL = ATTACHMENT_TYPES.register("link_signal",
            () -> AttachmentType.builder(() -> 1f)
                    .sync((holder, to) -> holder == to, net.minecraft.network.codec.ByteBufCodecs.FLOAT)
                    .build());

    /** Seconds left of a lost signal before the player is pulled home, 0 with no drop coming. For the HUD and the check, and not saved. */
    public static final Supplier<AttachmentType<Integer>> LINK_LOSING = ATTACHMENT_TYPES.register("link_losing",
            () -> AttachmentType.builder(() -> 0)
                    .sync((holder, to) -> holder == to, net.minecraft.network.codec.ByteBufCodecs.VAR_INT)
                    .build());

    /**
     * What the lamp of a short-range Uplink a body wears shows ({@link com.voidreclaimer.link.UplinkLamp}): on a player, and on the body left
     * behind. Sent to everyone who sees the body, and only when it changes. Not saved: it is worked out again every second.
     */
    public static final Supplier<AttachmentType<Integer>> UPLINK_LAMP = ATTACHMENT_TYPES.register("uplink_lamp",
            () -> AttachmentType.builder(() -> com.voidreclaimer.link.UplinkLamp.DARK)
                    .sync((holder, to) -> true, net.minecraft.network.codec.ByteBufCodecs.VAR_INT)
                    .build());

    /** While in a shell, the main body's dust storage: the mind's dust stays with it, and the HUD needs this too. Negative when not linked. */
    public static final Supplier<AttachmentType<Float>> HOME_DUST_CAPACITY = ATTACHMENT_TYPES.register("home_dust_capacity",
            () -> AttachmentType.builder(() -> com.voidreclaimer.dust.DustData.NOT_LINKED)
                    .serialize(com.mojang.serialization.Codec.FLOAT)
                    .copyOnDeath()
                    .sync((holder, to) -> holder == to, net.minecraft.network.codec.ByteBufCodecs.FLOAT)
                    .build());

    /**
     * While in a shell, whether the main body waiting in the link can't be read (a gone mod's part, a damaged tag): the HUD says so until
     * it is mended ({@code link.HomeReadout}). Not saved: it is worked out again every second, and synced only to the owning player.
     */
    public static final Supplier<AttachmentType<Boolean>> HOME_UNREADABLE = ATTACHMENT_TYPES.register("home_unreadable",
            () -> AttachmentType.builder(() -> false)
                    .sync((holder, to) -> holder == to, net.minecraft.network.codec.ByteBufCodecs.BOOL)
                    .build());

    /** The main body's tag {@link #HOME_UNREADABLE} was last worked out for, so an unchanged tag is not read again. Not saved, not synced. */
    public static final Supplier<AttachmentType<com.voidreclaimer.link.HomeReadout.Read>> HOME_READ = ATTACHMENT_TYPES.register("home_read",
            () -> AttachmentType.builder(() -> com.voidreclaimer.link.HomeReadout.Read.NONE).build());

    /**
     * How many starter bodies the player has been issued since the first: raised each time the main body is wrecked and a new one
     * issued ({@code body.IssuedParts#issueStarter}). An issued part fits only a body of its own issue. Kept on death, and the owner's
     * client hears it, for the tooltip of a part from an old body.
     */
    public static final Supplier<AttachmentType<Integer>> STARTER_ISSUE = ATTACHMENT_TYPES.register("starter_issue",
            () -> AttachmentType.builder(() -> 0).serialize(com.mojang.serialization.Codec.INT).copyOnDeath()
                    .sync((holder, to) -> holder == to, net.minecraft.network.codec.ByteBufCodecs.VAR_INT)
                    .build());

    /**
     * The places a player's jump drives know by themselves (jump drive PR 2b, {@code ship/jump/JumpPlaces}): the places a body of theirs
     * has been near. The player's own marks are their waypoints ({@link #HUD_MARKS}) since 2026-12-14; a save from before keeps its marks
     * here only until they join the waypoints at the next login. Saved, and kept on death. Server only: the jump list is sent on its own.
     */
    public static final Supplier<AttachmentType<com.voidreclaimer.ship.jump.JumpPlaces>> JUMP_PLACES = ATTACHMENT_TYPES.register("jump_places",
            () -> AttachmentType.builder(() -> com.voidreclaimer.ship.jump.JumpPlaces.EMPTY)
                    .serialize(com.voidreclaimer.ship.jump.JumpPlaces.CODEC)
                    .copyOnDeath()
                    .build());

    public static final Supplier<AttachmentType<BodyData>> BODY = ATTACHMENT_TYPES.register("body",
            () -> AttachmentType.builder(() -> Bodies.starter())
                    .serialize(BodyData.CODEC)
                    .copyOnDeath()
                    // Everyone who can see the player gets the body, to draw it on the model.
                    .sync((holder, to) -> true, BodyData.STREAM_CODEC)
                    .build());

    /**
     * A level's test black hole ({@code debug/DebugAttractor}): none, or one point that pulls ships. Saved with the level, so an orbit
     * set up in the orbit scene survives a restart, until {@code debug attractor clear}. A list so the empty default needs no marker.
     */
    public static final Supplier<AttachmentType<java.util.List<com.voidreclaimer.debug.DebugAttractor.Attractor>>> DEBUG_ATTRACTOR = ATTACHMENT_TYPES.register("debug_attractor",
            () -> AttachmentType.<java.util.List<com.voidreclaimer.debug.DebugAttractor.Attractor>>builder(() -> java.util.List.of())
                    .serialize(com.voidreclaimer.debug.DebugAttractor.Attractor.CODEC.listOf())
                    .build());

    /**
     * Overworld only: the last id the world gave a Hull Camera ({@code shipcam/CameraIds}), 0 before the first. Saved with the level,
     * so no id is given twice, even after a restart. The server's alone.
     */
    public static final Supplier<AttachmentType<Integer>> CAMERA_IDS = ATTACHMENT_TYPES.register("camera_ids",
            () -> AttachmentType.builder(() -> 0).serialize(com.mojang.serialization.Codec.INT).build());

    private ModAttachments() {}
}
