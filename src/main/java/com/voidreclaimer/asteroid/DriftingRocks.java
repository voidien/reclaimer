package com.voidreclaimer.asteroid;

import com.voidreclaimer.Config;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.api.event.AsteroidDriftEvent;
import com.voidreclaimer.registry.ModAttachments;
import com.voidreclaimer.registry.ModBlocks;
import com.voidreclaimer.space.NaturalFields;
import com.voidreclaimer.space.NaturalGravity;
import com.voidreclaimer.space.ModDimensions;
import com.voidreclaimer.space.SpawnHandler;
import dev.ryanhcode.sable.api.SubLevelAssemblyHelper;
import dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.companion.math.BoundingBox3i;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.tick.LevelTickEvent;
import org.joml.Vector3d;

/**
 * Small asteroids that drift (build order step 8; the Drifting Asteroids Calls page, answered as recommended on 2026-11-19,
 * https://claude.ai/artifact/5uawkWR2hjKdQvwjxPVWfx). A small rock of the world (3 to 8 blocks in radius) is lifted whole into a ship of
 * its own, named {@link #NAME}, and pushed off at {@link #SLOWEST} to {@link #FASTEST} blocks a second in a random direction, tumbling at
 * up to {@link #MOST_TUMBLE}. From then on it is an ordinary ship: saved where it drifted, crashing and wearing by the ships' rules, put
 * away with its chunk when no one is near.
 *
 * <p>Plan PR 1, "measure first": the lift, {@code debug drift} to lift rocks by hand, and the bench cases. PR 2, the drift by itself
 * ({@link #look}): once a second each player in deep space looks at the small rocks within {@code asteroids.driftApproach} (96) of it;
 * a rock chosen by its own seed ({@link #chosen}, one in four), at least {@code driftClearOfSpawn} (1,000) from the spawn and still as
 * the generator left it, lifts, unless the player already has {@code driftMostNear} (12) drifting rocks loaded round it or an addon
 * cancels {@link AsteroidDriftEvent}. A rock lifts once: its blocks are gone from where it was generated, so it is never untouched again.
 */
@EventBusSubscriber(modid = VoidReclaimer.MOD_ID)
public final class DriftingRocks {
    /** The name a drifting rock goes by, as a ship. */
    public static final String NAME = "void_reclaimer:drifting_rock";
    /** The slowest and fastest push, in blocks a second. */
    public static final double SLOWEST = 0.2;
    public static final double FASTEST = 1.0;
    /** The fastest tumble, in radians a second: one turn a minute. */
    public static final double MOST_TUMBLE = 2.0 * Math.PI / 60.0;
    /** How often, in ticks, the drift looks round each player. */
    static final int LOOK_EVERY = 20;
    /** How far round a player, in blocks, its drifting rocks are counted against {@code asteroids.driftMostNear}. */
    public static final double AROUND = 256.0;
    /** The most rocks one look lifts round one player, so a field met at speed lifts over a few seconds, not in one tick. */
    static final int MOST_A_LOOK = 2;
    /** How long, in ticks, a chosen rock that could not lift (touched, cancelled, refused by Sable) waits before it is looked at again. */
    static final long WAIT = 1_200L;
    private static final long SALT = 0x5EED_D21F_7A57_0C4BL;

    private static volatile boolean paused;
    /** Each level's field and the chosen rocks that wait, by their seed, with the game time they may be looked at again. */
    private static final Map<ServerLevel, Seen> SEEN = new WeakHashMap<>();

    private DriftingRocks() {}

    private static final class Seen {
        long seed;
        Vec3 spawn;
        AsteroidField field;
        final Map<Long, Long> waiting = new java.util.HashMap<>();
    }

    /** The numbers the drift goes by, from config. */
    public record Settings(double share, int mostNear, double clearOfSpawn, double approach, double slowest, double fastest, double mostTumble,
            Vec3 spawn) {
        public static Settings fromConfig() {
            return new Settings(Config.DRIFT_SHARE.get(), Config.DRIFT_MOST_NEAR.get(), Config.DRIFT_CLEAR_OF_SPAWN.get(), Config.DRIFT_APPROACH.get(),
                    Config.DRIFT_SLOWEST.get(), Config.DRIFT_FASTEST.get(), Config.DRIFT_MOST_TUMBLE.get() * 2.0 * Math.PI / 60.0, SpawnHandler.spawnPosition());
        }
    }

