package com.voidreclaimer.debug;

import com.voidreclaimer.energy.NeighbourEnergy;
import java.util.ArrayList;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.energy.IEnergyStorage;

/**
 * {@code /void_reclaimer debug energycache <pos>} (row n1202a-energy-cache-readout): read only, a power block's {@link NeighbourEnergy}:
 * whether its caches are built and when, when they are next built afresh, and for each side it holds a cache for, the handle the cache
 * gives beside the one the level gives now. A handle that differs is what a mod that forgets to invalidate its capability leaves (the one
 * case the five-second refresh covers), so it is marked stale. Reading a side's cache asks it as the owner would; nothing else changes.
 */
public final class EnergyCacheReadout {
    private EnergyCacheReadout() {}

    /** The lines for the block at {@code pos}. */
    public static List<String> lines(ServerLevel level, BlockPos pos) {
        String at = pos.getX() + " " + pos.getY() + " " + pos.getZ();
        if (!level.isLoaded(pos)) {
            return List.of("Energy cache at " + at + ": the chunk is not loaded");
        }
        BlockEntity entity = level.getBlockEntity(pos);
        String block = BuiltInRegistries.BLOCK.getKey(level.getBlockState(pos).getBlock()).toString();
        if (!(entity instanceof NeighbourEnergy.Owner owner)) {
            return List.of("Energy cache at " + at + ": " + block + " keeps no neighbour energy cache (a Solar Panel, a Wired Plate and a Hull"
                    + " Battery do)");
        }
        NeighbourEnergy cache = owner.neighbourEnergy();
        long now = level.getGameTime();
        List<String> lines = new ArrayList<>();
        if (!cache.built()) {
            lines.add("Energy cache of " + block + " at " + at + ": not built (no side asked since it was placed, loaded, put back or the"
                    + " caches were dropped)");
            return lines;
        }
        lines.add("Energy cache of " + block + " at " + at + ": built at tick " + cache.builtAt() + " (" + (now - cache.builtAt()) + " ticks ago)"
                + (cache.builtFor(level) ? "" : ", for another level: the next ask builds them afresh"));
        long next = cache.rebuildAt();
        lines.add("  next built afresh at tick " + next + (next > now ? " (in " + (next - now) + " ticks" : " (due now" ) + "; every "
                + NeighbourEnergy.REFRESH_TICKS + " ticks, at its own tick)");
        List<String> straight = new ArrayList<>();
        List<NeighbourEnergy.CachedSide> sides = cache.cachedSides();
        for (Direction side : Direction.values()) {
            NeighbourEnergy.CachedSide held = sides.stream().filter(one -> one.side() == side).findFirst().orElse(null);
            if (held == null) {
                straight.add(side.getName());
                continue;
            }
            if (held.refused()) {
                lines.add("  " + side.getName() + ": the cache refuses (its listener let go; the next ask starts afresh)");
                continue;
            }
            IEnergyStorage current = level.getCapability(Capabilities.EnergyStorage.BLOCK, pos.relative(side), side.getOpposite());
            lines.add("  " + side.getName() + ": holds " + handle(held.handle()) + "; the level now: "
                    + (current == held.handle() ? "the same" : handle(current) + ", STALE" + (current != null && held.handle() != null
                    && current.getClass() == held.handle().getClass() ? " (or a handle its block makes anew at each ask)" : "")));
        }
        lines.add("  no cache (looked up straight, or never asked): " + (straight.isEmpty() ? "none" : String.join(", ", straight)));
        return lines;
    }

    /** "ChargingPadBlockEntity$1 1200/40000 FE", or "none". */
    static String handle(@Nullable IEnergyStorage handle) {
        if (handle == null) {
            return "none";
        }
        String name = handle.getClass().getName();
        return name.substring(name.lastIndexOf('.') + 1) + " " + handle.getEnergyStored() + "/" + handle.getMaxEnergyStored() + " FE";
    }
}
