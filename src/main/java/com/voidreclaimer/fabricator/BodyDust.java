package com.voidreclaimer.fabricator;

import com.voidreclaimer.Config;
import com.voidreclaimer.api.dust.DustSource;
import com.voidreclaimer.api.dust.DustView;
import com.voidreclaimer.dust.DustData;
import com.voidreclaimer.dust.DustTransfer;
import com.voidreclaimer.registry.ModAttachments;
import com.voidreclaimer.ship.Ships;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;

/**
 * A player's dust reserve offered to a Fabricator as a dust source, for a job nobody queued by hand: a computer's, or a standing order's
 * (the owner's answer of 2026-11-14: "If I am near it, it can pull from a body or shell"). The reserve belongs to the mind and not to the
 * body, so the same one is reached from the body a player wears and from a shell they are in; what counts is that the player stands
 * within {@code fabricator.bodyDustRange} blocks of the Fabricator, measured in the world even for a Fabricator on a ship. All or
 * nothing each way, a simulation changes nothing, and what is taken or put back is sent to the player.
 */
final class BodyDust implements DustSource {
    private final ServerPlayer player;

    private BodyDust(ServerPlayer player) {
        this.player = player;
    }

    /**
     * The players standing near the Fabricator at {@code pos} (in the same level, alive, not spectators), as dust sources: nearest first,
     * none when {@code fabricator.bodyDustRange} is 0. They come after the blocks that hold dust, which pay first.
     */
    static void addNear(ServerLevel level, BlockPos pos, List<DustSource> found) {
        double range = Config.FABRICATOR_BODY_DUST_RANGE.get();
        if (range <= 0d) {
            return;
        }
        Vec3 centre = Ships.worldCentre(level, pos);
        level.players().stream()
                .filter(player -> player.isAlive() && !player.isSpectator() && player.position().distanceToSqr(centre) <= range * range)
                .sorted(java.util.Comparator.comparingDouble(player -> player.position().distanceToSqr(centre)))
                .forEach(player -> found.add(new BodyDust(player)));
    }

    @Override
    public DustView held() {
        return player.getData(ModAttachments.DUST);
    }

    @Override
    public boolean take(Map<ResourceLocation, Float> amounts, boolean simulate) {
        DustData held = player.getData(ModAttachments.DUST);
        if (!DustTransfer.valid(amounts) || !DustTransfer.covers(held, amounts)) {
            return false;
        }
        if (!simulate) {
            player.setData(ModAttachments.DUST, DustTransfer.minus(held, amounts));
            player.syncData(ModAttachments.DUST);
        }
        return true;
    }

    @Override
    public boolean give(Map<ResourceLocation, Float> amounts, boolean simulate) {
        DustData held = player.getData(ModAttachments.DUST);
        float capacity = DustData.capacity(player);
        if (!DustTransfer.valid(amounts) || !DustTransfer.fits(held, amounts, capacity)) {
            return false;
        }
        if (!simulate) {
            player.setData(ModAttachments.DUST, DustTransfer.plus(held, amounts, capacity));
            player.syncData(ModAttachments.DUST);
        }
        return true;
    }
}
