package com.voidreclaimer.space;

import com.voidreclaimer.Config;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.asteroid.AsteroidChunkGenerator;
import com.voidreclaimer.asteroid.AsteroidField;
import com.voidreclaimer.registry.ModAttachments;
import com.voidreclaimer.asteroid.AsteroidBody;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.level.LevelEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;

/**
 * The natural gravity fields of a level's big asteroids ({@link NaturalGravity}), on both sides: the client moves its own player, so it
 * needs them as much as the server. The server tells each client the seed its rocks come from (the synced {@code asteroid_seed} level
 * attachment, as the dust field's seed is told), and each side works the fields out a cell at a time, as it is asked.
 */
@EventBusSubscriber(modid = VoidReclaimer.MOD_ID)
public final class NaturalFields {
    private static final int CACHE_LIMIT = 512;
    /** Ticks between looks at how much is left of the rocks near each player: five seconds. */
    public static final int MEASURE_EVERY = 100;

    private static final class Loaded {
        long seed;
        Vec3 spawn;
        NaturalGravity.Rules rules;
        AsteroidField asteroids;
        final Long2ObjectOpenHashMap<List<GravityFields.Field>> cells = new Long2ObjectOpenHashMap<>();
        /** The record of wear {@link #wornCells} were scaled by: a new record (they are never changed in place) starts them over. */
        RockWear wornFor;
        final Long2ObjectOpenHashMap<List<GravityFields.Field>> wornCells = new Long2ObjectOpenHashMap<>();
        /** The cells as made, and as worn by {@link #wornFor}: made once, not once a call, as this is asked for every body every tick. */
        final NaturalGravity.Cells whole = (cx, cy, cz) -> cell(this, cx, cy, cz);
        final NaturalGravity.Cells worn = (cx, cy, cz) -> wornCell(this, wornFor, cx, cy, cz);
    }

    /** Each level's fields are read on its own thread only, the server's or the client's. */
    private static final Map<LevelAccessor, Loaded> LEVELS = new ConcurrentHashMap<>();

    private static volatile boolean paused;

    private NaturalFields() {}

    /**
     * Turns every natural field off or on again, whatever the config says. For the GameTest server only: its world's rocks lie where a
     * random seed puts them, and tests at fixed places measure exact pulls, so there natural gravity runs only in its own tests.
     */
    public static void pause(boolean pause) {
        paused = pause;
    }

    /** The rules now, from the config. */
    public static NaturalGravity.Rules rules() {
        return new NaturalGravity.Rules(Config.NATURAL_GRAVITY_MIN_BLOCKS.get(), Config.NATURAL_GRAVITY_STRENGTH.get(), Config.NATURAL_GRAVITY_REACH.get());
    }

    /** The natural fields whose sphere holds {@code at}: none outside deep space, or on a client not yet told the seed. */
    public static List<GravityFields.Field> at(Level level, Vec3 at) {
        Loaded loaded = loaded(level);
        if (loaded == null) {
            return List.of();
        }
        RockWear wear = level.getExistingDataOrNull(ModAttachments.ROCK_WEAR);
        if (wear == null || wear.left().isEmpty()) {
            return NaturalGravity.at(at, loaded.whole);
        }
        // A mined rock pulls by what is left of it, and one whose core block is gone not at all. Worked out once a cell for each record
        // of wear, not once a call: this is asked for every body, every tick.
        if (loaded.wornFor != wear) {
            loaded.wornFor = wear;
            loaded.wornCells.clear();
        }
        return NaturalGravity.at(at, loaded.worn);
    }

    private static List<GravityFields.Field> wornCell(Loaded loaded, RockWear wear, int cx, int cy, int cz) {
        long key = key(cx, cy, cz);
        List<GravityFields.Field> worn = loaded.wornCells.get(key);
        if (worn == null) {
            if (loaded.wornCells.size() > CACHE_LIMIT) {
                loaded.wornCells.clear();
            }
            List<GravityFields.Field> whole = cell(loaded, cx, cy, cz);
            worn = new ArrayList<>(whole.size());
            for (GravityFields.Field field : whole) {
                GravityFields.Field left = NaturalGravity.worn(field, wear.left(field.centre()));
                if (left != null) {
                    worn.add(left);
                }
            }
            loaded.wornCells.put(key, worn);
        }
        return worn;
    }

    private static long key(int cx, int cy, int cz) {
        return ((long) (cx & 0x1FFFFF) << 42) | ((long) (cy & 0x1FFFFF) << 21) | (cz & 0x1FFFFF);
    }

    /**
     * Looks at every big rock whose field, whole, reaches {@code at}, and records how much of each is left ({@link RockWear}): a sample of
     * its blocks counted, and its core block. Blocks in chunks not loaded are not counted, and a rock mostly unloaded keeps what it had.
     * The server does this for the rocks near each player every {@value #MEASURE_EVERY} ticks; any way a block goes or comes back counts.
     */
    public static void measure(ServerLevel level, Vec3 at) {
        Loaded loaded = loaded(level);
        if (loaded == null) {
            return;
        }
        RockWear before = level.getExistingDataOrNull(ModAttachments.ROCK_WEAR);
        RockWear wear = before == null ? RockWear.NONE : before;
        for (AsteroidBody body : NaturalGravity.bodiesAt(loaded.asteroids, loaded.rules, at)) {
            List<BlockPos> samples = NaturalGravity.samples(body);
            int seen = 0;
            int solid = 0;
            for (BlockPos pos : samples) {
                Boolean there = there(level, pos);
                if (there != null) {
                    seen++;
                    solid += there ? 1 : 0;
                }
            }
            Vec3 centre = body.center();
            wear = wear.with(centre, NaturalGravity.left(solid, seen, samples.size(), there(level, BlockPos.containing(centre)), wear.left(centre)));
        }
        if (wear != before && !(before == null && wear.left().isEmpty())) {
            level.setData(ModAttachments.ROCK_WEAR, wear);
        }
    }

