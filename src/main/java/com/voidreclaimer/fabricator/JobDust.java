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
 * Where the dust of a job nobody queued by hand goes back to when the job is not made: a cancel (a computer's, or the screen's), a break,
 * a result that can't be read. It was paid by blocks (a Dust Tank) and by the players standing near, each from their own reserve
 * ({@link FabricatorJob#fromPlayers}, {@link BodyDust}). What a player paid goes back to that player, now or at their next login
 * ({@link DustOwed}), and never to a block or to a bystander; what the blocks paid goes into a block, the first with room for all of it
 * ({@link DustPay#refund}), and never to a player. A job a body queued has an owner and gives everything to them, as it always did.
 */
final class JobDust {
    /** Dust is counted in floats: less than this left over is none, as {@link DustPay} counts. */
    private static final float TINY = 1.0E-4f;

    private JobDust() {}

    /** A job's dust divided: what each player's reserve gets back, and what the blocks get back. */
    record Split(Map<UUID, DustCost> players, DustCost blocks) {}

    /**
     * {@code dust} divided between the players who paid and the blocks: each player gets their share, but never more of a kind than the
     * job's dust holds (a share that a corrupt or hand-edited save made too big can't make dust), and the blocks get the rest. A kind
     * nothing is left of is left out (a sliver of float rounding is none), and so is a share of nothing.
     */
    static Split split(DustCost dust, Map<UUID, DustCost> fromPlayers) {
        if (fromPlayers.isEmpty()) {
            return new Split(Map.of(), dust);
        }
        Map<ResourceLocation, Float> left = new HashMap<>(dust.amounts());
        Map<UUID, DustCost> players = new HashMap<>();
        fromPlayers.forEach((player, share) -> {
            Map<ResourceLocation, Float> given = new HashMap<>();
            share.amounts().forEach((kind, amount) -> {
                float have = left.getOrDefault(kind, 0f);
                float give = Math.min(amount, have);
                if (give > TINY) {
                    given.put(kind, give);
                    left.put(kind, have - give);
                }
            });
            if (!given.isEmpty()) {
                players.put(player, new DustCost(given));
            }
        });
        left.values().removeIf(amount -> amount <= TINY);
        return new Split(players, new DustCost(left));
    }

    /** What of {@code job}'s dust the blocks paid: all of it less each player's share. */
    static DustCost blocksPart(FabricatorJob job) {
        return split(job.dust(), job.fromPlayers()).blocks();
    }

    /** {@code dust} less every share in {@code fromPlayers}, kind by kind: see {@link #split}. */
    static DustCost blocksPart(DustCost dust, Map<UUID, DustCost> fromPlayers) {
        return split(dust, fromPlayers).blocks();
    }

    /** Puts back what the blocks paid of {@code job}'s dust, into the first block with room for all of it: false, with nothing put, when none has. */
    static boolean refundBlocks(ServerLevel level, BlockPos pos, FabricatorJob job) {
        return DustPay.refund(DustLinks.blocksAround(level, pos), blocksPart(job));
    }

    /** Gives each player the share of {@code job}'s dust their reserve paid: at once if they are online, past their capacity, else at their next login. */
    static void owePlayers(MinecraftServer server, FabricatorJob job) {
        split(job.dust(), job.fromPlayers()).players().forEach((player, share) -> DustOwed.owe(server, player, share));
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
