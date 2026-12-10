package com.voidreclaimer.debug;

import com.mojang.logging.LogUtils;
import com.voidreclaimer.VoidReclaimer;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.BooleanSupplier;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.slf4j.Logger;

/**
 * {@code /void_reclaimer scene <name>} moves the player first and builds when the chunks round the scene are loaded (the owner's yes of
 * 2026-11-23, idea t1122d-scene-arrive-first). The command used to build and then teleport, so for the second or so before the player's chunks
 * loaded every ship the scene made was unloaded and anything the scene did in its first ticks met none (the ring's docking and spin did: a ring
 * that never turned), and a second {@code scene ring} from far away could not see the first ring to take it away (two rings in one place).
 * Here the build waits, for at most {@link #MOST_TICKS}, and a player who already stands there gets it in the same tick as before.
 */
@EventBusSubscriber(modid = VoidReclaimer.MOD_ID)
public final class SceneArrival {
    /** How many chunks each way round a scene's origin have to be loaded before it is built: the ring's wall is 41 blocks out, and 3 chunks reach 48. */
    public static final int RADIUS = 3;
    /**
     * The big ring's wall is 81 blocks out, but Sable unloads a ship whose bounding box reaches a chunk that is not loaded, and a turning
     * ring's box grows to 127 blocks out with a vessel docked ({@link #BIG_RING_BOX}): 8 chunks reach 128. It was 6 until 2026-11-27 (the
     * owner's answer on row n1127d-bigring-eight-chunks), which the scene's own GameTest found too few.
     */
    public static final int BIG_RING_RADIUS = 8;
    /** How far out, in blocks, the big ring's box reaches at its widest, an eighth of a turn round with a vessel docked (measured by its GameTest). */
    public static final int BIG_RING_BOX = 127;

    /**
     * How many chunks each way round the scene called {@code sceneId} have to be loaded: {@link #RADIUS}, and more for the big ring and the
     * perf scenes that reach farther ({@link PerfScenes#chunkRadius}).
     */
    public static int radiusFor(String sceneId) {
        if ("bigring".equals(sceneId)) {
            return BIG_RING_RADIUS;
        }
        for (TestScenes.Scene scene : TestScenes.Scene.values()) {
            if (scene.perf() && scene.id().equals(sceneId)) {
                return PerfScenes.chunkRadius(scene);
            }
        }
        return RADIUS;
    }

    /** How long to wait for them, in ticks (ten seconds): then the scene is built anyway, and the player told. */
    public static final int MOST_TICKS = 200;

    /**
     * The longest wait now: {@link #MOST_TICKS}, but for a GameTest that checks the arrival itself ({@link #longestWaitForTests}). On
     * GitHub's runner the 49 chunks round the ring took over 200 ticks to load (run 48487999907), so the scene gave up and built anyway, as
     * it should, and the arrival test raced the runner's speed instead of checking the arrival. Back to {@link #MOST_TICKS} at {@link #clear}.
     */
    private static int longestWait = MOST_TICKS;

    /** Sets the longest wait for a GameTest of the arrival; {@link #clear} sets it back. */
    public static void longestWaitForTests(int ticks) {
        longestWait = ticks;
    }

    /**
     * How many ticks after the chunks are loaded a scene built for a player who had to be moved waits for the ships already there to load too:
     * a ship that nobody was near is stored, and comes back about 55 ticks after the player arrives (the ring's own look at it, {@code RingScene}),
     * later than its chunks. A scene built the tick they were loaded found none of them to take away, and the old ones came back beside the new
     * (a client's second {@code scene ring} from far away left two rings and eight clamps).
     */
    public static final int GRACE_TICKS = 80;

    /**
     * {@code chunks}, but true only on the {@link #GRACE_TICKS}th time it has been asked with the chunks loaded, one ask for each tick: the
     * old ships of a scene are loaded again by then. For a player already there ({@code alreadyThere}: the chunks were loaded when the
     * command ran) it is {@code chunks} itself, and the scene is built in that tick as before.
     */
    public static BooleanSupplier afterGrace(BooleanSupplier chunks, boolean alreadyThere) {
        return new Grace(chunks, alreadyThere ? 0 : GRACE_TICKS);
    }

    /**
     * {@link #afterGrace}'s answer. A tick it saw the chunks loaded is a tick of its grace, not of waiting for the chunks, so the longest wait
     * ({@link #MOST_TICKS}) does not count it: in the full CI of 669b8e978 the chunks took about 176 ticks to load, the wait ran out 25 ticks into
     * the grace and the ring was built before the old ships could come back. A tick with the chunks gone counts toward the wait again.
     */
    private static final class Grace implements BooleanSupplier {
        private final BooleanSupplier chunks;
        private int left;
        private boolean inGrace;

