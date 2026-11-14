package com.voidreclaimer.probe;

import com.voidreclaimer.api.event.ProbeLostEvent;
import com.voidreclaimer.blackhole.BlackHoleField;
import com.voidreclaimer.blackhole.BlackHoles;
import java.util.Optional;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;

/**
 * A probe whose straight line crosses a black hole's edge is lost to it (black holes Phase 3, the owner's extra tick of 2026-11-14): the
 * launcher pays for the shot as for any other, but no flight starts, and whoever fired it is told how far out contact was lost. Losing
 * one does not find the black hole.
 */
public final class LostShots {
    private LostShots() {}

    /** Where a shot's line first meets a black hole's edge: the black hole, and how far out from the launcher, in blocks. */
    public record Loss(BlackHoles.Hole hole, Vec3 at, double blocksOut) {}

    /** The first black hole edge the straight line from {@code from} to {@code to} in {@code level} crosses, if any. */
    public static Optional<Loss> first(ServerLevel level, Vec3 from, Vec3 to) {
        BlackHoleField field = BlackHoles.fieldOf(level);
        if (field == null) {
            return Optional.empty();
        }
        BlackHoles.Hole nearest = null;
        double nearestShare = 2.0;
        for (BlackHoleField.Spot spot : field.along(from, to)) {
            BlackHoles.Hole hole = BlackHoles.of(level, spot);
            double share = hole == null ? -1.0 : ProbeMath.crossing(from, to, hole.centre(), hole.edge());
            if (share >= 0.0 && share < nearestShare) {
                nearest = hole;
                nearestShare = share;
            }
        }
        if (nearest == null) {
            return Optional.empty();
        }
        Vec3 at = from.lerp(to, nearestShare);
        return Optional.of(new Loss(nearest, at, from.distanceTo(at)));
    }

    /** A shot fired from {@code launcher} at {@code target} is gone at {@code loss}: tells addons, then whoever fired it. */
    static void lose(ServerLevel level, BlockPos launcher, ItemStack payload, BlockPos target, Loss loss, @Nullable UUID by) {
        NeoForge.EVENT_BUS.post(new ProbeLostEvent(level, launcher, payload.copy(), target, loss.at(), loss.hole().centre(), by));
        ServerPlayer player = by == null ? null : level.getServer().getPlayerList().getPlayer(by);
        if (player != null) {
            player.displayClientMessage(Component.translatable("message.void_reclaimer.probe.lost", Math.round(loss.blocksOut()))
                    .withStyle(ChatFormatting.GOLD), false);
        }
    }
}
