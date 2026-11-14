package com.voidreclaimer.asteroid;

import com.voidreclaimer.Config;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.api.body.ModuleKind;
import com.voidreclaimer.body.Bodies;
import com.voidreclaimer.energy.Energy;
import com.voidreclaimer.network.OreProspectorPayload;
import com.voidreclaimer.registry.ModBlocks;
import com.voidreclaimer.registry.ModTags;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.PriorityQueue;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * An Ore Prospector: a sensor that marks the nearest block of each ore in reach, through any rock. One mark an ore rather than one in all, since
 * the rarest lie deep in rock whose surface is full of the common ones. It reads the real blocks, so a vein that has been mined is gone from it,
 * and only chunks already loaded. A section's palette says at almost no cost whether to look inside, and an ore stops being looked for once no
 * closer block can exist, so a scan opens few sections however many it passes.
 */
@EventBusSubscriber(modid = VoidReclaimer.MOD_ID)
public final class OreProspector {
    private static final int EVERY_TICKS = 20;
    private static final int SLOWEST_PING = 60;
    private static final int FASTEST_PING = 8;

    /** The nearest block of one ore. */
    public record Mark(BlockPos at, Block block) {}

    /** A section to look in, by the square of the distance to its nearest edge. */
    private record Spot(double near, SectionPos at, LevelChunkSection section) {}

    private OreProspector() {}

    /** Whether a sensor slot holds an item tagged {@code #void_reclaimer:modules/ore_prospector} (both sides). */
    public static boolean has(Player player) {
        return Bodies.data(player).hasInstalled(ModuleKind.SENSOR, stack -> stack.is(ModTags.ORE_PROSPECTOR_MODULES));
    }

    /** What {@code player}'s Prospector marks now: nothing in low power. */
    public static List<Mark> marks(ServerPlayer player) {
        return Energy.canPowerSystems(player) ? scan(player.serverLevel(), player.getEyePosition(), com.voidreclaimer.relic.MindsEye.has(player) ? 2 * Config.PROSPECTOR_RANGE.get() : Config.PROSPECTOR_RANGE.get()) : List.of();
    }

    /** Ticks to the next ping with the nearest mark {@code distance} off: slowest at the edge of {@code range}, quickest on top of it. */
    public static int pingTicks(double distance, int range) {
        return (int) Math.round(Mth.clampedLerp(FASTEST_PING, SLOWEST_PING, distance / range));
    }

    /** The nearest block of each ore within {@code range} of {@code from}, nearest first. */
    public static List<Mark> scan(ServerLevel level, Vec3 from, int range) {
        Map<Block, Mark> nearest = new HashMap<>();
        double reach = (double) range * range;
        for (Spot spot : spots(level, from, range)) {
            if (spot.section().getStates().maybeHas(state -> state.is(ModBlocks.PROSPECTED) && closerCould(nearest.get(state.getBlock()), from, spot.near()))) {
                look(spot, from, reach, nearest);
            }
        }
        return nearest.values().stream().sorted(Comparator.comparingDouble(mark -> mark.at().distToCenterSqr(from))).toList();
    }

    /**
     * Every block of any ore within {@code range} of {@code from}, nearest first, at most {@code limit} of them (a Survey Scanner's list, where a
     * prospector marks one a kind). Sections are visited nearest first, and once {@code limit} are kept the visit stops at the first section that
     * lies farther than the farthest kept, so a long list in a small cluster opens few sections.
     */
    public static List<Mark> survey(ServerLevel level, Vec3 from, int range, int limit) {
        if (limit <= 0) {
            return List.of();
        }
        double reach = (double) range * range;
        Comparator<Mark> nearestFirst = Comparator.<Mark>comparingDouble(mark -> mark.at().distToCenterSqr(from)).thenComparingLong(mark -> mark.at().asLong());
        PriorityQueue<Mark> kept = new PriorityQueue<>(nearestFirst.reversed());
        for (Spot spot : spots(level, from, range)) {
            if (kept.size() >= limit && spot.near() >= kept.peek().at().distToCenterSqr(from)) {
                break;
            }
            if (spot.section().getStates().maybeHas(state -> state.is(ModBlocks.PROSPECTED))) {
                keepNearest(spot, from, reach, limit, nearestFirst, kept);
            }
        }
        List<Mark> out = new ArrayList<>(kept);
        out.sort(nearestFirst);
        return out;
    }

