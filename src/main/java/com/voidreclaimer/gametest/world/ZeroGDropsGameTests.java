package com.voidreclaimer.gametest.world;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.gametest.TestAreas;
import com.voidreclaimer.gametest.TestPlayers;
import com.voidreclaimer.space.ZeroGDrops;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * The removal scope that puts what a body's break lets go of at rest ({@code space/ZeroGDrops}) catches only items that join inside the
 * block's own cube while it is open: an item a few blocks off is left as it came, and once the removal ends, even by a throw, nothing is
 * caught; and a body's break it does not apply to (under gravity, with an item in hand) still tosses what the block held. The breaks in
 * zero-G themselves are in {@code RemovalPathsGameTests} (aero).
 */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class ZeroGDropsGameTests {
    private static final Vec3 TOSS = new Vec3(0.1, 0.2, -0.1);

    private ZeroGDropsGameTests() {}

    private static ItemEntity tossed(ServerLevel level, Vec3 at) {
        ItemEntity item = new ItemEntity(level, at.x, at.y, at.z, new ItemStack(Items.COBBLESTONE), TOSS.x, TOSS.y, TOSS.z);
        item.setPickUpDelay(32_767);
        level.addFreshEntity(item);
        return item;
    }

    @GameTest(template = "empty")
    public static void theRemovalScopeCatchesOnlyItsOwnBlocksItems(GameTestHelper helper) {
        BlockPos pos = new BlockPos(944_000, 120, 3_000);
        TestAreas.inLoadedArea(helper, pos, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            ItemEntity[] items = new ItemEntity[2];
            ZeroGDrops.removing(level, pos, () -> {
                items[0] = tossed(level, new Vec3(pos.getX() + 0.2, pos.getY() + 0.7, pos.getZ() + 0.8));
                items[1] = tossed(level, Vec3.atCenterOf(pos.east(3)));
                return null;
            });
            try {
                ItemEntity own = items[0];
                ItemEntity other = items[1];
                helper.assertTrue(own.getDeltaMovement().equals(Vec3.ZERO), "the block's own item still moves: " + own.getDeltaMovement());
                helper.assertTrue(Math.abs(own.getBoundingBox().getCenter().distanceTo(Vec3.atCenterOf(pos))) < 1.0E-6,
                        "the block's own item is not in the middle of where it stood: " + own.position());
                helper.assertTrue(other.getDeltaMovement().equals(TOSS), "an item three blocks off was stilled: " + other.getDeltaMovement());
                helper.assertTrue(other.position().equals(Vec3.atCenterOf(pos.east(3))), "an item three blocks off was moved: " + other.position());
                helper.assertFalse(ZeroGDrops.open(), "the scope is still open after its removal");
            } finally {
                for (ItemEntity item : items) {
                    if (item != null) {
                        item.discard();
                    }
                }
            }
            helper.succeed();
        });
    }

    @GameTest(template = "empty")
    public static void aRemovalThatThrowsClosesItsScope(GameTestHelper helper) {
        BlockPos pos = new BlockPos(945_000, 120, 3_000);
        TestAreas.inLoadedArea(helper, pos, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            boolean threw = false;
            try {
                ZeroGDrops.removing(level, pos, () -> {
                    throw new IllegalStateException("a break that fails");
                });
            } catch (IllegalStateException expected) {
                threw = true;
            }
            helper.assertTrue(threw, "the removal's throw did not come through");
            helper.assertFalse(ZeroGDrops.open(), "a removal that threw left its scope open");
            ItemEntity after = tossed(level, Vec3.atCenterOf(pos));
            try {
                helper.assertTrue(after.getDeltaMovement().equals(TOSS), "an item after the removal threw was still caught: " + after.getDeltaMovement());
            } finally {
                after.discard();
            }
            helper.succeed();
        });
    }

    /** Fills a fresh chest at {@code pos}, has {@code player} (Matter Harvester fitted) break it, and gives back what it held, as items. */
    private static java.util.List<ItemEntity> breakFilledChest(GameTestHelper helper, ServerLevel level, BlockPos pos,
            net.minecraft.server.level.ServerPlayer player, ItemStack inHand) {
        level.setBlock(pos, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 3);
        level.setBlock(pos, net.minecraft.world.level.block.Blocks.CHEST.defaultBlockState(), 3);
        net.minecraft.world.Container chest = (net.minecraft.world.Container) level.getBlockEntity(pos);
        chest.setItem(0, new ItemStack(Items.GOLD_INGOT, 4));
        chest.setItem(13, new ItemStack(Items.GOLD_INGOT, 5));
        player.getInventory().clearContent();
        TestPlayers.installModule(player, com.voidreclaimer.api.body.ModuleKind.TOOL, 0,
                new ItemStack(com.voidreclaimer.registry.ModItems.MATTER_HARVESTER.get()));
        player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, inHand);
        player.gameMode.destroyBlock(pos);
        helper.assertFalse(level.getBlockState(pos).is(net.minecraft.world.level.block.Blocks.CHEST), "the chest is still there");
        return level.getEntitiesOfClass(ItemEntity.class, new net.minecraft.world.phys.AABB(pos).inflate(4.0), item -> item.getItem().is(Items.GOLD_INGOT));
    }

    /** Asserts that what the chest held was tossed by the game, as a break the scope stays shut for leaves it; then clears it all away. */
    private static void assertTossed(GameTestHelper helper, ServerLevel level, BlockPos pos, java.util.List<ItemEntity> held, String why) {
        try {
            helper.assertTrue(held.stream().mapToInt(item -> item.getItem().getCount()).sum() == 9, why + ": the chest held 9 gold, found " + held);
            helper.assertTrue(held.stream().allMatch(item -> item.getDeltaMovement().lengthSqr() > 1.0E-12),
                    why + ": what the chest held was stilled, not tossed as the game tosses it: " + held.stream().map(ItemEntity::getDeltaMovement).toList());
        } finally {
            level.getEntitiesOfClass(ItemEntity.class, new net.minecraft.world.phys.AABB(pos).inflate(4.0)).forEach(ItemEntity::discard);
        }
    }

    @GameTest(template = "empty")
    public static void aBodysBreakUnderGravityStillTossesWhatABlockHeld(GameTestHelper helper) {
        ServerLevel overworld = helper.getLevel();
        BlockPos pos = helper.absolutePos(new BlockPos(1, 2, 1));
        net.minecraft.server.level.ServerPlayer player = TestPlayers.join(helper);
        player.teleportTo(overworld, pos.getX() + 0.5, pos.getY() + 2.0, pos.getZ() + 0.5, 0f, 0f);
        player.gameMode.changeGameModeForPlayer(net.minecraft.world.level.GameType.SURVIVAL);
        try {
            assertTossed(helper, overworld, pos, breakFilledChest(helper, overworld, pos, player, ItemStack.EMPTY), "under gravity");
        } finally {
            TestPlayers.remove(player);
        }
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void aBreakWithAnItemInHandStillTossesWhatABlockHeld(GameTestHelper helper) {
        BlockPos pos = new BlockPos(946_000, 120, 3_000);
        TestAreas.inLoadedArea(helper, pos, 3, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            net.minecraft.server.level.ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, pos.getX() + 0.5, pos.getY() + 2.0, pos.getZ() + 0.5);
            try {
                assertTossed(helper, level, pos, breakFilledChest(helper, level, pos, player, new ItemStack(Items.STICK)), "an item in hand");
            } finally {
                TestPlayers.remove(player);
            }
            helper.succeed();
        });
    }
}
