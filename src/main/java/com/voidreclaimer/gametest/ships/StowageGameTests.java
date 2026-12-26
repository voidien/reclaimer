package com.voidreclaimer.gametest.ships;

import com.simibubi.create.AllBlocks;
import com.simibubi.create.content.contraptions.AssemblyException;
import com.simibubi.create.content.contraptions.StructureTransform;
import com.simibubi.create.content.contraptions.bearing.BearingContraption;
import com.voidreclaimer.api.body.ModuleKind;
import com.voidreclaimer.body.BodyData;
import com.voidreclaimer.body.ModuleSet;
import com.voidreclaimer.fabricator.FabricatorBlockEntity;
import com.voidreclaimer.fabricator.FabricatorRules;
import com.voidreclaimer.fabricator.StorageCrafting;
import com.voidreclaimer.gametest.TestAreas;
import com.voidreclaimer.gametest.TestPlayers;
import com.voidreclaimer.hull.FacePieceBlock;
import com.voidreclaimer.hull.ShelfBlockEntity;
import com.voidreclaimer.hull.StowageBlockEntity;
import com.voidreclaimer.hull.SuitRackBlockEntity;
import com.voidreclaimer.registry.ModBlocks;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.items.ItemHandlerHelper;

/**
 * A Crew Locker, a Medicine Cabinet, a Parts Shelf and a Cargo Crate store items. That each keeps them once through every way it can go is in
 * {@link RemovalPathsGameTests}, aboard a station in {@link StationGameTests}, and what it can't read in {@code KeptItemsGameTests}.
 */
@GameTestHolder(AeronauticsGameTests.NAMESPACE)
@PrefixGameTestTemplate(false)
public final class StowageGameTests {
    private StowageGameTests() {}