    /**
     * For {@code debug rockwear}: each big rock whose field, whole, reaches {@code at}, nearest first: where its core block is and how
     * far, whether that block is there, the share of the rock left on record, and its pull at {@code at} whole and as worn. It reads
     * the record and looks at the core block; it measures nothing itself.
     */
    public static List<String> readout(ServerLevel level, Vec3 at) {
        if (!ModDimensions.isDeepSpace(level)) {
            return List.of("Rocks pull only in deep space");
        }
        Loaded loaded = loaded(level);
        if (loaded == null) {
            return List.of(paused ? "Natural gravity is paused (a test's switch)" : "Natural gravity is off (config), or this world's rocks aren't ours");
        }
        RockWear before = level.getExistingDataOrNull(ModAttachments.ROCK_WEAR);
        RockWear wear = before == null ? RockWear.NONE : before;
        List<AsteroidBody> bodies = new ArrayList<>(NaturalGravity.bodiesAt(loaded.asteroids, loaded.rules, at));
        bodies.sort(java.util.Comparator.comparingDouble(body -> body.center().distanceToSqr(at)));
        if (bodies.isEmpty()) {
            return List.of("No big rock's field reaches here (" + wear.left().size() + " mined rocks on record in this level)");
        }
        List<String> out = new ArrayList<>();
        for (AsteroidBody body : bodies) {
            Vec3 centre = body.center();
            BlockPos core = BlockPos.containing(centre);
            Boolean there = there(level, core);
            float left = wear.left(centre);
            GravityFields.Field whole = NaturalGravity.field(body, loaded.rules);
            GravityFields.Field worn = NaturalGravity.worn(whole, left);
            out.add(String.format(java.util.Locale.ROOT, "Rock of about %d blocks, core at %d %d %d (%.1f away, its field reaches %.1f): core block %s, %.0f%% left",
                    (int) NaturalGravity.blocks(body), core.getX(), core.getY(), core.getZ(), Math.sqrt(centre.distanceToSqr(at)), whole.radius(),
                    there == null ? "not loaded" : there ? "there" : "gone", 100.0 * left));
            out.add(String.format(java.util.Locale.ROOT, "  pull here %.4f b/t² (%.0f%% of normal); whole it would be %.4f", worn == null ? 0.0 : worn.pull(at).length(),
                    worn == null ? 0.0 : 100.0 * worn.pull(at).length() / GravityField.NORMAL, whole.pull(at).length()));
        }
        return out;
    }

    /** Whether a block is at {@code pos}, or null where its chunk is not loaded (never loading one to look) or the world does not reach. */
    @javax.annotation.Nullable
    private static Boolean there(ServerLevel level, BlockPos pos) {
        // Past the top or bottom of the world there was never a block to mine.
        LevelChunk chunk = level.isOutsideBuildHeight(pos) ? null : level.getChunkSource().getChunkNow(pos.getX() >> 4, pos.getZ() >> 4);
        return chunk == null ? null : !chunk.getBlockState(pos).isAir();
    }

    @SubscribeEvent
    static void onLevelTick(LevelTickEvent.Post event) {
        if (event.getLevel() instanceof ServerLevel level && level.getGameTime() % MEASURE_EVERY == 0 && !paused && ModDimensions.isDeepSpace(level)) {
            for (ServerPlayer player : level.players()) {
                measure(level, player.position());
            }
        }
    }

    private static List<GravityFields.Field> cell(Loaded loaded, int cx, int cy, int cz) {
        long key = key(cx, cy, cz);
        List<GravityFields.Field> fields = loaded.cells.get(key);
        if (fields == null) {
            if (loaded.cells.size() > CACHE_LIMIT) {
                loaded.cells.clear();
            }
            fields = NaturalGravity.fieldsIn(loaded.asteroids, cx, cy, cz, loaded.rules);
            loaded.cells.put(key, fields);
        }
        return fields;
    }

    /** This level's rocks and rules, made anew when the seed, the spawn or a rule changed. */
    @javax.annotation.Nullable
    private static Loaded loaded(Level level) {
        if (paused || !ModDimensions.isDeepSpace(level)) {
            return null;
        }
        Long seed = level.getExistingDataOrNull(ModAttachments.ASTEROID_SEED);
        NaturalGravity.Rules rules = rules();
        if (seed == null || rules.off()) {
            return null;
        }
        Vec3 spawn = SpawnHandler.spawnPosition();
        Loaded loaded = LEVELS.computeIfAbsent(level, key -> new Loaded());
        if (loaded.asteroids == null || loaded.seed != seed || !spawn.equals(loaded.spawn) || !rules.equals(loaded.rules)) {
            loaded.seed = seed;
            loaded.spawn = spawn;
            loaded.rules = rules;
            loaded.asteroids = new AsteroidField(seed, spawn, AsteroidChunkGenerator.SPAWN_CLEARANCE);
            loaded.cells.clear();
            loaded.wornCells.clear();
        }
        return loaded;
    }

    @SubscribeEvent
    static void onLevelLoad(LevelEvent.Load event) {
        // Only where the rocks are ours: a datapack's own generator for deep space has no such asteroids to pull.
        if (event.getLevel() instanceof ServerLevel level && ModDimensions.isDeepSpace(level)
                && level.getChunkSource().getGenerator() instanceof AsteroidChunkGenerator) {
            level.setData(ModAttachments.ASTEROID_SEED, level.getSeed());
        }
    }

    @SubscribeEvent
    static void onLevelUnload(LevelEvent.Unload event) {
        LEVELS.remove(event.getLevel());
    }
}
