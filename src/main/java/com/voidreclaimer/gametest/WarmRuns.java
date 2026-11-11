package com.voidreclaimer.gametest;

import com.voidreclaimer.VoidReclaimer;
import dev.ryanhcode.sable.sublevel.storage.SubLevelRemovalReason;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import it.unimi.dsi.fastutil.longs.LongArrayList;
import java.io.IOException;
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

/**
 * Test infrastructure only: a warm GameTest server ({@code -PgametestWarm}, {@code tools/gametest-warm.sh}) runs no test when it
 * starts. It waits for a request file naming a filter, runs the tests that match, prints the usual summary and waits again, so a
 * second run costs no server start, and a changed method body can be swapped into it between runs. It is for iterating only:
 * {@code tools/verify.sh} and CI always start a fresh server.
 *
 * <p>Between runs it removes what the last run left: test players, loaded entities, forced chunks and ships. An entity the
 * last run left in an unloaded chunk is refused when its chunk loads again. Saved level data (a railgun shot in flight) and the
 * mod's static state are not reset: stop and start the server for those.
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
    private static int run;
    private static boolean listening;

    private WarmRuns() {}

    /** Whether this JVM is a warm GameTest server. */
    public static boolean on() {
        return ON;
    }

    /** Called as each test method is registered. */
    public static void note(String className, String methodName) {
        CLASS_BY_TEST.put(methodName.toLowerCase(Locale.ROOT), className);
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

    /** A new run starts: what an earlier one left on disk is told apart by its number. */
    public static void begin() {
        run++;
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
