package com.voidreclaimer.gametest;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.gametest.ships.AeronauticsGameTests;
import dev.ryanhcode.sable.sublevel.storage.SubLevelRemovalReason;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import it.unimi.dsi.fastutil.longs.LongArrayList;
import java.io.IOException;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.BiPredicate;
import net.minecraft.gametest.framework.GameTestRegistry;
import net.minecraft.gametest.framework.TestFunction;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.ChunkPos;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;

/**
 * Test infrastructure only: a warm GameTest server ({@code -PgametestWarm}, {@code tools/gametest-warm.sh}) runs no test when it
 * starts. It waits for a request file naming a filter, runs the tests that match, prints the usual summary and waits again, so a
 * second run costs no server start, and a changed method body can be swapped into it between runs. It is for iterating only:
 * {@code tools/verify.sh} and CI always start a fresh server.
 *
 * <p>Between runs it removes what the last run left: test players, loaded entities, forced chunks and ships. An entity the
 * last run left in an unloaded chunk is refused when its chunk loads again, and a ship it left unloaded is removed when it comes
 * back. As each run begins, the state the mod keeps for one
 * session of a server is cleared as a real stop clears it ({@link #reset}). Saved level data (a railgun shot in flight) is not
 * reset: stop and start the server for that.
 */
public final class WarmRuns {
    public static final String PROPERTY = "void_reclaimer.gametestWarm";
    /** Where {@code tools/gametest-warm.sh} leaves a request, under the server's run directory: one line, the filter. */
    public static final Path REQUEST = Path.of("warm", "request");
    private static final String RUN_TAG = "void_reclaimer_warm_run";
    private static final boolean ON = Boolean.getBoolean(PROPERTY);
    /** A test's class by its name: a test function carries no class, and a filter may name one. */
    private static final Map<String, String> CLASS_BY_TEST = new ConcurrentHashMap<>();
    private static final int SETTLE_TICKS = 10;
    private static final int SETTLE_LIMIT = 200;
    /**
     * The classes that keep state for one session of a server and clear it in a listener of the server's stop. A warm server never
     * stops between runs, so {@link #reset} runs those listeners itself. {@code WarmRunsTest} fails when a class with such a listener
     * is missing here.
     */
    static final List<String> SESSION_STATE = List.of(
            "com.voidreclaimer.asteroid.Fracture",
            "com.voidreclaimer.asteroid.TowedRocks",
            "com.voidreclaimer.blackhole.BlackHoleOrbits",
            "com.voidreclaimer.blackhole.BlackHoleShips",
            "com.voidreclaimer.blackhole.BlackHoleTides",
            "com.voidreclaimer.blackhole.CatchUpTides",
            "com.voidreclaimer.blackhole.CrewAway",
            "com.voidreclaimer.blackhole.MatterExtractors",
            "com.voidreclaimer.blockwear.ShipGWear",
            "com.voidreclaimer.body.Wear",
            "com.voidreclaimer.compat.cc.CCEventBridge",
            "com.voidreclaimer.compat.cc.ListeningComputers",
            "com.voidreclaimer.dyson.SwarmDishes",
            "com.voidreclaimer.earth.PortalCrew",
            "com.voidreclaimer.hull.ShipAlarms",
            "com.voidreclaimer.earth.PortalLandings",
            "com.voidreclaimer.earth.SettleHold",
            "com.voidreclaimer.compat.cc.RelayModems",
            "com.voidreclaimer.compat.cc.VesselSensorWatch",
            "com.voidreclaimer.core.BackupCores",
            "com.voidreclaimer.marks.ProgramHud",
            "com.voidreclaimer.marks.ar.ProgramAr",
            "com.voidreclaimer.ship.balance.BalanceSync",
            "com.voidreclaimer.display.HoloSceneTarget",
            "com.voidreclaimer.shipcam.ScreenDisplay",
            "com.voidreclaimer.debug.DebugAttractor",
            "com.voidreclaimer.debug.DebugMenus",
            "com.voidreclaimer.debug.OrbitBurn",
            "com.voidreclaimer.debug.PlaytestRecorder",
            "com.voidreclaimer.debug.PaceWatch",
            "com.voidreclaimer.debug.DebugBurn",
            "com.voidreclaimer.debug.RingScene",
            "com.voidreclaimer.debug.SceneArrival",
            "com.voidreclaimer.debug.RandomTickWatch",
            "com.voidreclaimer.debug.SectionWatch",
            "com.voidreclaimer.debug.SlowTicks",
            "com.voidreclaimer.debug.StaleSceneDecks",
            "com.voidreclaimer.debug.Speedway",
            "com.voidreclaimer.debug.StandIns",
            "com.voidreclaimer.debug.TickCost",
            "com.voidreclaimer.debug.SyncCount",
            "com.voidreclaimer.debug.showcase.ShowcaseBuilder",
            "com.voidreclaimer.dust.DustSpills",
            "com.voidreclaimer.link.BodyUplink",
            "com.voidreclaimer.link.GoneBodies",
            "com.voidreclaimer.link.Links",
            "com.voidreclaimer.link.BodiesAway",
            "com.voidreclaimer.link.Outboxes",
            "com.voidreclaimer.link.SeatsAway",
            "com.voidreclaimer.link.ShellReach",
            "com.voidreclaimer.link.ShipWrites",
            "com.voidreclaimer.link.ShellRecovery",
            "com.voidreclaimer.network.AskBlockNamePayload",
            "com.voidreclaimer.network.AskControlRowsPayload",
            "com.voidreclaimer.network.AskFarScreensPayload",
            "com.voidreclaimer.network.ControlSettingPayload",
            "com.voidreclaimer.network.ImpactReports",
            "com.voidreclaimer.network.PlayerCache",
            "com.voidreclaimer.ship.ClosingWarning",
            "com.voidreclaimer.ship.CrashReport",
            "com.voidreclaimer.ship.CrashTripwire",
            "com.voidreclaimer.ship.DockingAutopilots",
            "com.voidreclaimer.ship.HelmSeats",
            "com.voidreclaimer.ship.SeatBack",
            "com.voidreclaimer.ship.MagClamps",
            "com.voidreclaimer.ship.ShipCrash",
            "com.voidreclaimer.ship.jump.JumpedCrew",
            "com.voidreclaimer.ship.jump.Jumps",
            "com.voidreclaimer.ship.motion.CarriedResend",
            "com.voidreclaimer.ship.motion.RejoinPlace",
            "com.voidreclaimer.ship.motion.ShipCatchUp",
            "com.voidreclaimer.ship.motion.ShipSpeedLimit",
            "com.voidreclaimer.ship.motion.ShipSweeper",
            "com.voidreclaimer.station.StationChunks",
            "com.voidreclaimer.station.Stations");
    private static int run;
    /** The run each ship was first seen in, by its id. */
    private static final Map<java.util.UUID, Integer> SHIP_RUN = new ConcurrentHashMap<>();
    private static boolean listening;
    /** What tests asked to have run as each warm run begins ({@link #onBegin}). */
    private static final List<Runnable> RESETS = new java.util.concurrent.CopyOnWriteArrayList<>();

