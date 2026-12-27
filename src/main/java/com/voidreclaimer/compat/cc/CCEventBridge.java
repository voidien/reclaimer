package com.voidreclaimer.compat.cc;

import com.voidreclaimer.api.blockwear.BlockWearStage;
import com.voidreclaimer.api.event.BlackHoleFoundEvent;
import com.voidreclaimer.api.event.BlockWearEvent;
import com.voidreclaimer.api.event.FabricatorJobFinishedEvent;
import com.voidreclaimer.api.event.HelmAutopilotEndedEvent;
import com.voidreclaimer.api.event.HelmPilotEvent;
import com.voidreclaimer.api.event.MagClampEvent;
import com.voidreclaimer.api.event.MassDriverLaunchEvent;
import com.voidreclaimer.api.event.MonolithRaisedEvent;
import com.voidreclaimer.api.event.ProbeFiredEvent;
import com.voidreclaimer.api.event.PylonChargedEvent;
import com.voidreclaimer.api.event.RailgunArrivedEvent;
import com.voidreclaimer.api.event.RailgunFiredEvent;
import com.voidreclaimer.api.event.RelayPowerEvent;
import com.voidreclaimer.api.event.RockKeptEvent;
import com.voidreclaimer.api.event.SectorRestoredEvent;
import com.voidreclaimer.api.event.ShipCaughtUpEvent;
import com.voidreclaimer.api.event.ShipCrashEvent;
import com.voidreclaimer.api.event.ShipDockedEvent;
import com.voidreclaimer.api.event.ShipHitEvent;
import com.voidreclaimer.api.event.ShipJumpEvent;
import com.voidreclaimer.api.event.ShipRestedEvent;
import com.voidreclaimer.api.event.ShipResumeEvent;
import com.voidreclaimer.api.event.ShipUndockedEvent;
import com.voidreclaimer.api.event.SpaceWeatherEvent;
import com.voidreclaimer.api.event.VillageHouseBuiltEvent;
import com.voidreclaimer.api.event.VillageTributeEvent;
import com.voidreclaimer.api.event.VillagerArrivedEvent;
import com.voidreclaimer.blackhole.BlackHoleShips;
import com.voidreclaimer.compat.functions.LuaValues;
import com.voidreclaimer.ship.HelmBlockEntity;
import com.voidreclaimer.ship.Ships;
import com.voidreclaimer.ship.jump.JumpDriveBlockEntity;
import com.voidreclaimer.ship.motion.ShipCatchUp;
import com.voidreclaimer.space.OrbitPath;
import com.voidreclaimer.terraform.SpireBlockEntity;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import dev.ryanhcode.sable.sublevel.SubLevel;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.TickTask;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/**
 * Turns our own events ({@code api.event}) into CC events on the computers listening to the block each one names
 * ({@link ListeningComputers}), so a script waits with {@code os.pullEvent} instead of asking over and over. On the game bus only while
 * CC: Tweaked is loaded. Every event's name starts {@code vr_}; its values are listed in {@code docs/CC_PERIPHERALS.md}.
 */
public final class CCEventBridge {
    /**
     * A watch drone at a Charging Pad warns (the watch drone, PR 2): what it saw ({@code forming}, {@code warning}, {@code active},
     * {@code over} or {@code rocks}), the weather's id or nil, the seconds that go with it, and how many rocks are on course.
     */
    public static final String WATCH = "vr_watch";

    /** A Fabricator finished a job: the recipe's id, then what went into its output as a list of {name, count}. */
    public static final String FABRICATOR_DONE = "vr_fabricator_done";

    /** A Cargo Railgun fired: its Catcher's x, y and z, then how many stacks went. */
    public static final String RAILGUN_FIRED = "vr_railgun_fired";
    /** A crate ended its flight to a Railgun Catcher: whether the Catcher caught it, then the Cargo Relay it came through (an id), or nil. */
    public static final String RAILGUN_ARRIVED = "vr_railgun_arrived";

    /** A Cargo Relay will fail soon, told at its railgun and its Catcher: the relay's id, then the game ticks it has left. */
    public static final String RELAY_FAILING = "vr_relay_failing";

    /** A Probe Launcher fired: its target's x, y and z, then the payload as {name, count}. */
    public static final String PROBE_FIRED = "vr_probe_fired";
    /** A Launch Controller's mass driver fired: the payload as {name, count}, then the satellites and trusses it counted for. */
    public static final String LAUNCH = "vr_launch";

    /** A Climate Shield pylon is fully charged: no values. */
    public static final String PYLON_CHARGED = "vr_pylon_charged";

    /** A Data Monolith's shape was filled and it began to call villagers: no values. */
    public static final String MONOLITH_RAISED = "vr_monolith_raised";
    /** Villagers finished a house round a Data Monolith, a repair included: the house's corner x, y and z, then its design's id. */
    public static final String HOUSE_BUILT = "vr_house_built";
    /** A survivor came to a Data Monolith's village: no values. */
    public static final String VILLAGER_ARRIVED = "vr_villager_arrived";
    /** A village gave its tribute: the trust it was sized by, then the items as a list of {name, count}. */
    public static final String TRIBUTE = "vr_tribute";

