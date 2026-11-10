package com.voidreclaimer.space;

import com.voidreclaimer.Config;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.asteroid.AsteroidChunkGenerator;
import com.voidreclaimer.asteroid.AsteroidField;
import com.voidreclaimer.registry.ModAttachments;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.level.LevelEvent;

/**
 * The natural gravity fields of a level's big asteroids ({@link NaturalGravity}), on both sides: the client moves its own player, so it
 * needs them as much as the server. The server tells each client the seed its rocks come from (the synced {@code asteroid_seed} level
 * attachment, as the dust field's seed is told), and each side works the fields out a cell at a time, as it is asked.
 */
@EventBusSubscriber(modid = VoidReclaimer.MOD_ID)
public final class NaturalFields {
    private static final int CACHE_LIMIT = 512;

    private static final class Loaded {
        long seed;
        Vec3 spawn;
        NaturalGravity.Rules rules;
        AsteroidField asteroids;
        final Map<Long, List<GravityFields.Field>> cells = new HashMap<>();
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
        return NaturalGravity.at(at, (cx, cy, cz) -> cell(loaded, cx, cy, cz));
    }

    private static List<GravityFields.Field> cell(Loaded loaded, int cx, int cy, int cz) {
        long key = ((long) (cx & 0x1FFFFF) << 42) | ((long) (cy & 0x1FFFFF) << 21) | (cz & 0x1FFFFF);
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
