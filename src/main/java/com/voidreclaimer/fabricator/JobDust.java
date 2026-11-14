package com.voidreclaimer.fabricator;

import com.voidreclaimer.replicator.DustCost;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;

/**
 * Where the dust of a job nobody queued by hand goes back to when the job is not made: a cancel, a break, a result that can't be read.
 * It was paid by blocks (a Dust Tank) and by the players standing near, each from their own reserve ({@link FabricatorJob#fromPlayers},
 * {@link BodyDust}). What a player paid goes back to that player, now or at their next login ({@link DustOwed}), and never to a block
 * or to a bystander; what the blocks paid goes into a block, the first with room for all of it ({@link DustPay#refund}), and never to a
 * player. A job a body queued has an owner and gives everything to them, as it always did.
 */
final class JobDust {
    /** Dust is counted in floats: less than this left over is none, as {@link DustPay} counts. */
    private static final float TINY = 1.0E-4f;

    private JobDust() {}

    /** What of {@code job}'s dust the blocks paid: all of it less each player's share. */
    static DustCost blocksPart(FabricatorJob job) {
        return blocksPart(job.dust(), job.fromPlayers());
    }

    /**
     * {@code dust} less every share in {@code fromPlayers}, kind by kind: a kind that nothing is left of (a share can't make it negative,
     * and a sliver of float rounding is none) is left out.
     */
    static DustCost blocksPart(DustCost dust, Map<UUID, DustCost> fromPlayers) {
        if (fromPlayers.isEmpty()) {
            return dust;
        }
        Map<ResourceLocation, Float> left = new HashMap<>(dust.amounts());
        for (DustCost share : fromPlayers.values()) {
            share.amounts().forEach((kind, amount) -> left.computeIfPresent(kind, (key, held) -> held - amount));
        }
        left.values().removeIf(amount -> amount <= TINY);
        return new DustCost(left);
    }

    /** Puts back what the blocks paid of {@code job}'s dust, into the first block with room for all of it: false, with nothing put, when none has. */
    static boolean refundBlocks(ServerLevel level, BlockPos pos, FabricatorJob job) {
        return DustPay.refund(DustLinks.blocksAround(level, pos), blocksPart(job));
    }

    /** Gives each player the share of {@code job}'s dust their reserve paid: at once if they are online, past their capacity, else at their next login. */
    static void owePlayers(MinecraftServer server, FabricatorJob job) {
        job.fromPlayers().forEach((player, share) -> DustOwed.owe(server, player, share));
    }

    /**
     * All of an ownerless job's dust back to whoever paid it: each player their share, and the blocks' part into a block. False when no
     * block had room for the blocks' part, which is then lost (the players' shares are given in any case).
     */
    static boolean refund(ServerLevel level, BlockPos pos, FabricatorJob job) {
        owePlayers(level.getServer(), job);
        return refundBlocks(level, pos, job);
    }
}
