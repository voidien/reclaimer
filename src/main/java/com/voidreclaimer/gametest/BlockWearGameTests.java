package com.voidreclaimer.gametest;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.api.blockwear.BlockWearStage;
import com.voidreclaimer.blueprint.ShipBlueprints;
import com.voidreclaimer.registry.ModBlocks;
import com.voidreclaimer.station.StationAssembly;
import dev.ryanhcode.sable.api.SubLevelAssemblyHelper;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import dev.ryanhcode.sable.sublevel.storage.SubLevelRemovalReason;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Block wear's first step (build order step 7, {@code docs/design/plans.md}, "Block wear and repair"): the stage in the block's state,
 * the one call every cause wears through, its event, and a vessel keeping its blocks' wear.
 */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class BlockWearGameTests {
    private static final String BLUEPRINT_OWNER = "vr_test_block_wear";

    private BlockWearGameTests() {}

    /**
     * The Nanite Swarm mends a worn block (block wear PR 5c, the owner's answers of 2026-11-18): a plain click with the Swarm on a failing
     * hull plating mends it to damaged, for a fifth of its worth in dust (1.0, so 0.15 Metallic and 0.05 Silicate) and a block's energy;
     * on to whole, and then nothing more is taken. With too little dust nothing is mended or taken. An addon that cancels the mend
     * ({@code BlockMendEvent}) costs nothing; one that doubles it mends two stages for the price of one, and never past whole. A plain click on a whole block
     * or on stone mends nothing and is left to the block.
     */
    @GameTest(template = "empty", timeoutTicks = 100)
    public static void theSwarmMendsAWornBlockAStageForAFifthOfItsWorth(GameTestHelper helper) {
        BlockPos origin = new BlockPos(52_400, 80, 0);
        NaniteGameTests.inLoadedArea(helper, origin, 4, () -> {
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, origin.getX() + 0.5, origin.getY(), origin.getZ() + 0.5);
            ServerLevel level = player.serverLevel();
            // Straight ahead of the eyes, two blocks off: what a plain click with the Swarm aims at.
            BlockPos at = origin.offset(0, 1, 2);
            var set = ModBlocks.HULL.values().stream().filter(each -> each.grade().name().equals("hull_plating")).findFirst().orElseThrow();
            BlockState failing = set.block().get().defaultBlockState().setValue(BlockWearStage.STAGE, BlockWearStage.FAILING);
            net.minecraft.world.item.ItemStack swarm = new net.minecraft.world.item.ItemStack(com.voidreclaimer.registry.ModItems.NANITE_SWARM.get());
            var metallic = com.voidreclaimer.dust.DustKinds.METALLIC;
            var silicate = com.voidreclaimer.dust.DustKinds.SILICATE;
            try {
                level.setBlock(at, failing, 3);
                player.setData(com.voidreclaimer.registry.ModAttachments.DUST, com.voidreclaimer.dust.DustData.of(10f, 10f, 0f, 0f));
                float energy = player.getData(com.voidreclaimer.registry.ModAttachments.ENERGY).energy();
                helper.assertTrue(com.voidreclaimer.body.ToolModules.NANITE_SWARM.get().use(player, swarm, true, false)
                        && BlockWearStage.of(level.getBlockState(at)) == BlockWearStage.DAMAGED, "a click on a failing hull left it " + level.getBlockState(at));
                var dust = player.getData(com.voidreclaimer.registry.ModAttachments.DUST);
                helper.assertTrue(Math.abs(dust.get(metallic) - 9.85f) < 1e-3f && Math.abs(dust.get(silicate) - 9.95f) < 1e-3f,
                        "a stage cost " + (10f - dust.get(metallic)) + " Metallic and " + (10f - dust.get(silicate)) + " Silicate, not 0.15 and 0.05");
                helper.assertTrue(Math.abs(energy - player.getData(com.voidreclaimer.registry.ModAttachments.ENERGY).energy() - 1f) < 1e-3f, "a stage took no block's energy");
                helper.assertTrue(com.voidreclaimer.blockwear.SwarmMend.mend(player, at) == com.voidreclaimer.blockwear.SwarmMend.Result.MENDED
                        && com.voidreclaimer.blockwear.SwarmMend.mend(player, at) == com.voidreclaimer.blockwear.SwarmMend.Result.MENDED
                        && BlockWearStage.of(level.getBlockState(at)) == BlockWearStage.WHOLE, "two more stages left it " + level.getBlockState(at));
                float whole = player.getData(com.voidreclaimer.registry.ModAttachments.DUST).get(metallic);
                helper.assertTrue(com.voidreclaimer.blockwear.SwarmMend.mend(player, at) == com.voidreclaimer.blockwear.SwarmMend.Result.NOT_WORN
                        && player.getData(com.voidreclaimer.registry.ModAttachments.DUST).get(metallic) == whole, "a whole block was mended or paid for");

                // Too little dust: nothing mended, nothing taken.
                level.setBlock(at, failing, 3);
                player.setData(com.voidreclaimer.registry.ModAttachments.DUST, com.voidreclaimer.dust.DustData.of(0.1f, 10f, 0f, 0f));
                helper.assertTrue(com.voidreclaimer.blockwear.SwarmMend.mend(player, at) == com.voidreclaimer.blockwear.SwarmMend.Result.NO_DUST
                        && BlockWearStage.of(level.getBlockState(at)) == BlockWearStage.FAILING
                        && player.getData(com.voidreclaimer.registry.ModAttachments.DUST).get(metallic) == 0.1f, "short of dust it mended or took");

                // An addon refuses it: nothing taken. One doubles it: two stages for the price of one.
                player.setData(com.voidreclaimer.registry.ModAttachments.DUST, com.voidreclaimer.dust.DustData.of(10f, 10f, 0f, 0f));
                TestEventListeners.MEND_REFUSED.add(at);
                helper.assertTrue(com.voidreclaimer.blockwear.SwarmMend.mend(player, at) == com.voidreclaimer.blockwear.SwarmMend.Result.REFUSED
                        && BlockWearStage.of(level.getBlockState(at)) == BlockWearStage.FAILING
                        && player.getData(com.voidreclaimer.registry.ModAttachments.DUST).get(metallic) == 10f, "a refused mend mended or took");
                TestEventListeners.MEND_REFUSED.remove(at);
                TestEventListeners.MEND_DOUBLED.add(at);
                helper.assertTrue(com.voidreclaimer.blockwear.SwarmMend.mend(player, at) == com.voidreclaimer.blockwear.SwarmMend.Result.MENDED
                        && BlockWearStage.of(level.getBlockState(at)) == BlockWearStage.WORN
                        && Math.abs(player.getData(com.voidreclaimer.registry.ModAttachments.DUST).get(metallic) - 9.85f) < 1e-3f,
                        "a doubled mend left it " + level.getBlockState(at) + ", " + player.getData(com.voidreclaimer.registry.ModAttachments.DUST).get(metallic) + " Metallic");
                // Doubled again on a worn block, it stops at whole: never past it.
                helper.assertTrue(com.voidreclaimer.blockwear.SwarmMend.mend(player, at) == com.voidreclaimer.blockwear.SwarmMend.Result.MENDED
                        && BlockWearStage.of(level.getBlockState(at)) == BlockWearStage.WHOLE, "a doubled mend of a worn block left it " + level.getBlockState(at));
                TestEventListeners.MEND_DOUBLED.remove(at);

                // A whole block, and stone, are left to themselves: a plain click mends nothing (the cooldown has passed by being reset).
                player.getCooldowns().removeCooldown(swarm.getItem());
                level.setBlock(at, set.block().get().defaultBlockState(), 3);
                helper.assertTrue(!com.voidreclaimer.body.ToolModules.NANITE_SWARM.get().use(player, swarm, true, false), "a click on a whole hull was taken");
                level.setBlock(at, Blocks.STONE.defaultBlockState(), 3);
                helper.assertTrue(!com.voidreclaimer.body.ToolModules.NANITE_SWARM.get().use(player, swarm, true, false), "a click on stone was taken");
                helper.succeed();
            } finally {
                TestEventListeners.MEND_REFUSED.remove(at);
                TestEventListeners.MEND_DOUBLED.remove(at);
                level.setBlock(at, Blocks.AIR.defaultBlockState(), 3);
                TestPlayers.remove(player);
            }
        });
    }

    /**
     * What a block that wears drops (block wear PR 5a, the owner's answers of 2026-11-18), from its live loot table: whole or worn, itself;
     * damaged or failing, never itself, and a plate by its share of one, a quarter for hull plating, so 400 failing hull plating give about
     * a hundred; a worn double slab two of itself; and a damaged gondola hull, made with no plate, nothing.
     */
    @GameTest(template = "empty", timeoutTicks = 100)
    public static void aDamagedBlockDropsAPlateByItsShareAndNeverItself(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos at = helper.absolutePos(new BlockPos(1, 2, 1));
        var set = ModBlocks.HULL.values().stream().filter(each -> each.grade().name().equals("hull_plating")).findFirst().orElseThrow();
        BlockState whole = set.block().get().defaultBlockState();
        net.minecraft.world.item.Item plate = com.voidreclaimer.registry.ModMaterials.PLATE.get();
        for (int stage : new int[] {BlockWearStage.WHOLE, BlockWearStage.WORN}) {
            List<net.minecraft.world.item.ItemStack> drops = net.minecraft.world.level.block.Block.getDrops(whole.setValue(BlockWearStage.STAGE, stage), level, at, null);
            helper.assertTrue(drops.size() == 1 && drops.get(0).is(set.block().get().asItem()) && drops.get(0).getCount() == 1,
                    "hull plating at stage " + stage + " dropped " + drops);
        }
        int plates = 0;
        int others = 0;
        for (int roll = 0; roll < 400; roll++) {
            for (net.minecraft.world.item.ItemStack drop : net.minecraft.world.level.block.Block.getDrops(
                    whole.setValue(BlockWearStage.STAGE, roll % 2 == 0 ? BlockWearStage.DAMAGED : BlockWearStage.FAILING), level, at, null)) {
                if (drop.is(plate)) {
                    plates += drop.getCount();
                } else {
                    others += drop.getCount();
                }
            }
        }
        helper.assertTrue(others == 0 && plates >= 60 && plates <= 140, "400 damaged and failing hull plating gave " + plates + " plates (about 100 wanted) and "
                + others + " other items");
        BlockState doubled = set.slab().get().defaultBlockState().setValue(net.minecraft.world.level.block.SlabBlock.TYPE, net.minecraft.world.level.block.state.properties.SlabType.DOUBLE)
                .setValue(BlockWearStage.STAGE, BlockWearStage.WORN);
        List<net.minecraft.world.item.ItemStack> slabs = net.minecraft.world.level.block.Block.getDrops(doubled, level, at, null);
        helper.assertTrue(slabs.size() == 1 && slabs.get(0).is(set.slab().get().asItem()) && slabs.get(0).getCount() == 2, "a worn double slab dropped " + slabs);
        int gondola = 0;
        for (int roll = 0; roll < 100; roll++) {
            gondola += net.minecraft.world.level.block.Block.getDrops(ModBlocks.GONDOLA_HULL.get().defaultBlockState().setValue(BlockWearStage.STAGE, BlockWearStage.DAMAGED),
                    level, at, null).size();
        }
        helper.assertTrue(gondola == 0, "a damaged gondola hull dropped something " + gondola + " times in 100");
        helper.succeed();
    }

    /**
     * A gondola hull is placed whole, keeps its stage through a save, and wears stage by stage through the one call; worn past failing it
     * breaks and drops nothing: broken from failing, it gives what a failing hull gives, and the gondola hull is made with no plate (PR
     * 5a). A wear of no stages changes nothing, stairs keep their shape as they wear, a half added to a failing slab makes a failing
     * double, and stone, which doesn't wear, is left alone.
     */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void wearRaisesTheStageAndPastFailingTheBlockBreaksWhole(GameTestHelper helper) {
        BlockPos at = new BlockPos(182_200, 80, 0);
        NaniteGameTests.inEntityTickingArea(helper, at, 3, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            AABB around = new AABB(at).inflate(4);
            BlockPos stone = at.east(2);
            BlockPos stairs = at.west(2);
            BlockPos slab = at.north(2);
            level.getEntitiesOfClass(ItemEntity.class, around).forEach(ItemEntity::discard);
            try {
                level.setBlock(at, ModBlocks.GONDOLA_HULL.get().defaultBlockState(), 3);
                level.setBlock(stone, Blocks.STONE.defaultBlockState(), 3);
                ModBlocks.HullSet hull = ModBlocks.HULL.values().iterator().next();
                level.setBlock(stairs, hull.stairs().get().defaultBlockState().setValue(StairBlock.FACING, Direction.EAST), 3);
                BlockState placed = level.getBlockState(at);
                helper.assertTrue(BlockWearStage.wears(placed) && BlockWearStage.of(placed) == BlockWearStage.WHOLE,
                        "a gondola hull was not placed whole, with the wear property: " + placed);

                // Saved as a chunk's palette saves it, a stage comes back; a block saved before wear existed comes back whole.
                BlockState damaged = placed.setValue(BlockWearStage.STAGE, BlockWearStage.DAMAGED);
                BlockState reloaded = BlockState.CODEC.parse(NbtOps.INSTANCE, BlockState.CODEC.encodeStart(NbtOps.INSTANCE, damaged).getOrThrow())
                        .getOrThrow();
                CompoundTag before = new CompoundTag();
                before.putString("Name", "void_reclaimer:gondola_hull");
                BlockState old = BlockState.CODEC.parse(NbtOps.INSTANCE, before).getOrThrow();
                helper.assertTrue(reloaded == damaged && old == placed, "saved and loaded, a damaged hull is " + reloaded + ", an older one " + old);

                helper.assertTrue(BlockWearStage.wear(level, at, 0, BlockWearStage.COMMAND) == BlockWearStage.NOT_WORN
                        && BlockWearStage.of(level.getBlockState(at)) == BlockWearStage.WHOLE, "a wear of no stages changed it");
                int worn = BlockWearStage.wear(level, at, 1, BlockWearStage.COMMAND);
                helper.assertTrue(worn == BlockWearStage.WORN && BlockWearStage.of(level.getBlockState(at)) == BlockWearStage.WORN,
                        "worn by one it is at " + worn + ", " + level.getBlockState(at));
                int failing = BlockWearStage.wear(level, at, 2, BlockWearStage.COMMAND);
                helper.assertTrue(failing == BlockWearStage.FAILING && level.getBlockState(at).is(ModBlocks.GONDOLA_HULL.get())
                        && BlockWearStage.of(level.getBlockState(at)) == BlockWearStage.FAILING, "worn by two more it is at " + failing + ", "
                        + level.getBlockState(at));

                int broke = BlockWearStage.wear(level, at, 1, BlockWearStage.COMMAND);
                helper.assertTrue(broke == BlockWearStage.BROKEN && level.getBlockState(at).isAir(),
                        "worn past failing it did not break: " + broke + ", " + level.getBlockState(at));
                List<ItemEntity> dropped = level.getEntitiesOfClass(ItemEntity.class, around);
                helper.assertTrue(dropped.isEmpty(), "broken from failing, it dropped " + dropped.stream().map(ItemEntity::getItem).toList());

                int stairsWorn = BlockWearStage.wear(level, stairs, 2, BlockWearStage.DEBRIS);
                BlockState stairsNow = level.getBlockState(stairs);
                helper.assertTrue(stairsWorn == BlockWearStage.DAMAGED && stairsNow.is(hull.stairs().get())
                        && stairsNow.getValue(StairBlock.FACING) == Direction.EAST && BlockWearStage.of(stairsNow) == BlockWearStage.DAMAGED,
                        "hull stairs worn by two: " + stairsNow);

                // A half added to a failing slab makes a failing double: one block has one stage, and adding a half is no free mend.
                level.setBlock(slab, hull.slab().get().defaultBlockState().setValue(BlockWearStage.STAGE, BlockWearStage.FAILING), 3);
                net.minecraft.world.phys.BlockHitResult top = new net.minecraft.world.phys.BlockHitResult(
                        net.minecraft.world.phys.Vec3.atCenterOf(slab), Direction.UP, slab, false);
                BlockState doubled = hull.slab().get().getStateForPlacement(new net.minecraft.world.item.context.BlockPlaceContext(level, null,
                        net.minecraft.world.InteractionHand.MAIN_HAND, new net.minecraft.world.item.ItemStack(hull.slab().get()), top));
                helper.assertTrue(doubled != null && doubled.getValue(net.minecraft.world.level.block.SlabBlock.TYPE)
                        == net.minecraft.world.level.block.state.properties.SlabType.DOUBLE && BlockWearStage.of(doubled) == BlockWearStage.FAILING,
                        "a half added to a failing slab made " + doubled);

                helper.assertTrue(BlockWearStage.wear(level, stone, 3, BlockWearStage.COMMAND) == BlockWearStage.NOT_WORN
                        && level.getBlockState(stone).is(Blocks.STONE), "stone, which doesn't wear, was worn: " + level.getBlockState(stone));
                helper.succeed();
            } finally {
                level.getEntitiesOfClass(ItemEntity.class, around).forEach(ItemEntity::discard);
                for (BlockPos pos : List.of(at, stone, stairs, slab)) {
                    level.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
                }
            }
        });
    }

    /**
     * The extension point {@code BlockWearEvent}: a listener cancels the wear of one block, which stays whole, and doubles another's,
     * which goes two stages for one; a listener that throws (after changing the stages) is logged and the block wears as asked; a listener
     * that breaks the block itself takes over, so the old state is not put back worn (the test listeners act only at these places).
     */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void anAddonCancelsWearOrChangesHowFarItGoes(GameTestHelper helper) {
        BlockPos refused = new BlockPos(183_600, 80, 0);
        BlockPos doubled = refused.east(2);
        BlockPos thrown = refused.west(2);
        BlockPos broken = refused.north(2);
        NaniteGameTests.inLoadedArea(helper, refused, 3, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            TestEventListeners.WEAR_REFUSED.add(refused);
            TestEventListeners.WEAR_DOUBLED.add(doubled);
            TestEventListeners.WEAR_THROWS.add(thrown);
            TestEventListeners.WEAR_BREAKS.add(broken);
            AABB around = new AABB(refused).inflate(4);
            try {
                level.setBlock(thrown, ModBlocks.GONDOLA_HULL.get().defaultBlockState(), 3);
                level.setBlock(refused, ModBlocks.GONDOLA_HULL.get().defaultBlockState(), 3);
                level.setBlock(doubled, ModBlocks.GONDOLA_HULL.get().defaultBlockState(), 3);
                int kept = BlockWearStage.wear(level, refused, 2, BlockWearStage.DEBRIS);
                helper.assertTrue(kept == BlockWearStage.NOT_WORN && BlockWearStage.of(level.getBlockState(refused)) == BlockWearStage.WHOLE,
                        "a cancelled wear wore it: " + kept + ", " + level.getBlockState(refused));
                int twice = BlockWearStage.wear(level, doubled, 1, BlockWearStage.DEBRIS);
                helper.assertTrue(twice == BlockWearStage.DAMAGED && BlockWearStage.of(level.getBlockState(doubled)) == BlockWearStage.DAMAGED,
                        "a wear the listener doubled went to " + twice + ", " + level.getBlockState(doubled));
                int asked = BlockWearStage.wear(level, thrown, 1, BlockWearStage.DEBRIS);
                helper.assertTrue(asked == BlockWearStage.WORN && BlockWearStage.of(level.getBlockState(thrown)) == BlockWearStage.WORN,
                        "with a listener that threw, a wear of one went to " + asked + ", " + level.getBlockState(thrown));
                level.setBlock(broken, ModBlocks.GONDOLA_HULL.get().defaultBlockState(), 3);
                int taken = BlockWearStage.wear(level, broken, 1, BlockWearStage.DEBRIS);
                helper.assertTrue(taken == BlockWearStage.NOT_WORN && level.getBlockState(broken).isAir()
                        && level.getEntitiesOfClass(ItemEntity.class, around).isEmpty(),
                        "a listener broke the block, and the wear went on: " + taken + ", " + level.getBlockState(broken) + ", dropped "
                        + level.getEntitiesOfClass(ItemEntity.class, around).stream().map(ItemEntity::getItem).toList());
                helper.succeed();
            } finally {
                TestEventListeners.WEAR_REFUSED.remove(refused);
                TestEventListeners.WEAR_DOUBLED.remove(doubled);
                TestEventListeners.WEAR_THROWS.remove(thrown);
                TestEventListeners.WEAR_BREAKS.remove(broken);
                level.getEntitiesOfClass(ItemEntity.class, around).forEach(ItemEntity::discard);
                level.setBlock(broken, Blocks.AIR.defaultBlockState(), 3);
                level.setBlock(thrown, Blocks.AIR.defaultBlockState(), 3);
                level.setBlock(refused, Blocks.AIR.defaultBlockState(), 3);
                level.setBlock(doubled, Blocks.AIR.defaultBlockState(), 3);
            }
        });
    }

    /**
     * With {@code blockWear.enabled} off in the config nothing wears a block: the call returns "not worn" and the stage it has stays as it
     * is (its own batch, so the switch is put back after it whatever happens).
     */
    @GameTest(template = "empty", timeoutTicks = 200, batch = "block_wear_off")
    public static void withWearOffInTheConfigNothingWears(GameTestHelper helper) {
        BlockPos at = new BlockPos(184_600, 80, 400);
        NaniteGameTests.inLoadedArea(helper, at, 1, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            try {
                level.setBlock(at, ModBlocks.GONDOLA_HULL.get().defaultBlockState().setValue(BlockWearStage.STAGE, BlockWearStage.WORN), 3);
                com.voidreclaimer.Config.BLOCK_WEAR_ENABLED.set(false);
                int off = BlockWearStage.wear(level, at, 3, BlockWearStage.COMMAND);
                helper.assertTrue(off == BlockWearStage.NOT_WORN && BlockWearStage.of(level.getBlockState(at)) == BlockWearStage.WORN,
                        "with wear off a wear of three went to " + off + ", " + level.getBlockState(at));
                // And a crash breaks a block that would wear, as before block wear, at its own hardness, not softened.
                helper.assertTrue(com.voidreclaimer.blockwear.BlockWear.crashHardness(level.getBlockState(at), 1.5f) == 1.5,
                        "with wear off a worn hull is softer to a crash");
                com.voidreclaimer.ship.ShipCrash.hit(level, at, 10.0, 1.55);
                helper.assertTrue(level.getBlockState(at).isAir(), "with wear off a crash left " + level.getBlockState(at));
                helper.succeed();
            } finally {
                com.voidreclaimer.Config.BLOCK_WEAR_ENABLED.set(true);
                level.setBlock(at, Blocks.AIR.defaultBlockState(), 3);
            }
        });
    }

    @net.minecraft.gametest.framework.AfterBatch(batch = "block_wear_off")
    public static void afterWearOff(ServerLevel level) {
        com.voidreclaimer.Config.BLOCK_WEAR_ENABLED.set(true);
    }

    /**
     * PR 3b: the viewport and its pane, the deck grating and its slab, the hull frame and the truss wear too, through the same call, and
     * keep their shape as they wear (a pane's side, a slab's half, a beam's axis).
     */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void theOtherShipBlocksWearToo(GameTestHelper helper) {
        BlockPos at = new BlockPos(183_000, 80, 800);
        NaniteGameTests.inLoadedArea(helper, at, 3, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            List<BlockState> states = List.of(
                    ModBlocks.VIEWPORT.get().defaultBlockState(),
                    ModBlocks.VIEWPORT_PANE.get().defaultBlockState().setValue(net.minecraft.world.level.block.IronBarsBlock.NORTH, true),
                    ModBlocks.DECK_GRATING.get().defaultBlockState(),
                    ModBlocks.DECK_GRATING_SLAB.get().defaultBlockState().setValue(net.minecraft.world.level.block.SlabBlock.TYPE,
                            net.minecraft.world.level.block.state.properties.SlabType.TOP),
                    ModBlocks.HULL_FRAME.get().defaultBlockState().setValue(net.minecraft.world.level.block.RotatedPillarBlock.AXIS, Direction.Axis.X),
                    ModBlocks.HULL_TRUSS.get().defaultBlockState());
            List<BlockPos> placed = new java.util.ArrayList<>();
            try {
                for (int i = 0; i < states.size(); i++) {
                    BlockPos pos = at.east(i * 2);
                    placed.add(pos);
                    BlockState state = states.get(i);
                    helper.assertTrue(BlockWearStage.wears(state) && BlockWearStage.of(state) == BlockWearStage.WHOLE,
                            "not a whole block that wears: " + state);
                    level.setBlock(pos, state, net.minecraft.world.level.block.Block.UPDATE_CLIENTS);
                    int worn = BlockWearStage.wear(level, pos, 2, BlockWearStage.COMMAND);
                    BlockState now = level.getBlockState(pos);
                    helper.assertTrue(worn == BlockWearStage.DAMAGED && now == state.setValue(BlockWearStage.STAGE, BlockWearStage.DAMAGED),
                            state + " worn by two is " + worn + ", " + now);
                }
                helper.succeed();
            } finally {
                for (BlockPos pos : placed) {
                    level.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
                }
            }
        });
    }

    /**
     * Ghosts (block wear PR 6a): a vessel of two iron blocks, a failing gondola hull and glass at the end. The glass broken by a crash
     * leaves its ghost, at its place in the vessel's own blocks; a world block broken the same way leaves none; the gondola hull worn past
     * failing leaves its ghost whole, and the glass's ghost stays, reaching the iron through it; rock aboard leaves none, and a body's
     * crash at tinted glass aboard leaves one; a block put in the gondola hull's place
     * fills it; a ghost that reaches no block of the vessel (as a split off part's would) goes at the next look; and the vessel removed
     * for good takes its ghosts with it.
     */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aBlockBrokenAboardAVesselLeavesAGhostUntilFilled(GameTestHelper helper) {
        BlockPos at = new BlockPos(185_600, 80, 6_000);
        ServerLevel space = TestPlayers.deepSpace(helper);
        NaniteGameTests.inEntityTickingArea(helper, space, at, 4, () -> {
            ServerSubLevel ship = null;
            BlockPos world = at.south(4);
            try {
                space.setBlock(at, Blocks.IRON_BLOCK.defaultBlockState(), 2);
                space.setBlock(at.east(), Blocks.IRON_BLOCK.defaultBlockState(), 2);
                space.setBlock(at.east(2), ModBlocks.GONDOLA_HULL.get().defaultBlockState().setValue(BlockWearStage.STAGE, BlockWearStage.FAILING), 2);
                space.setBlock(at.east(3), Blocks.GLASS.defaultBlockState(), 2);
                space.setBlock(at.below(), Blocks.TINTED_GLASS.defaultBlockState(), 2);
                space.setBlock(at.above(), ModBlocks.ASTEROID_SILICATE.get().defaultBlockState(), 2);
                space.setBlock(world, Blocks.GLASS.defaultBlockState(), 2);
                var gathered = SubLevelAssemblyHelper.gatherConnectedBlocks(at, space, 100, null);
                ship = SubLevelAssemblyHelper.assembleBlocks(space, at, gathered.blocks(), gathered.boundingBox());
                helper.assertTrue(ship != null, "the vessel was not made");
                java.util.UUID vessel = ship.getUniqueId();
                BlockPos glass = null;
                BlockPos hull = null;
                BlockPos tinted = null;
                BlockPos rock = null;
                for (BlockPos pos : StationAssembly.blocksOf(space, ship)) {
                    BlockState here = space.getBlockState(pos);
                    if (here.is(Blocks.GLASS)) {
                        glass = pos.immutable();
                    } else if (here.is(ModBlocks.GONDOLA_HULL.get())) {
                        hull = pos.immutable();
                    } else if (here.is(Blocks.TINTED_GLASS)) {
                        tinted = pos.immutable();
                    } else if (here.is(ModBlocks.ASTEROID_SILICATE.get())) {
                        rock = pos.immutable();
                    }
                }
                helper.assertTrue(glass != null && hull != null && tinted != null && rock != null,
                        "the vessel lacks a block: glass " + glass + ", hull " + hull + ", tinted " + tinted + ", rock " + rock);

                com.voidreclaimer.ship.ShipCrash.breakBlock(space, glass, 10.0);
                var ghosts = com.voidreclaimer.blockwear.Ghosts.of(space, vessel);
                helper.assertTrue(space.getBlockState(glass).isAir() && ghosts.size() == 1 && ghosts.get(glass) != null && ghosts.get(glass).is(Blocks.GLASS),
                        "the glass a crash broke aboard left " + ghosts);
                // A world block, and rock aboard (#void_reclaimer:leaves_no_ghost), leave none; a body's crash aboard leaves one too.
                var before = com.voidreclaimer.blockwear.Ghosts.counts(space);
                com.voidreclaimer.ship.ShipCrash.breakBlock(space, world, 10.0);
                com.voidreclaimer.ship.ShipCrash.breakBlock(space, rock, 10.0);
                helper.assertTrue(space.getBlockState(world).isAir() && space.getBlockState(rock).isAir() && com.voidreclaimer.blockwear.Ghosts.counts(space).equals(before),
                        "a world block or rock aboard left a ghost: " + before + " became " + com.voidreclaimer.blockwear.Ghosts.counts(space));
                com.voidreclaimer.body.BodyCrash.hitBlock(space, tinted, Double.POSITIVE_INFINITY, null);
                helper.assertTrue(space.getBlockState(tinted).isAir() && com.voidreclaimer.blockwear.Ghosts.of(space, vessel).containsKey(tinted),
                        "a body's crash aboard left no ghost: " + com.voidreclaimer.blockwear.Ghosts.of(space, vessel));

                helper.assertTrue(BlockWearStage.wear(space, hull, 1, BlockWearStage.COMMAND) == BlockWearStage.BROKEN, "the failing hull did not break");
                ghosts = com.voidreclaimer.blockwear.Ghosts.of(space, vessel);
                helper.assertTrue(ghosts.size() == 3 && ghosts.get(hull) != null && ghosts.get(hull).is(ModBlocks.GONDOLA_HULL.get())
                                && BlockWearStage.of(ghosts.get(hull)) == BlockWearStage.WHOLE && ghosts.get(glass) != null,
                        "worn past failing, the hull left " + ghosts + " (the glass's ghost should stay, reaching the iron through the hull's)");

                space.setBlock(hull, Blocks.IRON_BLOCK.defaultBlockState(), 3);
                ghosts = com.voidreclaimer.blockwear.Ghosts.of(space, vessel);
                helper.assertTrue(ghosts.size() == 2 && ghosts.containsKey(glass) && ghosts.containsKey(tinted), "after the hull's place was filled the ghosts are " + ghosts);

                // A ghost reaching no block of the vessel, as a split off part's would: it goes at the next look.
                com.voidreclaimer.blockwear.Ghosts.leave(space, vessel, glass.east(3), Blocks.GLASS.defaultBlockState());
                helper.assertTrue(com.voidreclaimer.blockwear.Ghosts.counts(space).get(vessel) == 3, "a ghost left by hand was not kept");
                ghosts = com.voidreclaimer.blockwear.Ghosts.of(space, vessel);
                helper.assertTrue(ghosts.size() == 2 && ghosts.containsKey(glass) && com.voidreclaimer.blockwear.Ghosts.counts(space).get(vessel) == 2,
                        "a ghost cut off from the vessel stayed: " + ghosts);
                SubLevelContainer.getContainer(space).removeSubLevel(ship, SubLevelRemovalReason.REMOVED);
                helper.assertTrue(!com.voidreclaimer.blockwear.Ghosts.counts(space).containsKey(vessel), "a vessel removed for good kept its ghosts");
                space.getEntitiesOfClass(ItemEntity.class, new AABB(glass).inflate(8)).forEach(ItemEntity::discard);
                helper.succeed();
            } finally {
                if (ship != null && !ship.isRemoved()) {
                    SubLevelContainer.getContainer(space).removeSubLevel(ship, SubLevelRemovalReason.REMOVED);
                }
                for (int x = 0; x <= 3; x++) {
                    space.setBlock(at.east(x), Blocks.AIR.defaultBlockState(), 2);
                }
                space.setBlock(at.below(), Blocks.AIR.defaultBlockState(), 2);
                space.setBlock(at.above(), Blocks.AIR.defaultBlockState(), 2);
                space.setBlock(world, Blocks.AIR.defaultBlockState(), 2);
                space.getEntitiesOfClass(ItemEntity.class, new AABB(at).inflate(16)).forEach(ItemEntity::discard);
            }
        });
    }

    /**
     * Ghosts told to a client (block wear PR 6b, {@code blockwear/GhostSync}): a player beside a vessel is sent its ghosts once, each place
     * with its block; not again while nothing changes; again with two when a second block breaks aboard; and an empty list once out of
     * reach, so the client forgets them. The payload comes back whole over the wire.
     */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aPlayerNearAVesselIsToldItsGhostsWhenTheyChange(GameTestHelper helper) {
        BlockPos at = new BlockPos(186_400, 80, 6_000);
        ServerLevel space = TestPlayers.deepSpace(helper);
        NaniteGameTests.inEntityTickingArea(helper, space, at, 4, () -> {
            ServerSubLevel ship = null;
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, at.getX() + 0.5, at.getY() + 3, at.getZ() + 0.5);
            try {
                space.setBlock(at, Blocks.IRON_BLOCK.defaultBlockState(), 2);
                space.setBlock(at.east(), Blocks.GLASS.defaultBlockState(), 2);
                space.setBlock(at.west(), Blocks.TINTED_GLASS.defaultBlockState(), 2);
                var gathered = SubLevelAssemblyHelper.gatherConnectedBlocks(at, space, 100, null);
                ship = SubLevelAssemblyHelper.assembleBlocks(space, at, gathered.blocks(), gathered.boundingBox());
                helper.assertTrue(ship != null, "the vessel was not made");
                java.util.UUID vessel = ship.getUniqueId();
                BlockPos glass = null;
                BlockPos tinted = null;
                for (BlockPos pos : StationAssembly.blocksOf(space, ship)) {
                    if (space.getBlockState(pos).is(Blocks.GLASS)) {
                        glass = pos.immutable();
                    } else if (space.getBlockState(pos).is(Blocks.TINTED_GLASS)) {
                        tinted = pos.immutable();
                    }
                }
                helper.assertTrue(glass != null && tinted != null, "the vessel lacks its glass: " + glass + ", " + tinted);
                com.voidreclaimer.blockwear.GhostSync.forget(player);
                var sent = TestPlayers.record(player, com.voidreclaimer.network.GhostsPayload.TYPE);
                com.voidreclaimer.ship.ShipCrash.breakBlock(space, glass, 10.0);
                com.voidreclaimer.blockwear.GhostSync.look(space);
                java.util.List<com.voidreclaimer.network.GhostsPayload> mine = ofVessel(sent, vessel);
                helper.assertTrue(mine.size() == 1 && mine.get(0).places().equals(java.util.List.of(glass)) && mine.get(0).states().get(0).is(Blocks.GLASS),
                        "beside the vessel the player was told " + mine);
                com.voidreclaimer.blockwear.GhostSync.look(space);
                helper.assertTrue(ofVessel(sent, vessel).size() == 1, "told again with nothing changed: " + ofVessel(sent, vessel));
                com.voidreclaimer.ship.ShipCrash.breakBlock(space, tinted, 10.0);
                com.voidreclaimer.blockwear.GhostSync.look(space);
                mine = ofVessel(sent, vessel);
                helper.assertTrue(mine.size() == 2 && mine.get(1).places().size() == 2, "after a second break the player was told " + mine);

                var wire = new net.minecraft.network.RegistryFriendlyByteBuf(io.netty.buffer.Unpooled.buffer(), space.registryAccess());
                com.voidreclaimer.network.GhostsPayload.STREAM_CODEC.encode(wire, mine.get(1));
                var back = com.voidreclaimer.network.GhostsPayload.STREAM_CODEC.decode(wire);
                helper.assertTrue(back.equals(mine.get(1)) && wire.readableBytes() == 0, "the ghosts came back over the wire as " + back);

                player.teleportTo(at.getX() + 0.5, at.getY() + 3, at.getZ() + 300.5);
                com.voidreclaimer.blockwear.GhostSync.look(space);
                mine = ofVessel(sent, vessel);
                helper.assertTrue(mine.size() == 3 && mine.get(2).places().isEmpty(), "out of reach the player was told " + mine);
                TestPlayers.stopRecording(player);
                helper.succeed();
            } finally {
                TestPlayers.stopRecording(player);
                if (ship != null && !ship.isRemoved()) {
                    SubLevelContainer.getContainer(space).removeSubLevel(ship, SubLevelRemovalReason.REMOVED);
                }
                space.setBlock(at, Blocks.AIR.defaultBlockState(), 2);
                space.setBlock(at.east(), Blocks.AIR.defaultBlockState(), 2);
                space.setBlock(at.west(), Blocks.AIR.defaultBlockState(), 2);
                TestPlayers.remove(player);
            }
        });
    }

    /**
     * The Swarm puts a ghost back (block wear PR 6c, {@code blockwear/SwarmRefill}): a vessel of iron, hull plating stairs turned north and
     * upside down, and iron. The stairs broken aboard leave a ghost; a plain use of the Swarm, its client aimed at the iron's face beside
     * the ghost, puts the stairs back as they stood, from the offhand first, for a block's energy, and the ghost goes. Broken again, the
     * next is paid from the pack. With none carried nothing is placed and the ghost stays; with the body in the place, nothing either. A
     * ghost beside only another ghost can't be filled until that one is; then it can. A place in the world is no ghost.
     */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void theSwarmPutsAGhostBackFromTheOffhandThenThePack(GameTestHelper helper) {
        BlockPos at = new BlockPos(187_200, 80, 6_000);
        ServerLevel space = TestPlayers.deepSpace(helper);
        NaniteGameTests.inEntityTickingArea(helper, space, at, 4, () -> {
            ServerSubLevel ship = null;
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, at.getX() + 1.5, at.getY(), at.getZ() + 3.5);
            var set = ModBlocks.HULL.values().stream().filter(each -> each.grade().name().equals("hull_plating")).findFirst().orElseThrow();
            net.minecraft.world.item.Item stairsItem = set.stairs().get().asItem();
            net.minecraft.world.item.Item swarmItem = com.voidreclaimer.registry.ModItems.NANITE_SWARM.get();
            try {
                space.setBlock(at, Blocks.IRON_BLOCK.defaultBlockState(), 2);
                space.setBlock(at.east(), set.stairs().get().defaultBlockState().setValue(StairBlock.FACING, Direction.NORTH)
                        .setValue(StairBlock.HALF, net.minecraft.world.level.block.state.properties.Half.TOP), 2);
                space.setBlock(at.east(2), Blocks.IRON_BLOCK.defaultBlockState(), 2);
                var gathered = SubLevelAssemblyHelper.gatherConnectedBlocks(at, space, 100, null);
                ship = SubLevelAssemblyHelper.assembleBlocks(space, at, gathered.blocks(), gathered.boundingBox());
                helper.assertTrue(ship != null, "the vessel was not made");
                java.util.UUID vessel = ship.getUniqueId();
                BlockPos stairs = null;
                for (BlockPos pos : StationAssembly.blocksOf(space, ship)) {
                    if (space.getBlockState(pos).is(set.stairs().get())) {
                        stairs = pos.immutable();
                    }
                }
                helper.assertTrue(stairs != null && space.getBlockState(stairs.west()).is(Blocks.IRON_BLOCK), "the vessel lacks its stairs beside iron: " + stairs);
                BlockState asBuilt = space.getBlockState(stairs);
                BlockPos iron = stairs.west();
                BlockHitResult onIron = new BlockHitResult(Vec3.atCenterOf(iron).add(0.5, 0, 0), Direction.EAST, iron, false);
                TestPlayers.installModule(player, com.voidreclaimer.api.body.ModuleKind.TOOL, 0, new net.minecraft.world.item.ItemStack(swarmItem));
                player.setItemInHand(net.minecraft.world.InteractionHand.OFF_HAND, new net.minecraft.world.item.ItemStack(stairsItem, 1));
                player.getInventory().items.set(5, new net.minecraft.world.item.ItemStack(stairsItem, 3));

                com.voidreclaimer.blockwear.Ghosts.breakLeaving(space, stairs, false, null);
                helper.assertTrue(space.getBlockState(stairs).isAir() && com.voidreclaimer.blockwear.Ghosts.raw(space, vessel).containsKey(stairs),
                        "the stairs broken aboard left no ghost: " + com.voidreclaimer.blockwear.Ghosts.raw(space, vessel));
                float energy = player.getData(com.voidreclaimer.registry.ModAttachments.ENERGY).energy();
                com.voidreclaimer.body.Modules.use(player, false, onIron);
                helper.assertTrue(space.getBlockState(stairs) == asBuilt, "a click beside the ghost put back " + space.getBlockState(stairs) + ", not " + asBuilt);
                helper.assertTrue(player.getOffhandItem().isEmpty() && player.getInventory().items.get(5).getCount() == 3,
                        "the first refill took " + player.getOffhandItem() + " left in the offhand and " + player.getInventory().items.get(5) + " in the pack");
                helper.assertTrue(!com.voidreclaimer.blockwear.Ghosts.raw(space, vessel).containsKey(stairs), "the filled ghost was kept");
                helper.assertTrue(Math.abs(energy - player.getData(com.voidreclaimer.registry.ModAttachments.ENERGY).energy() - 1f) < 1e-3f, "a refill took no block's energy");
                helper.assertTrue(player.getCooldowns().isOnCooldown(swarmItem), "a refill did not take the click: the Swarm is not cooling down");

                // Broken again: paid from the pack.
                com.voidreclaimer.blockwear.Ghosts.breakLeaving(space, stairs, false, null);
                player.getCooldowns().removeCooldown(swarmItem); // a test player's cooldowns don't tick
                com.voidreclaimer.body.Modules.use(player, false, onIron);
                helper.assertTrue(space.getBlockState(stairs) == asBuilt && player.getInventory().items.get(5).getCount() == 2,
                        "the second refill left " + space.getBlockState(stairs) + " and " + player.getInventory().items.get(5) + " in the pack");

                // None carried: nothing placed, the ghost stays.
                com.voidreclaimer.blockwear.Ghosts.breakLeaving(space, stairs, false, null);
                player.getInventory().items.set(5, net.minecraft.world.item.ItemStack.EMPTY);
                player.getCooldowns().removeCooldown(swarmItem);
                com.voidreclaimer.body.Modules.use(player, false, onIron);
                helper.assertTrue(space.getBlockState(stairs).isAir() && com.voidreclaimer.blockwear.Ghosts.raw(space, vessel).containsKey(stairs),
                        "with no stairs carried the place holds " + space.getBlockState(stairs));

                // The body in the place: nothing placed, nothing paid.
                player.getInventory().items.set(5, new net.minecraft.world.item.ItemStack(stairsItem, 1));
                Vec3 inPlace = ship.logicalPose().transformPosition(Vec3.atBottomCenterOf(stairs));
                player.teleportTo(inPlace.x, inPlace.y, inPlace.z);
                com.voidreclaimer.body.Modules.use(player, false, onIron);
                helper.assertTrue(space.getBlockState(stairs).isAir() && player.getInventory().items.get(5).getCount() == 1,
                        "with the body in the place it put back " + space.getBlockState(stairs));
                player.teleportTo(at.getX() + 1.5, at.getY(), at.getZ() + 3.5);

                // A ghost beside only the stairs' ghost waits for it; once the stairs are back, it can be filled.
                BlockPos above = stairs.above();
                com.voidreclaimer.blockwear.Ghosts.leave(space, vessel, above, Blocks.GLASS.defaultBlockState());
                player.getInventory().items.set(6, new net.minecraft.world.item.ItemStack(Blocks.GLASS.asItem(), 1));
                helper.assertTrue(com.voidreclaimer.blockwear.SwarmRefill.fill(player, above, Direction.UP) == com.voidreclaimer.blockwear.SwarmRefill.Result.NO_GHOST
                        && space.getBlockState(above).isAir(), "a ghost beside only a ghost was filled: " + space.getBlockState(above));
                com.voidreclaimer.body.Modules.use(player, false, onIron);
                helper.assertTrue(space.getBlockState(stairs) == asBuilt
                        && com.voidreclaimer.blockwear.SwarmRefill.fill(player, above, Direction.UP) == com.voidreclaimer.blockwear.SwarmRefill.Result.FILLED
                        && space.getBlockState(above).is(Blocks.GLASS) && player.getInventory().items.get(6).isEmpty(),
                        "with the stairs back the glass above holds " + space.getBlockState(above));
                helper.assertTrue(com.voidreclaimer.blockwear.SwarmRefill.fill(player, at.south(2), Direction.UP) == com.voidreclaimer.blockwear.SwarmRefill.Result.NO_GHOST,
                        "a place in the world was taken for a ghost");
                helper.succeed();
            } finally {
                if (ship != null && !ship.isRemoved()) {
                    SubLevelContainer.getContainer(space).removeSubLevel(ship, SubLevelRemovalReason.REMOVED);
                }
                for (int x = 0; x <= 2; x++) {
                    space.setBlock(at.east(x), Blocks.AIR.defaultBlockState(), 2);
                }
                space.getEntitiesOfClass(ItemEntity.class, new AABB(at).inflate(16)).forEach(ItemEntity::discard);
                TestPlayers.remove(player);
            }
        });
    }

    private static java.util.List<com.voidreclaimer.network.GhostsPayload> ofVessel(java.util.List<net.minecraft.network.protocol.common.custom.CustomPacketPayload> sent,
            java.util.UUID vessel) {
        return sent.stream().filter(payload -> payload instanceof com.voidreclaimer.network.GhostsPayload ghosts && ghosts.vessel().equals(vessel))
                .map(com.voidreclaimer.network.GhostsPayload.class::cast).toList();
    }

    /**
     * Ghosts as kept (block wear PR 6a), with no vessel: a vessel keeps the newest {@code blockWear.mostGhosts}, the oldest going first; a
     * ghost of a block no mod here knows is kept as saved and not shown; and a ghost where its vessel isn't (the world, here) is kept, not
     * judged, however it touches nothing.
     */
    @GameTest(template = "empty", timeoutTicks = 100, batch = "ghosts_most")
    public static void ghostsKeepTheNewestAndWhatCantBeJudged(GameTestHelper helper) {
        ServerLevel space = TestPlayers.deepSpace(helper);
        java.util.UUID vessel = new java.util.UUID(0x6405L, 0xCA9L);
        BlockPos at = new BlockPos(185_600, 120, 800);
        int most = com.voidreclaimer.Config.BLOCK_WEAR_MOST_GHOSTS.get();
        try {
            com.voidreclaimer.Config.BLOCK_WEAR_MOST_GHOSTS.set(2);
            com.voidreclaimer.blockwear.Ghosts.leave(space, vessel, at, Blocks.GLASS.defaultBlockState());
            com.voidreclaimer.blockwear.Ghosts.leave(space, vessel, at.east(), Blocks.STONE.defaultBlockState());
            com.voidreclaimer.blockwear.Ghosts.leave(space, vessel, at.east(2), Blocks.IRON_BLOCK.defaultBlockState());
            var kept = com.voidreclaimer.blockwear.Ghosts.raw(space, vessel);
            helper.assertTrue(kept.keySet().equals(java.util.Set.of(at.east(), at.east(2))), "past the most, the ghosts kept are " + kept.keySet() + ", not the newest two");
            com.voidreclaimer.Config.BLOCK_WEAR_MOST_GHOSTS.set(most);
            CompoundTag gone = new CompoundTag();
            gone.putString("Name", "gone_mod:hull");
            com.voidreclaimer.blockwear.Ghosts.leaveSaved(space, vessel, at.east(3), gone);
            var standing = com.voidreclaimer.blockwear.Ghosts.of(space, vessel);
            kept = com.voidreclaimer.blockwear.Ghosts.raw(space, vessel);
            helper.assertTrue(standing.isEmpty() && kept.size() == 3 && kept.get(at.east(3)).getString("Name").equals("gone_mod:hull"),
                    "a look where no vessel is showed " + standing + " and kept " + kept);
            helper.succeed();
        } finally {
            com.voidreclaimer.Config.BLOCK_WEAR_MOST_GHOSTS.set(most);
            com.voidreclaimer.blockwear.Ghosts.forget(space, vessel);
        }
    }

    /**
     * Why wear is in the block's state: a damaged gondola hull built into a vessel is still damaged aboard (Sable moves blocks with their
     * states), and wears on there through the same call, at its place in the vessel's own blocks; a blueprint of the vessel saves it
     * whole.
     */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aVesselBuiltFromAWornBlockKeepsItsWear(GameTestHelper helper) {
        BlockPos at = new BlockPos(183_800, 80, 0);
        ServerLevel space = TestPlayers.deepSpace(helper);
        NaniteGameTests.inEntityTickingArea(helper, space, at, 4, () -> {
            ServerSubLevel ship = null;
            try {
                space.setBlock(at, Blocks.IRON_BLOCK.defaultBlockState(), 2);
                space.setBlock(at.east(), ModBlocks.GONDOLA_HULL.get().defaultBlockState().setValue(BlockWearStage.STAGE, BlockWearStage.DAMAGED), 2);
                var gathered = SubLevelAssemblyHelper.gatherConnectedBlocks(at, space, 100, null);
                ship = SubLevelAssemblyHelper.assembleBlocks(space, at, gathered.blocks(), gathered.boundingBox());
                helper.assertTrue(ship != null, "the vessel was not made");
                BlockPos aboard = null;
                for (BlockPos pos : StationAssembly.blocksOf(space, ship)) {
                    if (space.getBlockState(pos).is(ModBlocks.GONDOLA_HULL.get())) {
                        aboard = pos.immutable();
                    }
                }
                helper.assertTrue(aboard != null, "no gondola hull aboard the vessel");
                BlockState there = space.getBlockState(aboard);
                helper.assertTrue(BlockWearStage.of(there) == BlockWearStage.DAMAGED, "aboard, the damaged hull is " + there);
                // A blueprint of the vessel saves it whole: a print is new.
                CompoundTag data = blueprint(space, ship);
                List<String> hullWear = data.getList("palette", Tag.TAG_COMPOUND).stream().map(CompoundTag.class::cast)
                        .filter(state -> state.getString("Name").equals("void_reclaimer:gondola_hull"))
                        .map(state -> state.getCompound("Properties").getString("wear")).toList();
                helper.assertTrue(hullWear.equals(List.of("0")), "the vessel's blueprint saved its gondola hull at wear " + hullWear);

                int worn = BlockWearStage.wear(space, aboard, 1, BlockWearStage.CRASH);
                helper.assertTrue(worn == BlockWearStage.FAILING && BlockWearStage.of(space.getBlockState(aboard)) == BlockWearStage.FAILING,
                        "aboard, it did not wear on: " + worn + ", " + space.getBlockState(aboard));
                helper.succeed();
            } finally {
                if (ship != null && !ship.isRemoved()) {
                    SubLevelContainer.getContainer(space).removeSubLevel(ship, SubLevelRemovalReason.REMOVED);
                }
                space.setBlock(at, Blocks.AIR.defaultBlockState(), 2);
                space.setBlock(at.east(), Blocks.AIR.defaultBlockState(), 2);
            }
        });
    }

    /**
     * A crash at a block that wears (PR 2, wear-crash), called as a ship's hit calls it: a hit that would break a whole gondola hull (1.5)
     * only just, at 1.6, wears it one stage; at 3.3, three (at {@code blockWear.crashStageStep} 0.5, a stage for each further half; at the
     * old 0.1 it took 1.9); with no limit it breaks. A listener that cancels the wear keeps the block
     * whole (the crash event itself is not cancelled). A body's crash rule sees a failing hull, a quarter as hard, broken by a hit of
     * 1.0, which leaves a whole one be.
     */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aCrashWearsABlockItWouldBreak(GameTestHelper helper) {
        BlockPos at = new BlockPos(184_200, 80, 0);
        NaniteGameTests.inLoadedArea(helper, at, 3, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            BlockPos refused = at.east(2);
            BlockPos failing = at.west(2);
            TestEventListeners.WEAR_REFUSED.add(refused);
            try {
                BlockState whole = ModBlocks.GONDOLA_HULL.get().defaultBlockState();
                level.setBlock(at, whole, 3);
                level.setBlock(refused, whole, 3);
                level.setBlock(failing, whole.setValue(BlockWearStage.STAGE, BlockWearStage.FAILING), 3);

                com.voidreclaimer.ship.ShipCrash.hit(level, at, 10.0, 1.6);
                helper.assertTrue(BlockWearStage.of(level.getBlockState(at)) == BlockWearStage.WORN, "a hit of 1.6 left " + level.getBlockState(at));
                level.setBlock(at, whole, 3);
                com.voidreclaimer.ship.ShipCrash.hit(level, at, 10.0, 3.3);
                helper.assertTrue(BlockWearStage.of(level.getBlockState(at)) == BlockWearStage.FAILING, "a hit of 3.3 left " + level.getBlockState(at));
                com.voidreclaimer.ship.ShipCrash.breakBlock(level, at, 10.0);
                helper.assertTrue(level.getBlockState(at).isAir(), "a hit with no limit left " + level.getBlockState(at));

                com.voidreclaimer.ship.ShipCrash.hit(level, refused, 10.0, 1.9);
                helper.assertTrue(level.getBlockState(refused) == whole, "a crash wear an addon cancelled left " + level.getBlockState(refused));

                helper.assertTrue(com.voidreclaimer.body.BodyCrash.canBreak(level, failing, 1.0)
                        && !com.voidreclaimer.body.BodyCrash.canBreak(level, refused, 1.0),
                        "a body's hit of 1.0 should reach a failing hull and not a whole one");

                // A body's crash wears the same way: a hull it would break is worn, not broken.
                level.setBlock(at, whole, 3);
                com.voidreclaimer.body.BodyCrash.hitBlock(level, at, 1.6, null);
                helper.assertTrue(BlockWearStage.of(level.getBlockState(at)) == BlockWearStage.WORN, "a body's hit of 1.6 left " + level.getBlockState(at));
                // And one it wears past failing it breaks as the body that rammed it, as before block wear (the loot's and the game
                // event's breaker; a pig stands in for the body, never added to the level).
                level.setBlock(at, whole.setValue(BlockWearStage.STAGE, BlockWearStage.FAILING), 3);
                TestEventListeners.BROKEN_BY.put(at, "");
                try {
                    com.voidreclaimer.body.BodyCrash.hitBlock(level, at, 1.6, net.minecraft.world.entity.EntityType.PIG.create(level));
                    helper.assertTrue(level.getBlockState(at).isAir() && "pig".equals(TestEventListeners.BROKEN_BY.get(at)),
                            "a body's hit past failing left " + level.getBlockState(at) + ", broken by " + TestEventListeners.BROKEN_BY.get(at));
                } finally {
                    TestEventListeners.BROKEN_BY.remove(at);
                }

                // Two ships that meet both find the same blocks in one tick: a ship's crash hits a block once a tick, the next tick again.
                level.setBlock(at, whole, 3);
                helper.assertTrue(com.voidreclaimer.ship.ShipCrash.hitOnce(level, at, 10.0, 1.55)
                        && !com.voidreclaimer.ship.ShipCrash.hitOnce(level, at, 10.0, 1.55)
                        && BlockWearStage.of(level.getBlockState(at)) == BlockWearStage.WORN,
                        "two crash hits in one tick left " + level.getBlockState(at));
                // The next tick (the test's own cleanup has run by then, so it sets the worn hull again) it is hit, softer, and wears on to
                // damaged (at the step of 0.5; at 0.1 the same hit broke it).
                helper.runAfterDelay(1, () -> {
                    try {
                        level.setBlock(at, whole.setValue(BlockWearStage.STAGE, BlockWearStage.WORN), 3);
                        helper.assertTrue(com.voidreclaimer.ship.ShipCrash.hitOnce(level, at, 10.0, 1.55)
                                        && BlockWearStage.of(level.getBlockState(at)) == BlockWearStage.DAMAGED,
                                "a worn hull hit again the next tick, softer, left " + level.getBlockState(at));
                        helper.succeed();
                    } finally {
                        level.getEntitiesOfClass(ItemEntity.class, new AABB(at).inflate(4)).forEach(ItemEntity::discard);
                        level.setBlock(at, Blocks.AIR.defaultBlockState(), 3);
                    }
                });
            } finally {
                TestEventListeners.WEAR_REFUSED.remove(refused);
                level.getEntitiesOfClass(ItemEntity.class, new AABB(at).inflate(4)).forEach(ItemEntity::discard);
                for (BlockPos pos : List.of(at, refused, failing)) {
                    level.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
                }
            }
        });
    }

    /** What a blueprint of {@code ship} saves, its file deleted after. */
    private static CompoundTag blueprint(ServerLevel space, ServerSubLevel ship) {
        try {
            ShipBlueprints.Saved saved = ShipBlueprints.save(space, ship, BLUEPRINT_OWNER, "worn vessel");
            Path file = ShipBlueprints.folder(BLUEPRINT_OWNER).resolve(saved.file());
            try (InputStream in = Files.newInputStream(file)) {
                return NbtIo.readCompressed(in, NbtAccounter.unlimitedHeap());
            } finally {
                Files.deleteIfExists(file);
            }
        } catch (java.io.IOException e) {
            throw new java.io.UncheckedIOException(e);
        }
    }
}
