package com.voidreclaimer.gametest.machines;

import com.simibubi.create.AllBlocks;
import com.simibubi.create.content.fluids.drain.ItemDrainBlockEntity;
import com.simibubi.create.content.logistics.depot.DepotBlockEntity;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.dust.DustBucketItem;
import com.voidreclaimer.dust.DustFluid;
import com.voidreclaimer.dust.DustKinds;
import com.voidreclaimer.dust.DustPoolBlock;
import com.voidreclaimer.dust.DustPoolBlockEntity;
import com.voidreclaimer.dust.DustPour;
import com.voidreclaimer.dust.DustTankBlockEntity;
import com.voidreclaimer.gametest.TestAreas;
import com.voidreclaimer.gametest.TestPlayers;
import com.voidreclaimer.registry.ModBlocks;
import com.voidreclaimer.registry.ModDataComponents;
import com.voidreclaimer.registry.ModItems;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * A bucket of dust ({@link DustBucketItem}, the owner's answer of 2026-12-22): it takes a pool up and pours it with its kind, and tanks,
 * Create's Spout and its Item Drain fill and empty it, 10 dust each way, none made or lost.
 */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class DustBucketGameTests {
    private static final BlockPos POOL = new BlockPos(1_667_000, 80, 0);
    private static final BlockPos TANKS = new BlockPos(1_667_000, 80, 80);
    private static final BlockPos CREATE = new BlockPos(1_667_000, 80, 160);
    private static final ResourceLocation GONE = ResourceLocation.fromNamespaceAndPath("gone_mod", "stardust");

    private DustBucketGameTests() {}

    /** Uses {@code stack} as a player's right-click does, looking straight down. */
    private static ItemStack use(ServerPlayer player, ServerLevel level, ItemStack stack) {
        player.setXRot(90f);
        player.setItemInHand(InteractionHand.OFF_HAND, ItemStack.EMPTY);
        player.setItemInHand(InteractionHand.MAIN_HAND, stack);
        player.gameMode.useItem(player, level, stack, InteractionHand.MAIN_HAND);
        return player.getMainHandItem();
    }

    /** Clicks {@code pos} from the north with {@code stack}, as a player's right-click on a block does. */
    private static ItemStack click(ServerPlayer player, ServerLevel level, BlockPos pos, ItemStack stack) {
        player.setItemInHand(InteractionHand.OFF_HAND, ItemStack.EMPTY);
        player.setItemInHand(InteractionHand.MAIN_HAND, stack);
        player.gameMode.useItemOn(player, level, stack, InteractionHand.MAIN_HAND,
                new BlockHitResult(Vec3.atCenterOf(pos).add(0, 0, -0.5), Direction.NORTH, pos, false));
        return player.getMainHandItem();
    }

    private static boolean isBucketOf(ItemStack stack, ResourceLocation kind) {
        return stack.is(ModItems.DUST_BUCKET.get()) && kind.equals(stack.get(ModDataComponents.DUST_KIND.get()));
    }

    private static boolean isPoolOf(ServerLevel level, BlockPos pos, ResourceLocation kind) {
        return level.getBlockEntity(pos) instanceof DustPoolBlockEntity pool && kind.equals(pool.kind());
    }

    /** By hand, a kind of ours and one no pack knows: pool to bucket, saved, to pool again elsewhere; never into another pool. */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aBucketTakesAPoolUpAndPoursItElsewhereWithItsKind(GameTestHelper helper) {
        BlockPos there = POOL.east(4);
        TestAreas.inLoadedArea(helper, POOL, 6, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            for (BlockPos pos : List.of(POOL, there)) {
                level.setBlock(pos.below(), Blocks.STONE.defaultBlockState(), 3);
                level.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
            }
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, POOL.getX() + 0.5, POOL.getY() + 1.2, POOL.getZ() + 0.5);
            for (ResourceLocation kind : List.of(DustKinds.METALLIC, GONE)) {
                player.setPos(Vec3.atBottomCenterOf(POOL).add(0, 1.2, 0));
                DustPour.pour(level, POOL, DustFluid.stack(kind, 10f), false);
                ItemStack full = use(player, level, new ItemStack(Items.BUCKET));
                helper.assertTrue(isBucketOf(full, kind) && level.getBlockState(POOL).isAir(),
                        "an empty bucket on a pool of " + kind + " became " + full + " " + full.getComponentsPatch() + " and left " + level.getBlockState(POOL));
                // No language is loaded on the server, so an untranslated name shows its key and its argument stays apart from it.
                helper.assertTrue(full.getHoverName().getContents() instanceof net.minecraft.network.chat.contents.TranslatableContents name
                        && name.getArgs().length == 1 && name.getArgs()[0].equals(DustFluid.kindName(kind)), "its name does not say its kind: " + full.getHoverName());
                full = ItemStack.parse(level.registryAccess(), full.save(level.registryAccess())).orElse(ItemStack.EMPTY);
                helper.assertTrue(isBucketOf(full, kind), "a bucket of " + kind + " loaded as " + full);

                player.setPos(Vec3.atBottomCenterOf(there).add(0, 1.2, 0));
                DustPour.pour(level, there, DustFluid.stack(DustKinds.ICE, 10f), false);
                ItemStack kept = use(player, level, full);
                helper.assertTrue(isBucketOf(kept, kind) && isPoolOf(level, there, DustKinds.ICE), "poured into a pool of ice: " + kept + " left");
                level.setBlock(there, Blocks.AIR.defaultBlockState(), 3);
                ItemStack empty = use(player, level, kept);
                helper.assertTrue(empty.is(Items.BUCKET) && isPoolOf(level, there, kind),
                        "a bucket of " + kind + " became " + empty + " and poured " + level.getBlockState(there));
                level.setBlock(there, Blocks.AIR.defaultBlockState(), 3);
            }
            TestPlayers.remove(player);
            helper.succeed();
        });
    }

    /** What would lose a kind takes and pours nothing: a pool with none, a dispenser's ask, a bucket with none. */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void dustWithNoKindIsNeitherTakenUpNorPouredAndADispenserTakesNoPool(GameTestHelper helper) {
        BlockPos pos = POOL.south(30);
        TestAreas.inLoadedArea(helper, pos, 6, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            level.setBlock(pos.below(), Blocks.STONE.defaultBlockState(), 3);
            level.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, pos.getX() + 0.5, pos.getY() + 1.2, pos.getZ() + 0.5);
            ItemStack bare = use(player, level, new ItemStack(ModItems.DUST_BUCKET.get()));
            helper.assertTrue(bare.is(ModItems.DUST_BUCKET.get()) && level.getBlockState(pos).isAir(), "a bucket with no kind poured " + level.getBlockState(pos));
            IFluidHandler nothing = bare.getCapability(Capabilities.FluidHandler.ITEM);
            helper.assertTrue(nothing != null && nothing.drain(1000, FluidAction.SIMULATE).isEmpty(), "a bucket with no kind holds a fluid");

            level.setBlock(pos, ModBlocks.DUST_POOL.get().defaultBlockState(), 3);
            ItemStack hand = use(player, level, new ItemStack(Items.BUCKET));
            helper.assertTrue(hand.is(Items.BUCKET) && level.getBlockState(pos).is(ModBlocks.DUST_POOL.get()), "a pool with no kind filled " + hand);
            helper.assertTrue(DustFluid.TYPE.get().getBucket(new FluidStack(DustFluid.SOURCE.get(), 1000)).isEmpty(), "dust with no kind has a bucket");

            ((DustPoolBlockEntity) level.getBlockEntity(pos)).setKind(DustKinds.METALLIC);
            ItemStack dispensed = ((DustPoolBlock) ModBlocks.DUST_POOL.get()).pickupBlock(null, level, pos, level.getBlockState(pos));
            helper.assertTrue(dispensed.isEmpty() && isPoolOf(level, pos, DustKinds.METALLIC), "with no player it gave " + dispensed);
            level.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
            TestPlayers.remove(player);
            helper.succeed();
        });
    }

    /** A click empties one into a Dust Tank and a Create Fluid Tank and fills one from each, the kind and the 10 dust kept. */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aClickEmptiesADustBucketIntoATankAndFillsOneFromIt(GameTestHelper helper) {
        BlockPos other = TANKS.east(4);
        TestAreas.inLoadedArea(helper, TANKS, 6, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            for (BlockPos pos : List.of(TANKS, other)) {
                level.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
                level.setBlock(pos.north(), Blocks.AIR.defaultBlockState(), 3);
            }
            level.setBlock(TANKS, ModBlocks.DUST_TANK.get().defaultBlockState(), 3);
            level.setBlock(other, AllBlocks.FLUID_TANK.getDefaultState(), 3);
            DustTankBlockEntity tank = (DustTankBlockEntity) level.getBlockEntity(TANKS);
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, TANKS.getX() + 2.5, TANKS.getY(), TANKS.getZ() - 2.5);
            // Some ice in it already: a second kind goes in beside the first.
            tank.dustSource().give(Map.of(DustKinds.ICE, 3f), false);
            ItemStack left = click(player, level, TANKS, DustBucketItem.of(DustKinds.METALLIC));
            helper.assertTrue(left.is(Items.BUCKET) && Math.abs(tank.held().get(DustKinds.METALLIC) - 10f) < 1e-4f && level.getBlockState(TANKS.north()).isAir(),
                    "a Dust Tank holds " + tank.held().get(DustKinds.METALLIC) + " metallic, the hand " + left + ", beside it " + level.getBlockState(TANKS.north()));
            ItemStack full = click(player, level, TANKS, new ItemStack(Items.BUCKET));
            helper.assertTrue(isBucketOf(full, DustKinds.METALLIC) && tank.held().get(DustKinds.METALLIC) < 1e-4f
                    && Math.abs(tank.held().get(DustKinds.ICE) - 3f) < 1e-4f, "a Dust Tank gave " + full + " " + full.getComponentsPatch());

            // Full of that kind: the bucket stays full, nothing is poured beside it, and the line names the room left for that kind.
            tank.dustSource().give(Map.of(DustKinds.METALLIC, DustTankBlockEntity.capacity() - 5f), false);
            var said = TestPlayers.recordPackets(player, net.minecraft.network.protocol.game.ClientboundSystemChatPacket.class);
            ItemStack kept = click(player, level, TANKS, full);
            helper.assertTrue(isBucketOf(kept, DustKinds.METALLIC) && level.getBlockState(TANKS.north()).isAir(), "a full Dust Tank left the hand " + kept);
            helper.assertTrue(said.size() == 1 && ((net.minecraft.network.protocol.game.ClientboundSystemChatPacket) said.get(0)).content().getContents()
                    instanceof net.minecraft.network.chat.contents.TranslatableContents line && line.getKey().equals("message.void_reclaimer.pour.no_room"),
                    "a full Dust Tank said " + said);

            IFluidHandler create = level.getCapability(Capabilities.FluidHandler.BLOCK, other, Direction.UP);
            helper.assertTrue(click(player, level, other, DustBucketItem.of(GONE)).is(Items.BUCKET), "a Fluid Tank left the bucket full");
            FluidStack inTank = create.getFluidInTank(0);
            helper.assertTrue(inTank.getAmount() == 1000 && DustFluid.kindOf(inTank).equals(Optional.of(GONE)),
                    "a Fluid Tank holds " + inTank.getAmount() + " mB of " + DustFluid.kindOf(inTank));
            ItemStack back = click(player, level, other, new ItemStack(Items.BUCKET));
            helper.assertTrue(isBucketOf(back, GONE) && create.getFluidInTank(0).isEmpty(), "a Fluid Tank gave " + back + " " + back.getComponentsPatch());
            level.setBlock(TANKS, Blocks.AIR.defaultBlockState(), 3);
            level.setBlock(other, Blocks.AIR.defaultBlockState(), 3);
            TestPlayers.remove(player);
            helper.succeed();
        });
    }

    /** A real Spout fills a bucket on a Depot with a bucket of dust of its kind, and a real Item Drain empties it. */
    @GameTest(template = "empty", timeoutTicks = 600)
    public static void aSpoutFillsADustBucketAndAnItemDrainEmptiesIt(GameTestHelper helper) {
        BlockPos spout = CREATE.above(2);
        BlockPos drain = CREATE.east(4);
        TestAreas.inLoadedArea(helper, CREATE, 6, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            for (BlockPos pos : List.of(CREATE, spout, drain)) {
                level.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
            }
            level.setBlock(CREATE, AllBlocks.DEPOT.getDefaultState(), 3);
            level.setBlock(spout, AllBlocks.SPOUT.getDefaultState(), 3);
            level.setBlock(drain, AllBlocks.ITEM_DRAIN.getDefaultState(), 3);
            IFluidHandler tank = level.getCapability(Capabilities.FluidHandler.BLOCK, spout, null);
            helper.assertTrue(tank.fill(DustFluid.stack(GONE, 10f), FluidAction.EXECUTE) == 1000, "the Spout took no bucket of dust");
            DepotBlockEntity depot = (DepotBlockEntity) level.getBlockEntity(CREATE);
            depot.setHeldItem(new ItemStack(Items.BUCKET));
            helper.startSequence()
                    .thenWaitUntil(() -> helper.assertTrue(isBucketOf(onDepot(level), GONE),
                            "the Spout made " + onDepot(level) + ", " + tank.getFluidInTank(0).getAmount() + " mB left in it"))
                    .thenExecute(() -> {
                        helper.assertTrue(tank.getFluidInTank(0).isEmpty(), "the Spout kept " + tank.getFluidInTank(0).getAmount() + " mB");
                        var in = level.getCapability(Capabilities.ItemHandler.BLOCK, drain, Direction.WEST);
                        helper.assertTrue(in.insertItem(0, onDepot(level).copy(), false).isEmpty(), "the Item Drain took no Dust Bucket");
                    })
                    .thenWaitUntil(() -> {
                        FluidStack drained = level.getCapability(Capabilities.FluidHandler.BLOCK, drain, null).getFluidInTank(0);
                        ItemStack left = ((ItemDrainBlockEntity) level.getBlockEntity(drain)).getHeldItemStack();
                        helper.assertTrue(drained.getAmount() == 1000 && DustFluid.kindOf(drained).equals(Optional.of(GONE)) && left.is(Items.BUCKET),
                                "the Item Drain holds " + drained.getAmount() + " mB of " + DustFluid.kindOf(drained) + " and " + left);
                    })
                    .thenExecute(() -> {
                        for (BlockPos pos : List.of(CREATE, spout, drain)) {
                            level.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
                        }
                    })
                    .thenSucceed();
        });
    }

    /** The Dust Bucket on the depot, or what it holds instead: a filled item goes to the depot's output, beside the held one. */
    private static ItemStack onDepot(ServerLevel level) {
        var items = level.getCapability(Capabilities.ItemHandler.BLOCK, CREATE, null);
        ItemStack found = ItemStack.EMPTY;
        for (int slot = 0; slot < items.getSlots(); slot++) {
            ItemStack stack = items.getStackInSlot(slot);
            if (stack.is(ModItems.DUST_BUCKET.get()) || found.isEmpty()) {
                found = stack;
            }
        }
        return found;
    }
}
