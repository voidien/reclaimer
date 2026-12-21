package com.voidreclaimer.gametest.replicator;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.api.milestone.Milestone;
import com.voidreclaimer.dust.DustData;
import com.voidreclaimer.dust.DustTankBlockEntity;
import com.voidreclaimer.gametest.GameTestPack;
import com.voidreclaimer.gametest.TestAreas;
import com.voidreclaimer.gametest.TestPlayers;
import com.voidreclaimer.registry.ModAttachments;
import com.voidreclaimer.registry.ModBlocks;
import com.voidreclaimer.api.VoidReclaimerRegistries;
import com.voidreclaimer.replicator.Replicator;
import com.voidreclaimer.replicator.ReplicatorLogic;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * The Replicator pays from Dust Tanks near the body, after its own store (the owner's answer of 2026-12-21, row n1221b-tank-to-replicator).
 * The test pack's Plasma Glass costs 2 plasma.
 */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class ReplicatorTankGameTests {
    private static final ResourceLocation PLASMA = ResourceLocation.fromNamespaceAndPath(GameTestPack.NAMESPACE, "plasma");
    private static final ResourceKey<Milestone> PLASMA_HOARDER = ResourceKey.create(VoidReclaimerRegistries.MILESTONE,
            ResourceLocation.fromNamespaceAndPath(GameTestPack.NAMESPACE, "plasma_hoarder"));
    private static final ResourceLocation PLASMA_GLASS = ResourceLocation.fromNamespaceAndPath(GameTestPack.NAMESPACE, "replicator/plasma_glass");

    private ReplicatorTankGameTests() {}

    private static DustTankBlockEntity tank(ServerLevel space, BlockPos at, float plasma) {
        space.setBlockAndUpdate(at, ModBlocks.DUST_TANK.get().defaultBlockState());
        DustTankBlockEntity tank = (DustTankBlockEntity) space.getBlockEntity(at);
        if (plasma > 0f && !tank.dustSource().give(Map.of(PLASMA, plasma), false)) {
            throw new IllegalStateException("the tank took no plasma");
        }
        return tank;
    }

    private static boolean near(float a, float b) {
        return Math.abs(a - b) < 1.0e-3f;
    }

    @GameTest(template = "empty", timeoutTicks = 200)
    public static void theReplicatorPaysFromItsOwnStoreFirstThenTheNearestTankAndACancelFillsItBack(GameTestHelper helper) {
        BlockPos pos = new BlockPos(0, 80, 97_000);
        TestAreas.inEntityTickingArea(helper, pos, 1, () -> {
            ServerLevel space = TestPlayers.deepSpace(helper);
            BlockPos nearAt = pos.east(3), nextAt = pos.west(5), farAt = pos.south(12);
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5);
            try {
                DustTankBlockEntity near = tank(space, nearAt, 3f), next = tank(space, nextAt, 5f), far = tank(space, farAt, 5f);
                Replicator.store(player, Replicator.data(player).withUnlocked(PLASMA_HOARDER));
                player.setData(ModAttachments.DUST, DustData.EMPTY.add(PLASMA, 0.5f, 200f));
                helper.assertTrue(Replicator.queue(player, PLASMA_GLASS) == ReplicatorLogic.QueueResult.QUEUED, "not paid from the body and a tank");
                helper.assertTrue(near(player.getData(ModAttachments.DUST).get(PLASMA), 0f), "the body's store paid last: " + player.getData(ModAttachments.DUST));
                helper.assertTrue(near(near.held().get(PLASMA), 1.5f) && near(next.held().get(PLASMA), 5f),
                        "the nearest tank pays first: near " + near.held().get(PLASMA) + ", next " + next.held().get(PLASMA));
                helper.assertTrue(Replicator.queue(player, PLASMA_GLASS) == ReplicatorLogic.QueueResult.QUEUED, "two tanks did not pay together");
                helper.assertTrue(near(near.held().get(PLASMA), 0f) && near(next.held().get(PLASMA), 4.5f) && near(far.held().get(PLASMA), 5f),
                        "near " + near.held().get(PLASMA) + ", next " + next.held().get(PLASMA) + ", far (out of range) " + far.held().get(PLASMA));
                float top = DustData.capacity(player);
                player.setData(ModAttachments.DUST, DustData.EMPTY.add(PLASMA, top, top));
                helper.assertTrue(Replicator.cancel(player, 1), "the cancel was refused");
                helper.assertTrue(near(near.held().get(PLASMA), 2f), "a full body's refund did not go back to the nearest tank: " + near.held().get(PLASMA));
            } finally {
                for (BlockPos at : new BlockPos[] {nearAt, nextAt, farAt}) {
                    space.removeBlock(at, false);
                }
                TestPlayers.remove(player);
            }
            helper.succeed();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aTankOutOfRangePaysNothing(GameTestHelper helper) {
        BlockPos pos = new BlockPos(0, 80, 99_000);
        TestAreas.inEntityTickingArea(helper, pos, 1, () -> {
            ServerLevel space = TestPlayers.deepSpace(helper);
            BlockPos farAt = pos.east(9);
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5);
            try {
                DustTankBlockEntity far = tank(space, farAt, 5f);
                Replicator.store(player, Replicator.data(player).withUnlocked(PLASMA_HOARDER));
                player.setData(ModAttachments.DUST, DustData.EMPTY);
                helper.assertTrue(Replicator.queue(player, PLASMA_GLASS) == ReplicatorLogic.QueueResult.NOT_ENOUGH_DUST, "a tank 9 blocks off paid");
                helper.assertTrue(near(far.held().get(PLASMA), 5f), "a tank out of range changed: " + far.held().get(PLASMA));
            } finally {
                space.removeBlock(farAt, false);
                TestPlayers.remove(player);
            }
            helper.succeed();
        });
    }
}