    /** Each opens at a right-click with its own rows, takes from a pipe, tells a comparator how full it is, and keeps it all turned and saved. */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aLockerACabinetAndACrateOpenOnTheirRowsAndKeepWhatIsInThem(GameTestHelper helper) {
        BlockPos at = new BlockPos(1_901_000, 80, 0);
        TestAreas.inEntityTickingArea(helper, at, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, at.getX() + 0.5, at.getY() + 0.5, at.getZ() - 2.5);
            Map<Block, Integer> rows = Map.of(ModBlocks.CREW_LOCKER.get(), 2, ModBlocks.MEDICINE_CABINET.get(), 1, ModBlocks.PARTS_SHELF.get(), 1, ModBlocks.CARGO_CRATE.get(), 3);
            rows.forEach((block, count) -> {
                String what = block.getName().getString();
                level.setBlock(at, Blocks.AIR.defaultBlockState(), 2 | 16);
                level.setBlock(at, block.defaultBlockState(), 3);
                StowageBlockEntity stowage = (StowageBlockEntity) level.getBlockEntity(at);
                player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
                player.gameMode.useItemOn(player, level, ItemStack.EMPTY, InteractionHand.MAIN_HAND, new BlockHitResult(Vec3.atCenterOf(at), Direction.NORTH, at, false));
                helper.assertTrue(player.containerMenu instanceof ChestMenu menu && menu.getContainer() == stowage && menu.getRowCount() == count,
                        what + " opened " + player.containerMenu);
                helper.assertTrue(player.containerMenu.stillValid(player), what + " closes at once");
                player.closeContainer();

                var pipe = level.getCapability(Capabilities.ItemHandler.BLOCK, at, Direction.DOWN);
                helper.assertTrue(pipe != null && pipe.getSlots() == count * 9, what + " shows a pipe " + (pipe == null ? "nothing" : pipe.getSlots() + " slots"));
                helper.assertTrue(level.getBlockState(at).getAnalogOutputSignal(level, at) == 0, what + " is empty and a comparator reads more");
                ItemStack left = ItemHandlerHelper.insertItem(pipe, new ItemStack(Items.ENDER_PEARL, count * 9 * 16 + 1), false);
                helper.assertTrue(left.getCount() == 1 && level.getBlockState(at).getAnalogOutputSignal(level, at) == 15,
                        what + " left " + left + " of one more than it has room for, and a comparator reads " + level.getBlockState(at).getAnalogOutputSignal(level, at));

                level.setBlock(at, level.getBlockState(at).rotate(level, at, Rotation.CLOCKWISE_90), 3);
                StowageBlockEntity again = new StowageBlockEntity(at, level.getBlockState(at));
                again.loadCustomOnly(level.getBlockEntity(at).saveCustomOnly(level.registryAccess()), level.registryAccess());
                helper.assertTrue(again.countItem(Items.ENDER_PEARL) == count * 9 * 16, "turned, saved and loaded, " + what + " has " + again.countItem(Items.ENDER_PEARL));
                stowage.clearContent();
            });
            level.setBlock(at, Blocks.AIR.defaultBlockState(), 3);
            helper.succeed();
        });
    }

    /**
     * A Parts Shelf set down while it was a look has no block entity. A hopper over it fills it all the same, it opens, it faces and lies as it
     * did, a Fabricator beside it pays for sticks from it, and the shelf next to it has none of that. One broken before anything asked it drops itself.
     */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aPartsShelfFromWhenItWasALookHoldsItems(GameTestHelper helper) {
        BlockPos at = new BlockPos(1_920_000, 80, 0);
        TestAreas.inEntityTickingArea(helper, at, 3, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            for (BlockPos near : BlockPos.betweenClosed(at.offset(-3, -3, -3), at.offset(3, 3, 3))) {
                level.setBlock(near, Blocks.AIR.defaultBlockState(), 2 | 16);
            }
            var old = ModBlocks.PARTS_SHELF.get().defaultBlockState().setValue(FacePieceBlock.FACING, Direction.NORTH).setValue(FacePieceBlock.ACROSS, true);
            for (BlockPos shelf : List.of(at, at.east(), at.east(2))) {
                level.setBlock(shelf, old, 3);
                level.removeBlockEntity(shelf);
                helper.assertTrue(level.getChunkAt(shelf).getBlockEntity(shelf, net.minecraft.world.level.chunk.LevelChunk.EntityCreationType.CHECK) == null, "the old shelf already has a block entity");
            }
            level.destroyBlock(at.east(2), true);
            helper.assertTrue(fell(level, at).stream().filter(stack -> stack.is(ModBlocks.PARTS_SHELF.asItem())).count() == 1, "an old shelf dropped " + fell(level, at));
            level.setBlock(at.above(), Blocks.HOPPER.defaultBlockState(), 3);
            ((net.minecraft.world.Container) level.getBlockEntity(at.above())).setItem(0, new ItemStack(Items.OAK_PLANKS, 3));
            helper.startSequence().thenWaitUntil(() -> {
                var there = level.getChunkAt(at).getBlockEntity(at, net.minecraft.world.level.chunk.LevelChunk.EntityCreationType.CHECK);
                helper.assertTrue(there instanceof StowageBlockEntity shelf && shelf.countItem(Items.OAK_PLANKS) == 3, "the hopper has not filled the shelf: " + there);
            }).thenExecute(() -> {
                helper.assertTrue(level.getBlockState(at) == old, "the shelf turned into " + level.getBlockState(at));
                helper.assertTrue(((StowageBlockEntity) level.getBlockEntity(at.east())).isEmpty(), "the shelf beside it holds what this one was given");
                ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, at.getX() + 0.5, at.getY() + 0.5, at.getZ() - 2.5);
                player.gameMode.useItemOn(player, level, ItemStack.EMPTY, InteractionHand.MAIN_HAND, new BlockHitResult(Vec3.atCenterOf(at), Direction.NORTH, at, false));
                helper.assertTrue(player.containerMenu instanceof ChestMenu menu && menu.getContainer() == level.getBlockEntity(at), "it opened " + player.containerMenu);
                TestPlayers.remove(player);

                BlockPos maker = at.below();
                level.setBlock(maker, ModBlocks.FABRICATOR.get().defaultBlockState(), 3);
                var made = StorageCrafting.craft(level, (FabricatorBlockEntity) level.getBlockEntity(maker), net.minecraft.resources.ResourceLocation.withDefaultNamespace("stick"), true);
                int left = ((StowageBlockEntity) level.getBlockEntity(at)).countItem(Items.OAK_PLANKS);
                helper.assertTrue(made == FabricatorRules.Result.QUEUED && left == 1, "the Fabricator's sticks: " + made + ", planks left on the shelf " + left);
                for (BlockPos used : List.of(maker, at.above(), at.east(), at)) {
                    level.setBlock(used, Blocks.AIR.defaultBlockState(), 3);
                }
                level.getEntitiesOfClass(ItemEntity.class, new AABB(at).inflate(5)).forEach(ItemEntity::discard);
            }).thenSucceed();
        });
    }

    /**
     * Riding a Create contraption, a locker, a cabinet, a Parts Shelf, a crate, a Wall Shelf and a Suit Rack go down again with all they held, and where the
     * contraption stops at a block it can't break, as bedrock, they drop with it, once. The ones that store the contraption uses on the way as it does a
     * barrel: what a drill put in and what was taken out is so at the end.
     */
    @GameTest(template = "empty", timeoutTicks = 100)
    public static void onAContraptionEachKeepsWhatItHoldsAndDropsItWhereThereIsNoRoom(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1_907_000, 80, 0);
        TestAreas.inLoadedArea(helper, pos, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            BlockPos bearing = pos.below();
            ItemStack named = new ItemStack(Items.IRON_PICKAXE);
            named.set(DataComponents.CUSTOM_NAME, Component.literal("keepsake"));
            for (Block block : List.of(ModBlocks.CREW_LOCKER.get(), ModBlocks.MEDICINE_CABINET.get(), ModBlocks.PARTS_SHELF.get(), ModBlocks.CARGO_CRATE.get(), ModBlocks.WALL_SHELF.get(), ModBlocks.TABLE.get(), ModBlocks.SUIT_RACK.get())) {
                for (boolean room : new boolean[] {true, false}) {
                    String what = block.getName().getString() + (room ? ", with room" : ", with none");
                    level.setBlock(bearing, AllBlocks.MECHANICAL_BEARING.getDefaultState().setValue(BlockStateProperties.FACING, Direction.UP), 3);
                    level.setBlock(pos, block.defaultBlockState(), 2 | 16);
                    boolean two = block == ModBlocks.SUIT_RACK.get();
                    if (two) {
                        level.setBlock(pos.above(), block.defaultBlockState().setValue(BlockStateProperties.DOUBLE_BLOCK_HALF, DoubleBlockHalf.UPPER), 3);
                    }
                    fill(level.getBlockEntity(pos), named);
                    BearingContraption contraption = new BearingContraption(false, Direction.UP);
                    try {
                        helper.assertTrue(contraption.assemble(level, bearing), "the bearing took nothing up: " + what);
                    } catch (AssemblyException e) {
                        helper.fail("the bearing could not take it up: " + what + ": " + e.getMessage());
                    }
                    contraption.removeBlocksFromWorld(level, BlockPos.ZERO);
                    contraption.getStorage().initialize();
                    helper.assertTrue(level.getBlockState(pos).isAir() && level.getBlockState(pos.above()).isAir() && fell(level, pos).isEmpty(), what + ": it dropped " + fell(level, pos) + " as it was taken up");
                    boolean used = block instanceof com.voidreclaimer.hull.Stowage;
                    helper.assertTrue(contraption.getStorage().getAllItemStorages().size() == (used ? 1 : 0), what + ": the contraption uses " + contraption.getStorage().getAllItemStorages());
                    if (used) {
                        var stores = contraption.getStorage().getAllItems();
                        helper.assertTrue(ItemStack.matches(stores.extractItem(4, 64, false), new ItemStack(Items.STICK, 7)), what + ": the contraption could not take the sticks out");
                        helper.assertTrue(ItemHandlerHelper.insertItem(stores, new ItemStack(Items.DIAMOND, 5), false).isEmpty(), what + ": the contraption could not put the diamonds in");
                    }
                    if (!room) {
                        level.setBlock(pos, Blocks.BEDROCK.defaultBlockState(), 3);
                    }
                    contraption.addBlocksToWorld(level, new StructureTransform(contraption.anchor, Direction.Axis.Y, Rotation.NONE, Mirror.NONE));
                    if (room) {
                        helper.assertTrue(level.getBlockState(pos).is(block) && level.getBlockState(pos.above()).is(block) == two && fell(level, pos).isEmpty(),
                                what + ": " + level.getBlockState(pos) + " under " + level.getBlockState(pos.above()) + ", and it dropped " + fell(level, pos));
                        level.destroyBlock(pos, true);
                    }
                    List<ItemStack> fell = fell(level, pos);
                    helper.assertTrue(fell.size() == (used ? 3 : 2) && fell.stream().filter(stack -> stack.is(Items.DIAMOND) && stack.getCount() == 5).count() == (used ? 1 : 0)
                            && fell.stream().filter(stack -> ItemStack.matches(stack, named)).count() == 1
                            && fell.stream().filter(stack -> stack.is(block.asItem()) && stack.getCount() == 1).count() == 1, what + ": it dropped as " + fell);
                    level.getEntitiesOfClass(ItemEntity.class, new AABB(pos).inflate(4)).forEach(ItemEntity::discard);
                    level.setBlock(pos.above(), Blocks.AIR.defaultBlockState(), 2 | 16);
                    level.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
                    level.setBlock(bearing, Blocks.AIR.defaultBlockState(), 3);
                }
            }
            helper.succeed();
        });
    }

    private static void fill(BlockEntity entity, ItemStack item) {
        switch (entity) {
            case StowageBlockEntity stowage -> {
                stowage.setItem(3, item.copy());
                stowage.setItem(4, new ItemStack(Items.STICK, 7));
            }
            case ShelfBlockEntity shelf -> shelf.slots().setStackInSlot(0, item.copy());
            case com.voidreclaimer.hull.TableBlockEntity table -> table.slot().setStackInSlot(0, item.copy());
            case SuitRackBlockEntity rack -> rack.hang(List.of(new ModuleSet.Piece(new BodyData.Mount("hull", ModuleKind.STORAGE, 0), item.copy())));
            default -> throw new IllegalStateException("holds nothing: " + entity);
        }
    }

    private static List<ItemStack> fell(ServerLevel level, BlockPos pos) {
        return level.getEntitiesOfClass(ItemEntity.class, new AABB(pos).inflate(4)).stream().map(ItemEntity::getItem).toList();
    }
}
