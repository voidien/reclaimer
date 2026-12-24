package com.voidreclaimer.gametest.ships;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.gametest.TestAreas;
import com.voidreclaimer.gametest.TestPlayers;
import com.voidreclaimer.registry.ModBlocks;
import com.voidreclaimer.registry.ModItems;
import com.voidreclaimer.ship.HelmSeat;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** The chair is nearly two blocks tall, and a look only reaches the blocks it passes through, so its top half is a block of its own. */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class HelmChairGameTests {
    private static final int Y = 80;

    private HelmChairGameTests() {}

    private static BlockPos spot(int x) {
        return new BlockPos(135_500 + x, Y, 0);
    }

    /** A Helm at {@code helm} that has grown its top, then {@code then}, which ends the test. */
    private static void chair(GameTestHelper helper, BlockPos helm, Runnable then) {
        ServerLevel space = TestPlayers.deepSpace(helper);
        TestAreas.inEntityTickingArea(helper, helm, 2, () -> {
            space.setBlock(helm, ModBlocks.HELM.get().defaultBlockState(), 3);
            helper.startSequence()
                    .thenWaitUntil(() -> helper.assertTrue(space.getBlockState(helm.above()).is(ModBlocks.HELM_TOP.get()), "the chair grew no top"))
                    .thenExecute(then);
        });
    }

    @GameTest(template = "empty", timeoutTicks = 200)
    public static void theTopOfAChairIsThereForALookAndNothingElse(GameTestHelper helper) {
        ServerLevel space = TestPlayers.deepSpace(helper);
        BlockPos helm = spot(0);
        chair(helper, helm, () -> {
            var top = space.getBlockState(helm.above());
            helper.assertTrue(!top.getShape(space, helm.above()).isEmpty(), "a look finds nothing at the top of the chair");
            helper.assertTrue(top.getCollisionShape(space, helm.above()).isEmpty(), "a body would catch on the top of the chair");
            helper.assertTrue(space.getBlockState(helm).getCollisionShape(space, helm).bounds().getXsize() < 1.0, "a body would catch on the wider chair");
            space.setBlock(helm, Blocks.AIR.defaultBlockState(), 3);
            helper.assertTrue(space.getBlockState(helm.above()).isAir(), "the top outlived the chair");
            helper.succeed();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aClickOnTheTopOfAChairSeatsAPilotWhoThenLooksThroughIt(GameTestHelper helper) {
        ServerLevel space = TestPlayers.deepSpace(helper);
        BlockPos helm = spot(32);
        chair(helper, helm, () -> {
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, helm.getX() + 2.5, helm.getY(), helm.getZ() + 0.5);
            try {
                BlockPos top = helm.above();
                var state = space.getBlockState(top);
                helper.assertTrue(!state.getShape(space, top, CollisionContext.of(player)).isEmpty(), "a click could not find the chair");
                state.useWithoutItem(space, player, new BlockHitResult(Vec3.atCenterOf(top), Direction.EAST, top, false));
                helper.assertTrue(player.getVehicle() instanceof HelmSeat, "the click did not seat the pilot");
                helper.assertTrue(state.getShape(space, top, CollisionContext.of(player)).isEmpty(), "the pilot's look stops at the top of the chair");
                var chair = space.getBlockState(helm);
                helper.assertTrue(chair.getShape(space, helm, CollisionContext.of(player)).isEmpty(), "the pilot's look stops at the chair");
                helper.assertTrue(!chair.getCollisionShape(space, helm, CollisionContext.of(player)).isEmpty(), "the chair stopped holding its base");
                helper.succeed();
            } finally {
                TestPlayers.remove(player);
            }
        });
    }

    @GameTest(template = "empty", timeoutTicks = 200)
    public static void miningTheTopOfAChairMinesTheChairOnce(GameTestHelper helper) {
        ServerLevel space = TestPlayers.deepSpace(helper);
        BlockPos helm = spot(64);
        chair(helper, helm, () -> {
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, helm.getX() + 2.5, helm.getY(), helm.getZ() + 0.5);
            try {
                player.gameMode.destroyBlock(helm.above());
                helper.assertTrue(space.getBlockState(helm).isAir() && space.getBlockState(helm.above()).isAir(), "the chair is still there");
                List<ItemEntity> drops = space.getEntitiesOfClass(ItemEntity.class, new AABB(helm).inflate(3.0), item -> item.getItem().is(ModItems.HELM.get()));
                helper.assertTrue(drops.size() == 1 && drops.get(0).getItem().getCount() == 1, "the chair dropped " + drops.size() + " stacks");
                helper.succeed();
            } finally {
                TestPlayers.remove(player);
            }
        });
    }

    /** A chair placed has its top at once, not on its next tick that grows one: what is built is whole when it is built. */
    @GameTest(template = "empty", timeoutTicks = 100)
    public static void aPlacedChairHasItsTopAtOnce(GameTestHelper helper) {
        ServerLevel space = TestPlayers.deepSpace(helper);
        BlockPos helm = spot(192);
        TestAreas.inEntityTickingArea(helper, helm, 2, () -> {
            space.setBlock(helm.above(), Blocks.AIR.defaultBlockState(), 3);
            space.setBlock(helm, ModBlocks.HELM.get().defaultBlockState(), 3);
            helper.assertTrue(space.getBlockState(helm.above()).is(ModBlocks.HELM_TOP.get()), "the chair had no top right after it was placed");
            space.setBlock(helm, Blocks.AIR.defaultBlockState(), 3);
            space.setBlock(helm.above(), Blocks.AIR.defaultBlockState(), 3);
            helper.succeed();
        });
    }

    /** A cockpit's roof can sit right above the chair, as it always could. The chair gets its top back if the roof goes. */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aRoofTakesThePlaceOfTheTopOfAChair(GameTestHelper helper) {
        ServerLevel space = TestPlayers.deepSpace(helper);
        BlockPos helm = spot(96);
        BlockPos top = helm.above();
        chair(helper, helm, () -> {
            helper.assertTrue(space.getBlockState(top).canBeReplaced(), "a roof could not go above the chair");
            space.setBlock(top, Blocks.STONE.defaultBlockState(), 3);
            helper.assertTrue(space.getBlockState(helm).is(ModBlocks.HELM.get()), "the roof took the chair with it");
            helper.startSequence()
                    .thenIdle(25)
                    .thenExecute(() -> helper.assertTrue(space.getBlockState(top).is(Blocks.STONE), "the chair ate the roof"))
                    .thenExecute(() -> space.setBlock(top, Blocks.AIR.defaultBlockState(), 3))
                    .thenWaitUntil(() -> helper.assertTrue(space.getBlockState(top).is(ModBlocks.HELM_TOP.get()), "the chair did not get its top back"))
                    .thenSucceed();
        });
    }

    /**
     * However a ship is turned, its pilot's eyes stand over the chair along the ship's own up, as high as on a level one (helm-eye-roll): along the
     * world's up, a pilot rolled a quarter turn looked, reached and clicked from inside the deck beside the chair. Out of the chair nothing is moved.
     */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aPilotsEyesStayOverTheChairHoweverTheShipIsTurned(GameTestHelper helper) {
        net.minecraft.server.level.ServerLevel space = com.voidreclaimer.gametest.TestPlayers.deepSpace(helper);
        net.minecraft.core.BlockPos pos = new net.minecraft.core.BlockPos(1_760_500, 120, 0);
        com.voidreclaimer.gametest.TestAreas.inEntityTickingArea(helper, space, pos, 3, () -> {
            org.joml.Quaterniond[] turns = {new org.joml.Quaterniond(), new org.joml.Quaterniond().rotateZ(Math.PI / 2), new org.joml.Quaterniond().rotateX(Math.toRadians(140))};
            double[] rise = new double[turns.length];
            for (int i = 0; i < turns.length; i++) {
                net.minecraft.core.BlockPos[] at = new net.minecraft.core.BlockPos[1];
                var deck = com.voidreclaimer.gametest.HeldDecks.build(space, pos.east(16 * i), 2, turns[i],
                        (level, top) -> level.setBlock(top, com.voidreclaimer.registry.ModBlocks.HELM.get().defaultBlockState(), 3));
                net.minecraft.server.level.ServerPlayer pilot = null;
                try {
                    for (net.minecraft.core.BlockPos block : com.voidreclaimer.ship.Ships.blocksOf(space, deck.ship())) {
                        if (space.getBlockEntity(block) instanceof com.voidreclaimer.ship.HelmBlockEntity) {
                            at[0] = block.immutable();
                        }
                    }
                    var pose = deck.ship().logicalPose();
                    net.minecraft.world.phys.Vec3 foot = net.minecraft.world.phys.Vec3.atBottomCenterOf(at[0]);
                    net.minecraft.world.phys.Vec3 chair = pose.transformPosition(foot);
                    var made = com.voidreclaimer.gametest.TestPlayers.survivalInDeepSpace(helper, chair.x, chair.y + 1, chair.z);
                    var current = space.getServer().getPlayerList().getPlayer(made.getUUID());
                    pilot = current != null ? current : made;
                    helper.assertTrue(com.voidreclaimer.ship.HelmSeat.eyeShift(pilot).equals(net.minecraft.world.phys.Vec3.ZERO), "eyes moved out of the chair");
                    helper.assertTrue(space.getBlockEntity(at[0]) instanceof com.voidreclaimer.ship.HelmBlockEntity helm && helm.seat(pilot), "the pilot could not sit on ship " + i);
                    net.minecraft.world.phys.Vec3 eyes = pose.transformPositionInverse(pilot.getEyePosition()).subtract(foot);
                    net.minecraft.world.phys.Vec3 drawn = pose.transformPositionInverse(pilot.getEyePosition(1f)).subtract(foot);
                    rise[i] = eyes.y;
                    helper.assertTrue(Math.hypot(eyes.x, eyes.z) < 0.01 && Math.hypot(drawn.x, drawn.z) < 0.01, "turn " + i + ": the eyes stand " + eyes + " from the chair, drawn " + drawn);
                    helper.assertTrue(rise[i] > 0.5 && Math.abs(rise[i] - rise[0]) < 0.01, "turn " + i + ": eyes " + rise[i] + " over the chair, " + rise[0] + " on a level ship");
                } finally {
                    if (pilot != null) {
                        pilot.stopRiding();
                        com.voidreclaimer.gametest.TestPlayers.remove(pilot);
                    }
                    deck.remove(space);
                }
            }
            helper.succeed();
        });
    }
}
