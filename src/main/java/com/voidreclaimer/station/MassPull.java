package com.voidreclaimer.station;

import com.voidreclaimer.Config;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.api.gravity.PulledMass;
import com.voidreclaimer.ship.Ships;
import com.voidreclaimer.space.GravityField;
import com.voidreclaimer.space.GravityFields;
import dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.level.LevelEvent;
import org.joml.Quaterniond;
import org.joml.Vector3d;

/**
 * Gravity fields pulling on Artificial Mass blocks and an addon's pulled masses ({@link PulledMass}; every block kept here is one),
 * and through them on the vessels that carry them (held bodies plan Track G4, the owner's answers of 2026-11-10 and 2026-11-11): a step of the ship layer ({@code ship/motion/ShipLayer}). After each physics step, every running mass
 * block aboard a vessel is pushed where it stands by all the fields that reach it ({@link GravityFields#at}: every generator's, its own
 * vessel's included, big asteroids' natural gravity and Dense Cores'), added up to no more than normal gravity, by its mass as set
 * ({@link MassRules#impulse}). A push off the vessel's centre of mass turns it. A vessel with no running mass block is never touched,
 * and a mass block in the world, on no vessel, does nothing. Server only.
 */
@EventBusSubscriber(modid = VoidReclaimer.MOD_ID)
public final class MassPull {
    private static final class Loaded {
        final Set<BlockEntity> blocks = ConcurrentHashMap.newKeySet();
        long tick = Long.MIN_VALUE;
        Map<UUID, List<BlockEntity>> byShip = Map.of();
        /** Each vessel's push at its last physics step, as a share of normal gravity on one full mass block, for the readouts. */
        final Map<UUID, Vec3> pushed = new ConcurrentHashMap<>();
    }

    private static final Map<LevelAccessor, Loaded> LEVELS = new ConcurrentHashMap<>();

    private MassPull() {}

    /** A mass block came into its level on the server: placed, or its chunk loaded. */
    public static <T extends BlockEntity & PulledMass> void add(T block) {
        if (block.getLevel() instanceof ServerLevel level) {
            Loaded loaded = LEVELS.computeIfAbsent(level, key -> new Loaded());
            loaded.blocks.add(block);
            loaded.tick = Long.MIN_VALUE;
        }
    }

    /** A mass block left: broken, or its chunk unloaded. */
    public static <T extends BlockEntity & PulledMass> void remove(T block) {
        Loaded loaded = block.getLevel() == null ? null : LEVELS.get(block.getLevel());
        if (loaded != null) {
            loaded.blocks.remove(block);
            loaded.tick = Long.MIN_VALUE;
        }
    }

    /** How many mass blocks {@code level} has loaded, running or not. */
    public static int blocks(ServerLevel level) {
        Loaded loaded = LEVELS.get(level);
        return loaded == null ? 0 : loaded.blocks.size();
    }

    /**
     * What pushed {@code ship} at its last physics step: every field's pull on each of its mass blocks times that block's mass, added
     * up, so 2 is two full blocks in normal gravity. Zero for a vessel nothing pushed.
     */
    public static Vec3 pushed(ServerSubLevel ship) {
        Loaded loaded = LEVELS.get(ship.getLevel());
        Vec3 pushed = loaded == null ? null : loaded.pushed.get(ship.getUniqueId());
        return pushed == null ? Vec3.ZERO : pushed;
    }

    /** Every field's pull at {@code world}, added up to no more than normal gravity, in blocks a tick each tick: what a mass block there feels. */
    public static Vec3 pullAt(ServerLevel level, Vec3 world) {
        Vec3 pull = Vec3.ZERO;
        for (GravityFields.Field field : GravityFields.at(level, world)) {
            pull = GravityField.add(pull, field.pull(world));
        }
        return pull;
    }

    /**
     * What a mass block of {@code ship} at {@code world} feels: other vessels' fields and the world's where it is now, and its own
     * vessel's where it was when they were placed, {@code lag} ago.
     */
    private static Vec3 pullAt(ServerLevel level, ServerSubLevel ship, Vec3 world, @javax.annotation.Nullable Vec3 lag) {
        if (lag == null || lag.lengthSqr() == 0.0) {
            return pullAt(level, world);
        }
        UUID id = ship.getUniqueId();
        Vec3 pull = Vec3.ZERO;
        for (GravityFields.Field field : GravityFields.at(level, world)) {
            if (!id.equals(field.ship())) {
                pull = GravityField.add(pull, field.pull(world));
            }
        }
        Vec3 then = world.subtract(lag);
        for (GravityFields.Field field : GravityFields.at(level, then)) {
            if (id.equals(field.ship())) {
                pull = GravityField.add(pull, field.pull(then));
            }
        }
        return pull;
    }

    /** Every mass block {@code level} has loaded (each a {@link PulledMass}), running or not, aboard a vessel or in the world: for {@code debug mass}. */
    public static List<BlockEntity> loaded(ServerLevel level) {
        Loaded loaded = LEVELS.get(level);
        List<BlockEntity> blocks = new ArrayList<>();
        if (loaded != null) {
            for (BlockEntity block : loaded.blocks) {
                if (!block.isRemoved() && block.getLevel() == level) {
                    blocks.add(block);
                }
            }
        }
        return blocks;
    }

