package com.voidreclaimer.gametest.body;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.api.blockwear.BlockWearStage;
import com.voidreclaimer.blueprint.ShipBlueprints;
import com.voidreclaimer.gametest.TestAreas;
import com.voidreclaimer.gametest.TestEventListeners;
import com.voidreclaimer.gametest.TestPlayers;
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
        TestAreas.inLoadedArea(helper, origin, 4, () -> {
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
                var said = TestPlayers.recordPackets(player, net.minecraft.network.protocol.game.ClientboundSystemChatPacket.class);
                helper.assertTrue(com.voidreclaimer.blockwear.SwarmMend.mend(player, at) == com.voidreclaimer.blockwear.SwarmMend.Result.NO_DUST
                        && BlockWearStage.of(level.getBlockState(at)) == BlockWearStage.FAILING
                        && player.getData(com.voidreclaimer.registry.ModAttachments.DUST).get(metallic) == 0.1f, "short of dust it mended or took");
                helper.assertTrue(shortOf(said, player, metallic), "short of Metallic dust alone it said " + said);
                player.setData(com.voidreclaimer.registry.ModAttachments.DUST, com.voidreclaimer.dust.DustData.of(10f, 0f, 0f, 0f));
                com.voidreclaimer.blockwear.SwarmMend.mend(player, at);
                helper.assertTrue(shortOf(said, player, silicate), "short of Silicate dust alone it said " + said);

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
        TestAreas.inEntityTickingArea(helper, at, 3, () -> {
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
        TestAreas.inLoadedArea(helper, refused, 3, () -> {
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
     * The extension points {@code BlockWearEvent.getShip} and {@code BlockWornEvent} (the owner's yes of 2026-11-19,
     * {@code n1117k-wear-event-ship}): the test listener writes down what each event said at the places it is given. In the normal world
     * the wear asks "on world" and, once the block has changed, is told what came of it (stages from and to, the cause). A wear an
     * addon cancels, or one an addon's listener broke the block for, is asked and never told. A block worn past failing is told as
     * broken. Aboard a vessel the same two events name the vessel by its id, for a worn block and for a broken one.
     */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aWearIsToldWithItsVesselAndWhatCameOfIt(GameTestHelper helper) {
        BlockPos at = new BlockPos(181_600, 80, 0);
        ServerLevel space = TestPlayers.deepSpace(helper);
        TestAreas.inEntityTickingArea(helper, space, at, 6, () -> {
            ServerSubLevel ship = null;
            BlockPos row = at.south(4);
            BlockPos plain = row.west(1);
            BlockPos refused = row.west(3);
            BlockPos taken = row.west(5);
            BlockPos failing = row.east(2);
            List<BlockPos> tracked = new java.util.ArrayList<>(List.of(plain, refused, taken, failing));
            try {
                BlockState whole = ModBlocks.GONDOLA_HULL.get().defaultBlockState();
                BlockState atFailing = whole.setValue(BlockWearStage.STAGE, BlockWearStage.FAILING);
                for (BlockPos pos : tracked) {
                    TestEventListeners.WEAR_TOLD.put(pos.immutable(), new java.util.concurrent.CopyOnWriteArrayList<>());
                }
                TestEventListeners.WEAR_REFUSED.add(refused);
                TestEventListeners.WEAR_BREAKS.add(taken);
                for (BlockPos pos : List.of(plain, refused, taken)) {
                    space.setBlock(pos, whole, 3);
                }
                space.setBlock(failing, atFailing, 3);

                // In the normal world: asked "on world", then told after the block changed.
                helper.assertTrue(BlockWearStage.wear(space, plain, 2, BlockWearStage.DEBRIS) == BlockWearStage.DAMAGED, "the plain hull did not wear to damaged");
                helper.assertTrue(told(plain).equals(List.of("asked 2 by debris on world", "worn 0>2 by debris on world after")),
                        "a wear in the normal world was heard as " + told(plain));
                // Cancelled: asked, never told. A listener that broke the block itself: the same.
                helper.assertTrue(BlockWearStage.wear(space, refused, 1, BlockWearStage.DEBRIS) == BlockWearStage.NOT_WORN, "a cancelled wear wore the hull");
                helper.assertTrue(told(refused).equals(List.of("asked 1 by debris on world")), "a cancelled wear was heard as " + told(refused));
                helper.assertTrue(BlockWearStage.wear(space, taken, 1, BlockWearStage.DEBRIS) == BlockWearStage.NOT_WORN && space.getBlockState(taken).isAir(),
                        "the listener's own break was not left to it: " + space.getBlockState(taken));
                helper.assertTrue(told(taken).equals(List.of("asked 1 by debris on world")), "a wear a listener took over was heard as " + told(taken));
                // Past failing: told as broken, to the stage past the last.
                helper.assertTrue(BlockWearStage.wear(space, failing, 1, BlockWearStage.COMMAND) == BlockWearStage.BROKEN && space.getBlockState(failing).isAir(),
                        "the failing hull did not break");
                helper.assertTrue(told(failing).equals(List.of("asked 1 by command on world", "worn 3>4 broken by command on world after")),
                        "a block worn past failing was heard as " + told(failing));

                // Aboard a vessel: the same events, naming the vessel.
                space.setBlock(at, Blocks.IRON_BLOCK.defaultBlockState(), 2);
                space.setBlock(at.east(), whole, 2);
                space.setBlock(at.east(2), atFailing, 2);
                var gathered = SubLevelAssemblyHelper.gatherConnectedBlocks(at, space, 100, null);
                ship = SubLevelAssemblyHelper.assembleBlocks(space, at, gathered.blocks(), gathered.boundingBox());
                helper.assertTrue(ship != null, "the vessel was not made");
                String vessel = ship.getUniqueId().toString();
                BlockPos hull = null;
                BlockPos last = null;
                for (BlockPos pos : StationAssembly.blocksOf(space, ship)) {
                    BlockState here = space.getBlockState(pos);
                    if (here.is(ModBlocks.GONDOLA_HULL.get())) {
                        if (BlockWearStage.of(here) == BlockWearStage.FAILING) {
                            last = pos.immutable();
                        } else {
                            hull = pos.immutable();
                        }
                    }
                }
                helper.assertTrue(hull != null && last != null, "the vessel lacks a hull: whole " + hull + ", failing " + last);
                TestEventListeners.WEAR_TOLD.put(hull, new java.util.concurrent.CopyOnWriteArrayList<>());
                TestEventListeners.WEAR_TOLD.put(last, new java.util.concurrent.CopyOnWriteArrayList<>());
                tracked.add(hull);
                tracked.add(last);
                helper.assertTrue(BlockWearStage.wear(space, hull, 1, BlockWearStage.CRASH) == BlockWearStage.WORN, "the whole hull aboard did not wear");
                helper.assertTrue(told(hull).equals(List.of("asked 1 by crash on " + vessel, "worn 0>1 by crash on " + vessel + " after")),
                        "a wear aboard a vessel was heard as " + told(hull) + ", the vessel being " + vessel);
                helper.assertTrue(BlockWearStage.wear(space, last, 1, BlockWearStage.COMMAND) == BlockWearStage.BROKEN, "the failing hull aboard did not break");
                helper.assertTrue(told(last).equals(List.of("asked 1 by command on " + vessel, "worn 3>4 broken by command on " + vessel + " after")),
                        "a break aboard a vessel was heard as " + told(last) + ", the vessel being " + vessel);
                helper.succeed();
            } finally {
                TestEventListeners.WEAR_REFUSED.remove(refused);
                TestEventListeners.WEAR_BREAKS.remove(taken);
                tracked.forEach(TestEventListeners.WEAR_TOLD::remove);
                if (ship != null && !ship.isRemoved()) {
                    SubLevelContainer.getContainer(space).removeSubLevel(ship, SubLevelRemovalReason.REMOVED);
                }
                for (BlockPos pos : List.of(plain, refused, taken, failing, at, at.east(), at.east(2))) {
                    space.setBlock(pos, Blocks.AIR.defaultBlockState(), 2);
                }
                space.getEntitiesOfClass(ItemEntity.class, new AABB(at).inflate(8)).forEach(ItemEntity::discard);
            }
        });
    }

    /** What the test listener heard at {@code pos}: see {@code TestEventListeners.WEAR_TOLD}. */
    private static List<String> told(BlockPos pos) {
        return List.copyOf(TestEventListeners.WEAR_TOLD.get(pos));
    }

    /**
     * With {@code blockWear.enabled} off in the config nothing wears a block: the call returns "not worn" and the stage it has stays as it
     * is (its own batch, so the switch is put back after it whatever happens).
     */
    @GameTest(template = "empty", timeoutTicks = 200, batch = "block_wear_off")
    public static void withWearOffInTheConfigNothingWears(GameTestHelper helper) {
        BlockPos at = new BlockPos(184_600, 80, 400);
        TestAreas.inLoadedArea(helper, at, 1, () -> {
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
        TestAreas.inLoadedArea(helper, at, 3, () -> {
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
     * A block that pops off when its support breaks aboard a vessel leaves its own ghost (L170): a wall torch on glass, the glass broken by
     * a crash, leaves the glass's ghost and the torch's, so the hull's ghosts and the Swarm put both back; the iron beside the glass, which
     * still stands, leaves none.
     */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aTorchThatFallsWithItsBlockAboardAVesselLeavesItsGhost(GameTestHelper helper) {
        BlockPos at = new BlockPos(186_000, 80, 6_000);
        ServerLevel space = TestPlayers.deepSpace(helper);
        TestAreas.inEntityTickingArea(helper, space, at, 4, () -> {
            ServerSubLevel ship = null;
            try {
                space.setBlock(at, Blocks.IRON_BLOCK.defaultBlockState(), 2);
                space.setBlock(at.east(), Blocks.IRON_BLOCK.defaultBlockState(), 2);
                space.setBlock(at.east(2), Blocks.GLASS.defaultBlockState(), 2);
                space.setBlock(at.east(2).north(), Blocks.WALL_TORCH.defaultBlockState().setValue(net.minecraft.world.level.block.WallTorchBlock.FACING, Direction.NORTH), 2);
                var gathered = SubLevelAssemblyHelper.gatherConnectedBlocks(at, space, 100, null);
                ship = SubLevelAssemblyHelper.assembleBlocks(space, at, gathered.blocks(), gathered.boundingBox());
                helper.assertTrue(ship != null, "the vessel was not made");
                java.util.UUID vessel = ship.getUniqueId();
                BlockPos glass = null;
                BlockPos torch = null;
                for (BlockPos pos : StationAssembly.blocksOf(space, ship)) {
                    BlockState here = space.getBlockState(pos);
                    if (here.is(Blocks.GLASS)) {
                        glass = pos.immutable();
                    } else if (here.is(Blocks.WALL_TORCH)) {
                        torch = pos.immutable();
                    }
                }
                helper.assertTrue(glass != null && torch != null, "the vessel lacks a block: glass " + glass + ", torch " + torch);
                com.voidreclaimer.ship.ShipCrash.breakBlock(space, glass, 10.0);
                var ghosts = com.voidreclaimer.blockwear.Ghosts.of(space, vessel);
                helper.assertTrue(space.getBlockState(torch).isAir(), "the torch did not fall with the glass");
                helper.assertTrue(ghosts.size() == 2 && ghosts.get(glass) != null && ghosts.get(glass).is(Blocks.GLASS) && ghosts.get(torch) != null
                        && ghosts.get(torch).is(Blocks.WALL_TORCH), "the glass and the torch that fell with it left " + ghosts + ", not a ghost each");
                helper.succeed();
            } finally {
                if (ship != null && !ship.isRemoved()) {
                    SubLevelContainer.getContainer(space).removeSubLevel(ship, SubLevelRemovalReason.REMOVED);
                }
                BlockPos.betweenClosed(at.offset(-1, -1, -1), at.offset(4, 1, 1)).forEach(pos -> space.setBlock(pos, Blocks.AIR.defaultBlockState(), 2));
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
        TestAreas.inEntityTickingArea(helper, space, at, 4, () -> {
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
                // debug ghosts reads without dropping, and says why a ghost would go.
                var said = com.voidreclaimer.blockwear.Ghosts.verdicts(space, vessel);
                final BlockPos filledHull = hull;
                helper.assertTrue(said.stream().anyMatch(ghost -> ghost.pos().equals(filledHull) && ghost.verdict().equals(com.voidreclaimer.blockwear.Ghosts.FILLED))
                                && com.voidreclaimer.blockwear.Ghosts.counts(space).get(vessel) == 3,
                        "reading the verdicts dropped a ghost or didn't say the hull's place is filled: " + said);
                String counted = com.voidreclaimer.debug.BlockWearDebug.ghostLines("ship", said).get(0);
                helper.assertTrue(counted.equals("ship ship: 3 ghosts kept: 2 standing, 1 filled, 0 cut off, 0 half blocks, 0 where the ship isn't loaded, 0 that can't be read"),
                        "debug ghosts counts " + counted);
                ghosts = com.voidreclaimer.blockwear.Ghosts.of(space, vessel);
                helper.assertTrue(ghosts.size() == 2 && ghosts.containsKey(glass) && ghosts.containsKey(tinted), "after the hull's place was filled the ghosts are " + ghosts);

                // A ghost reaching no block of the vessel, as a split off part's would: it goes at the next look.
                com.voidreclaimer.blockwear.Ghosts.leave(space, vessel, glass.east(3), Blocks.GLASS.defaultBlockState());
                helper.assertTrue(com.voidreclaimer.blockwear.Ghosts.counts(space).get(vessel) == 3, "a ghost left by hand was not kept");
                said = com.voidreclaimer.blockwear.Ghosts.verdicts(space, vessel);
                final BlockPos cutOff = glass.east(3);
                helper.assertTrue(said.stream().anyMatch(ghost -> ghost.pos().equals(cutOff) && ghost.verdict().equals(com.voidreclaimer.blockwear.Ghosts.CUT_OFF))
                                && com.voidreclaimer.blockwear.Ghosts.counts(space).get(vessel) == 3,
                        "reading the verdicts dropped a ghost or didn't say the one left by hand is cut off: " + said);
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
     * {@code debug blockwear} with no position (the owner's idea n1117k-blockwear-look): a player looks at a vessel of four gondola hulls
     * in a row, and a fifth on top of the third, from its west end. The looked-at block is the vessel's west hull, in the vessel's own
     * blocks; the command's {@code wear 1} wears it; {@code area 2 3} puts the three hulls within two of it at failing and leaves the
     * fourth and the one on top (a corner of the box round the ball, root 5 away); {@code area} at random sets all five, not all to one
     * stage.
     */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void debugBlockwearActsOnTheLookedAtBlockAboardAVesselAndRoundIt(GameTestHelper helper) {
        BlockPos at = new BlockPos(188_000, 80, 6_000);
        ServerLevel space = TestPlayers.deepSpace(helper);
        TestAreas.inEntityTickingArea(helper, space, at, 4, () -> {
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, at.getX() - 3.5, at.getY(), at.getZ() + 0.5);
            for (int x = 0; x <= 3; x++) {
                space.setBlock(at.east(x), ModBlocks.GONDOLA_HULL.get().defaultBlockState(), 2);
            }
            space.setBlock(at.east(2).above(), ModBlocks.GONDOLA_HULL.get().defaultBlockState(), 2);
            var gathered = SubLevelAssemblyHelper.gatherConnectedBlocks(at, space, 100, null);
            ServerSubLevel ship = SubLevelAssemblyHelper.assembleBlocks(space, at, gathered.blocks(), gathered.boundingBox());
            Runnable tidy = () -> {
                if (ship != null && !ship.isRemoved()) {
                    SubLevelContainer.getContainer(space).removeSubLevel(ship, SubLevelRemovalReason.REMOVED);
                }
                for (int x = 0; x <= 3; x++) {
                    space.setBlock(at.east(x), Blocks.AIR.defaultBlockState(), 2);
                }
                space.setBlock(at.east(2).above(), Blocks.AIR.defaultBlockState(), 2);
                TestPlayers.remove(player);
            };
            // A look meets a vessel once Sable has had a tick with it.
            helper.runAfterDelay(10, () -> {
                try {
                    helper.assertTrue(ship != null, "the vessel was not made");
                    // The vessel's own blocks, west to east by where they stand in the world.
                    List<BlockPos> hulls = StationAssembly.blocksOf(space, ship).stream().map(BlockPos::immutable)
                            .sorted(java.util.Comparator.comparingDouble(pos -> ship.logicalPose().transformPosition(Vec3.atCenterOf(pos)).x)).toList();
                    helper.assertTrue(hulls.size() == 5, "the vessel holds " + hulls);
                    player.teleportTo(at.getX() - 3.5, at.getY() + 0.5 - player.getEyeHeight(), at.getZ() + 0.5);
                    player.setYRot(-90f);
                    player.setYHeadRot(-90f);
                    player.setXRot(0f);
                    var source = player.createCommandSourceStack().withPermission(net.minecraft.commands.Commands.LEVEL_GAMEMASTERS);
                    var looked = com.voidreclaimer.debug.BlockWearDebug.looked(source);
                    net.minecraft.world.phys.HitResult raw = player.pick(com.voidreclaimer.debug.BlockWearDebug.LOOK_REACH, 1f, false);
                    helper.assertTrue(looked.isPresent() && looked.get().equals(hulls.get(0)),
                            "the player looks at " + looked + ", not the vessel's west hull " + hulls.get(0) + " (the vessel: " + hulls + "; eyes "
                                    + player.getEyePosition(1f) + ", view " + player.getViewVector(1f) + ", the look " + raw.getType() + " at " + raw.getLocation()
                                    + ", the west hull in the world at " + ship.logicalPose().transformPosition(Vec3.atCenterOf(hulls.get(0))) + ")");
                    // The vessel's blocks stand in its plot as they stood in the world: the row east of the west hull, the fifth on the third.
                    BlockPos west = hulls.get(0);
                    List<BlockPos> row = List.of(west, west.east(), west.east(2), west.east(3), west.east(2).above());
                    helper.assertTrue(new java.util.HashSet<>(row).equals(new java.util.HashSet<>(hulls)), "the vessel holds " + hulls + ", not " + row);
                    var commands = space.getServer().getCommands();
                    commands.performPrefixedCommand(source, "void_reclaimer debug blockwear wear 1");
                    helper.assertTrue(BlockWearStage.of(space.getBlockState(west)) == BlockWearStage.WORN,
                            "debug blockwear wear 1 left the looked-at hull " + space.getBlockState(west));
                    commands.performPrefixedCommand(source, "void_reclaimer debug blockwear area 2 3");
                    List<Integer> stages = row.stream().map(pos -> BlockWearStage.of(space.getBlockState(pos))).toList();
                    helper.assertTrue(stages.equals(List.of(BlockWearStage.FAILING, BlockWearStage.FAILING, BlockWearStage.FAILING, BlockWearStage.WHOLE,
                                    BlockWearStage.WHOLE)),
                            "debug blockwear area 2 3 left the row west to east, then the hull on top, at " + stages);
                    int set = com.voidreclaimer.debug.BlockWearDebug.area(source, looked.get(), 3, com.voidreclaimer.debug.BlockWearDebug.RANDOM,
                            net.minecraft.util.RandomSource.create(7));
                    stages = row.stream().map(pos -> BlockWearStage.of(space.getBlockState(pos))).toList();
                    helper.assertTrue(set == 5 && stages.stream().distinct().count() > 1, "area 3 at random set " + set + ", the hulls at " + stages);
                    helper.succeed();
                } finally {
                    tidy.run();
                }
            });
        });
    }

    /**
     * {@code debug blockwear}'s crash line and {@code hit} (the owner's idea n1117k-blockwear-hit), on a vessel of two whole gondola
     * hulls: the line gives the hull's crash hardness, the ladder up to "breaks it" and this vessel's speeds; a crash softer than the hull
     * does nothing; the command's hit just past the ladder's second rung wears it two stages, to damaged; one past the damaged hull's last
     * rung breaks it.
     */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void debugBlockwearSaysHowHardACrashWearsABlockAndTriesOne(GameTestHelper helper) {
        BlockPos at = new BlockPos(188_800, 80, 6_000);
        ServerLevel space = TestPlayers.deepSpace(helper);
        TestAreas.inEntityTickingArea(helper, space, at, 4, () -> {
            ServerSubLevel ship = null;
            try {
                space.setBlock(at, ModBlocks.GONDOLA_HULL.get().defaultBlockState(), 2);
                space.setBlock(at.east(), ModBlocks.GONDOLA_HULL.get().defaultBlockState(), 2);
                var gathered = SubLevelAssemblyHelper.gatherConnectedBlocks(at, space, 100, null);
                ship = SubLevelAssemblyHelper.assembleBlocks(space, at, gathered.blocks(), gathered.boundingBox());
                helper.assertTrue(ship != null, "the vessel was not made");
                BlockPos hull = StationAssembly.blocksOf(space, ship).iterator().next().immutable();
                BlockState whole = space.getBlockState(hull);
                float own = whole.getDestroySpeed(space, hull);
                double step = com.voidreclaimer.Config.BLOCK_WEAR_CRASH_STEP.get();
                double hardness = com.voidreclaimer.blockwear.BlockWear.crashHardness(whole, own);
                double[] ladder = com.voidreclaimer.blockwear.BlockWear.crashLadder(hardness, BlockWearStage.WHOLE, step);
                String line = com.voidreclaimer.debug.BlockWearDebug.crashLine(space, hull, whole);
                helper.assertTrue(hardness > 0.0 && ladder.length == 4
                                && line.startsWith(String.format(java.util.Locale.ROOT, "To a crash: hardness %.2f", hardness))
                                && line.contains(String.format(java.util.Locale.ROOT, "%.2f wears it 2 stages", ladder[1]))
                                && line.contains(String.format(java.util.Locale.ROOT, "%.2f breaks it", ladder[3])) && line.contains("blocks a second"),
                        "the crash line reads " + line);
                // and whether the hull random ticks now, as debug randomtick reads it (n1201g-randomtick-in-wear).
                String ticks = com.voidreclaimer.debug.BlockWearDebug.tickLine(space, hull);
                var facts = com.voidreclaimer.debug.RandomTickReadout.read(space, hull);
                helper.assertTrue(facts.x() == hull.getX() && facts.z() == hull.getZ()
                                && ticks.equals("Weathering wears it only on a random tick; random ticks now: " + com.voidreclaimer.debug.RandomTickReadout.now(facts)),
                        "the random tick line reads " + ticks + " for " + facts);
                var source = space.getServer().createCommandSourceStack().withLevel(space).withPermission(net.minecraft.commands.Commands.LEVEL_GAMEMASTERS);
                helper.assertTrue(com.voidreclaimer.debug.BlockWearDebug.hit(source, hull, hardness * 0.5) == 0 && space.getBlockState(hull) == whole,
                        "a crash softer than the hull left it " + space.getBlockState(hull));
                space.getServer().getCommands().performPrefixedCommand(source,
                        "void_reclaimer debug blockwear " + hull.getX() + " " + hull.getY() + " " + hull.getZ() + " hit " + (ladder[1] + 0.01));
                helper.assertTrue(BlockWearStage.of(space.getBlockState(hull)) == BlockWearStage.DAMAGED,
                        "a crash past the second rung, " + (ladder[1] + 0.01) + ", left the hull " + space.getBlockState(hull));
                double[] left = com.voidreclaimer.blockwear.BlockWear.crashLadder(
                        com.voidreclaimer.blockwear.BlockWear.crashHardness(space.getBlockState(hull), own), BlockWearStage.DAMAGED, step);
                helper.assertTrue(com.voidreclaimer.debug.BlockWearDebug.hit(source, hull, left[left.length - 1] + 0.01) == 1 && space.getBlockState(hull).isAir(),
                        "a crash past the damaged hull's last rung left it " + space.getBlockState(hull));
                space.getEntitiesOfClass(ItemEntity.class, new AABB(hull).inflate(8)).forEach(ItemEntity::discard);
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
     * Ghosts told to a client (block wear PR 6b, {@code blockwear/GhostSync}): a player beside a vessel is sent its ghosts once, each place
     * with its block; not again while nothing changes; again with two when a second block breaks aboard; and an empty list once out of
     * reach, so the client forgets them. The payload comes back whole over the wire.
     */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aPlayerNearAVesselIsToldItsGhostsWhenTheyChange(GameTestHelper helper) {
        BlockPos at = new BlockPos(186_400, 80, 6_000);
        ServerLevel space = TestPlayers.deepSpace(helper);
        TestAreas.inEntityTickingArea(helper, space, at, 4, () -> {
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
     * The Swarm puts ghosts back (block wear PR 6c, and 6d for the owner's answer {@code n1118b-refill-which}: every ghost in reach, two a
     * use, as printing does; {@code blockwear/SwarmRefill}). A vessel is a wall of hull plating five wide and two high, with stairs turned
     * north and upside down in the bottom row's middle. With nothing aimed at:
     * - the stairs broken aboard come back as they stood, from the offhand first, for a block's energy; the ghost goes and the Swarm cools down;
     * - three broken in the top row: one use puts back two, the next the third, paid from the pack;
     * - a worn block aimed at is mended, and the ghost beside it waits for the next use;
     * - with none carried, with the body in the place, or from out of reach, nothing is placed or paid;
     * - a ghost beside only another ghost can't be filled alone, but once that one is back it can, in the same use, though it is nearer;
     * - a place in the world is no ghost.
     */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void theSwarmPutsTwoGhostsInReachBackAUse(GameTestHelper helper) {
        BlockPos at = new BlockPos(187_200, 80, 6_000);
        ServerLevel space = TestPlayers.deepSpace(helper);
        TestAreas.inEntityTickingArea(helper, space, at, 4, () -> {
            ServerSubLevel ship = null;
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, at.getX() + 2.5, at.getY(), at.getZ() + 3.5);
            var set = ModBlocks.HULL.values().stream().filter(each -> each.grade().name().equals("hull_plating")).findFirst().orElseThrow();
            net.minecraft.world.item.Item stairsItem = set.stairs().get().asItem();
            net.minecraft.world.item.Item hullItem = set.block().get().asItem();
            net.minecraft.world.item.Item swarmItem = com.voidreclaimer.registry.ModItems.NANITE_SWARM.get();
            var inventory = player.getInventory().items;
            try {
                for (int x = 0; x <= 4; x++) {
                    for (int y = 0; y <= 1; y++) {
                        space.setBlock(at.offset(x, y, 0), set.block().get().defaultBlockState(), 2);
                    }
                }
                space.setBlock(at.east(2), set.stairs().get().defaultBlockState().setValue(StairBlock.FACING, Direction.NORTH)
                        .setValue(StairBlock.HALF, net.minecraft.world.level.block.state.properties.Half.TOP), 2);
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
                helper.assertTrue(stairs != null && space.getBlockState(stairs.above()).is(set.block().get()), "the vessel lacks its stairs under hull: " + stairs);
                BlockState asBuilt = space.getBlockState(stairs);
                BlockState hull = space.getBlockState(stairs.above());
                BlockPos left = stairs.above().west();
                BlockPos top = stairs.above();
                BlockPos right = stairs.above().east();
                TestPlayers.installModule(player, com.voidreclaimer.api.body.ModuleKind.TOOL, 0, new net.minecraft.world.item.ItemStack(swarmItem));
                player.setItemInHand(net.minecraft.world.InteractionHand.OFF_HAND, new net.minecraft.world.item.ItemStack(stairsItem, 1));
                inventory.set(5, new net.minecraft.world.item.ItemStack(stairsItem, 3));
                inventory.set(6, new net.minecraft.world.item.ItemStack(hullItem, 4));

                // The stairs: back as they stood, from the offhand, for a block's energy, and the Swarm cools down.
                com.voidreclaimer.blockwear.Ghosts.breakLeaving(space, stairs, false, null);
                helper.assertTrue(space.getBlockState(stairs).isAir() && com.voidreclaimer.blockwear.Ghosts.raw(space, vessel).containsKey(stairs),
                        "the stairs broken aboard left no ghost: " + com.voidreclaimer.blockwear.Ghosts.raw(space, vessel));
                float energy = player.getData(com.voidreclaimer.registry.ModAttachments.ENERGY).energy();
                com.voidreclaimer.body.Modules.use(player, false, null);
                helper.assertTrue(space.getBlockState(stairs) == asBuilt, "a use put back " + space.getBlockState(stairs) + ", not " + asBuilt);
                helper.assertTrue(player.getOffhandItem().isEmpty() && inventory.get(5).getCount() == 3,
                        "the refill took " + player.getOffhandItem() + " left in the offhand and " + inventory.get(5) + " in the pack");
                helper.assertTrue(!com.voidreclaimer.blockwear.Ghosts.raw(space, vessel).containsKey(stairs), "the filled ghost was kept");
                int counted = com.voidreclaimer.replicator.Replicator.data(player).blocksPlaced();
                helper.assertTrue(counted == 1, "one block put back counted as " + counted + " placed");
                helper.assertTrue(Math.abs(energy - player.getData(com.voidreclaimer.registry.ModAttachments.ENERGY).energy() - 1f) < 1e-3f, "a refill took no block's energy");
                helper.assertTrue(player.getCooldowns().isOnCooldown(swarmItem), "a refill did not take the use: the Swarm is not cooling down");

                // Three in the top row: two a use, then the third, from the pack.
                for (BlockPos each : List.of(left, top, right)) {
                    com.voidreclaimer.blockwear.Ghosts.breakLeaving(space, each, false, null);
                }
                player.getCooldowns().removeCooldown(swarmItem); // a test player's cooldowns don't tick
                com.voidreclaimer.body.Modules.use(player, false, null);
                long back = List.of(left, top, right).stream().filter(each -> space.getBlockState(each) == hull).count();
                helper.assertTrue(back == 2 && inventory.get(6).getCount() == 2, "one use put back " + back + " of three, the pack holds " + inventory.get(6));
                player.getCooldowns().removeCooldown(swarmItem);
                com.voidreclaimer.body.Modules.use(player, false, null);
                helper.assertTrue(List.of(left, top, right).stream().allMatch(each -> space.getBlockState(each) == hull) && inventory.get(6).getCount() == 1,
                        "a second use left the top row " + List.of(left, top, right).stream().map(space::getBlockState).toList());

                // A worn block aimed at is mended; the ghost beside it waits.
                com.voidreclaimer.blockwear.Ghosts.breakLeaving(space, top, false, null);
                space.setBlock(left, hull.setValue(BlockWearStage.STAGE, BlockWearStage.FAILING), 3);
                player.setData(com.voidreclaimer.registry.ModAttachments.DUST, com.voidreclaimer.dust.DustData.of(10f, 10f, 0f, 0f));
                player.getCooldowns().removeCooldown(swarmItem);
                com.voidreclaimer.body.Modules.use(player, false, new BlockHitResult(Vec3.atCenterOf(left).add(0, 0, 0.5), Direction.SOUTH, left, false));
                helper.assertTrue(BlockWearStage.of(space.getBlockState(left)) == BlockWearStage.DAMAGED && space.getBlockState(top).isAir(),
                        "a use aimed at a failing hull beside a ghost left it " + space.getBlockState(left) + " and the ghost's place " + space.getBlockState(top));

                // None carried: nothing placed, the ghost stays.
                inventory.set(6, net.minecraft.world.item.ItemStack.EMPTY);
                player.getCooldowns().removeCooldown(swarmItem);
                com.voidreclaimer.body.Modules.use(player, false, null);
                helper.assertTrue(space.getBlockState(top).isAir() && com.voidreclaimer.blockwear.Ghosts.raw(space, vessel).containsKey(top)
                        && !player.getCooldowns().isOnCooldown(swarmItem), "with no hull carried the place holds " + space.getBlockState(top)
                        + (player.getCooldowns().isOnCooldown(swarmItem) ? ", and the Swarm cools down after doing nothing" : ""));

                // The body in the place: nothing placed, nothing paid.
                inventory.set(6, new net.minecraft.world.item.ItemStack(hullItem, 1));
                Vec3 inPlace = ship.logicalPose().transformPosition(Vec3.atBottomCenterOf(top));
                player.teleportTo(inPlace.x, inPlace.y, inPlace.z);
                com.voidreclaimer.body.Modules.use(player, false, null);
                helper.assertTrue(space.getBlockState(top).isAir() && inventory.get(6).getCount() == 1, "with the body in the place it put back " + space.getBlockState(top));

                // Out of reach (16), 18 blocks off: nothing.
                player.teleportTo(at.getX() + 2.5, at.getY(), at.getZ() + 18.5);
                com.voidreclaimer.body.Modules.use(player, false, null);
                helper.assertTrue(space.getBlockState(top).isAir() && inventory.get(6).getCount() == 1, "from out of reach it put back " + space.getBlockState(top));
                player.teleportTo(at.getX() + 2.5, at.getY(), at.getZ() + 3.5);

                // A ghost hanging in front of the top row's ghost, nearer the eyes, waits for it; with that one back, it fills in the same use.
                BlockPos front = top.south();
                com.voidreclaimer.blockwear.Ghosts.leave(space, vessel, front, Blocks.GLASS.defaultBlockState());
                inventory.set(7, new net.minecraft.world.item.ItemStack(Blocks.GLASS.asItem(), 1));
                helper.assertTrue(com.voidreclaimer.blockwear.SwarmRefill.fill(player, front, Direction.UP) == com.voidreclaimer.blockwear.SwarmRefill.Result.NO_GHOST
                        && space.getBlockState(front).isAir(), "a ghost beside only a ghost was filled: " + space.getBlockState(front));
                com.voidreclaimer.body.Modules.use(player, false, null);
                helper.assertTrue(space.getBlockState(top) == hull && space.getBlockState(front).is(Blocks.GLASS) && inventory.get(7).isEmpty(),
                        "one use left the top row's place " + space.getBlockState(top) + " and the glass's in front " + space.getBlockState(front));
                helper.assertTrue(com.voidreclaimer.blockwear.SwarmRefill.fill(player, at.south(2), Direction.UP) == com.voidreclaimer.blockwear.SwarmRefill.Result.NO_GHOST,
                        "a place in the world was taken for a ghost");
                helper.succeed();
            } finally {
                if (ship != null && !ship.isRemoved()) {
                    SubLevelContainer.getContainer(space).removeSubLevel(ship, SubLevelRemovalReason.REMOVED);
                }
                for (int x = 0; x <= 4; x++) {
                    for (int y = 0; y <= 2; y++) {
                        space.setBlock(at.offset(x, y, 0), Blocks.AIR.defaultBlockState(), 2);
                    }
                }
                space.getEntitiesOfClass(ItemEntity.class, new AABB(at).inflate(16)).forEach(ItemEntity::discard);
                TestPlayers.remove(player);
            }
        });
    }

    private static java.util.List<com.voidreclaimer.network.GhostsPayload> ofVessel(TestPlayers.Recorder sent,
            java.util.UUID vessel) {
        return sent.all(com.voidreclaimer.network.GhostsPayload.class).stream().filter(ghosts -> ghosts.vessel().equals(vessel)).toList();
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
            var said = com.voidreclaimer.blockwear.Ghosts.verdicts(space, vessel);
            helper.assertTrue(said.size() == 3 && said.stream().allMatch(ghost -> ghost.verdict().equals(com.voidreclaimer.blockwear.Ghosts.UNSEEN)),
                    "where no vessel is, the verdicts are " + said);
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
        TestAreas.inEntityTickingArea(helper, space, at, 4, () -> {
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
        TestAreas.inLoadedArea(helper, at, 3, () -> {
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

    /** Whether the last line the player was sent says a mend is short of {@code kind}'s dust, and of no other. */
    private static boolean shortOf(java.util.List<net.minecraft.network.protocol.Packet<?>> said, ServerPlayer player, net.minecraft.resources.ResourceLocation kind) {
        return !said.isEmpty() && said.get(said.size() - 1) instanceof net.minecraft.network.protocol.game.ClientboundSystemChatPacket packet
                && packet.content().getContents() instanceof net.minecraft.network.chat.contents.TranslatableContents line
                && line.getKey().equals("message.void_reclaimer.nanite.mend_dust") && line.getArgs()[0] instanceof net.minecraft.network.chat.Component named
                && named.getString().equals(com.voidreclaimer.dust.DustKinds.name(player.registryAccess(), kind).getString());
    }
}