    /** Weather is on its way to a Sky Sensor's dimension and its warning has begun: the weather's id. Not told for one a listener cancelled. */
    public static final String WEATHER_WARNING = "vr_weather_warning";
    /** The weather has started in the Sky Sensor's dimension: the weather's id. */
    public static final String WEATHER_STARTED = "vr_weather_started";
    /** The weather has ended in the Sky Sensor's dimension: the weather's id. */
    public static final String WEATHER_ENDED = "vr_weather_ended";

    /** A sector of ruined Earth was restored, told to every Terraforming Spire on the planet: the sector, then how many are restored now. */
    public static final String SECTOR_RESTORED = "vr_sector_restored";

    /**
     * A ship met the world's blocks or another ship at speed, told to every Helm on either ship: how fast they were closing, in blocks a
     * second, then the share of the stop this Helm's ship takes, 0 to 1.
     */
    public static final String SHIP_HIT = "vr_ship_hit";
    /**
     * What this Helm's vessel will meet along its motion (crash damage PR 5, {@code ship/ClosingWarning}): the seconds to impact, the
     * closing speed in blocks a second, and whether it would break blocks. Told only on a change ({@link ClosingTold}); -1, 0 and false
     * when nothing is ahead any more.
     */
    public static final String SHIP_CLOSING = "vr_ship_closing";
    /** A hit is breaking blocks of this Helm's ship: how fast the first of them was hit, in blocks a second. Once a tick for a ship. */
    public static final String SHIP_CRASH = "vr_ship_crash";
    /** This Helm's ship, which was moving, has come to rest: no values. */
    public static final String SHIP_RESTED = "vr_ship_rested";
    /** This Helm's ship came back, its chunks loaded again, and was given the speeds it went with: no values. */
    public static final String SHIP_RESUMED = "vr_ship_resumed";

    /** A player took this Helm's chair: their name. From now the Helm flies by their keys, and a script's input is not kept. */
    public static final String PILOT_SEATED = "vr_pilot_seated";
    /** The player who sat at this Helm is gone from its chair: their name. A script that wants the Helm sets its input again. */
    public static final String PILOT_LEFT = "vr_pilot_left";

    /**
     * A command this Helm's script gave its autopilot ended, whatever ended it: the command's name, then how it ended
     * ({@code "out_of_range"}, {@code "not_ready"}, {@code "cleared"}, {@code "pilot"} and the rest: {@code HelmAutopilotEndedEvent}'s reasons),
     * then the command's number (the one {@code getAutopilot()} read while it stood) and whether the Helm's own script caused the end
     * ({@code true} for a command it cleared or took the place of itself; n1116z-ap-command-serial and -self-flag).
     */
    public static final String AUTOPILOT_DONE = "vr_autopilot_done";
    /**
     * How long a {@code "docked"} end waits at the Helm's new place in the station for a computer to call {@code listen()} there, in
     * ticks: docking moves the vessel's computer with its Helm, and CC starts a moved computer again. Ten seconds covers a startup.
     */
    public static final int DOCKED_END_HELD_TICKS = 200;

    /**
     * A black hole was found for the first time, told to the listening Helms of the vessel its finder is aboard, and to no other (the
     * owner's answer of 2026-11-14): its middle's x, y and z, its kind's id, then how it was found ({@code BlackHoleFoundEvent}'s ways,
     * such as {@code "void_reclaimer:reached"}). A find with no finder, or by one aboard no vessel, is told to none.
     */
    public static final String BLACK_HOLE_FOUND = "vr_black_hole_found";
    /** A vessel came into orbit round a black hole, as the server judges it: its kind, its middle, and the orbit's closest and farthest pass and lap. */
    public static final String ORBIT_ENTERED = "vr_orbit_entered";
    /** A vessel's orbit round a black hole ended: why (a {@code ShipLeftOrbitEvent.Reason} in lower case), then as {@link #ORBIT_ENTERED}. */
    public static final String ORBIT_LEFT = "vr_orbit_left";
    /**
     * This Helm's vessel woke after time away and was moved on along its orbit round a black hole (the orbit catch-up): from x, y, z,
     * then to x, y, z, then the seconds of its orbit it was moved on by.
     */
    public static final String SHIP_CAUGHT_UP = "vr_ship_caught_up";
    /** How long {@link #SHIP_CAUGHT_UP} waits at a Helm: the vessel has just woken, and its computers are only starting. */
    public static final int CAUGHT_UP_HELD_TICKS = 200;