    private static void keepNearest(Spot spot, Vec3 from, double reach, int limit, Comparator<Mark> nearestFirst, PriorityQueue<Mark> kept) {
        BlockPos origin = spot.at().origin();
        for (int y = 0; y < SectionPos.SECTION_SIZE; y++) {
            for (int z = 0; z < SectionPos.SECTION_SIZE; z++) {
                for (int x = 0; x < SectionPos.SECTION_SIZE; x++) {
                    BlockState state = spot.section().getBlockState(x, y, z);
                    if (state.is(ModBlocks.PROSPECTED)) {
                        BlockPos pos = origin.offset(x, y, z);
                        if (pos.distToCenterSqr(from) <= reach) {
                            Mark mark = new Mark(pos, state.getBlock());
                            if (kept.size() < limit) {
                                kept.add(mark);
                            } else if (nearestFirst.compare(mark, kept.peek()) < 0) {
                                kept.poll();
                                kept.add(mark);
                            }
                        }
                    }
                }
            }
        }
    }

    private static boolean closerCould(Mark best, Vec3 from, double near) {
        return best == null || best.at().distToCenterSqr(from) > near;
    }

    private static void look(Spot spot, Vec3 from, double reach, Map<Block, Mark> nearest) {
        BlockPos origin = spot.at().origin();
        for (int y = 0; y < SectionPos.SECTION_SIZE; y++) {
            for (int z = 0; z < SectionPos.SECTION_SIZE; z++) {
                for (int x = 0; x < SectionPos.SECTION_SIZE; x++) {
                    BlockState state = spot.section().getBlockState(x, y, z);
                    if (state.is(ModBlocks.PROSPECTED)) {
                        BlockPos pos = origin.offset(x, y, z);
                        double distance = pos.distToCenterSqr(from);
                        Mark best = nearest.get(state.getBlock());
                        if (distance <= reach && (best == null || distance < best.at().distToCenterSqr(from))) {
                            nearest.put(state.getBlock(), new Mark(pos, state.getBlock()));
                        }
                    }
                }
            }
        }
    }

    /** The sections of loaded chunks that reach within {@code range} of {@code from}, nearest first. */
    private static List<Spot> spots(ServerLevel level, Vec3 from, int range) {
        double reach = (double) range * range;
        int lowY = Math.max(SectionPos.blockToSectionCoord(from.y - range), level.getMinSection());
        int highY = Math.min(SectionPos.blockToSectionCoord(from.y + range), level.getMaxSection() - 1);
        List<Spot> spots = new ArrayList<>();
        for (int x = SectionPos.blockToSectionCoord(from.x - range); x <= SectionPos.blockToSectionCoord(from.x + range); x++) {
            for (int z = SectionPos.blockToSectionCoord(from.z - range); z <= SectionPos.blockToSectionCoord(from.z + range); z++) {
                LevelChunk chunk = level.getChunkSource().getChunkNow(x, z);
                if (chunk != null) {
                    for (int y = lowY; y <= highY; y++) {
                        LevelChunkSection section = chunk.getSection(level.getSectionIndexFromSectionY(y));
                        SectionPos at = SectionPos.of(x, y, z);
                        double near = nearSquared(from, at);
                        if (!section.hasOnlyAir() && near <= reach) {
                            spots.add(new Spot(near, at, section));
                        }
                    }
                }
            }
        }
        spots.sort(Comparator.comparingDouble(Spot::near));
        return spots;
    }

    private static double nearSquared(Vec3 from, SectionPos at) {
        double x = outside(from.x, at.minBlockX());
        double y = outside(from.y, at.minBlockY());
        double z = outside(from.z, at.minBlockZ());
        return x * x + y * y + z * z;
    }

    /** How far {@code at} lies outside the section starting at {@code low}, along one axis. */
    private static double outside(double at, int low) {
        return Math.max(0.0, Math.max(low - at, at - (low + SectionPos.SECTION_SIZE)));
    }

    @SubscribeEvent
    static void onServerTick(ServerTickEvent.Post event) {
        if (event.getServer().getTickCount() % EVERY_TICKS == 0) {
            for (ServerPlayer player : event.getServer().getPlayerList().getPlayers()) {
                if (has(player)) {
                    PacketDistributor.sendToPlayer(player, new OreProspectorPayload(marks(player)));
                }
            }
        }
    }
}