    /**
     * The gravity {@code block} stands in now, exactly as {@link #push} reads it for a block aboard {@code ship}; for one in the world
     * ({@code ship} null), what the fields give at its place, though nothing is pushed there.
     */
    public static Vec3 felt(ServerLevel level, @javax.annotation.Nullable ServerSubLevel ship, BlockEntity block) {
        Vec3 local = Vec3.atCenterOf(block.getBlockPos());
        if (ship == null) {
            return pullAt(level, local);
        }
        return pullAt(level, ship, ship.logicalPose().transformPosition(local), lag(level, ship));
    }

    /**
     * How far {@code ship} has moved since this tick's fields were placed, or null if it makes none. A vessel's own fields are placed
     * once a tick and it moves every physics step, so they trail it by up to a tick: at 30 blocks a second, a block and a half, which
     * put a deck's mass blocks out of its own field and cut a drive out at exactly that speed (measured 2026-11-11). So its own fields
     * are read where the block was when they were placed, which is where the block is in the vessel. A turn within the tick is let go.
     */
    @javax.annotation.Nullable
    private static Vec3 lag(ServerLevel level, ServerSubLevel ship) {
        for (GravityFields.Field field : GravityFields.fields(level)) {
            if (ship.getUniqueId().equals(field.ship())) {
                return ship.logicalPose().transformPosition(field.localCentre()).subtract(field.centre());
            }
        }
        return null;
    }

    /** One physics step of {@code seconds} for {@code ship}: the fields push it at each of its running mass blocks. */
    public static void push(ServerLevel level, ServerSubLevel ship, RigidBodyHandle handle, double seconds) {
        Loaded loaded = LEVELS.get(level);
        if (loaded == null || loaded.blocks.isEmpty()) {
            return;
        }
        List<BlockEntity> aboard = aboard(level, loaded).get(ship.getUniqueId());
        if (aboard == null) {
            loaded.pushed.remove(ship.getUniqueId());
            return;
        }
        double kilograms = Config.MASS_KILOGRAMS.get();
        Quaterniond toShip = new Quaterniond(Ships.orientation(ship)).conjugate();
        Vec3 lag = lag(level, ship);
        Vec3 total = Vec3.ZERO;
        for (BlockEntity block : aboard) {
            double mass = block.isRemoved() ? 0.0 : held(((PulledMass) block).pulledMass());
            if (mass <= 0.0) {
                continue;
            }
            Vec3 local = Vec3.atCenterOf(block.getBlockPos());
            Vec3 world = ship.logicalPose().transformPosition(local);
            Vec3 pull = pullAt(level, ship, world, lag);
            if (pull.lengthSqr() == 0.0) {
                continue;
            }
            total = total.add(pull.scale(mass / GravityField.NORMAL));
            Vec3 impulse = MassRules.impulse(pull, mass, kilograms, seconds);
            // Sable takes an impulse and its point in the ship's own coordinates.
            handle.applyImpulseAtPoint(new Vector3d(local.x, local.y, local.z), toShip.transform(new Vector3d(impulse.x, impulse.y, impulse.z)));
        }
        if (total.lengthSqr() == 0.0) {
            loaded.pushed.remove(ship.getUniqueId());
        } else {
            loaded.pushed.put(ship.getUniqueId(), total);
        }
    }

    /**
     * What {@code ship}'s running mass blocks weigh as the fields pull them, in the kilograms vessels are weighed in: each block's mass
     * setting ({@link #held}) times {@code massKilograms}, added up. Nothing for a vessel with none.
     */
    public static double pulledKilograms(ServerLevel level, ServerSubLevel ship) {
        Loaded loaded = LEVELS.get(level);
        List<BlockEntity> aboard = loaded == null || loaded.blocks.isEmpty() ? null : aboard(level, loaded).get(ship.getUniqueId());
        if (aboard == null) {
            return 0.0;
        }
        double mass = 0.0;
        for (BlockEntity block : aboard) {
            mass += block.isRemoved() ? 0.0 : held(((PulledMass) block).pulledMass());
        }
        return mass * Config.MASS_KILOGRAMS.get();
    }

    /** A pulled mass as the fields take it: from 0 to 1, and nothing for a number that is none. */
    public static double held(double asked) {
        return Double.isNaN(asked) ? 0.0 : Math.clamp(asked, 0.0, 1.0);
    }

    /** The level's mass blocks by the vessel each is on, worked out once a tick: a block never changes vessel without being loaded anew. */
    private static Map<UUID, List<BlockEntity>> aboard(ServerLevel level, Loaded loaded) {
        long now = level.getGameTime();
        if (loaded.tick != now) {
            Map<UUID, List<BlockEntity>> byShip = new HashMap<>();
            for (BlockEntity block : loaded.blocks) {
                if (block.isRemoved() || block.getLevel() != level) {
                    continue;
                }
                ServerSubLevel ship = Ships.shipAt(level, block.getBlockPos());
                if (ship != null) {
                    byShip.computeIfAbsent(ship.getUniqueId(), id -> new ArrayList<>()).add(block);
                }
            }
            loaded.byShip = byShip;
            loaded.tick = now;
        }
        return loaded.byShip;
    }

    /** Forgets vessels that are gone: called by the ship layer with those it stepped. */
    public static void keepOnly(ServerLevel level, Set<UUID> here) {
        Loaded loaded = LEVELS.get(level);
        if (loaded != null) {
            loaded.pushed.keySet().retainAll(here);
        }
    }

    @SubscribeEvent
    static void onLevelUnload(LevelEvent.Unload event) {
        LEVELS.remove(event.getLevel());
    }
}