    private WarmRuns() {}

    /** Whether this JVM is a warm GameTest server. */
    public static boolean on() {
        return ON;
    }

    /** Called as each test method is registered. */
    public static void note(String className, String methodName) {
        CLASS_BY_TEST.put(methodName.toLowerCase(Locale.ROOT), className);
    }

    /**
     * Called as a {@code @GameTestGenerator} method of {@code className} is registered: every test it added to {@code all}, the registry's
     * tests, past the first {@code before} (how many there were before it ran) is noted as that class's, so a filter term naming the
     * generator's class counts as picking its tests (a generated test is named by its generator, {@code showcase_<id>}, not by a method).
     * Before, {@code tools/gametest.sh aero ShowcaseAero} ran all seven exhibits, every one passing, and still failed for a term that
     * matched nothing (the aero-leftover-ships lane, 2026-12-18).
     */
    public static void noteGenerated(String className, java.util.Collection<TestFunction> all, int before) {
        all.stream().skip(before).forEach(test -> note(className, test.testName()));
    }

    /** The class a registered test's method is in, by the test's name (its method's), or "" for one not registered here. */
    public static String classOf(String testName) {
        return CLASS_BY_TEST.getOrDefault(testName.toLowerCase(Locale.ROOT), "");
    }

    /** The filter of a waiting request, or null. The request is taken: it runs once. */
    public static String takeRequest() {
        if (!Files.exists(REQUEST)) {
            return null;
        }
        try {
            String filter = Files.readString(REQUEST).strip();
            Files.delete(REQUEST);
            return filter;
        } catch (IOException e) {
            VoidReclaimer.LOGGER.warn("VR_WARM could not read {}", REQUEST, e);
            return null;
        }
    }

