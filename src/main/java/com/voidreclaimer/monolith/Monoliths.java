package com.voidreclaimer.monolith;

import com.voidreclaimer.Config;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.api.VoidReclaimerRegistries;
import com.voidreclaimer.api.monolith.MonolithShape;
import com.voidreclaimer.earth.RuinedEarth;
import com.voidreclaimer.earth.SectorMap;
import com.voidreclaimer.earth.Sectors;
import com.voidreclaimer.registry.ModAttachments;
import com.voidreclaimer.registry.ModBlocks;
import java.util.List;
import java.util.Optional;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;

/** Where Data Monoliths stand: one to a sector, on healed ground, and each calls villagers to its own sector. */
public final class Monoliths {
    /** The shape every Monolith is raised from. A pack changes it by replacing this file. */
    public static final ResourceKey<MonolithShape> SHAPE = ResourceKey.create(VoidReclaimerRegistries.MONOLITH_SHAPE, VoidReclaimer.id("monolith"));
    /** Five wide for most of its height, then three, then a spire: about 500 blocks by the owner's choice of 5 by 5 by 24. */
    public static final MonolithShape BUILT_IN = new MonolithShape(VoidReclaimer.id("monolith_stone"),
            List.of(new MonolithShape.Layer(16, 2), new MonolithShape.Layer(6, 1), new MonolithShape.Layer(2, 0)));
    private static final String REFUSED = "message.void_reclaimer.monolith.";

    private Monoliths() {}

    /** The shape in force. Both sides have it: the registry is synced. */
    public static MonolithShape shape(Level level) {
        return shape(level, SHAPE);
    }

    /** The block {@code shape} takes. A typo in a pack would read as air, and every empty cell would count as filled. */
    public static Block fill(MonolithShape shape) {
        return BuiltInRegistries.BLOCK.getOptional(shape.block()).orElseGet(ModBlocks.MONOLITH_STONE::get);
    }

    /** The shape {@code key} in force, or the Monolith's if a pack has taken it away and the block can't say. */
    public static MonolithShape shape(Level level, ResourceKey<MonolithShape> key) {
        return level.registryAccess().registryOrThrow(VoidReclaimerRegistries.MONOLITH_SHAPE).getOptional(key).orElse(key.equals(com.voidreclaimer.shield.Pylons.SHAPE) ? com.voidreclaimer.shield.Pylons.BUILT_IN : BUILT_IN);
    }

    /** The cells of the shape still to fill around the Monolith at {@code pos}, relative to it, from the bottom up. */
    public static List<BlockPos> left(Level level, BlockPos pos) {
        return left(level, pos, SHAPE);
    }

    /** The same for any block raised from a shape. */
    public static List<BlockPos> left(Level level, BlockPos pos, ResourceKey<MonolithShape> key) {
        MonolithShape shape = shape(level, key);
        Block block = fill(shape);
        return shape.cells().stream().filter(cell -> !level.hasChunkAt(pos.offset(cell)) || !level.getBlockState(pos.offset(cell)).is(block)).toList();
    }

    /** Where the cells of a shape at {@code pos} hold something that must be cleared before it can rise. */
    public static List<BlockPos> blocked(Level level, BlockPos pos, ResourceKey<MonolithShape> key) {
        return left(level, pos, key).stream().map(pos::offset).filter(at -> level.hasChunkAt(at) && !level.getBlockState(at).canBeReplaced()).toList();
    }

    public static MonolithList of(ServerLevel level) {
        return level.getData(ModAttachments.MONOLITHS);
    }

    /** The Monolith standing in {@code sector}. */
    public static Optional<MonolithList.Entry> in(ServerLevel level, int sector) {
        return of(level).in(sector);
    }

    public static void note(ServerLevel level, MonolithList.Entry entry) {
        MonolithList list = of(level);
        if (!list.monoliths().contains(entry)) {
            level.setData(ModAttachments.MONOLITHS, list.with(entry));
        }
    }

    public static void forget(ServerLevel level, BlockPos pos) {
        level.setData(ModAttachments.MONOLITHS, of(level).without(pos));
    }

    /** The Monolith whose shape holds the block at {@code pos}, or null. Server only: the list of Monoliths is. */
    @Nullable
    public static MonolithBlockEntity at(Level level, BlockPos pos) {
        if (!(level instanceof ServerLevel server)) {
            return null;
        }
        Optional<MonolithList.Entry> entry = in(server, Sectors.at(pos.getX(), pos.getZ()));
        if (entry.isEmpty() || !server.isLoaded(entry.get().pos()) || !shape(server).holds(pos.subtract(entry.get().pos()))) {
            return null;
        }
        return server.getBlockEntity(entry.get().pos()) instanceof MonolithBlockEntity monolith ? monolith : null;
    }

    /**
     * Why {@code player} can't set a Monolith at {@code pos}, or null if they can. Both sides ask, and only the server knows what stands in a
     * sector, so a client may place one for a moment before the server takes it back.
     */
    @Nullable
    public static Component refusal(Level level, BlockPos pos, @Nullable Player player) {
        if (!RuinedEarth.is(level)) {
            return Component.translatable(REFUSED + "not_earth");
        }
        int sector = Sectors.at(pos.getX(), pos.getZ());
        if (sector == Sectors.NONE || !SectorMap.of(level).isRestored(sector)) {
            return Component.translatable(REFUSED + "not_healed");
        }
        if (level instanceof ServerLevel server && in(server, sector).isPresent()) {
            return Component.translatable(REFUSED + "taken");
        }
        int logs = player == null ? 0 : player.getData(ModAttachments.REPLICATOR).unlocked().size();
        int needed = Config.MONOLITH_LOGS.get();
        return player == null || player.isCreative() || logs >= needed ? null : Component.translatable(REFUSED + "logs", needed, logs);
    }
}
