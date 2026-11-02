package com.voidreclaimer.shield;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.api.VoidReclaimerRegistries;
import com.voidreclaimer.api.monolith.MonolithShape;
import com.voidreclaimer.earth.ClimateShield;
import com.voidreclaimer.earth.RuinedEarth;
import com.voidreclaimer.earth.Sectors;
import com.voidreclaimer.monolith.MonolithList;
import com.voidreclaimer.registry.ModAttachments;
import com.voidreclaimer.registry.ModTags;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/**
 * Where the Climate Shield's pylons stand: one in each corner sector of the planet. They go on the same list a Monolith does, where a pylon's
 * {@code lit} says it is fully charged.
 */
public final class Pylons {
    /** The shape a pylon is raised from. A pack changes it by replacing this file. */
    public static final ResourceKey<MonolithShape> SHAPE = ResourceKey.create(VoidReclaimerRegistries.MONOLITH_SHAPE, VoidReclaimer.id("pylon"));
    /** Nine wide, then seven, five and three, 60 tall, with a tunnel in from each side at the bottom for a shaft. */
    public static final MonolithShape BUILT_IN = new MonolithShape(VoidReclaimer.id("pylon_stone"),
            List.of(new MonolithShape.Layer(16, 4), new MonolithShape.Layer(16, 3), new MonolithShape.Layer(16, 2), new MonolithShape.Layer(12, 1)), tunnels(4));
    /** The planet's corners. */
    public static final Set<Integer> CORNERS = Set.of(0, Sectors.GRID - 1, Sectors.COUNT - Sectors.GRID, Sectors.COUNT - 1);
    private static final String REFUSED = "message.void_reclaimer.pylon.";

    private Pylons() {}

    private static List<BlockPos> tunnels(int length) {
        List<BlockPos> open = new ArrayList<>();
        for (int step = 1; step <= length; step++) {
            open.add(new BlockPos(step, 0, 0));
            open.add(new BlockPos(-step, 0, 0));
            open.add(new BlockPos(0, 0, step));
            open.add(new BlockPos(0, 0, -step));
        }
        return open;
    }

    public static MonolithList of(ServerLevel level) {
        return level.getData(ModAttachments.PYLONS);
    }

    public static Optional<MonolithList.Entry> in(ServerLevel level, int sector) {
        return of(level).in(sector);
    }

    public static void note(ServerLevel level, MonolithList.Entry entry) {
        MonolithList list = of(level);
        if (!list.monoliths().contains(entry)) {
            level.setData(ModAttachments.PYLONS, list.with(entry));
        }
    }

    public static void forget(ServerLevel level, BlockPos pos) {
        level.setData(ModAttachments.PYLONS, of(level).without(pos));
    }

    /** A right-click with a Shield Cell: whether {@code pylon} took it. */
    public static boolean feed(PylonBlockEntity pylon, ItemStack stack, Player player) {
        if (!stack.is(ModTags.SHIELD_CELLS)) {
            return false;
        }
        if (!pylon.getLevel().isClientSide() && pylon.takeCell(stack) && !player.getAbilities().instabuild) {
            stack.shrink(1);
        }
        return true;
    }

    /** If every pylon is full and the Shield is still down, raises it, by {@code player}'s hand. Says what it did. */
    public static boolean raiseBy(ServerLevel level, Player player) {
        if (!allCharged(level) || !ClimateShield.raise(level)) {
            return false;
        }
        player.displayClientMessage(Component.translatable("message.void_reclaimer.pylon.shield_up"), false);
        return true;
    }

    /** Whether a pylon stands fully charged in every corner of the planet. */
    public static boolean allCharged(ServerLevel level) {
        return CORNERS.stream().allMatch(corner -> in(level, corner).filter(MonolithList.Entry::lit).isPresent());
    }

    /** The pylon whose shape holds the block at {@code pos}, or null. Server only. */
    @Nullable
    public static PylonBlockEntity at(Level level, BlockPos pos) {
        if (!(level instanceof ServerLevel server)) {
            return null;
        }
        Optional<MonolithList.Entry> entry = in(server, Sectors.at(pos.getX(), pos.getZ()));
        if (entry.isEmpty() || !server.isLoaded(entry.get().pos()) || !com.voidreclaimer.monolith.Monoliths.shape(server, SHAPE).holds(pos.subtract(entry.get().pos()))) {
            return null;
        }
        return server.getBlockEntity(entry.get().pos()) instanceof PylonBlockEntity pylon ? pylon : null;
    }

    /** Why {@code player} can't set a pylon at {@code pos}, or null if they can. Only the server knows what stands in a sector, or if work can start. */
    @Nullable
    public static Component refusal(Level level, BlockPos pos, @Nullable Player player) {
        if (!RuinedEarth.is(level)) {
            return Component.translatable(REFUSED + "not_earth");
        }
        int sector = Sectors.at(pos.getX(), pos.getZ());
        if (!CORNERS.contains(sector)) {
            return Component.translatable(REFUSED + "not_corner");
        }
        if (level instanceof ServerLevel server) {
            if (!ClimateShield.canStart(server)) {
                return Component.translatable(REFUSED + "too_soon");
            }
            if (in(server, sector).isPresent()) {
                return Component.translatable(REFUSED + "taken");
            }
        }
        return null;
    }
}