    /**
     * Stops or starts the drift by itself, whatever the config says. For the GameTest server only: its world's rocks lie where a random seed
     * puts them, and its test players fly about them, so there rocks drift only in their own tests.
     */
    public static void pause(boolean pause) {
        paused = pause;
    }

    /** Forgets that the rock of {@code noiseSeed} waits to be looked at again, in {@code level}: for tests, which reuse their rocks. */
    public static void forget(ServerLevel level, long noiseSeed) {
        Seen seen = SEEN.get(level);
        if (seen != null) {
            seen.waiting.remove(noiseSeed);
        }
    }

    /** Whether a test has stopped the drift by itself. */
    public static boolean paused() {
        return paused;
    }

    /**
     * Whether the rock of {@code noiseSeed} is one of the {@code share} that drift: the same rocks in every world of a seed, whoever comes
     * near them first.
     */
    public static boolean chosen(long noiseSeed, double share) {
        if (share <= 0.0) {
            return false;
        }
        if (share >= 1.0) {
            return true;
        }
        long z = noiseSeed ^ SALT;
        z = (z ^ (z >>> 30)) * 0xBF58_476D_1CE4_E5B9L;
        z = (z ^ (z >>> 27)) * 0x94D0_49BB_1331_11EBL;
        z = z ^ (z >>> 31);
        return (z >>> 11) * 0x1.0p-53 < share;
    }

    /** A push and a tumble: the velocity in blocks a second and the spin in radians a second, along the world's axes. */
    public record Motion(Vector3d velocity, Vector3d spin) {}

    /** The blocks of {@code body} as the generator placed them ({@link AsteroidChunkGenerator#fillAsteroids}): every block whose middle it holds. */
    public static List<BlockPos> blocksOf(AsteroidBody body) {
        List<BlockPos> out = new ArrayList<>();
        double extent = body.maxExtent();
        Vec3 c = body.center();
        for (int x = Mth.floor(c.x - extent); x <= Mth.ceil(c.x + extent); x++) {
            for (int y = Mth.floor(c.y - extent); y <= Mth.ceil(c.y + extent); y++) {
                for (int z = Mth.floor(c.z - extent); z <= Mth.ceil(c.z + extent); z++) {
                    if (body.contains(x + 0.5, y + 0.5, z + 0.5)) {
                        out.add(new BlockPos(x, y, z));
                    }
                }
            }
        }
        return out;
    }

    /**
     * Whether {@code body}'s rock is as the generator left it, so it may lift: its chunks loaded, every block of it still a block that may
     * drift ({@link ModBlocks#DRIFTING_ROCK}), and nothing within a block of it but air and what drifts along on it
     * ({@link ModBlocks#DRIFTS_ALONG}, such as the snow that settles on rocks high in deep space). A rock someone has started to mine or
     * build on stays where it is (the page's row {@code n1119g-drift-when}).
     */
    public static boolean untouched(Level level, AsteroidBody body, List<BlockPos> blocks) {
        if (blocks.isEmpty()) {
            return false;
        }
        if (!loaded(level, body)) {
            return false;
        }
        Set<BlockPos> rock = new HashSet<>(blocks);
        for (BlockPos pos : BlockPos.betweenClosed(near(body, -1), near(body, 1))) {
            var state = level.getBlockState(pos);
            if (rock.contains(pos) ? !state.is(ModBlocks.DRIFTING_ROCK) : !state.isAir() && !restsOn(state, pos, rock)) {
                return false;
            }
        }
        return true;
    }

    /** Whether {@code state} at {@code pos}, beside a rock of the blocks {@code rock}, drifts along with it: one of {@link ModBlocks#DRIFTS_ALONG} touching a face of it. */
    static boolean restsOn(BlockState state, BlockPos pos, Set<BlockPos> rock) {
        if (!state.is(ModBlocks.DRIFTS_ALONG)) {
            return false;
        }
        for (Direction side : Direction.values()) {
            if (rock.contains(pos.relative(side))) {
                return true;
            }
        }
        return false;
    }

    /** The blocks of {@link ModBlocks#DRIFTS_ALONG} touching a face of the rock {@code blocks} in {@code level}, which lift with it. */
    public static List<BlockPos> along(Level level, List<BlockPos> blocks) {
        Set<BlockPos> rock = new HashSet<>(blocks);
        Set<BlockPos> out = new java.util.LinkedHashSet<>();
        for (BlockPos pos : blocks) {
            for (Direction side : Direction.values()) {
                BlockPos next = pos.relative(side);
                if (!rock.contains(next) && level.getBlockState(next).is(ModBlocks.DRIFTS_ALONG)) {
                    out.add(next);
                }
            }
        }
        return new ArrayList<>(out);
    }