    /**
     * A Docking Clamp docked a ship. To a computer listening to the clamp: the ship's name, or an empty string for one never named. To a
     * computer listening to a Helm of the ship that docked, the one {@code getDockedTo()} reads: the station's name, or an empty string for
     * a station with none (n1116z-ap-docked-ship-events). The ship's computer starts again at the station, so the Helm's event waits for it
     * ({@link #DOCKED_END_HELD_TICKS}).
     */
    public static final String DOCKED = "vr_docked";
    /**
     * Told once to a computer that starts listening to a Helm whose ship a Docking Clamp already holds, when no {@link #DOCKED} was kept
     * for it: the station's name, then the clamp's middle in the world as x, y and z. A script that starts docked, or too late for the
     * dock's own event, learns where it is without asking {@code isDocked()} and looking for the clamp (n1116z-ap-docked-here).
     */
    public static final String DOCKED_HERE = "vr_docked_here";
    /**
     * A Docking Clamp let its ship go. To a computer listening to the clamp: the ship's name, or an empty string; not told for a clamp that
     * was broken, which has no computer left. To a computer listening to a Helm of the ship let go: the name of the station it left, or an
     * empty string, told when the clamp was broken as well. The computer starts again with the new ship, so the event waits for it
     * ({@link #DOCKED_END_HELD_TICKS}).
     */
    public static final String UNDOCKED = "vr_undocked";
    /** A hangar pad has parked a ship: told as {@link #DOCKED} is, to the pad and to the parked ship's Helms, in its place (n1224d-q-hangar-cc). */
    public static final String HANGAR_PARKED = "vr_hangar_parked";
    /** A hangar pad let its ship go: told as {@link #UNDOCKED} is, in its place. */
    public static final String HANGAR_LEFT = "vr_hangar_left";

    /**
     * A Repair Bay finished repairing the vessel it held, and let it go (crash plan PR 10, bay-cc): to a computer listening to the bay, the
     * vessel's name (an empty string for one never named), then the ghosts put back and the stages mended while it was held.
     */
    public static final String REPAIR_DONE = "vr_repair_done";
    /** A Repair Bay went short: the vessel's name and what it lacks, the table {@code getWork} gives as {@code lack}. */
    public static final String REPAIR_SHORT = "vr_repair_short";

    /** A Docking Clamp set to keep rocks took one as a ship: how many blocks it has. */
    public static final String ROCK_KEPT = "vr_rock_kept";
    /** A Docking Clamp let its kept rock go: why, {@code "released"} or {@code "lost"}. Not told for a clamp that was broken. */
    public static final String ROCK_LET_GO = "vr_rock_let_go";

    /** A Mag Clamp locked to a vessel and holds it: the vessel's id, as text. Told once per lock, not when a hold is made again after a load. */
    public static final String MAG_LOCKED = "vr_mag_locked";
    /**
     * A Mag Clamp let its vessel go: why, {@code "released"} (turned off) or {@code "lost"} (it drifted off while one of them was not
     * loaded, was removed for good, or the clamp was carried to another level), then the vessel's id as text. Not told for a clamp that
     * was broken, which has no computer left.
     */
    public static final String MAG_LET_GO = "vr_mag_let_go";

    /** A Relay has gone dark: why, which is always {@link #UNPOWERED} today. */
    public static final String RELAY_OFFLINE = "vr_relay_offline";
    /** A Relay has come online: no values. */
    public static final String RELAY_ONLINE = "vr_relay_online";
    /** Why a Relay went dark: it ran out of Forge Energy. The only reason there is; a script should still read it. */
    public static final String UNPOWERED = "unpowered";
    /** A vessel came within a listening Vessel Sensor's reach: its id, its name (empty with none) and how far away it is ({@link VesselSensorWatch}). */
    public static final String VESSEL_ENTERED = "vr_vessel_entered";
    /** A vessel went out of a listening Vessel Sensor's reach, docked (and so is part of a station) or is gone: its id and its name. */
    public static final String VESSEL_LEFT = "vr_vessel_left";
    /** A listening Vessel Sensor could not pay for a check: what a check takes and what it has, in Forge Energy. Told once until a check goes through. */
    public static final String VESSEL_SENSOR_UNPOWERED = "vr_vessel_sensor_unpowered";
    /** This Jump Drive's vessel started spooling for a jump (jump drive PR 4b): the place's name, the seconds to the jump and its cost in FE. */
    public static final String JUMP_SPOOLING = "vr_jump_spooling";
    /** This Jump Drive's vessel's spool ended with no jump: the place's name and why ({@code cancelled}, {@code not_charged}, ...). */
    public static final String JUMP_STOPPED = "vr_jump_stopped";
    /** This Jump Drive's vessel jumped: the place's name, the blocks it went and the FE it paid. */
    public static final String JUMPED = "vr_jumped";

    /** The crashes of this tick that are still to tell, by ship, in the order they began. The server's thread only. */
    private static final Map<UUID, Crash> CRASHES = new LinkedHashMap<>();