    /** The registered tests a filter picks; a blank filter picks them all. */
    public static List<TestFunction> pick(String filter) {
        return pick(filter, GameTestRegistry.getAllTestFunctions(), TestFunction::testName,
                (cls, name) -> GameTestFilter.matches(filter, cls, name));
    }

    static <T> List<T> pick(String filter, Collection<T> tests, java.util.function.Function<T, String> name, BiPredicate<String, String> matches) {
        if (filter == null || filter.isBlank()) {
            return List.copyOf(tests);
        }
        List<T> picked = new ArrayList<>();
        for (T test : tests) {
            String testName = name.apply(test);
            if (matches.test(CLASS_BY_TEST.getOrDefault(testName.toLowerCase(Locale.ROOT), ""), testName)) {
                picked.add(test);
            }
        }
        return picked;
    }

    /**
     * Has {@code reset} run as every warm run begins, for a test class's own statics (a "once per run" flag, a counter), which a
     * fresh server starts clean and a warm one would carry from run to run (the owner's yes of 2026-11-11). Call it once, from the
     * class's static initializer: {@code static { WarmRuns.onBegin(() -> FLAG.set(false)); }}. On a cold server nothing calls it back.
     */
    public static void onBegin(Runnable reset) {
        RESETS.add(reset);
    }

    /** Runs every {@link #onBegin} reset; one that throws is logged and the rest still run. Returns how many ran clean. */
    static int resetTests() {
        int ran = 0;
        for (Runnable reset : RESETS) {
            try {
                reset.run();
                ran++;
            } catch (RuntimeException e) {
                VoidReclaimer.LOGGER.warn("VR_WARM a test's own reset failed", e);
            }
        }
        return ran;
    }

    /** A new run starts: what an earlier one left on disk is told apart by its number. */
    public static void begin(MinecraftServer server) {
        run++;
        VoidReclaimer.LOGGER.info("VR_WARM reset: {} resets of tests' own statics ran", resetTests());
        VoidReclaimer.LOGGER.info("VR_WARM reset: {} listeners of the server's stop ran", reset(server));
        // As a cold server does at its start: an earlier run's ships go before this run's tests make theirs.
        AeronauticsGameTests.clearEarlierRuns(server);
    }