    /**
     * Whether {@code body} may ever drift by {@code rules}: not a rock big enough to pull, whose field (and Dense Core) stays where it was
     * generated ({@link NaturalGravity#field}).
     */
    public static boolean mayDrift(AsteroidBody body, NaturalGravity.Rules rules) {
        return NaturalGravity.field(body, rules) == null;
    }

    /** Whether every chunk within a block of {@code body}'s rock is loaded. */
    static boolean loaded(Level level, AsteroidBody body) {
        return level.hasChunksAt(near(body, -1), near(body, 1));
    }

    /** The corner of the box a block round {@code body}'s rock, the low one for {@code side} -1, the high one for 1. */
    private static BlockPos near(AsteroidBody body, int side) {
        double reach = side * (body.maxExtent() + 1);
        Vec3 c = body.center();
        return BlockPos.containing(c.x + reach, c.y + reach, c.z + reach);
    }

    /** A push of {@link #SLOWEST} to {@link #FASTEST} blocks a second and a tumble of up to {@link #MOST_TUMBLE}, each about a random way. */
    public static Motion motion(RandomSource random) {
        return motion(random, SLOWEST, FASTEST, MOST_TUMBLE);
    }

    /** A push of {@code slowest} to {@code fastest} blocks a second and a tumble of up to {@code mostTumble} radians a second, each about a random way. */
    public static Motion motion(RandomSource random, double slowest, double fastest, double mostTumble) {
        double speed = Mth.lerp(random.nextDouble(), slowest, Math.max(slowest, fastest));
        double tumble = random.nextDouble() * mostTumble;
        return new Motion(direction(random).mul(speed), direction(random).mul(tumble));
    }

    private static Vector3d direction(RandomSource random) {
        double y = random.nextDouble() * 2.0 - 1.0;
        double angle = random.nextDouble() * Math.PI * 2.0;
        double ring = Math.sqrt(1.0 - y * y);
        return new Vector3d(ring * Math.cos(angle), y, ring * Math.sin(angle));
    }

    /**
     * Lifts {@code rock}, a rock of the world, into a ship of its own named {@link #NAME}, with what drifts along on it ({@link #along}),
     * and sets it moving by {@code motion}; null if Sable made no ship of them.
     */
    @Nullable
    public static ServerSubLevel lift(ServerLevel level, List<BlockPos> rock, Motion motion) {
        return lift(level, rock, motion, NAME);
    }

    /** The same, naming the ship {@code name} (a rogue wreck's, {@code discovery/RogueWreckDiscovery}). */
    @Nullable
    public static ServerSubLevel lift(ServerLevel level, List<BlockPos> rock, Motion motion, String name) {
        if (rock.isEmpty()) {
            return null;
        }
        List<BlockPos> blocks = new ArrayList<>(rock);
        blocks.addAll(along(level, rock));
        BlockPos min = blocks.get(0);
        BlockPos max = blocks.get(0);
        for (BlockPos pos : blocks) {
            min = BlockPos.min(min, pos);
            max = BlockPos.max(max, pos);
        }
        ServerSubLevel ship = SubLevelAssemblyHelper.assembleBlocks(level, blocks.get(0), blocks, new BoundingBox3i(min, max));
        if (ship == null) {
            return null;
        }
        ship.setName(name);
        RigidBodyHandle handle = RigidBodyHandle.of(ship);
        if (handle != null && handle.isValid()) {
            handle.addLinearAndAngularVelocity(motion.velocity(), motion.spin());
        }
        return ship;
    }

    /** The drifting rocks in {@code level} now. */
    public static List<ServerSubLevel> drifting(ServerLevel level) {
        return named(level, NAME);
    }

    /** The ships of {@code level} named {@code name} now, not removed. */
    public static List<ServerSubLevel> named(ServerLevel level, String name) {
        List<ServerSubLevel> out = new ArrayList<>();
        SubLevelContainer container = SubLevelContainer.getContainer(level);
        if (container != null) {
            for (var sub : container.getAllSubLevels()) {
                if (sub instanceof ServerSubLevel ship && !ship.isRemoved() && name.equals(ship.getName())) {
                    out.add(ship);
                }
            }
        }
        return out;
    }

