package com.voidreclaimer.blockwear;

import com.voidreclaimer.api.blockwear.BlockWearStage;
import com.voidreclaimer.station.StationAssembly;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;

/**
 * A vessel's blocks by condition (block wear PR 8a): how many of its blocks that wear stand whole, worn, damaged and failing, the places
 * of the worn ones, and its ghosts (the blocks broken off it that can be put back) by block. Read from its loaded plot chunks only
 * ({@link StationAssembly#blocksOf}), so nothing is loaded to count. One look serves everyone who asks within the age they allow: the
 * Helm's computer, a holo-display, a repair drone, so a script asking every tick reads a big ship once a second.
 */
public final class WearCensus {
    /** The oldest look a computer or a display is given, in ticks. */
    public static final int READOUT_TICKS = 20;
    private static final Map<ServerSubLevel, Look> LOOKS = new WeakHashMap<>();

    private WearCensus() {}

    /** The counts: blocks that wear by stage, and the ghosts by block id. */
    public record Count(int whole, int worn, int damaged, int failing, Map<ResourceLocation, Integer> missing) {
        /** The ghosts in all. */
        public int ghosts() {
            return missing.values().stream().mapToInt(Integer::intValue).sum();
        }

        /** The blocks that wear, at any stage. */
        public int wearing() {
            return whole + worn + damaged + failing;
        }
    }

    /** One look through a vessel: when, its counts, and the places of its worn blocks. */
    public record Look(long tick, Count count, List<BlockPos> worn) {}

    /** {@code ship}'s look, taken now unless the last one is younger than {@code maxAge} ticks. */
    public static Look of(ServerLevel level, ServerSubLevel ship, int maxAge) {
        long now = level.getGameTime();
        Look look = LOOKS.get(ship);
        if (look == null || now - look.tick() >= maxAge || now < look.tick()) {
            look = look(level, ship, now);
            LOOKS.put(ship, look);
        }
        return look;
    }

    private static Look look(ServerLevel level, ServerSubLevel ship, long now) {
        int[] byStage = new int[BlockWearStage.FAILING + 1];
        List<BlockPos> worn = new ArrayList<>();
        for (BlockPos pos : StationAssembly.blocksOf(level, ship)) {
            BlockState state = level.getBlockState(pos);
            if (!BlockWearStage.wears(state)) {
                continue;
            }
            int stage = Math.clamp(BlockWearStage.of(state), BlockWearStage.WHOLE, BlockWearStage.FAILING);
            byStage[stage]++;
            if (stage > BlockWearStage.WHOLE) {
                worn.add(pos);
            }
        }
        Map<ResourceLocation, Integer> missing = new TreeMap<>();
        Ghosts.of(level, ship.getUniqueId()).forEach((pos, ghost) -> {
            if (!Ghosts.comesWithItsOther(level, pos, ghost)) {
                missing.merge(BuiltInRegistries.BLOCK.getKey(ghost.getBlock()), 1, Integer::sum);
            }
        });
        Count count = new Count(byStage[BlockWearStage.WHOLE], byStage[BlockWearStage.WORN], byStage[BlockWearStage.DAMAGED],
                byStage[BlockWearStage.FAILING], Collections.unmodifiableMap(missing));
        return new Look(now, count, List.copyOf(worn));
    }
}
