package com.voidreclaimer.fabricator;

import com.voidreclaimer.Config;
import com.voidreclaimer.api.dust.DustSource;
import com.voidreclaimer.api.dust.DustSources;
import com.voidreclaimer.ship.Ships;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;

/**
 * The dust sources a Fabricator reaches ({@link DustSource}: a Dust Tank, or an addon's block), found as its storage is
 * ({@link StorageLinks}): the blocks touching it, and on a ship or station every block entity aboard; then the player who placed it, when
 * they stand near it (the owner's answers of 2026-11-14, "If I am near it, it can pull from a body or shell", and of 2026-11-15, only the
 * placer: {@link BodyDust}, within {@code fabricator.bodyDustRange} blocks), who pays last. None when {@code fabricator.storageLinks} is off. A source is counted once, told apart by the position of its block and not by object
 * equality (a capability provider may build a new object for each lookup, and a block touching a ship's Fabricator is found
 * both ways); counted twice, one tank could be asked for dust it had already given.
 */
public final class DustLinks {
    private static final int ABOARD_TICKS = 20;
    /** Where the dust sources aboard each ship are, as of a tick: a ship is not looked through for every job. */
    private static final Map<ServerSubLevel, Aboard> ABOARD = new WeakHashMap<>();

    private record Aboard(long tick, List<BlockPos> sources) {}

    private DustLinks() {}

    /** Drops the look kept of {@code ship}: something docked to it ({@link StorageLinks#onDocked}). */
    static void forget(UUID ship) {
        ABOARD.keySet().removeIf(kept -> kept.getUniqueId().equals(ship));
    }

    /**
     * Every dust source a job at {@code pos} is paid from: the blocks ({@link #blocksAround}), then the Fabricator's placer, when they stand
     * near it, who pays last, from their own reserve ({@link BodyDust}): a tank is always drawn on first. A refund goes to
     * {@link #blocksAround} and to the players who paid ({@link JobDust}), never to whoever happens to stand near.
     */
    public static List<DustSource> around(Level level, BlockPos pos) {
        List<DustSource> found = blocksAround(level, pos);
        if (Config.FABRICATOR_STORAGE.get() && level instanceof ServerLevel server) {
            BodyDust.addNear(server, pos, found);
        }
        return found;
    }

    /** The dust sources touching {@code pos} that are blocks, and, on a ship or station, every one aboard it. Reads nothing in an unloaded chunk. */
    public static List<DustSource> blocksAround(Level level, BlockPos pos) {
        List<DustSource> found = new ArrayList<>();
        for (Found one : blocksFound(level, pos)) {
            found.add(one.source());
        }
        return found;
    }

    /**
     * A dust source that is a block, where it stands, and the side of the block that looked it touches; {@code side} null for one found aboard
     * the Fabricator's ship or station and not touching it.
     */
    public record Found(BlockPos at, @javax.annotation.Nullable Direction side, DustSource source) {}

    /** {@link #blocksAround}, each with where it was found: for {@code fabricator info}. */
    public static List<Found> blocksFound(Level level, BlockPos pos) {
        List<Found> found = new ArrayList<>();
        if (!Config.FABRICATOR_STORAGE.get()) {
            return found;
        }
        Set<BlockPos> counted = new HashSet<>();
        for (Found beside : touching(level, pos)) {
            counted.add(beside.at());
            found.add(beside);
        }
        if (level instanceof ServerLevel server && Ships.shipAt(server, pos) instanceof ServerSubLevel ship) {
            for (BlockPos at : aboard(server, ship)) {
                DustSource source = server.getCapability(DustSources.BLOCK, at, null);
                if (source != null && counted.add(at.immutable())) {
                    found.add(new Found(at.immutable(), null, source));
                }
            }
        }
        return found;
    }

    /**
     * The dust sources touching {@code pos}, and no others: what a Powered Press draws on, and the first a Fabricator does. Asks no
     * setting, and reads nothing in an unloaded chunk.
     */
    public static List<Found> touching(Level level, BlockPos pos) {
        List<Found> found = new ArrayList<>();
        for (Direction side : Direction.values()) {
            BlockPos at = pos.relative(side);
            if (!level.isLoaded(at)) {
                continue;
            }
            DustSource source = level.getCapability(DustSources.BLOCK, at, side.getOpposite());
            if (source != null) {
                found.add(new Found(at, side, source));
            }
        }
        return found;
    }

    private static List<BlockPos> aboard(ServerLevel level, ServerSubLevel ship) {
        long now = level.getGameTime();
        Aboard cached = ABOARD.get(ship);
        if (cached != null && now >= cached.tick() && now - cached.tick() < ABOARD_TICKS) {
            return cached.sources();
        }
        List<BlockPos> sources = new ArrayList<>();
        for (BlockPos at : Ships.blocksOf(level, ship)) {
            if (level.getCapability(DustSources.BLOCK, at, null) != null) {
                sources.add(at.immutable());
            }
        }
        ABOARD.put(ship, new Aboard(now, List.copyOf(sources)));
        return sources;
    }
}