    /**
     * Clears the mod's own per-session state as a server stop does: every {@link #SESSION_STATE} class's listener of
     * {@link ServerStoppedEvent} or {@link ServerStoppingEvent} is called with an event made here. The event is never posted, so
     * no other mod hears of a stop that did not happen. Returns how many listeners ran; one that cannot be found or throws is
     * logged, and the rest still run.
     */
    static int reset(MinecraftServer server) {
        int ran = 0;
        for (String name : SESSION_STATE) {
            try {
                for (Method method : Class.forName(name).getDeclaredMethods()) {
                    Class<?>[] takes = method.getParameterTypes();
                    if (!Modifier.isStatic(method.getModifiers()) || takes.length != 1) {
                        continue;
                    }
                    Object event = takes[0] == ServerStoppedEvent.class ? new ServerStoppedEvent(server)
                            : takes[0] == ServerStoppingEvent.class ? new ServerStoppingEvent(server) : null;
                    if (event != null) {
                        method.setAccessible(true);
                        method.invoke(null, event);
                        ran++;
                    }
                }
            } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
                VoidReclaimer.LOGGER.warn("VR_WARM could not reset {}", name, e);
            }
        }
        return ran;
    }

    /**
     * How many chunks the server holds. After {@link #clean} this falls for some ticks, as the chunks the last run forced and the plots
     * of its ships unload, and their block entities with them (a Gravity Generator's field lasts until then): a run waits for it to
     * stop falling ({@link #settled}), as a fresh server starts with none of them.
     */
    public static int loadedChunks(MinecraftServer server) {
        int chunks = 0;
        for (ServerLevel level : server.getAllLevels()) {
            chunks += level.getChunkSource().getLoadedChunksCount();
        }
        return chunks;
    }

    /** Whether the world has come to rest: the chunk count held for {@code steady} ticks, or the wait has gone on long enough. */
    public static boolean settled(int steady, int waited) {
        return steady >= SETTLE_TICKS || waited >= SETTLE_LIMIT;
    }

    /** Clears what the last run left in the live server. */
    public static void clean(MinecraftServer server) {
        if (!listening) {
            listening = true;
            NeoForge.EVENT_BUS.addListener(WarmRuns::onJoin);
            NeoForge.EVENT_BUS.addListener(WarmRuns::onTick);
        }
        for (ServerPlayer player : List.copyOf(server.getPlayerList().getPlayers())) {
            TestPlayers.remove(player);
        }
        for (ServerLevel level : server.getAllLevels()) {
            SubLevelContainer ships = SubLevelContainer.getContainer(level);
            if (ships != null) {
                for (var ship : List.copyOf(ships.getAllSubLevels())) {
                    if (!ship.isRemoved()) {
                        ships.removeSubLevel(ship, SubLevelRemovalReason.REMOVED);
                    }
                }
            }
            List<Entity> entities = new ArrayList<>();
            level.getAllEntities().forEach(entities::add);
            for (Entity entity : entities) {
                if (entity != null && !(entity instanceof ServerPlayer)) {
                    entity.discard();
                }
            }
            for (long chunk : new LongArrayList(level.getForcedChunks())) {
                level.setChunkForced(ChunkPos.getX(chunk), ChunkPos.getZ(chunk), false);
            }
        }
    }

    /** Whether an entity with this run mark, read from disk during run {@code now}, is one an earlier run left. */
    static boolean stale(int mark, int now) {
        return mark != now;
    }

    /**
     * A ship that unloaded before its run ended was not there for {@link #clean} to remove: Sable keeps it apart from the chunks and
     * brings it back when its chunks load, in a later run, where it shades a player or holds a name another test's ship needs. So
     * every ship is marked with the run it was first seen in, each tick, and one from an earlier run is removed as soon as it is
     * back. It can be there for a tick first.
     */
    private static void onTick(ServerTickEvent.Pre event) {
        for (ServerLevel level : event.getServer().getAllLevels()) {
            SubLevelContainer ships = SubLevelContainer.getContainer(level);
            if (ships == null) {
                continue;
            }
            for (var ship : List.copyOf(ships.getAllSubLevels())) {
                if (ship.isRemoved()) {
                    continue;
                }
                Integer seen = SHIP_RUN.putIfAbsent(ship.getUniqueId(), run);
                if (seen != null && stale(seen, run)) {
                    ships.removeSubLevel(ship, SubLevelRemovalReason.REMOVED);
                    SHIP_RUN.remove(ship.getUniqueId());
                    VoidReclaimer.LOGGER.info("VR_WARM removed a ship run {} left, back in run {}", seen, run);
                }
            }
        }
    }

    private static void onJoin(EntityJoinLevelEvent event) {
        if (event.getLevel().isClientSide() || event.getEntity() instanceof ServerPlayer) {
            return;
        }
        var data = event.getEntity().getPersistentData();
        if (event.loadedFromDisk()) {
            if (stale(data.getInt(RUN_TAG), run)) {
                event.setCanceled(true);
            }
        } else {
            data.putInt(RUN_TAG, run);
        }
    }
}