    /** One ship's crash in one tick: where, how fast its first block was hit, and how many blocks have gone so far. */
    private static final class Crash {
        final ServerLevel level;
        final double speed;
        int blocks = 1;
        /** Of {@link #blocks}, how many wore a stage and stayed (block wear) rather than broke. */
        int worn;

        Crash(ServerLevel level, double speed) {
            this.level = level;
            this.speed = speed;
        }
    }

    private CCEventBridge() {}

    @SubscribeEvent
    static void onFabricatorJobFinished(FabricatorJobFinishedEvent event) {
        ListeningComputers.queue(event.getLevel(), event.getFabricator(), FABRICATOR_DONE, event.getRecipe().toString(), items(event.getDelivered()));
    }

    /**
     * {@link RailgunFiredEvent} comes before the shot and can be cancelled, and nothing else can stop the shot after it. So this hears
     * it last, when every listener that came before has let it go (a cancelled event is not handed on).
     */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    static void onRailgunFired(RailgunFiredEvent event) {
        BlockPos catcher = event.catcher();
        ListeningComputers.queue(event.level(), event.railgun(), RAILGUN_FIRED, catcher.getX(), catcher.getY(), catcher.getZ(), event.stacks());
    }

    /** To the Catcher the crate was sent to, caught or not: a crate that came down beside it or was knocked off course was not. */
    /** To computers listening at either end of the relay, each in its own world. */
    @SubscribeEvent
    static void onRelayFailing(com.voidreclaimer.api.event.CargoRelayFailingEvent event) {
        for (net.minecraft.core.GlobalPos end : java.util.List.of(event.railgun(), event.catcher())) {
            net.minecraft.server.level.ServerLevel level = event.server().getLevel(end.dimension());
            if (level != null) {
                ListeningComputers.queue(level, end.pos(), RELAY_FAILING, event.relay().toString(), event.ticksLeft());
            }
        }
    }

    @SubscribeEvent
    static void onRailgunArrived(RailgunArrivedEvent event) {
        ListeningComputers.queue(event.level(), event.catcher(), RAILGUN_ARRIVED, event.caught(), event.relay() == null ? null : event.relay().toString());
    }

    /** As {@link #onRailgunFired}: {@link ProbeFiredEvent} comes before the shot and can be cancelled, so this hears it last. */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    static void onProbeFired(ProbeFiredEvent event) {
        BlockPos target = event.target();
        ListeningComputers.queue(event.level(), event.launcher(), PROBE_FIRED, target.getX(), target.getY(), target.getZ(), LuaValues.item(event.payload()));
    }

    /**
     * Heard last, so the counts are what the listeners left. A cancelled launch still uses its payload and is still a launch, so it is
     * told too, as counting for nothing.
     */
    @SubscribeEvent(priority = EventPriority.LOWEST, receiveCanceled = true)
    static void onMassDriverLaunch(MassDriverLaunchEvent event) {
        long satellites = event.isCanceled() ? 0L : event.getSatellites();
        long trusses = event.isCanceled() ? 0L : event.getTrusses();
        ListeningComputers.queue(event.getLevel(), event.getDriverPos(), LAUNCH, LuaValues.item(event.getPayload()), satellites, trusses);
    }

    @SubscribeEvent
    static void onPylonCharged(PylonChargedEvent event) {
        ListeningComputers.queue(event.getLevel(), event.getPos(), PYLON_CHARGED);
    }

    @SubscribeEvent
    static void onMonolithRaised(MonolithRaisedEvent event) {
        ListeningComputers.queue(event.getLevel(), event.getPos(), MONOLITH_RAISED);
    }

    @SubscribeEvent
    static void onHouseBuilt(VillageHouseBuiltEvent event) {
        BlockPos house = event.getHouse();
        ListeningComputers.queue(event.getLevel(), event.getMonolith(), HOUSE_BUILT, house.getX(), house.getY(), house.getZ(), event.getDesign().toString());
    }

    @SubscribeEvent
    static void onVillagerArrived(VillagerArrivedEvent event) {
        ListeningComputers.queue(event.getLevel(), event.getMonolith(), VILLAGER_ARRIVED);
    }

    /**
     * Heard last: {@link VillageTributeEvent} can be cancelled, for no tribute today, and its listeners may change the items. The items
     * are what the village gave; what the Monolith's slots had no room for stayed in the village.
     */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    static void onTribute(VillageTributeEvent event) {
        ListeningComputers.queue(event.getLevel(), event.getMonolith(), TRIBUTE, event.getTrust(), items(event.getItems()));
    }

    /**
     * To every Spire on the planet that a computer listens to, whichever tower restored the sector: a script watching one tower sees the
     * planet's count move. A Spire in a chunk that is not loaded is left alone; its computer is not running either.
     */
    @SubscribeEvent
    static void onSectorRestored(SectorRestoredEvent event) {
        ServerLevel level = event.getLevel();
        ListeningComputers.queueWhere(level, pos -> level.isLoaded(pos) && level.getBlockEntity(pos) instanceof SpireBlockEntity, SECTOR_RESTORED,
                event.getSector(), event.getRestored());
    }

