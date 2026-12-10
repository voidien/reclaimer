package com.voidreclaimer.energy;

import java.util.ArrayList;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.neoforge.capabilities.BlockCapabilityCache;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.energy.IEnergyStorage;

/**
 * The Forge Energy handle of each of a block entity's six neighbours, kept between ticks in NeoForge's {@link BlockCapabilityCache} rather
 * than looked up every tick (row {@code n1201d-perf-energy-capcache}, the owner's "Build it" of 2026-12-01). A Solar Panel, a Wired
 * Plate and a Hull Battery (row {@code n1201d-hull-battery-capcache}) each own one and ask it for a side's handle where they used to ask
 * the level.
 *
 * <p>The cache keeps its answer until the level is told the block there changed ({@code Level.invalidateCapabilities}), which NeoForge does
 * itself when a block entity is placed, broken, loaded or unloaded, and which every mod is meant to do when a capability of its own comes or
 * goes in any other way. A mod that forgets would keep a stale answer in the cache, so every {@link #REFRESH_TICKS} the caches are thrown away
 * and built afresh, at a tick of each owner's own by where it stands so a field of panels does not rebuild on one tick: a stale answer lasts
 * at most that long, never until the chunk reloads.
 *
 * <p>Server only: the caches are made on the first ask on a {@link ServerLevel}, never on a client, and anywhere else (a client, a
 * contraption's own level, a removed owner) a side is looked up straight from the level as before. Nothing is static, so an integrated
 * server and its client share nothing. The owner calls {@link #drop} when it is removed or put back ({@code setRemoved},
 * {@code clearRemoved}), and a new level rebuilds them.
 */
public final class NeighbourEnergy {
    /** How long a cache is trusted before it is built afresh, in game ticks: five seconds. */
    public static final int REFRESH_TICKS = 100;

    private final BlockEntity owner;
    /** One cache a side, by the side's ordinal, made on the first ask of that side; null until the first ask or after {@link #drop}. */
    @Nullable
    private BlockCapabilityCache<IEnergyStorage, Direction>[] caches;
    @Nullable
    private ServerLevel builtFor;
    private long builtAt;
    private long rebuildAt;

    public NeighbourEnergy(BlockEntity owner) {
        this.owner = owner;
    }

    /** The energy handle of the neighbour on {@code side}, asked on the face that touches the owner, or null if it has none. */
    @Nullable
    public IEnergyStorage get(Direction side) {
        return get(side, false);
    }

    /**
     * The same, but looked up straight from the level when {@code bare}: the owner has just seen no block entity on that side. A plain
     * block's lookup is cheap (no block entity to find), and on a sheet of Wired Plates, whose free sides are air, the cache cost
     * more than it saved (2026-12-01, {@code EnergyScanBench}: 0.34 ms against 0.19 for the 2,000 plates), so the cache is kept for the
     * sides where a block entity stands, whose lookup is the dear one.
     */
    @Nullable
    public IEnergyStorage get(Direction side, boolean bare) {
        Level level = owner.getLevel();
        if (level == null) {
            return null;
        }
        if (bare || !(level instanceof ServerLevel server) || owner.isRemoved()) {
            return straight(level, side);
        }
        long now = server.getGameTime();
        if (caches == null || builtFor != server || due(builtAt, rebuildAt, now)) {
            rebuild(server, now);
        }
        var mine = caches;
        var cache = mine[side.ordinal()];
        if (cache == null) {
            // Its listener stays only while these are still the owner's caches and the owner stands: a rebuilt or dropped set lets go.
            cache = BlockCapabilityCache.create(Capabilities.EnergyStorage.BLOCK, server, owner.getBlockPos().relative(side), side.getOpposite(),
                    () -> caches == mine && !owner.isRemoved(), () -> { });
            mine[side.ordinal()] = cache;
        }
        try {
            return cache.getCapability();
        } catch (IllegalStateException refused) {
            // A cache whose listener let go (the owner was removed and put back between two asks) refuses to answer: start afresh.
            drop();
            return straight(level, side);
        }
    }

    /** The neighbour's handle looked up from the level, as every side was before the cache. The cached path makes no position at all. */
    @Nullable
    private IEnergyStorage straight(Level level, Direction side) {
        return level.getCapability(Capabilities.EnergyStorage.BLOCK, owner.getBlockPos().relative(side), side.getOpposite());
    }

    /** Whether the caches are built: the owner has asked a side since it was made, removed or last {@link #drop}ped. For tests. */
    public boolean built() {
        return caches != null;
    }

    /** The game time at or after which the next ask builds the caches afresh. For tests. */
    public long rebuildAt() {
        return rebuildAt;
    }

    /** The game time the caches were last built at. For {@code debug energycache}. */
    public long builtAt() {
        return builtAt;
    }

    /** Whether the caches were built for {@code level}: one built for another level is built afresh at the next ask. For {@code debug energycache}. */
    public boolean builtFor(Level level) {
        return builtFor == level;
    }

    /** A side the owner holds a cache for, with the handle that cache gives now (null for none), or refused when its listener let go. */
    public record CachedSide(Direction side, @Nullable IEnergyStorage handle, boolean refused) {}

    /**
     * Each side the owner holds a cache for, with the handle it gives, for {@code debug energycache}: a side never asked, or asked only
     * straight ({@code bare}), has none. Reading a cache asks it as the owner would, so a cache told of a change looks its side up again.
     */
    public List<CachedSide> cachedSides() {
        List<CachedSide> out = new ArrayList<>();
        var mine = caches;
        if (mine == null) {
            return out;
        }
        for (Direction side : Direction.values()) {
            var cache = mine[side.ordinal()];
            if (cache == null) {
                continue;
            }
            try {
                out.add(new CachedSide(side, cache.getCapability(), false));
            } catch (IllegalStateException refused) {
                out.add(new CachedSide(side, null, true));
            }
        }
        return out;
    }

    /** A block entity that keeps a {@link NeighbourEnergy}, so {@code debug energycache} can find it. */
    public interface Owner {
        NeighbourEnergy neighbourEnergy();
    }

    /** Throws the caches away; the next ask builds them afresh. */
    public void drop() {
        caches = null;
        builtFor = null;
    }

    @SuppressWarnings("unchecked")
    private void rebuild(ServerLevel server, long now) {
        caches = new BlockCapabilityCache[Direction.values().length];
        builtFor = server;
        builtAt = now;
        BlockPos pos = owner.getBlockPos();
        rebuildAt = nextRefresh(now, pos.getX() + pos.getY() + pos.getZ());
    }

    /**
     * The first game time after {@code now} at which an owner with this {@code seed} (its x + y + z) rebuilds: every {@link #REFRESH_TICKS},
     * at a tick of its own, so neighbours rebuild on different ticks. Never more than {@link #REFRESH_TICKS} after {@code now}.
     */
    public static long nextRefresh(long now, long seed) {
        return now + REFRESH_TICKS - Math.floorMod(now + seed, REFRESH_TICKS);
    }

    /** Whether caches built at {@code builtAt}, due again at {@code rebuildAt}, are stale by {@code now}: due, or a clock that went back. */
    public static boolean due(long builtAt, long rebuildAt, long now) {
        return now < builtAt || now >= rebuildAt;
    }
}
