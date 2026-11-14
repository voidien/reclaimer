package com.voidreclaimer.gametest;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.api.dust.DustSource;
import com.voidreclaimer.api.dust.DustSources;
import com.voidreclaimer.dust.DustData;
import com.voidreclaimer.dust.DustKinds;
import com.voidreclaimer.dust.DustTankBlockEntity;
import com.voidreclaimer.registry.ModAttachments;
import com.voidreclaimer.registry.ModBlocks;
import com.voidreclaimer.registry.ModDataComponents;
import com.voidreclaimer.registry.ModItems;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** The Dust Tank: a body stores its dust there and takes it back by hand, a Fabricator draws on it, and broken, its item keeps the dust. */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public class DustTankGameTests {
    /** A kind no mod here knows: the tank keeps it as it was given. */
    private static final ResourceLocation UNKNOWN = ResourceLocation.fromNamespaceAndPath("gone_mod", "plasma");

    /** A plain click stores all of the body's dust; a sneaking click takes it back, as much as the body's reserve has room for. */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aBodyStoresItsDustAndTakesItBack(GameTestHelper helper) {
        BlockPos pos = new BlockPos(287_000, 80, 0);
        NaniteGameTests.inLoadedArea(helper, pos, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, pos.getX() + 0.5, pos.getY() + 1.5, pos.getZ() + 0.5);
            try {
                DustTankBlockEntity tank = placeTank(level, pos);
                float reserve = DustData.capacity(player);
                player.setData(ModAttachments.DUST, DustData.of(50f, 30f, 0f, 0f));
                level.getChunkAt(pos).setUnsaved(false);
                click(player, level, pos, false);
                helper.assertTrue(level.getChunkAt(pos).isUnsaved(), "a store did not mark the tank's chunk to be saved");
                DustData body = player.getData(ModAttachments.DUST);
                helper.assertTrue(body.total() == 0f, "the body kept dust it could store: " + body.amounts());
                helper.assertTrue(tank.held().get(DustKinds.METALLIC) == 50f && tank.held().get(DustKinds.SILICATE) == 30f,
                        "the tank holds " + tank.held().amounts());
                click(player, level, pos, false);
                helper.assertTrue(tank.held().total() == 80f, "a click with no dust changed the tank: " + tank.held().amounts());

                // The body has room for only 10 more Metallic: it takes 10 of the 50 and all 30 Silicate.
                player.setData(ModAttachments.DUST, DustData.of(reserve - 10f, 0f, 0f, 0f));
                level.getChunkAt(pos).setUnsaved(false);
                click(player, level, pos, true);
                helper.assertTrue(level.getChunkAt(pos).isUnsaved(), "a take did not mark the tank's chunk to be saved");
                body = player.getData(ModAttachments.DUST);
                helper.assertTrue(body.get(DustKinds.METALLIC) == reserve && body.get(DustKinds.SILICATE) == 30f,
                        "the body took back " + body.amounts() + " with a reserve of " + reserve);
                helper.assertTrue(tank.held().get(DustKinds.METALLIC) == 40f && tank.held().get(DustKinds.SILICATE) == 0f,
                        "the tank kept " + tank.held().amounts());

                // A tank 5 short of full takes 5 of the body's 20, and the body keeps the rest.
                float capacity = DustTankBlockEntity.capacity();
                helper.assertTrue(tank.dustSource().give(Map.of(DustKinds.METALLIC, capacity - 45f), false), "the tank took no dust to fill it");
                player.setData(ModAttachments.DUST, DustData.of(20f, 0f, 0f, 0f));
                click(player, level, pos, false);
                helper.assertTrue(tank.held().get(DustKinds.METALLIC) == capacity, "the nearly full tank holds " + tank.held().amounts());
                helper.assertTrue(player.getData(ModAttachments.DUST).get(DustKinds.METALLIC) == 15f,
                        "the body kept " + player.getData(ModAttachments.DUST).amounts() + " of 20, with room for 5");
                click(player, level, pos, false);
                helper.assertTrue(player.getData(ModAttachments.DUST).get(DustKinds.METALLIC) == 15f, "a full tank took dust");

                // With an item in hand the item does what it does: a block goes on the tank, and no dust moves.
                tank.dustSource().take(Map.of(DustKinds.METALLIC, 100f), false);
                clickHolding(player, level, pos, new ItemStack(Items.STONE));
                helper.assertTrue(player.getData(ModAttachments.DUST).get(DustKinds.METALLIC) == 15f && tank.held().get(DustKinds.METALLIC) == capacity - 100f,
                        "a click holding stone moved dust: the body has " + player.getData(ModAttachments.DUST).amounts() + ", the tank " + tank.held().amounts());
                helper.assertTrue(level.getBlockState(pos.north()).is(Blocks.STONE), "the stone was not placed on the tank");

                // A machine's fake player neither stores nor takes.
                net.neoforged.neoforge.common.util.FakePlayer fake = net.neoforged.neoforge.common.util.FakePlayerFactory.getMinecraft(level);
                fake.setData(ModAttachments.DUST, DustData.of(30f, 0f, 0f, 0f));
                click(fake, level, pos, false);
                click(fake, level, pos, true);
                helper.assertTrue(tank.held().get(DustKinds.METALLIC) == capacity - 100f && fake.getData(ModAttachments.DUST).get(DustKinds.METALLIC) == 30f,
                        "a fake player moved dust: it has " + fake.getData(ModAttachments.DUST).amounts() + ", the tank " + tank.held().amounts());
                fake.setData(ModAttachments.DUST, DustData.EMPTY);
                helper.succeed();
            } finally {
                TestPlayers.remove(player);
                level.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
                level.setBlock(pos.north(), Blocks.AIR.defaultBlockState(), 3);
            }
        });
    }

    /** The tank is a dust source: found through the capability on any side, it gives and takes all or nothing, and a simulation changes nothing. */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void theTankIsADustSource(GameTestHelper helper) {
        BlockPos pos = new BlockPos(288_000, 80, 0);
        NaniteGameTests.inLoadedArea(helper, pos, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            DustTankBlockEntity tank = placeTank(level, pos);
            helper.assertTrue(level.getCapability(DustSources.BLOCK, pos, Direction.UP) != null, "the tank offers no dust source on its top");
            DustSource source = level.getCapability(DustSources.BLOCK, pos, null);
            helper.assertTrue(source != null, "the tank offers no dust source aboard a vessel (no side)");
            Map<ResourceLocation, Float> ten = Map.of(DustKinds.METALLIC, 10f);
            helper.assertTrue(!source.take(ten, false), "an empty tank gave dust");
            helper.assertTrue(source.give(ten, true) && tank.held().total() == 0f, "a simulated give changed it");
            level.getChunkAt(pos).setUnsaved(false);
            helper.assertTrue(source.give(ten, false) && tank.held().get(DustKinds.METALLIC) == 10f, "the tank took no dust: " + tank.held().amounts());
            helper.assertTrue(level.getChunkAt(pos).isUnsaved(), "a give did not mark the tank's chunk to be saved");
            level.getChunkAt(pos).setUnsaved(false);
            helper.assertTrue(source.take(ten, true) && !level.getChunkAt(pos).isUnsaved(), "a simulated take marked the chunk to be saved");
            helper.assertTrue(source.held().get(DustKinds.METALLIC) == 10f, "the source does not show what the tank holds");
            helper.assertTrue(source.take(Map.of(DustKinds.METALLIC, 6f), true) && tank.held().get(DustKinds.METALLIC) == 10f, "a simulated take changed it");
            helper.assertTrue(!source.take(Map.of(DustKinds.METALLIC, 6f, DustKinds.SILICATE, 1f), false) && tank.held().get(DustKinds.METALLIC) == 10f,
                    "a take short of one kind took the other");
            helper.assertTrue(!source.take(Map.of(DustKinds.METALLIC, -1f), false) && !source.give(Map.of(DustKinds.METALLIC, Float.NaN), false)
                    && tank.held().get(DustKinds.METALLIC) == 10f, "a negative or NaN amount was moved");
            helper.assertTrue(source.take(Map.of(DustKinds.METALLIC, 6f), false) && tank.held().get(DustKinds.METALLIC) == 4f, "a take it could pay did not");
            float capacity = DustTankBlockEntity.capacity();
            helper.assertTrue(!source.give(Map.of(DustKinds.METALLIC, capacity, DustKinds.SILICATE, 1f), false)
                    && tank.held().get(DustKinds.METALLIC) == 4f && tank.held().get(DustKinds.SILICATE) == 0f, "a give past its room put some in");
            helper.assertTrue(source.give(Map.of(DustKinds.METALLIC, capacity - 4f), false) && tank.held().get(DustKinds.METALLIC) == capacity,
                    "a give that just fits did not");
            level.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
            helper.succeed();
        });
    }

    /** Broken, the tank's item keeps its dust, a kind no mod knows too; placed again from it, the tank holds it again. An empty tank's item keeps nothing. */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aBrokenTankKeepsItsDust(GameTestHelper helper) {
        BlockPos pos = new BlockPos(289_000, 80, 0);
        ServerLevel level = TestPlayers.deepSpace(helper);
        NaniteGameTests.inEntityTickingArea(helper, level, pos, 1, () -> {
            DustTankBlockEntity tank = placeTank(level, pos);
            Map<ResourceLocation, Float> held = Map.of(DustKinds.METALLIC, 70f, DustKinds.ICE, 12.5f, UNKNOWN, 3f);
            helper.assertTrue(tank.dustSource().give(held, false), "the tank took no dust");
            ItemStack dropped = breakAndPickUp(level, pos);
            helper.assertTrue(!dropped.isEmpty(), "no Dust Tank dropped");
            DustData kept = dropped.get(ModDataComponents.HELD_DUST.get());
            helper.assertTrue(kept != null && kept.amounts().equals(new DustData(held).amounts()), "the dropped tank kept " + (kept == null ? null : kept.amounts()));

            DustTankBlockEntity again = placeTank(level, pos);
            again.applyComponentsFromItemStack(dropped);
            helper.assertTrue(again.held().amounts().equals(new DustData(held).amounts()), "placed again it holds " + again.held().amounts());

            again.dustSource().take(again.held().amounts(), false);
            ItemStack empty = breakAndPickUp(level, pos);
            helper.assertTrue(!empty.isEmpty() && !empty.has(ModDataComponents.HELD_DUST.get()), "an empty tank's item kept dust: " + empty.getComponents());
            helper.assertTrue(ItemStack.isSameItemSameComponents(empty, new ItemStack(ModItems.DUST_TANK.get())), "an empty tank's item does not stack with a new one");
            helper.succeed();
        });
    }

    /** What the tank holds is saved and read back whole, a kind no mod knows included, and the update a client gets carries it too. */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void theTanksDustIsSaved(GameTestHelper helper) {
        BlockPos pos = new BlockPos(290_500, 80, 0);
        NaniteGameTests.inLoadedArea(helper, pos, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            DustTankBlockEntity tank = placeTank(level, pos);
            Map<ResourceLocation, Float> held = Map.of(DustKinds.SILICATE, 41.25f, UNKNOWN, 2f);
            tank.dustSource().give(held, false);
            CompoundTag saved = tank.saveWithFullMetadata(level.registryAccess());
            BlockEntity loaded = BlockEntity.loadStatic(pos, tank.getBlockState(), saved, level.registryAccess());
            helper.assertTrue(loaded instanceof DustTankBlockEntity read && read.held().amounts().equals(new DustData(held).amounts()),
                    "read back: " + (loaded instanceof DustTankBlockEntity read ? read.held().amounts() : loaded));
            DustTankBlockEntity client = new DustTankBlockEntity(pos, tank.getBlockState());
            client.onDataPacket(null, net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket.create(tank), level.registryAccess());
            helper.assertTrue(client.held().amounts().equals(new DustData(held).amounts()), "the client's update holds " + client.held().amounts());
            // Emptied, it sends its emptiness: a client skips an update with nothing in it, and would keep showing the old dust.
            helper.assertTrue(tank.dustSource().take(new DustData(held).amounts(), false), "the tank would not give all it held");
            client.onDataPacket(null, net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket.create(tank), level.registryAccess());
            helper.assertTrue(client.held().total() == 0f, "the client's copy of an emptied tank still holds " + client.held().amounts());
            level.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
            helper.succeed();
        });
    }

    private static DustTankBlockEntity placeTank(ServerLevel level, BlockPos pos) {
        level.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
        level.setBlock(pos, ModBlocks.DUST_TANK.get().defaultBlockState(), 3);
        return (DustTankBlockEntity) level.getBlockEntity(pos);
    }

    /** A click on the tank's top with an empty hand, through the server's own path for a player's click. */
    private static void click(ServerPlayer player, ServerLevel level, BlockPos pos, boolean sneaking) {
        player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        player.setItemInHand(InteractionHand.OFF_HAND, ItemStack.EMPTY);
        player.setShiftKeyDown(sneaking);
        BlockHitResult hit = new BlockHitResult(Vec3.atCenterOf(pos).add(0, 0.5, 0), Direction.UP, pos, false);
        player.gameMode.useItemOn(player, level, ItemStack.EMPTY, InteractionHand.MAIN_HAND, hit);
        player.setShiftKeyDown(false);
    }

    /** A click on the tank's north face holding {@code stack} in the main hand, not sneaking. */
    private static void clickHolding(ServerPlayer player, ServerLevel level, BlockPos pos, ItemStack stack) {
        player.setItemInHand(InteractionHand.MAIN_HAND, stack);
        player.setItemInHand(InteractionHand.OFF_HAND, ItemStack.EMPTY);
        player.setShiftKeyDown(false);
        // On the north face: the player stands on the tank, where a block on top would not fit.
        BlockHitResult hit = new BlockHitResult(Vec3.atCenterOf(pos).add(0, 0, -0.5), Direction.NORTH, pos, false);
        player.gameMode.useItemOn(player, level, stack, InteractionHand.MAIN_HAND, hit);
        player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
    }

    /** Breaks the block with drops and returns the Dust Tank item that fell, or empty; every dropped item is removed. */
    private static ItemStack breakAndPickUp(ServerLevel level, BlockPos pos) {
        level.destroyBlock(pos, true);
        ItemStack dropped = ItemStack.EMPTY;
        for (ItemEntity item : level.getEntitiesOfClass(ItemEntity.class, new AABB(pos).inflate(4))) {
            if (item.getItem().is(ModItems.DUST_TANK.get())) {
                dropped = item.getItem().copy();
            }
            item.discard();
        }
        return dropped;
    }
}