    /** A watch drone's warning, to the computers listening to its pad. Heard last: a warning a listener cancelled is not told. */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    static void onWatchWarning(com.voidreclaimer.api.event.WatchDroneWarningEvent event) {
        ListeningComputers.queue(event.getLevel(), event.getPad(), WATCH, event.getKind().name().toLowerCase(java.util.Locale.ROOT),
                event.getWeather().map(Object::toString).orElse(null), event.getSeconds(), event.getRocks());
    }

    /**
     * The weather's three moments, to every Sky Sensor of the weather's dimension that a computer listens to. The warning can be cancelled
     * by a listener, so it is heard last, as the Railgun's shot is: a cancelled warning is not handed on.
     */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    static void onWeatherWarning(SpaceWeatherEvent.Warning event) {
        tellSensors(event, WEATHER_WARNING);
    }

    @SubscribeEvent
    static void onWeatherStarted(SpaceWeatherEvent.Started event) {
        tellSensors(event, WEATHER_STARTED);
    }

    @SubscribeEvent
    static void onWeatherEnded(SpaceWeatherEvent.Ended event) {
        tellSensors(event, WEATHER_ENDED);
    }

    private static void tellSensors(SpaceWeatherEvent event, String name) {
        ServerLevel level = event.getLevel();
        ListeningComputers.queueWhere(level, pos -> SkySensorPeripheral.isSensor(level, pos), name, event.getId().toString());
    }

    /**
     * Heard last, so the share is what the listeners left. Only told: this runs just before a physics step, where a handler may change
     * nothing but the event, and queueing a computer's event changes nothing in the world.
     */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    static void onShipHit(ShipHitEvent event) {
        toHelms(event.getLevel(), event.getShip(), SHIP_HIT, event.getClosing(), event.getShare());
        if (event.getOther() != null) {
            toHelms(event.getLevel(), event.getOther(), SHIP_HIT, event.getClosing(), 1.0 - event.getShare());
        }
    }

    /**
     * {@link ShipCrashEvent} comes once for each block a hit breaks, and can be cancelled for a block that stays, so this hears it last
     * and only counts: a ship's Helms are told once, as the tick ends ({@link #onTickEnd}), with the first block's speed, how many
     * blocks the hit reached, and how many of those wore and stayed ({@link #onBlockWear}). A hull losing hundreds of blocks would otherwise fill a computer's queue and push its other events out. A block of
     * the world that a ship broke is on no ship, and nobody is told.
     */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    static void onShipCrash(ShipCrashEvent event) {
        UUID ship = Ships.idAt(event.getLevel(), event.getPos());
        if (ship == null) {
            return;
        }
        Crash crash = CRASHES.get(ship);
        if (crash == null) {
            CRASHES.put(ship, new Crash(event.getLevel(), event.getSpeed()));
        } else {
            crash.blocks++;
        }
    }

    /**
     * Counts a block of a crashing ship that wears and stays rather than breaks, for {@code vr_ship_crash}'s third value (the owner's
     * answer of 2026-11-18, {@code n1117k-crash-worn-count}). {@link ShipCrashEvent} comes before the wear, so this hears the wear itself:
     * last, uncancelled, a crash's, on a ship that crashed this tick, and only when the block is still the one asked about and the stages
     * leave it short of breaking, which is what {@code BlockWear.wear} then does.
     */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    static void onBlockWear(BlockWearEvent event) {
        if (!BlockWearStage.CRASH.equals(event.getCause()) || !BlockWearStage.wears(event.getState())
                || event.getLevel().getBlockState(event.getPos()) != event.getState()) {
            return;
        }
        UUID ship = Ships.idAt(event.getLevel(), event.getPos());
        Crash crash = ship == null ? null : CRASHES.get(ship);
        if (crash == null) {
            return;
        }
        int stage = event.getState().getValue(BlockWearStage.STAGE);
        int next = com.voidreclaimer.blockwear.BlockWear.after(stage, event.getStages());
        if (next != stage && next != BlockWearStage.BROKEN) {
            crash.worn++;
        }
    }

    /**
     * Tells each ship that lost blocks this tick, once: the Helms it still has hear the first block's speed, the count of blocks reached,
     * and how many of them wore and stayed.
     */
    @SubscribeEvent
    static void onTickEnd(ServerTickEvent.Post event) {
        if (CRASHES.isEmpty()) {
            return;
        }
        List<Map.Entry<UUID, Crash>> told = new ArrayList<>(CRASHES.entrySet());
        CRASHES.clear();
        for (Map.Entry<UUID, Crash> entry : told) {
            Crash crash = entry.getValue();
            toHelms(crash.level, entry.getKey(), SHIP_CRASH, crash.speed, crash.blocks, crash.worn);
        }
    }