    /**
     * The asteroids of {@code level}, as its generator places them ({@code AsteroidChunkGenerator}), kept while its seed and the spawn stay;
     * null where the level's rocks are not ours (no {@code asteroid_seed}: a datapack's own generator).
     */
    @Nullable
    public static AsteroidField field(ServerLevel level) {
        Long seed = level.getExistingDataOrNull(ModAttachments.ASTEROID_SEED);
        if (seed == null) {
            return null;
        }
        Vec3 spawn = SpawnHandler.spawnPosition();
        Seen seen = SEEN.computeIfAbsent(level, key -> new Seen());
        if (seen.field == null || seen.seed != seed || !spawn.equals(seen.spawn)) {
            seen.seed = seed;
            seen.spawn = spawn;
            seen.field = new AsteroidField(seed, spawn, AsteroidChunkGenerator.SPAWN_CLEARANCE);
            seen.waiting.clear();
        }
        return seen.field;
    }

    @SubscribeEvent
    static void onLevelTick(LevelTickEvent.Post event) {
        if (event.getLevel() instanceof ServerLevel level && level.getGameTime() % LOOK_EVERY == 0 && !paused && Config.DRIFT.get()
                && ModDimensions.isDeepSpace(level)) {
            AsteroidField field = field(level);
            if (field == null) {
                return;
            }
            Settings settings = Settings.fromConfig();
            for (ServerPlayer player : level.players()) {
                if (!player.isSpectator()) {
                    look(level, player, smallNear(field, level, player.position(), settings.approach()), settings);
                }
            }
        }
    }

    /**
     * One look round {@code player} at the small rocks {@code near} it, nearest first: lifts the chosen ones that may drift, at most
     * {@link #MOST_A_LOOK}, while the player has fewer than {@code mostNear} drifting rocks round it; the rocks lifted.
     */
    public static List<ServerSubLevel> look(ServerLevel level, ServerPlayer player, List<AsteroidBody> near, Settings settings) {
        List<ServerSubLevel> out = new ArrayList<>();
        int around = 0;
        for (ServerSubLevel ship : drifting(level)) {
            if (where(ship).distanceTo(player.position()) <= AROUND) {
                around++;
            }
        }
        Map<Long, Long> waiting = SEEN.computeIfAbsent(level, key -> new Seen()).waiting;
        long now = level.getGameTime();
        for (AsteroidBody body : near) {
            if (out.size() >= MOST_A_LOOK || around >= settings.mostNear()) {
                break;
            }
            if (body.size() != AsteroidBody.Size.SMALL || !chosen(body.noiseSeed(), settings.share())
                    || body.center().distanceTo(settings.spawn()) < settings.clearOfSpawn()) {
                continue;
            }
            Long until = waiting.get(body.noiseSeed());
            if (until != null && now < until) {
                continue;
            }
            if (!loaded(level, body)) {
                // Not all loaded yet, as when a player comes in fast: looked at again at the next look, with no wait.
                continue;
            }
            List<BlockPos> blocks = blocksOf(body);
            if (!untouched(level, body, blocks)) {
                waiting.put(body.noiseSeed(), now + WAIT);
                continue;
            }
            Motion motion = motion(level.getRandom(), settings.slowest(), settings.fastest(), settings.mostTumble());
            AsteroidDriftEvent event = NeoForge.EVENT_BUS.post(new AsteroidDriftEvent(level, player, body.center(), body.radius(), body.kind(), blocks,
                    new Vec3(motion.velocity().x, motion.velocity().y, motion.velocity().z), new Vec3(motion.spin().x, motion.spin().y, motion.spin().z)));
            if (event.isCanceled()) {
                waiting.put(body.noiseSeed(), now + WAIT);
                continue;
            }
            Vec3 velocity = event.getVelocity();
            Vec3 spin = event.getSpin();
            ServerSubLevel ship = lift(level, blocks, new Motion(new Vector3d(velocity.x, velocity.y, velocity.z), new Vector3d(spin.x, spin.y, spin.z)));
            if (ship == null) {
                waiting.put(body.noiseSeed(), now + WAIT);
                continue;
            }
            waiting.remove(body.noiseSeed());
            out.add(ship);
            around++;
            VoidReclaimer.LOGGER.debug("[drift] a rock of {} blocks at {} started drifting near {}", blocks.size(), body.center(), player.getScoreboardName());
        }
        return out;
    }

    /** Where {@code ship} is in the world. */
    public static Vec3 where(ServerSubLevel ship) {
        var at = ship.logicalPose().position();
        return new Vec3(at.x(), at.y(), at.z());
    }