        Grace(BooleanSupplier chunks, int left) {
            this.chunks = chunks;
            this.left = left;
        }

        @Override
        public boolean getAsBoolean() {
            inGrace = chunks.getAsBoolean();
            return inGrace && (left <= 0 || --left <= 0);
        }
    }

    /** Whether the tick just asked was one of {@code loaded}'s grace, which the longest wait does not count. */
    static boolean inGrace(BooleanSupplier loaded) {
        return loaded instanceof Grace grace && grace.inGrace;
    }

    private static final Logger LOGGER = LogUtils.getLogger();

    private SceneArrival() {}

    /** What one tick of waiting comes to (not an enum: a fixed set of three here would want a line in the extension points' list). */
    static final int WAIT = 0, BUILD = 1, GIVE_UP = 2;

    /** Build once loaded; give up waiting (and build anyway) after {@link #MOST_TICKS} ticks of waiting for the chunks (a grace's ticks are not counted). */
    static int verdict(boolean loaded, int waited) {
        return loaded ? BUILD : waited >= longestWait ? GIVE_UP : WAIT;
    }

    /** One scene waiting to be built: how it is known to be loaded, what builds it, and what is said when it is built after the wait ran out. */
    private static final class Pending {
        final BooleanSupplier loaded;
        final Runnable build;
        final Runnable gaveUp;
        int waited;

        Pending(BooleanSupplier loaded, Runnable build, Runnable gaveUp) {
            this.loaded = loaded;
            this.build = build;
            this.gaveUp = gaveUp;
        }
    }

    /** By whoever asked (a player's id): a second request from the same asker takes the place of the first. */
    private static final Map<Object, Pending> PENDING = new LinkedHashMap<>();

    /**
     * Builds a scene now when {@code loaded} says so, and otherwise on the first tick it does, or after {@link #MOST_TICKS} ticks without
     * ({@code gaveUp} is run first then). A request from the same {@code asker} while one waits takes its place. Returns whether it was built now.
     */
    public static boolean whenLoaded(Object asker, BooleanSupplier loaded, Runnable build, Runnable gaveUp) {
        PENDING.remove(asker);
        if (loaded.getAsBoolean()) {
            build.run();
            return true;
        }
        PENDING.put(asker, new Pending(loaded, build, gaveUp));
        return false;
    }

    /** Whether a scene is waiting to be built for {@code asker}. */
    public static boolean waiting(Object asker) {
        return PENDING.containsKey(asker);
    }

    /** Forgets every scene waiting: the server is going away, or a test is done with them. */
    public static void clear() {
        PENDING.clear();
        longestWait = MOST_TICKS;
    }

    /** Whether every chunk within {@code radius} chunks of {@code origin} is loaded in {@code level}. */
    public static boolean chunksLoaded(ServerLevel level, BlockPos origin, int radius) {
        int cx = origin.getX() >> 4, cz = origin.getZ() >> 4;
        for (int x = cx - radius; x <= cx + radius; x++) {
            for (int z = cz - radius; z <= cz + radius; z++) {
                if (level.getChunkSource().getChunkNow(x, z) == null) {
                    return false;
                }
            }
        }
        return true;
    }

    @SubscribeEvent
    static void onTick(ServerTickEvent.Post event) {
        tick();
    }

    /** A scene waiting holds its level and its player: none is kept from one world to the next in a client that opens another. */
    @SubscribeEvent
    static void onStopping(ServerStoppingEvent event) {
        clear();
    }

    /** One tick of every waiting scene: built, or counted, or built after the wait ran out. */
    static void tick() {
        if (PENDING.isEmpty()) {
            return;
        }
        for (Map.Entry<Object, Pending> entry : new ArrayList<>(PENDING.entrySet())) {
            Pending pending = entry.getValue();
            if (PENDING.get(entry.getKey()) != pending) {
                continue; // taken by another request run in this loop
            }
            int verdict = verdict(pending.loaded.getAsBoolean(), pending.waited);
            if (verdict == WAIT) {
                if (!inGrace(pending.loaded)) {
                    pending.waited++;
                }
            } else {
                run(entry.getKey(), pending, verdict == GIVE_UP);
            }
        }
    }

    private static void run(Object asker, Pending pending, boolean gaveUp) {
        PENDING.remove(asker);
        try {
            if (gaveUp) {
                pending.gaveUp.run();
            }
            pending.build.run();
        } catch (RuntimeException e) {
            LOGGER.error("a scene built after its player arrived failed", e);
        }
    }
}