    /**
     * To the listening Helms of the vessel (black holes Phase 5): the black hole's kind and middle, then the orbit's closest pass, farthest
     * pass and lap as the look that took it saw them. Told only, after the look has walked its vessels.
     */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    static void onShipEnteredOrbit(com.voidreclaimer.api.event.ShipEnteredOrbitEvent event) {
        Vec3 centre = event.getCentre();
        toHelms(event.getLevel(), event.getShip(), ORBIT_ENTERED, event.getKind().toString(), centre.x, centre.y, centre.z, event.getPeriapsis(),
                finite(event.getApoapsis()), finite(event.getPeriod()));
    }

    /**
     * To the listening Helms of the vessel: why its orbit ended ({@code "unbound"}, {@code "inner_band"}, {@code "leaves_reach"},
     * {@code "held"}, {@code "crossed"} or {@code "removed"}), then as {@link #onShipEnteredOrbit}. An unload or a restart tells
     * {@code "removed"}, and the orbit is told again once the vessel is back and judged in it.
     */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    static void onShipLeftOrbit(com.voidreclaimer.api.event.ShipLeftOrbitEvent event) {
        Vec3 centre = event.getCentre();
        toHelms(event.getLevel(), event.getShip(), ORBIT_LEFT, event.getReason().name().toLowerCase(java.util.Locale.ROOT), event.getKind().toString(),
                centre.x, centre.y, centre.z, event.getPeriapsis(), finite(event.getApoapsis()), finite(event.getPeriod()));
    }

    /**
     * To the Helms of a vessel the orbit catch-up moved on. {@link ShipCaughtUpEvent} comes before the move, and an addon may still cancel
     * it or, on a path that crossed the edge, spare the vessel where it woke: so this is heard last, and tells after the catch-up's step is
     * done, only if the vessel was moved and not taken. The event waits at each Helm for a computer to listen ({@link #CAUGHT_UP_HELD_TICKS}).
     */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    static void onShipCaughtUp(ShipCaughtUpEvent event) {
        ServerLevel level = event.getLevel();
        UUID id = event.getShip();
        Vec3 from = event.getFrom();
        Vec3 to = event.getTo();
        double seconds = event.getSeconds();
        MinecraftServer server = level.getServer();
        server.tell(new TickTask(server.getTickCount(), () -> {
            if (ShipCatchUp.last(level, id).flatMap(ShipCatchUp.Outcome::moved).filter(fate -> fate != OrbitPath.Fate.LOST).isEmpty()) {
                return;
            }
            SubLevelContainer container = SubLevelContainer.getContainer(level);
            if (container == null || !(container.getSubLevel(id) instanceof ServerSubLevel ship) || ship.isRemoved()) {
                return;
            }
            for (BlockPos pos : Ships.blocksOf(level, ship)) {
                if (level.getBlockEntity(pos) instanceof HelmBlockEntity) {
                    ListeningComputers.hold(level, pos, CAUGHT_UP_HELD_TICKS, SHIP_CAUGHT_UP, from.x, from.y, from.z, to.x, to.y, to.z, seconds);
                }
            }
        }));
    }

    /** {@code value}, or nothing (nil in Lua) when it is infinite: the farthest pass and lap of an orbit that is not bound. */
    @Nullable
    private static Double finite(double value) {
        return Double.isFinite(value) ? value : null;
    }

    @SubscribeEvent
    static void onShipRested(ShipRestedEvent event) {
        toHelms(event.getLevel(), event.getShip(), SHIP_RESTED);
    }

    /** {@link ShipResumeEvent} can be cancelled, for a ship that keeps what Sable gave it: heard last, a cancelled one never comes. */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    static void onShipResume(ShipResumeEvent event) {
        toHelms(event.getLevel(), event.getShip(), SHIP_RESUMED);
    }

    /** To the computers listening to that one Helm, not to every Helm on its ship: the chair is the Helm's own. */
    @SubscribeEvent
    static void onHelmPilotSeated(HelmPilotEvent.Seated event) {
        ListeningComputers.queue(event.getLevel(), event.getHelm(), PILOT_SEATED, event.getPilotName());
    }

    @SubscribeEvent
    static void onHelmPilotLeft(HelmPilotEvent.Left event) {
        ListeningComputers.queue(event.getLevel(), event.getHelm(), PILOT_LEFT, event.getPilotName());
    }

    /** To the computers listening to that one Helm, the script's own among them if it listens: the command was the Helm's. */
    @SubscribeEvent
    static void onHelmAutopilotEnded(HelmAutopilotEndedEvent event) {
        double serial = event.getSerial();
        ListeningComputers.queue(event.getLevel(), event.getHelm(), AUTOPILOT_DONE, event.getCommand(), event.getReason(), serial, event.isByScript());
        // A dock moved the Helm and its computer, which CC starts again there with nothing listening: the end waits for it at the new place.
        if (event.getMovedTo() != null) {
            ListeningComputers.hold(event.getLevel(), event.getMovedTo(), DOCKED_END_HELD_TICKS, AUTOPILOT_DONE, event.getCommand(), event.getReason(), serial,
                    event.isByScript());
        }
    }

