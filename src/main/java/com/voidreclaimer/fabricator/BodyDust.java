package com.voidreclaimer.fabricator;

import com.voidreclaimer.Config;
import com.voidreclaimer.api.dust.DustSource;
import com.voidreclaimer.api.dust.DustView;
import com.voidreclaimer.dust.DustData;
import com.voidreclaimer.dust.DustTransfer;
import com.voidreclaimer.registry.ModAttachments;
import com.voidreclaimer.replicator.DustCost;
import com.voidreclaimer.ship.Ships;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;

/**
 * The dust reserve of the player who placed a Fabricator, offered to it as a dust source, for a job nobody queued by hand: a computer's,
 * or a standing order's (the owner's answers of 2026-11-14, "If I am near it, it can pull from a body or shell", and of 2026-11-15, only
 * the player who placed it). The reserve belongs to the mind and not to the body, so the same one is reached from the body a player wears
 * and from a shell they are in; what counts is that the placer stands within {@code fabricator.bodyDustRange} blocks of the Fabricator,
 * measured in the world even for a Fabricator on a ship. All or nothing each way, a simulation changes nothing, and what is taken or put
 * back is sent to the player.
 */
final class BodyDust implements DustSource {
    private final ServerPlayer player;

    private BodyDust(ServerPlayer player) {
        this.player = player;
    }

    /**
     * The player who placed the Fabricator at {@code pos}, as a dust source, when they stand in reach (in the same level, alive, not a
     * spectator, within {@code fabricator.bodyDustRange} blocks): only they pay, and no one else however near (the owner's answer of
     * 2026-11-15: "Only the player who placed the Fabricator"). None when the range is 0, when the block has no saved placer (one placed
     * before it kept who placed it, or by a machine), or when the placer is away. They come after the blocks that hold dust, which pay first.
     */
    static void addNear(ServerLevel level, BlockPos pos, List<DustSource> found) {
        double range = Config.FABRICATOR_BODY_DUST_RANGE.get();
        if (range <= 0d || !(level.getBlockEntity(pos) instanceof FabricatorBlockEntity fabricator) || fabricator.owner().isEmpty()) {
            return;
        }
        Vec3 centre = Ships.worldCentre(level, pos);
        if (level.getPlayerByUUID(fabricator.owner().get()) instanceof ServerPlayer player
                && player.isAlive() && !player.isSpectator() && player.position().distanceToSqr(centre) <= range * range) {
            found.add(new BodyDust(player));
        }
    }

    /** The player whose reserve this is: who a share of a job's dust is given back to. */
    UUID payer() {
        return player.getUUID();
    }

    /**
     * What each player's reserve paid of a job's dust: of what each of {@code sources} gave ({@link DustPay#pay} says, one map for each
     * source in the same order), the part that came from a player, added up for each player. The blocks' shares are not here: they are
     * the rest of the job's dust ({@link JobDust#blocksPart}). Empty when no player paid.
     */
    static Map<UUID, DustCost> shares(List<? extends DustSource> sources, List<Map<ResourceLocation, Float>> paid) {
        Map<UUID, DustCost> shares = new HashMap<>();
        for (int i = 0; i < sources.size() && i < paid.size(); i++) {
            if (sources.get(i) instanceof BodyDust body && !paid.get(i).isEmpty()) {
                shares.merge(body.payer(), new DustCost(paid.get(i)), DustOwed::sum);
            }
        }
        return shares;
    }

    /**
     * Takes back what this reserve paid, whole, past its capacity: it is the player's own dust, and a reserve that was over capacity
     * before it paid ({@link DustOwed} and a cancel give past it) must not lose it when a payment is undone.
     */
    void giveBack(Map<ResourceLocation, Float> amounts) {
        if (!DustTransfer.valid(amounts)) {
            return;
        }
        player.setData(ModAttachments.DUST, DustTransfer.plus(player.getData(ModAttachments.DUST), amounts, Float.MAX_VALUE));
        player.syncData(ModAttachments.DUST);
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