    /**
     * The small rocks of {@code field} that may drift by the natural gravity rules now ({@link #mayDrift}), whose middle is within
     * {@code range} blocks of {@code at} and inside {@code level}'s height, nearest first.
     */
    public static List<AsteroidBody> smallNear(AsteroidField field, Level level, Vec3 at, double range) {
        return smallNear(field, level.getMinBuildHeight(), level.getMaxBuildHeight(), at, range, NaturalFields.rules());
    }

    /**
     * The same by {@code rules}, between {@code minY} and below {@code maxY}: every small rock there for rules that are off. Pure, for
     * tests.
     */
    public static List<AsteroidBody> smallNear(AsteroidField field, int minY, int maxY, Vec3 at, double range, NaturalGravity.Rules rules) {
        List<AsteroidBody> out = new ArrayList<>();
        int cells = Mth.ceil(range / AsteroidField.CELL);
        int cx = Mth.floor(at.x / AsteroidField.CELL);
        int cy = Mth.floor(at.y / AsteroidField.CELL);
        int cz = Mth.floor(at.z / AsteroidField.CELL);
        for (int dx = -cells; dx <= cells; dx++) {
            for (int dy = -cells; dy <= cells; dy++) {
                for (int dz = -cells; dz <= cells; dz++) {
                    for (AsteroidBody body : field.bodiesIn(cx + dx, cy + dy, cz + dz)) {
                        if (body.size() == AsteroidBody.Size.SMALL && body.center().distanceTo(at) <= range
                                && Mth.floor(body.center().y - body.maxExtent()) >= minY && Mth.ceil(body.center().y + body.maxExtent()) < maxY
                                && mayDrift(body, rules)) {
                            out.add(body);
                        }
                    }
                }
            }
        }
        out.sort(Comparator.comparingDouble(body -> body.center().distanceToSqr(at)));
        return out;
    }

    /**
     * Why {@code body}'s rock may lift or may not, in one line for {@code debug drift why}: where it is and how many blocks, whether it
     * pulls (and so never drifts), whether its chunks are loaded, how many of its blocks are not rock that drifts and how many blocks round
     * it are neither air nor drifting along on it, each with the first found, and how many drift along. It reads as {@link #untouched}
     * does, with nothing changed.
     */
    public static String why(Level level, AsteroidBody body, NaturalGravity.Rules rules) {
        List<BlockPos> blocks = blocksOf(body);
        Vec3 c = body.center();
        String rock = String.format(java.util.Locale.ROOT, "rock at %.0f %.0f %.0f, %d blocks", c.x, c.y, c.z, blocks.size());
        if (blocks.isEmpty()) {
            return rock + ": no blocks";
        }
        if (!mayDrift(body, rules)) {
            return rock + ": it pulls, so it never drifts";
        }
        BlockPos low = BlockPos.containing(c.x - body.maxExtent() - 1, c.y - body.maxExtent() - 1, c.z - body.maxExtent() - 1);
        BlockPos high = BlockPos.containing(c.x + body.maxExtent() + 1, c.y + body.maxExtent() + 1, c.z + body.maxExtent() + 1);
        if (!level.hasChunksAt(low, high)) {
            return rock + ": not loaded";
        }
        Set<BlockPos> inRock = new HashSet<>(blocks);
        int notRock = 0;
        int notAir = 0;
        int along = 0;
        String firstNotRock = "";
        String firstNotAir = "";
        String firstAlong = "";
        for (BlockPos pos : BlockPos.betweenClosed(low, high)) {
            var state = level.getBlockState(pos);
            if (inRock.contains(pos)) {
                if (!state.is(ModBlocks.DRIFTING_ROCK) && notRock++ == 0) {
                    firstNotRock = first(state, pos);
                }
            } else if (restsOn(state, pos, inRock)) {
                if (along++ == 0) {
                    firstAlong = first(state, pos);
                }
            } else if (!state.isAir() && notAir++ == 0) {
                firstNotAir = first(state, pos);
            }
        }
        String carried = along == 0 ? "" : ", " + along + " blocks drift along on it" + firstAlong;
        if (notRock == 0 && notAir == 0) {
            return rock + ": untouched, it may lift" + carried;
        }
        return rock + ": " + notRock + " of its blocks not rock that drifts" + firstNotRock + ", " + notAir + " blocks round it not air" + firstNotAir + carried;
    }

    private static String first(BlockState state, BlockPos pos) {
        return " (first " + BuiltInRegistries.BLOCK.getKey(state.getBlock()) + " at " + pos.toShortString() + ")";
    }
}