    /** To the listening Helms of the finder's own vessel only ({@link #BLACK_HOLE_FOUND}): the find is its crew's news. */
    @SubscribeEvent
    static void onBlackHoleFound(BlackHoleFoundEvent event) {
        ServerLevel level = event.getLevel();
        Entity finder = event.getFinder();
        SubLevel vessel = finder == null || finder.level() != level ? null : BlackHoleShips.vesselOf(finder);
        if (vessel == null) {
            return;
        }
        var centre = event.getCentre();
        ListeningComputers.queueWhere(level, pos -> level.isLoaded(pos) && level.getBlockEntity(pos) instanceof HelmBlockEntity
                && Ships.shipAt(level, pos) == vessel, BLACK_HOLE_FOUND, centre.x, centre.y, centre.z, event.getKind().toString(), event.getHow().toString());
    }

    @SubscribeEvent
    static void onShipDocked(ShipDockedEvent event) {
        ServerLevel level = event.getLevel();
        String docked = event.isHangar() ? HANGAR_PARKED : DOCKED;
        com.voidreclaimer.station.DockHolder.cells(level, event.getClamp()).forEach(at -> ListeningComputers.queue(level, at, docked, event.getName()));
        holdAtHelms(level, event.getBlocks(), docked, stationName(level, event.getClamp()));
    }

    @SubscribeEvent
    static void onRepairDone(com.voidreclaimer.api.event.RepairBayEvent.Done event) {
        ListeningComputers.queue(event.getLevel(), event.getBay(), REPAIR_DONE, event.getName(), event.getPutBack(), event.getMended());
    }

    @SubscribeEvent
    static void onRepairShort(com.voidreclaimer.api.event.RepairBayEvent.WentShort event) {
        Map<String, Object> lack = event.getEnergy() > 0 ? Map.of("energy", event.getEnergy())
                : event.getDust() != null ? Map.of("dust", event.getDust().toString()) : Map.of("item", String.valueOf(event.getItem()));
        ListeningComputers.queue(event.getLevel(), event.getBay(), REPAIR_SHORT, event.getName(), lack);
    }

    @SubscribeEvent
    static void onShipUndocked(ShipUndockedEvent event) {
        ServerLevel level = event.getLevel();
        String undocked = event.isHangar() ? HANGAR_LEFT : UNDOCKED;
        com.voidreclaimer.station.DockHolder.cells(level, event.getClamp()).forEach(at -> ListeningComputers.queue(level, at, undocked, event.getName()));
        SubLevelContainer ships = SubLevelContainer.getContainer(level);
        if (ships != null && ships.getSubLevel(event.getVessel()) instanceof ServerSubLevel vessel) {
            List<BlockPos> blocks = new ArrayList<>();
            Ships.blocksOf(level, vessel).forEach(blocks::add);
            holdAtHelms(level, blocks, undocked, stationName(level, event.getClamp()));
        }
    }

    /**
     * Docking and letting go move a vessel's blocks and its computers with them, and CC starts a moved computer again with nothing
     * listening: {@code event} waits at each Helm among {@code blocks} for it ({@link ListeningComputers#hold}).
     */
    private static void holdAtHelms(ServerLevel level, Iterable<BlockPos> blocks, String event, String station) {
        for (BlockPos pos : blocks) {
            if (level.getBlockEntity(pos) instanceof HelmBlockEntity) {
                ListeningComputers.hold(level, pos, DOCKED_END_HELD_TICKS, event, station);
            }
        }
    }

    /** The name of the station the clamp is built into, as a docked Helm reads it ({@code getDockedTo()}): an empty string when it has none. */
    static String stationName(ServerLevel level, BlockPos clamp) {
        ServerSubLevel station = Ships.shipAt(level, clamp);
        return station == null || station.getName() == null ? "" : HelmBlockEntity.limited(station.getName());
    }

    @SubscribeEvent
    static void onRockKept(RockKeptEvent.Kept event) {
        ListeningComputers.queue(event.getLevel(), event.getClamp(), ROCK_KEPT, event.getBlocks());
    }

    @SubscribeEvent
    static void onRockLetGo(RockKeptEvent.LetGo event) {
        if (event.getReason() != RockKeptEvent.LetGo.Reason.BROKEN) {
            ListeningComputers.queue(event.getLevel(), event.getClamp(), ROCK_LET_GO, event.getReason().name().toLowerCase(java.util.Locale.ROOT));
        }
    }

    @SubscribeEvent
    static void onMagLocked(MagClampEvent.Locked event) {
        ListeningComputers.queue(event.getLevel(), event.getClamp(), MAG_LOCKED, event.getHeld().toString());
    }

