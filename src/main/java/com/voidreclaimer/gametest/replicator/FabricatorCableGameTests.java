package com.voidreclaimer.gametest.replicator;

import com.simibubi.create.foundation.blockEntity.IMultiBlockEntityContainer;
import com.voidreclaimer.Config;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.control.LoadedNow;
import com.voidreclaimer.fabricator.FabricatorBlockEntity;
import com.voidreclaimer.fabricator.FabricatorRules;
import com.voidreclaimer.fabricator.StorageCrafting;
import com.voidreclaimer.fabricator.StorageLinkCableBlock;
import com.voidreclaimer.fabricator.StorageLinks;
import com.voidreclaimer.fabricator.StoredContainer;
import com.voidreclaimer.gametest.TestAreas;
import com.voidreclaimer.gametest.TestPlayers;
import com.voidreclaimer.gametest.WaitSpots;
import com.voidreclaimer.mixin.DistanceManagerAccessor;
import com.voidreclaimer.registry.ModBlocks;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import java.util.stream.Collectors;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.Container;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.ChestType;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.level.ChunkEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * The Storage Link Cable (the owner's idea of 2026-11-16, {@code b1116-storage-cable}): a container touching any cable of a run that
 * touches a Fabricator counts as touching it, as far as {@code fabricator.cableBlocks} cables, and the cable draws an arm toward what it links.
 */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public class FabricatorCableGameTests {
    private static Container put(ServerLevel level, BlockPos at, Block block, ItemStack stack) {
        level.setBlock(at, block.defaultBlockState(), 2);
        Container container = (Container) level.getBlockEntity(at);
        container.setItem(0, stack);
        return container;
    }

    private static void cables(ServerLevel level, BlockPos from, Direction along, int count) {
        for (int i = 1; i <= count; i++) {
            level.setBlock(from.relative(along, i), ModBlocks.STORAGE_LINK_CABLE.get().defaultBlockState(), 2);
        }
    }

    private static int held(List<ItemStack> stacks, Item item) {
        return stacks.stream().filter(stack -> stack.is(item)).mapToInt(ItemStack::getCount).sum();
    }

    private static void clear(ServerLevel level, BlockPos pos, int radius) {
        BlockPos.betweenClosed(pos.offset(-radius, -radius, -radius), pos.offset(radius, radius, radius))
                .forEach(at -> level.setBlock(at, Blocks.AIR.defaultBlockState(), 2));
    }

    /**
     * A double chest with its other half in a chunk that is not loaded, and a part of a vault with its controller there, are left out and
     * load nothing; the chest counts, whole, once the chunk is there. The forced chunk's tickets load two chunks round it, so the third is
     * not loaded. Both are set down first and the look is taken once the chunk beyond is away again (half-chest-loader): on GitHub it was
     * there twice right after the chest was filled, which is no word on what the look itself loads.
     */
    @GameTest(template = "empty", timeoutTicks = 800)
    public static void aContainerThatReachesIntoAnUnloadedChunkIsLeftOut(GameTestHelper helper) {
        ServerLevel space = TestPlayers.deepSpace(helper);
        BlockPos forced = new BlockPos(1_801_000, 80, 0);
        WaitSpots.waitsOn(helper, space, forced.east(48), "chunk that must stay unloaded");
        TestAreas.inLoadedArea(helper, forced, 1, () -> {
            BlockPos half = new BlockPos(((forced.getX() >> 4) + 3) * 16 - 1, 80, 8);
            BlockPos beyond = half.east();
            space.getChunk(half);
            // No word to the neighbours: a chest's own placing would read the chunk beyond.
            BlockState left = Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, Direction.NORTH).setValue(ChestBlock.TYPE, ChestType.LEFT);
            helper.assertTrue(ChestBlock.getConnectedDirection(left) == Direction.EAST, "the test's half looks for its other half " + ChestBlock.getConnectedDirection(left));
            space.setBlock(half, left, Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
            ((Container) space.getBlockEntity(half)).setItem(0, new ItemStack(Items.DIAMOND, 5));
            // Four blocks in from the edge: a full block set down beside the chunk beyond has that chunk read by its placing alone.
            BlockPos vault = half.offset(-4, 3, 0);
            space.setBlock(vault, BuiltInRegistries.BLOCK.get(ResourceLocation.fromNamespaceAndPath("create", "item_vault")).defaultBlockState(),
                    Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE | Block.UPDATE_MOVE_BY_PISTON); // as moved: a vault placed looks for others beside it
            ((IMultiBlockEntityContainer) space.getBlockEntity(vault)).setController(beyond.above(3));

            whenAway(helper, space, beyond, 0, () -> {
                Look chest = Look.at(space, half.west(), beyond);
                Look part = Look.at(space, vault.west(), beyond);
                space.setBlock(vault, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);

                space.getChunk(beyond);
                space.setBlock(beyond, left.setValue(ChestBlock.TYPE, ChestType.RIGHT), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
                List<StoredContainer> whole = StorageLinks.containers(space, half.west());
                int slots = whole.isEmpty() ? 0 : whole.get(0).handler().getSlots();
                space.setBlock(beyond, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
                space.setBlock(half, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
                helper.assertTrue(chest.leftOut(), "half a double chest: " + chest);
                helper.assertTrue(part.leftOut(), "a vault's part: " + part);
                helper.assertTrue(whole.size() == 1 && slots == 54, "with all of it loaded: " + whole.size() + " containers, " + slots + " slots");
                helper.succeed();
            });
        });
    }

    /**
     * Runs {@code then} once the chunk at {@code pos} is neither loaded nor on its way (a chunk with a ticket that still loads is one a
     * block read waits for); after 500 ticks the test fails, naming the tickets that hold it.
     */
    private static void whenAway(GameTestHelper helper, ServerLevel level, BlockPos pos, int waited, Runnable then) {
        if (!LoadedNow.loaded(level, pos) && !level.hasChunk(pos.getX() >> 4, pos.getZ() >> 4)) {
            then.run();
            return;
        }
        helper.assertTrue(waited < 500, "the chunk that must stay unloaded is held: " + tickets(level, pos));
        helper.runAfterDelay(1, () -> whenAway(helper, level, pos, waited + 1, then));
    }

    /** The tickets on the chunk at {@code pos} itself, as text. */
    private static String tickets(ServerLevel level, BlockPos pos) {
        var held = ((DistanceManagerAccessor) level.getChunkSource().chunkMap.getDistanceManager()).void_reclaimer$tickets().get(ChunkPos.asLong(pos));
        return held == null ? "no ticket of its own" : held.toString();
    }

    /** One look for containers from a spot: how many, whether the chunk beyond was there before and after, and what loaded it if anything did. */
    private record Look(int containers, boolean before, boolean after, String loader) {
        static Look at(ServerLevel level, BlockPos from, BlockPos beyond) {
            ChunkPos far = new ChunkPos(beyond);
            List<String> loads = new ArrayList<>();
            Consumer<ChunkEvent.Load> watch = event -> {
                if (event.getLevel() == level && event.getChunk().getPos().equals(far)) {
                    loads.add(StackWalker.getInstance().walk(frames -> frames.map(StackWalker.StackFrame::toString)
                            .filter(frame -> !frame.startsWith("java.")).limit(40).collect(Collectors.joining(" < "))));
                }
            };
            boolean before = LoadedNow.loaded(level, beyond);
            NeoForge.EVENT_BUS.addListener(ChunkEvent.Load.class, watch);
            try {
                int containers = StorageLinks.containers(level, from).size();
                return new Look(containers, before, LoadedNow.loaded(level, beyond), loads.isEmpty() ? "nothing" : String.join(" | ", loads));
            } finally {
                NeoForge.EVENT_BUS.unregister(watch);
            }
        }

        boolean leftOut() {
            return containers == 0 && !before && !after;
        }

        @Override
        public String toString() {
            return containers + " containers, the chunk beyond loaded before the look " + before + ", after it " + after + ", loaded by " + loader;
        }
    }

    /**
     * A chest four blocks away, touching the third cable of a run that leaves the Fabricator, counts and pays a job; a chest two blocks from
     * the run and a furnace touching it do not; the chest stops counting when the run is broken between it and the Fabricator.
     */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aCableRunCarriesTheStorageLinkToAChestFarFromTheFabricator(GameTestHelper helper) {
        ServerLevel space = TestPlayers.deepSpace(helper);
        BlockPos pos = new BlockPos(284_400, 80, 0);
        TestAreas.inLoadedArea(helper, pos, 6, () -> {
            space.setBlock(pos, ModBlocks.FABRICATOR.get().defaultBlockState(), 2);
            cables(space, pos, Direction.EAST, 3);
            put(space, pos.east(4), Blocks.CHEST, new ItemStack(Items.OAK_PLANKS, 3));
            put(space, pos.west(), Blocks.BARREL, new ItemStack(Items.STICK, 2));
            put(space, pos.offset(2, 0, 1), Blocks.FURNACE, new ItemStack(Items.COAL, 5));
            put(space, pos.offset(1, 0, 2), Blocks.CHEST, new ItemStack(Items.IRON_INGOT, 7));
            List<ItemStack> stored = StorageLinks.stacks(space, pos);
            helper.assertTrue(held(stored, Items.OAK_PLANKS) == 3, "the chest touching the run's far cable should count: " + stored);
            helper.assertTrue(held(stored, Items.STICK) == 2, "the barrel touching the Fabricator should still count: " + stored);
            helper.assertTrue(held(stored, Items.COAL) == 0 && held(stored, Items.IRON_INGOT) == 0,
                    "a furnace touching a cable and a chest two blocks from the run should not count: " + stored);
            var walk = StorageLinks.cablesAt(space, pos);
            helper.assertTrue(walk.cables().size() == 3 && !walk.truncated(), "the run is 3 cables and not cut: " + walk);

            FabricatorBlockEntity fabricator = (FabricatorBlockEntity) space.getBlockEntity(pos);
            FabricatorRules.Result result = StorageCrafting.craft(space, fabricator, ResourceLocation.withDefaultNamespace("stick"), true);
            int left = held(StorageLinks.stacks(space, pos), Items.OAK_PLANKS);
            helper.assertTrue(result == FabricatorRules.Result.QUEUED && left == 1 && fabricator.jobs().size() == 1,
                    "a job should be paid from the chest at the end of the run: " + result + ", planks left " + left);

            space.setBlock(pos.east(2), Blocks.AIR.defaultBlockState(), 2);
            stored = StorageLinks.stacks(space, pos);
            helper.assertTrue(held(stored, Items.OAK_PLANKS) == 0 && held(stored, Items.STICK) == 2,
                    "the chest should stop counting when the run is broken, the barrel still count: " + stored);
            clear(space, pos, 6);
            helper.succeed();
        });
    }

    /** A run longer than {@code fabricator.cableBlocks} keeps its nearest cables: the chest at the last kept cable counts, the next one's does not. */
    @GameTest(template = "empty", timeoutTicks = 200, batch = "cable_limit")
    public static void aRunPastTheLimitKeepsTheNearestCables(GameTestHelper helper) {
        ServerLevel space = TestPlayers.deepSpace(helper);
        BlockPos pos = new BlockPos(284_600, 80, 0);
        TestAreas.inLoadedArea(helper, pos, 8, () -> {
            int was = Config.FABRICATOR_CABLE_BLOCKS.get();
            Config.FABRICATOR_CABLE_BLOCKS.set(3);
            try {
                space.setBlock(pos, ModBlocks.FABRICATOR.get().defaultBlockState(), 2);
                cables(space, pos, Direction.EAST, 5);
                put(space, pos.offset(3, 0, 1), Blocks.CHEST, new ItemStack(Items.OAK_PLANKS, 3));
                put(space, pos.offset(4, 0, -1), Blocks.CHEST, new ItemStack(Items.STICK, 2));
                var walk = StorageLinks.cablesAt(space, pos);
                helper.assertTrue(walk.cables().size() == 3 && walk.truncated(), "a run of 5 with a limit of 3 keeps 3 and says it was cut: " + walk);
                List<ItemStack> stored = StorageLinks.stacks(space, pos);
                helper.assertTrue(held(stored, Items.OAK_PLANKS) == 3 && held(stored, Items.STICK) == 0,
                        "the chest at the third cable counts and the one at the fourth does not: " + stored);
            } finally {
                Config.FABRICATOR_CABLE_BLOCKS.set(was);
                clear(space, pos, 8);
            }
            helper.succeed();
        });
    }

    /**
     * The extension point: a block a pack puts in {@code #void_reclaimer:storage_link_cables} (the test pack names iron bars) joins a run, so a
     * chest beyond it counts, though the bars are no cable of ours.
     */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aBlockAPackAddsToTheCableTagJoinsTheRun(GameTestHelper helper) {
        ServerLevel space = TestPlayers.deepSpace(helper);
        BlockPos pos = new BlockPos(289_800, 80, 0);
        TestAreas.inLoadedArea(helper, pos, 5, () -> {
            space.setBlock(pos, ModBlocks.FABRICATOR.get().defaultBlockState(), 2);
            space.setBlock(pos.east(1), ModBlocks.STORAGE_LINK_CABLE.get().defaultBlockState(), 2);
            space.setBlock(pos.east(2), Blocks.IRON_BARS.defaultBlockState(), 2);
            space.setBlock(pos.east(3), ModBlocks.STORAGE_LINK_CABLE.get().defaultBlockState(), 2);
            put(space, pos.east(4), Blocks.CHEST, new ItemStack(Items.OAK_PLANKS, 3));
            List<ItemStack> stored = StorageLinks.stacks(space, pos);
            helper.assertTrue(held(stored, Items.OAK_PLANKS) == 3, "the chest past a pack's cable block should count: " + stored);
            helper.assertTrue(StorageLinks.cablesAt(space, pos).cables().size() == 3, "the run is two cables and the bars: " + StorageLinks.cablesAt(space, pos));
            clear(space, pos, 5);
            helper.succeed();
        });
    }

    /**
     * The default limit is 64 cables (the owner's answer of 2026-11-17, row {@code t1116a-cable-rule}: "More cables in a run (say 64)"): a run of 65
     * leaves out its last cable, so the chest beside the 64th counts and the one beside the 65th does not.
     */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aRunOfSixtyFiveCablesCarriesTheLinkAsFarAsTheSixtyFourth(GameTestHelper helper) {
        ServerLevel space = TestPlayers.deepSpace(helper);
        BlockPos pos = new BlockPos(289_200, 80, 0);
        helper.assertTrue(Config.FABRICATOR_CABLE_BLOCKS.getDefault() == 64, "the default limit is " + Config.FABRICATOR_CABLE_BLOCKS.getDefault() + ", not 64");
        TestAreas.inLoadedArea(helper, pos, 2, () -> {
            helper.assertTrue(Config.FABRICATOR_CABLE_BLOCKS.get() == 64, "the limit in force is " + Config.FABRICATOR_CABLE_BLOCKS.get() + ", not the default 64");
            space.setBlock(pos, ModBlocks.FABRICATOR.get().defaultBlockState(), 2);
            cables(space, pos, Direction.UP, 65);
            put(space, pos.above(64).east(), Blocks.CHEST, new ItemStack(Items.OAK_PLANKS, 3));
            put(space, pos.above(65).east(), Blocks.CHEST, new ItemStack(Items.STICK, 2));
            var walk = StorageLinks.cablesAt(space, pos);
            helper.assertTrue(walk.cables().size() == 64 && walk.truncated(), "a run of 65 with the default limit keeps 64 and says it was cut: " + walk.cables().size() + ", " + walk.truncated());
            List<ItemStack> stored = StorageLinks.stacks(space, pos);
            helper.assertTrue(held(stored, Items.OAK_PLANKS) == 3 && held(stored, Items.STICK) == 0,
                    "the chest at the 64th cable counts and the one at the 65th does not: " + stored);
            for (int i = 0; i <= 66; i++) {
                space.setBlock(pos.above(i), Blocks.AIR.defaultBlockState(), 2);
                space.setBlock(pos.above(i).east(), Blocks.AIR.defaultBlockState(), 2);
            }
            helper.succeed();
        });
    }

    /**
     * The extension point {@code #void_reclaimer:reads_storage_links} (n1201a-x-link-readers): a block a pack puts in it (the test pack names a
     * smithing table) reads a run as our Fabricator does. The cable touching it draws an arm toward it, a look at the run lists it among the
     * run's readers, and the storage at the run's far end is what it reads.
     */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aBlockAPackAddsToTheReaderTagReadsTheRun(GameTestHelper helper) {
        ServerLevel space = TestPlayers.deepSpace(helper);
        BlockPos pos = new BlockPos(286_400, 80, 0);
        TestAreas.inLoadedArea(helper, pos, 4, () -> {
            helper.assertTrue(StorageLinks.readsRuns(ModBlocks.FABRICATOR.get().defaultBlockState())
                    && StorageLinks.readsRuns(ModBlocks.BLUEPRINT_PRINTER.get().defaultBlockState()),
                    "the Fabricator and the Blueprint Printer should read runs");
            helper.assertTrue(!StorageLinks.readsRuns(Blocks.FURNACE.defaultBlockState()), "a furnace should not read a run");
            space.setBlock(pos.east(1), ModBlocks.STORAGE_LINK_CABLE.get().defaultBlockState(), 3);
            cables(space, pos.east(1), Direction.EAST, 1);
            put(space, pos.east(3), Blocks.CHEST, new ItemStack(Items.OAK_PLANKS, 3));
            space.setBlock(pos, Blocks.SMITHING_TABLE.defaultBlockState(), 3);
            helper.assertTrue(space.getBlockState(pos.east(1)).getValue(StorageLinkCableBlock.side(Direction.WEST)),
                    "the cable should draw an arm toward a pack's reader");
            var reach = StorageLinks.reach(space, pos.east(1));
            helper.assertTrue(reach.readers().equals(List.of(pos)), "the run's readers should be the pack's block alone: " + reach.readers());
            List<ItemStack> stored = StorageLinks.stacks(space, pos);
            helper.assertTrue(held(stored, Items.OAK_PLANKS) == 3, "the pack's reader should read the chest at the run's end: " + stored);
            clear(space, pos, 4);
            helper.succeed();
        });
    }

    /** A cable that touches nothing it links has no arm; it grows one toward a Fabricator, a container and another cable, and not a furnace. */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aCableDrawsAnArmTowardWhatItLinks(GameTestHelper helper) {
        ServerLevel space = TestPlayers.deepSpace(helper);
        BlockPos pos = new BlockPos(284_800, 80, 0);
        TestAreas.inLoadedArea(helper, pos, 3, () -> {
            space.setBlock(pos, ModBlocks.STORAGE_LINK_CABLE.get().defaultBlockState(), 3);
            for (Direction side : Direction.values()) {
                helper.assertTrue(!space.getBlockState(pos).getValue(StorageLinkCableBlock.side(side)), "a lone cable has an arm " + side);
            }
            space.setBlock(pos.west(), ModBlocks.FABRICATOR.get().defaultBlockState(), 3);
            space.setBlock(pos.north(), Blocks.CHEST.defaultBlockState(), 3);
            space.setBlock(pos.east(), ModBlocks.STORAGE_LINK_CABLE.get().defaultBlockState(), 3);
            space.setBlock(pos.south(), Blocks.FURNACE.defaultBlockState(), 3);
            var state = space.getBlockState(pos);
            helper.assertTrue(state.getValue(StorageLinkCableBlock.side(Direction.WEST)), "no arm toward the Fabricator");
            helper.assertTrue(state.getValue(StorageLinkCableBlock.side(Direction.NORTH)), "no arm toward the chest");
            helper.assertTrue(state.getValue(StorageLinkCableBlock.side(Direction.EAST)), "no arm toward the next cable");
            helper.assertTrue(!state.getValue(StorageLinkCableBlock.side(Direction.SOUTH)), "an arm toward a furnace, which does not count");
            helper.assertTrue(!state.getValue(StorageLinkCableBlock.side(Direction.UP)) && !state.getValue(StorageLinkCableBlock.side(Direction.DOWN)),
                    "an arm toward air");
            space.setBlock(pos.north(), Blocks.AIR.defaultBlockState(), 3);
            helper.assertTrue(!space.getBlockState(pos).getValue(StorageLinkCableBlock.side(Direction.NORTH)), "the arm stays after the chest is gone");
            clear(space, pos, 3);
            helper.succeed();
        });
    }

    /**
     * A cable placed in a water source keeps the water and grows its arms as a dry one does, and keeps both when a neighbour comes later
     * (cable-waterlogged, 2026-12-01: it took the water's place before); one placed in air holds no water.
     */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aCablePlacedInWaterKeepsTheWater(GameTestHelper helper) {
        ServerLevel space = TestPlayers.deepSpace(helper);
        BlockPos pos = new BlockPos(284_900, 80, 0);
        TestAreas.inLoadedArea(helper, pos, 3, () -> {
            clear(space, pos, 2);
            ItemStack item = new ItemStack(ModBlocks.STORAGE_LINK_CABLE.get());
            BlockState dry = placed(space, pos, item);
            helper.assertTrue(!dry.getValue(StorageLinkCableBlock.WATERLOGGED), "a cable placed in air is waterlogged");
            space.setBlock(pos.west(), ModBlocks.FABRICATOR.get().defaultBlockState(), 3);
            space.setBlock(pos.north(), Blocks.CHEST.defaultBlockState(), 3);
            space.setBlock(pos, Blocks.WATER.defaultBlockState(), 3);
            BlockState wet = placed(space, pos, item);
            helper.assertTrue(wet.getValue(StorageLinkCableBlock.WATERLOGGED), "a cable placed in a water source is not waterlogged: " + wet);
            space.setBlock(pos, wet, 3);
            helper.assertTrue(space.getFluidState(pos).isSource() && space.getFluidState(pos).getType() == Fluids.WATER,
                    "a cable placed in a water source holds no water: " + space.getFluidState(pos));
            BlockState state = space.getBlockState(pos);
            helper.assertTrue(state.getValue(StorageLinkCableBlock.side(Direction.WEST)) && state.getValue(StorageLinkCableBlock.side(Direction.NORTH)),
                    "a cable placed in water has no arm toward the Fabricator or the chest: " + state);
            space.setBlock(pos.east(), ModBlocks.STORAGE_LINK_CABLE.get().defaultBlockState(), 3);
            state = space.getBlockState(pos);
            helper.assertTrue(state.getValue(StorageLinkCableBlock.side(Direction.EAST)) && state.getValue(StorageLinkCableBlock.WATERLOGGED)
                    && space.getFluidState(pos).isSource(), "a waterlogged cable lost its water or grew no arm toward the next cable: " + state);
            clear(space, pos, 2);
            helper.succeed();
        });
    }

    /** The state a player would place the cable in at {@code pos}, as the block itself decides it. */
    private static BlockState placed(ServerLevel level, BlockPos pos, ItemStack item) {
        BlockPlaceContext context = new BlockPlaceContext(level, null, InteractionHand.MAIN_HAND, item,
                new BlockHitResult(Vec3.atCenterOf(pos), Direction.UP, pos, false));
        return ModBlocks.STORAGE_LINK_CABLE.get().getStateForPlacement(context);
    }
}
