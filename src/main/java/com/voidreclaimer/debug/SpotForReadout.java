package com.voidreclaimer.debug;

import com.voidreclaimer.api.VoidReclaimerRegistries;
import com.voidreclaimer.api.body.SizeClass;
import com.voidreclaimer.tether.Tether;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import javax.annotation.Nullable;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;

/**
 * {@code /void_reclaimer debug spotfor [size] [pos]} (the owner's yes, n1217q-idea-spotfor): the spot {@link Tether#freeSpotNear(Level,
 * BlockPos, EntityDimensions)} picks beside a block (a recall, a respawn at a core, a wake) for a body of each size class standing up,
 * its box a player's scaled by the class's {@code scale}: where, on which side, how far, and whether it fits the body or is only the
 * two-block spot every body falls back to. With no size, every size class, smallest first. Read-only.
 */
public final class SpotForReadout {
    private SpotForReadout() {}

    public static int show(CommandSourceStack source, BlockPos pos, Optional<ResourceLocation> size) {
        Level level = source.getLevel();
        Registry<SizeClass> sizes = level.registryAccess().registryOrThrow(VoidReclaimerRegistries.SIZE_CLASS);
        List<Map.Entry<ResourceKey<SizeClass>, SizeClass>> picked = new ArrayList<>(sizes.entrySet());
        if (size.isPresent()) {
            // a bare id ("mech") parses into minecraft's namespace; size classes take ours when bare, as ModCodecs.ID does
            ResourceLocation wanted = size.get().getNamespace().equals(ResourceLocation.DEFAULT_NAMESPACE)
                    ? com.voidreclaimer.VoidReclaimer.id(size.get().getPath()) : size.get();
            picked.removeIf(entry -> !entry.getKey().location().equals(wanted));
            if (picked.isEmpty()) {
                source.sendFailure(Component.literal("No size class " + wanted));
                return 0;
            }
        }
        picked.sort(Comparator.comparingDouble((Map.Entry<ResourceKey<SizeClass>, SizeClass> entry) -> entry.getValue().scale())
                .thenComparing(entry -> entry.getKey().location()));
        List<String> lines = lines(level, pos, picked);
        lines.forEach(line -> source.sendSuccess(() -> Component.literal(line), false));
        return lines.size() - 1;
    }

    /** The header, then one line for each size class, in the order given. */
    static List<String> lines(Level level, BlockPos pos, List<Map.Entry<ResourceKey<SizeClass>, SizeClass>> sizes) {
        List<String> lines = new ArrayList<>();
        lines.add("Spots beside " + BuiltInRegistries.BLOCK.getKey(level.getBlockState(pos).getBlock()) + " at " + pos.toShortString()
                + " (above, north, south, east, west, below):");
        for (Map.Entry<ResourceKey<SizeClass>, SizeClass> entry : sizes) {
            EntityDimensions box = Player.STANDING_DIMENSIONS.scale((float) entry.getValue().scale());
            BlockPos spot = Tether.freeSpotNear(level, pos, box);
            lines.add(line(entry.getKey().location().toString(), entry.getValue().scale(), box.width(), box.height(), pos, spot,
                    spot != null && Tether.fits(level, spot, box)));
        }
        return lines;
    }

    /** One size's line: the spot, its side and distance, and whether it fits the body; or that no side is free. */
    static String line(String size, double scale, float width, float height, BlockPos origin, @Nullable BlockPos spot, boolean fits) {
        String head = "  " + size + String.format(Locale.ROOT, " (scale %.2f, %.2f x %.2f): ", scale, width, height);
        if (spot == null) {
            return head + "none free beside the block";
        }
        String where = spot.toShortString() + ", " + side(origin, spot)
                + String.format(Locale.ROOT, ", %.1f blocks off", Math.sqrt(origin.distSqr(spot)));
        return head + (fits ? where : "none fits it; the two-block spot " + where);
    }

    /** Which side of {@code origin} the spot's feet are on. */
    static String side(BlockPos origin, BlockPos spot) {
        int dx = spot.getX() - origin.getX();
        int dy = spot.getY() - origin.getY();
        int dz = spot.getZ() - origin.getZ();
        if (dy != 0) {
            return dy > 0 ? "above" : "below";
        }
        if (dz != 0) {
            return dz < 0 ? "north" : "south";
        }
        return dx > 0 ? "east" : "west";
    }
}