    @SubscribeEvent
    static void onMagLetGo(MagClampEvent.LetGo event) {
        if (event.getReason() != MagClampEvent.LetGo.Reason.BROKEN) {
            ListeningComputers.queue(event.getLevel(), event.getClamp(), MAG_LET_GO, event.getReason().name().toLowerCase(java.util.Locale.ROOT),
                    event.getHeld().toString());
        }
    }

    @SubscribeEvent
    static void onRelayPower(RelayPowerEvent event) {
        if (event.isOnline()) {
            ListeningComputers.queue(event.getLevel(), event.getPos(), RELAY_ONLINE);
        } else {
            ListeningComputers.queue(event.getLevel(), event.getPos(), RELAY_OFFLINE, UNPOWERED);
        }
    }

    /** What each vessel's Helms were last told by {@link #SHIP_CLOSING}. */
    private static final Map<UUID, ClosingTold> CLOSING_TOLD = new java.util.HashMap<>();

    /**
     * Every {@code ClosingWarning.EVERY} ticks, each vessel a computer listens to a Helm of looks ahead (sharing the pilots' look that tick)
     * and its Helms are told {@link #SHIP_CLOSING} when what it would meet changed.
     */
    @SubscribeEvent
    static void onClosingLook(ServerTickEvent.Post event) {
        if (event.getServer().getTickCount() % com.voidreclaimer.ship.ClosingWarning.EVERY != 0) {
            return;
        }
        Map<UUID, ClosingTold> now = new java.util.HashMap<>();
        for (ServerLevel level : event.getServer().getAllLevels()) {
            for (BlockPos pos : ListeningComputers.places(level)) {
                // The ship first, then a loaded chunk, then the block: a listened place whose chunk unloaded is never loaded again here.
                var ship = Ships.shipAt(level, pos);
                if (ship == null || now.containsKey(ship.getUniqueId()) || !level.isLoaded(pos)
                        || !(level.getBlockEntity(pos) instanceof HelmBlockEntity)) {
                    continue;
                }
                var closing = com.voidreclaimer.ship.ClosingWarning.lookOnce(level, ship);
                ClosingTold told = closing == null ? ClosingTold.NONE
                        : ClosingTold.of(closing.seconds(), closing.closing() > closing.breakSpeed());
                now.put(ship.getUniqueId(), told);
                if (told.tellsAfter(CLOSING_TOLD.getOrDefault(ship.getUniqueId(), ClosingTold.NONE))) {
                    if (closing == null) {
                        toHelms(level, ship.getUniqueId(), SHIP_CLOSING, -1.0, 0.0, false);
                    } else {
                        toHelms(level, ship.getUniqueId(), SHIP_CLOSING, closing.seconds(), closing.closing(), told.breaks());
                    }
                }
            }
        }
        CLOSING_TOLD.clear();
        CLOSING_TOLD.putAll(now);
    }

    @SubscribeEvent
    static void onServerStopped(ServerStoppedEvent event) {
        CRASHES.clear();
        CLOSING_TOLD.clear();
    }

    @SubscribeEvent
    static void onJumpSpooling(ShipJumpEvent.Spooling event) {
        toDrives(event.getLevel(), event.getShip(), JUMP_SPOOLING, event.getPlace(), event.getTicks() / 20.0, event.getCost());
    }

    @SubscribeEvent
    static void onJumpStopped(ShipJumpEvent.Stopped event) {
        toDrives(event.getLevel(), event.getShip(), JUMP_STOPPED, event.getPlace(), event.getReason());
    }

    @SubscribeEvent
    static void onJumped(ShipJumpEvent.Post event) {
        toDrives(event.getLevel(), event.getShip(), JUMPED, event.getPlace(), event.getFrom().distanceTo(event.getTo()), event.getCost());
    }

    /** Queues {@code event} on every computer listening to a Jump Drive built into {@code ship}. */
    private static int toDrives(ServerLevel level, UUID ship, String event, Object... values) {
        return ListeningComputers.queueWhere(level, pos -> Ships.sameShipAt(level, pos, ship) && level.getBlockEntity(pos) instanceof JumpDriveBlockEntity,
                event, values);
    }

    /** Queues {@code event} on every computer listening to a Helm built into {@code ship}. */
    private static int toHelms(ServerLevel level, UUID ship, String event, Object... values) {
        return ListeningComputers.queueWhere(level, pos -> Ships.sameShipAt(level, pos, ship) && level.getBlockEntity(pos) instanceof HelmBlockEntity, event, values);
    }

    private static List<Map<String, Object>> items(List<ItemStack> stacks) {
        List<Map<String, Object>> items = new ArrayList<>();
        for (ItemStack stack : stacks) {
            if (!stack.isEmpty()) {
                items.add(LuaValues.item(stack));
            }
        }
        return items;
    }
}
