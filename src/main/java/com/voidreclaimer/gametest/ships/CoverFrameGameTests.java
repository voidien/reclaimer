package com.voidreclaimer.gametest.ships;

import com.simibubi.create.AllItems;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.api.blockwear.BlockWearStage;
import com.voidreclaimer.flight.FlightInput;
import com.voidreclaimer.gametest.TestAreas;
import com.voidreclaimer.gametest.TestPlayers;
import com.voidreclaimer.gametest.api.KeptItemsGameTests;
import com.voidreclaimer.hull.CoverFrame;
import com.voidreclaimer.hull.CoverFrameBlockEntity;
import com.voidreclaimer.hull.PlateShape;
import com.voidreclaimer.hull.Reshape;
import com.voidreclaimer.hull.ShapedBlock;
import com.voidreclaimer.registry.ModAttachments;
import com.voidreclaimer.registry.ModBlocks;
import com.voidreclaimer.registry.ModDataComponents;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** The Cover Frame (the owner's answers of 2026-12-22): the look it takes, what it gives back, and that neither is ever doubled or lost. */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public class CoverFrameGameTests {
    /** The thrust-down key held, and nothing else. */
    private static final FlightInput DOWN = FlightInput.of(false, false, false, false, false, true);

    private static BlockState frame(String name) {
        return ModBlocks.COVER_FRAMES.get(name).block().get().defaultBlockState();
    }

    static CoverFrameBlockEntity at(ServerLevel level, BlockPos pos) {
        return (CoverFrameBlockEntity) level.getBlockEntity(pos);
    }

    /** A click on the north side of the block at {@code pos} with what the player holds, as the game takes it. */
    private static void click(ServerPlayer player, BlockPos pos) {
        player.gameMode.useItemOn(player, player.serverLevel(), player.getMainHandItem(), InteractionHand.MAIN_HAND,
                new BlockHitResult(new Vec3(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ()), Direction.NORTH, pos, false));
    }

    private static void hold(ServerPlayer player, ItemStack stack) {
        player.setItemInHand(InteractionHand.MAIN_HAND, stack);
    }

    private static List<ItemEntity> dropped(ServerLevel level, BlockPos pos) {
        return level.getEntitiesOfClass(ItemEntity.class, new AABB(pos).inflate(4));
    }

    /**
     * A bare frame takes one block of the stack and its look: its sound, its light, and whether it is see-through. A covered one is as any
     * block to click. A sneaking wrench gives the block back, name and all, and only then picks the frame up; a wrench turns a log.
     */
    @GameTest(template = "empty", timeoutTicks = 100)
    public static void aFrameTakesABlocksLookAndGivesItBack(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1_756_000, 80, 0);
        TestAreas.inEntityTickingArea(helper, pos, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() - 2.5);
            ItemStack wrench = AllItems.WRENCH.asStack();
            try {
                for (boolean shaped : new boolean[] {false, true}) {
                    player.getInventory().clearContent();
                    var set = ModBlocks.COVER_FRAMES.get("armored_cover_frame");
                    level.removeBlock(pos, false);
                    level.setBlock(pos.north(), Blocks.AIR.defaultBlockState(), 3);
                    level.setBlock(pos, (shaped ? set.shaped().get() : set.block().get()).defaultBlockState(), 3);
                    BlockState bare = level.getBlockState(pos);
                    String what = shaped ? "a shaped frame" : "a whole frame";
                    ItemStack stone = new ItemStack(Items.STONE, 5);
                    stone.set(DataComponents.CUSTOM_NAME, Component.literal("keepsake"));
                    hold(player, stone);
                    click(player, pos);
                    helper.assertTrue(Blocks.STONE.defaultBlockState().equals(CoverFrame.coverAt(level, pos)) && player.getMainHandItem().getCount() == 4,
                            what + " clicked with 5 stone looks like " + CoverFrame.coverAt(level, pos) + ", and the hand holds " + player.getMainHandItem());
                    helper.assertTrue(level.getBlockState(pos).equals(bare) && level.getBlockState(pos).getSoundType(level, pos, null) == Blocks.STONE.defaultBlockState().getSoundType(level, pos, null),
                            what + " in stone is " + level.getBlockState(pos) + " and sounds as metal");
                    helper.assertTrue(level.getBlockState(pos).getDestroySpeed(level, pos) == set.grade().hardness(), what + " in stone is as hard as stone");
                    if (!shaped) {
                        click(player, pos);
                        helper.assertTrue(level.getBlockState(pos.north()).is(Blocks.STONE) && player.getMainHandItem().getCount() == 3,
                                "stone clicked on a covered frame went nowhere: " + level.getBlockState(pos.north()) + ", " + player.getMainHandItem());
                        level.setBlock(pos.north(), Blocks.AIR.defaultBlockState(), 3);
                    }
                    // Off again: the stone comes back with its name; the frame stays, and the next one takes the frame. A flying body never
                    // sneaks, as Shift is its down thruster: the thrust-down key does it for the shaped one here, the sneak for the whole.
                    hold(player, wrench.copy());
                    player.setShiftKeyDown(!shaped);
                    player.setData(ModAttachments.FLIGHT_INPUT, shaped ? DOWN : FlightInput.NONE);
                    click(player, pos);
                    helper.assertTrue(at(level, pos).cover() == null && level.getBlockState(pos).equals(bare), what + " keeps its cover: " + at(level, pos).cover());
                    ItemStack back = player.getInventory().items.stream().filter(s -> s.is(Items.STONE)).findFirst().orElse(ItemStack.EMPTY);
                    helper.assertTrue(back.getCount() == 1 && back.has(DataComponents.CUSTOM_NAME), what + " gave back " + back);
                    click(player, pos);
                    helper.assertTrue(level.getBlockState(pos).isAir() && player.getInventory().countItem(set.block().get().asItem()) == 1, what + " bare was not picked up: " + level.getBlockState(pos));
                    player.setShiftKeyDown(false);
                    player.setData(ModAttachments.FLIGHT_INPUT, FlightInput.NONE);

                    // Glass lets light through, glowstone shines, and both end with the cover.
                    level.setBlock(pos, bare, 3);
                    hold(player, new ItemStack(Items.GLASS));
                    click(player, pos);
                    helper.assertTrue(level.getBlockState(pos).getValue(CoverFrame.SEE_THROUGH) && level.getBlockState(pos).propagatesSkylightDown(level, pos)
                            && !level.getBlockState(pos).isSolidRender(level, pos), what + " in glass blocks the light: " + level.getBlockState(pos));
                    helper.assertTrue(player.getMainHandItem().isEmpty(), "the last glass is still in the hand");
                    at(level, pos).uncover();
                    helper.assertTrue(level.getBlockState(pos).equals(bare), what + " with its glass off is " + level.getBlockState(pos));
                    hold(player, new ItemStack(Items.GLOWSTONE));
                    click(player, pos);
                    helper.assertTrue(level.getBlockState(pos).getLightEmission(level, pos) == 15, what + " in glowstone gives light " + level.getBlockState(pos).getLightEmission(level, pos));
                    at(level, pos).uncover();
                    helper.assertTrue(level.getBlockState(pos).getLightEmission(level, pos) == 0, what + " shines with its glowstone off");
                }
                BlockState whole = frame("cover_frame");
                level.setBlock(pos, whole, 3);
                hold(player, new ItemStack(Items.OAK_LOG));
                click(player, pos);
                helper.assertTrue(CoverFrame.coverAt(level, pos).getValue(RotatedPillarBlock.AXIS) == Direction.Axis.Z, "a log clicked on the north side lies " + CoverFrame.coverAt(level, pos));
                hold(player, wrench.copy());
                click(player, pos);
                helper.assertTrue(CoverFrame.coverAt(level, pos).is(Blocks.OAK_LOG) && CoverFrame.coverAt(level, pos).getValue(RotatedPillarBlock.AXIS) != Direction.Axis.Z,
                        "a wrench left the log as " + CoverFrame.coverAt(level, pos));
                player.setData(ModAttachments.FLIGHT_INPUT, DOWN);
                click(player, pos);
                helper.assertTrue(at(level, pos).cover() == null && player.getInventory().countItem(Items.OAK_LOG) == 1,
                        "a flying body's wrench with thrust down held left the log on: " + at(level, pos).cover());
            } finally {
                TestPlayers.remove(player);
                at(level, pos).clearContent();
                level.removeBlock(pos, false);
            }
            helper.succeed();
        });
    }

    /** What is no cover: machines, chests, a bench with a screen, a half block, another frame. A lamp and a wired plate are, by the tag, for their look alone. */
    @GameTest(template = "empty", timeoutTicks = 100)
    public static void machinesAndPartBlocksAreNoCovers(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1_757_000, 80, 0);
        TestAreas.inEntityTickingArea(helper, pos, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() - 2.5);
            try {
                level.setBlock(pos, frame("cover_frame"), 3);
                for (Block block : List.of(Blocks.CHEST, Blocks.FURNACE, Blocks.CRAFTING_TABLE, Blocks.STONE_SLAB, Blocks.OAK_FENCE, Blocks.TORCH,
                        ModBlocks.FABRICATOR.get(), ModBlocks.HULL_BATTERY.get(), ModBlocks.COVER_FRAMES.get("light_cover_frame").block().get())) {
                    hold(player, new ItemStack(block));
                    click(player, pos);
                    helper.assertTrue(at(level, pos).cover() == null, block + " covered a frame");
                    level.setBlock(pos.north(), Blocks.AIR.defaultBlockState(), 3);
                }
                player.getAbilities().mayBuild = false;
                hold(player, new ItemStack(Items.STONE));
                click(player, pos);
                helper.assertTrue(at(level, pos).cover() == null && player.getMainHandItem().getCount() == 1, "a player who may not build covered a frame");
                player.getAbilities().mayBuild = true;
                for (Block block : List.of(ModBlocks.HULL_LAMP.get(), ModBlocks.WIRED_HULL_PLATE.get(), Blocks.OAK_LEAVES, Blocks.CARVED_PUMPKIN)) {
                    hold(player, new ItemStack(block));
                    click(player, pos);
                    helper.assertTrue(at(level, pos).cover() != null && at(level, pos).cover().is(block), block + " did not cover a frame: " + at(level, pos).cover());
                    helper.assertTrue(level.getBlockState(pos).getLightEmission(level, pos) == 0, block + " shines as a cover with no power");
                    at(level, pos).uncover();
                }
            } finally {
                TestPlayers.remove(player);
                level.removeBlock(pos, false);
            }
            helper.succeed();
        });
    }

    /** The wheel's reshape takes the cover over, once: none on the ground, one when the frame goes. Its light goes with it. */
    @GameTest(template = "empty", timeoutTicks = 100)
    public static void aReshapedFrameKeepsItsOneCover(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1_758_000, 80, 0);
        TestAreas.inEntityTickingArea(helper, pos, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() - 2.5);
            try {
                level.removeBlock(pos, false);
                dropped(level, pos).forEach(net.minecraft.world.entity.Entity::discard);
                level.setBlock(pos, frame("cover_frame"), 3);
                at(level, pos).cover(Blocks.GLOWSTONE.defaultBlockState(), new ItemStack(Items.GLOWSTONE));
                hold(player, new ItemStack(ModBlocks.COVER_FRAMES.get("cover_frame").block().get()));
                BlockHitResult aim = new BlockHitResult(new Vec3(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ()), Direction.NORTH, pos, false);
                for (PlateShape shape : new PlateShape[] {PlateShape.SLOPE, PlateShape.ROUND_PILLAR, null}) {
                    helper.assertTrue(Reshape.at(player, aim, shape), "it would not become " + shape);
                    helper.assertTrue(ShapedBlock.shape(level.getBlockState(pos)) == shape, "asked to be " + shape + " it is " + level.getBlockState(pos));
                    helper.assertTrue(at(level, pos).cover() != null && at(level, pos).cover().is(Blocks.GLOWSTONE) && at(level, pos).item().is(Items.GLOWSTONE),
                            "as " + shape + " it looks like " + at(level, pos).cover() + " and holds " + at(level, pos).item());
                    helper.assertTrue(level.getBlockState(pos).getLightEmission(level, pos) == 15, "as " + shape + " it went dark");
                    helper.assertTrue(dropped(level, pos).isEmpty(), "becoming " + shape + " dropped " + dropped(level, pos));
                }
                level.removeBlock(pos, false);
                List<ItemEntity> left = dropped(level, pos);
                helper.assertTrue(left.size() == 1 && left.get(0).getItem().is(Items.GLOWSTONE) && left.get(0).getItem().getCount() == 1, "gone, it left " + left);
                helper.assertTrue(level.getBlockState(pos).getLightEmission(level, pos) == 0, "the place still shines");
                left.forEach(net.minecraft.world.entity.Entity::discard);
            } finally {
                TestPlayers.remove(player);
            }
            helper.succeed();
        });
    }

    /**
     * A cover of a mod that is gone is kept as saved, through a save and through the frame's own item, damaged or not, and comes back with
     * the mod; the frame is bare meanwhile. A schematic keeps the look and asks for the block, a plain one.
     */
    @GameTest(template = "empty", timeoutTicks = 100)
    public static void aGoneModsCoverIsKeptAndAPrintPaysForItsCover(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1_759_000, 80, 0);
        TestAreas.inEntityTickingArea(helper, pos, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            var registries = level.registryAccess();
            level.setBlock(pos, frame("cover_frame"), 3);
            CompoundTag cover = new CompoundTag();
            CompoundTag state = new CompoundTag();
            state.putString("Name", "gone_mod:marble");
            cover.put("state", state);
            cover.put("item", KeptItemsGameTests.gone("gone_mod:marble"));
            CompoundTag saved = new CompoundTag();
            saved.put("cover", cover);
            at(level, pos).loadWithComponents(saved, registries);
            helper.assertTrue(at(level, pos).cover() == null, "a gone mod's block is shown as " + at(level, pos).cover());
            CompoundTag again = at(level, pos).saveWithoutMetadata(registries);
            helper.assertTrue(again.getList("kept_covers", 10).contains(cover), "saved again it keeps " + again);
            helper.assertTrue(at(level, pos).getUpdateTag(registries).getList("kept_covers", 10).isEmpty(), "a client is sent what can't be read");
            for (int stage : new int[] {BlockWearStage.WHOLE, BlockWearStage.DAMAGED}) {
                List<ItemStack> drops = Block.getDrops(level.getBlockState(pos).setValue(BlockWearStage.STAGE, stage), level, pos, at(level, pos));
                helper.assertTrue(drops.size() == 1 && drops.get(0).has(ModDataComponents.KEPT_UNREAD.get()), "at wear " + stage + " it drops " + drops);
                ItemStack item = drops.get(0);
                level.setBlock(pos.above(), frame("cover_frame"), 3);
                at(level, pos.above()).applyComponentsFromItemStack(item);
                CompoundTag down = at(level, pos.above()).saveWithoutMetadata(registries);
                helper.assertTrue(down.getList("kept_covers", 10).contains(cover), "set down again it keeps " + down);
                level.removeBlock(pos.above(), false);
            }
            // The mod is back: the block it could not read is one it can.
            state.putString("Name", "minecraft:stone");
            cover.put("item", new ItemStack(Items.STONE).save(registries));
            at(level, pos).loadWithComponents(again, registries);
            at(level, pos).onLoad();
            helper.assertTrue(at(level, pos).cover() == null, "still gone, it shows " + at(level, pos).cover());
            again.getList("kept_covers", 10).set(0, cover);
            at(level, pos).loadWithComponents(again, registries);
            at(level, pos).onLoad();
            helper.assertTrue(at(level, pos).cover() != null && at(level, pos).cover().is(Blocks.STONE) && at(level, pos).saveWithoutMetadata(registries).getList("kept_covers", 10).isEmpty(),
                    "with its mod back it shows " + at(level, pos).cover());

            ItemStack named = new ItemStack(Items.STONE);
            named.set(DataComponents.CUSTOM_NAME, Component.literal("keepsake"));
            at(level, pos).cover(Blocks.STONE.defaultBlockState(), named);
            var needs = com.simibubi.create.content.schematics.requirement.ItemRequirement.of(level.getBlockState(pos), at(level, pos)).getRequiredItems();
            helper.assertTrue(needs.size() == 2 && needs.stream().anyMatch(n -> n.stack.is(level.getBlockState(pos).getBlock().asItem()))
                    && needs.stream().anyMatch(n -> n.stack.is(Items.STONE) && n.stack.getCount() == 1), "a print of a frame in stone asks for " + needs.stream().map(n -> n.stack).toList());
            CompoundTag printed = com.simibubi.create.foundation.utility.BlockHelper.prepareBlockEntityData(level, level.getBlockState(pos), at(level, pos));
            level.setBlock(pos.above(), frame("cover_frame"), 3);
            at(level, pos.above()).loadWithComponents(printed, registries);
            helper.assertTrue(at(level, pos.above()).cover() != null && at(level, pos.above()).cover().is(Blocks.STONE), "printed it looks like " + at(level, pos.above()).cover());
            helper.assertTrue(!at(level, pos.above()).item().has(DataComponents.CUSTOM_NAME), "a print made a named block of a plain one");
            for (BlockPos p : List.of(pos, pos.above())) {
                at(level, p).clearContent();
                level.removeBlock(p, false);
            }
            helper.succeed();
        });
    }

    /** Another client's copy of the frame, as told by the updates it is sent: it wears the cover, and is bare again once that comes off. */
    @GameTest(template = "empty", timeoutTicks = 100)
    public static void aClientSeesACoverComeOffAndNoFrameLooksLikeAFrame(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1_767_000, 80, 0);
        TestAreas.inEntityTickingArea(helper, pos, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            var registries = level.registryAccess();
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() - 2.5);
            try {
                level.setBlock(pos, frame("cover_frame"), 3);
                CoverFrameBlockEntity client = new CoverFrameBlockEntity(pos, level.getBlockState(pos));
                at(level, pos).cover(Blocks.STONE.defaultBlockState(), new ItemStack(Items.STONE));
                client.onDataPacket(null, net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket.create(at(level, pos)), registries);
                helper.assertTrue(client.cover() != null && client.cover().is(Blocks.STONE), "a client is told of " + client.cover());
                at(level, pos).uncover();
                client.onDataPacket(null, net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket.create(at(level, pos)), registries);
                helper.assertTrue(client.cover() == null, "a client still shows the " + client.cover() + " that came off");

                // A lamp placed beside a powered block comes lit; as a cover nothing could put it out.
                level.setBlock(pos.north().above(), Blocks.REDSTONE_BLOCK.defaultBlockState(), 3);
                hold(player, new ItemStack(Items.REDSTONE_LAMP));
                click(player, pos);
                level.setBlock(pos.north().above(), Blocks.AIR.defaultBlockState(), 3);
                helper.assertTrue(Blocks.REDSTONE_LAMP.defaultBlockState().equals(CoverFrame.coverAt(level, pos)), "a lamp in beside power is " + CoverFrame.coverAt(level, pos));

                // Saved data that says a frame looks like a frame: it is kept, and never worn.
                CompoundTag cover = new CompoundTag();
                cover.put("state", net.minecraft.nbt.NbtUtils.writeBlockState(frame("light_cover_frame")));
                cover.put("item", new ItemStack(ModBlocks.COVER_FRAMES.get("light_cover_frame").block().get()).save(registries));
                CompoundTag saved = new CompoundTag();
                saved.put("cover", cover);
                at(level, pos).clearContent();
                at(level, pos).loadWithComponents(saved, registries);
                helper.assertTrue(at(level, pos).cover() == null && at(level, pos).saveWithoutMetadata(registries).getList("kept_covers", 10).contains(cover),
                        "told to look like a frame it looks like " + at(level, pos).cover());
                at(level, pos).clearContent();
            } finally {
                TestPlayers.remove(player);
                level.removeBlock(pos, false);
            }
            helper.succeed();
        });
    }

    /**
     * However else a frame comes and goes: one put here with its cover already in it shines, one put here bare in the state of a glass one
     * is no window, and one that another puts in a new shape (a schematicannon) drops its cover once.
     */
    @GameTest(template = "empty", timeoutTicks = 100)
    public static void aFrameOthersPutHereIsAsItsCoverSays(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1_768_000, 80, 0);
        TestAreas.inEntityTickingArea(helper, pos, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            var registries = level.registryAccess();
            BlockPos bare = pos.above();
            for (BlockPos p : List.of(pos, bare)) {
                level.removeBlock(p, false);
            }
            dropped(level, pos).forEach(net.minecraft.world.entity.Entity::discard);
            level.setBlock(pos, frame("cover_frame"), 3);
            at(level, pos).cover(Blocks.GLOWSTONE.defaultBlockState(), new ItemStack(Items.GLOWSTONE));
            CompoundTag saved = at(level, pos).saveWithFullMetadata(registries);
            at(level, pos).clearContent();
            level.removeBlock(pos, false);
            level.setBlock(pos, frame("cover_frame"), 3);
            level.setBlockEntity(net.minecraft.world.level.block.entity.BlockEntity.loadStatic(pos, level.getBlockState(pos), saved, registries));
            level.setBlock(bare, frame("cover_frame").setValue(CoverFrame.SEE_THROUGH, true), 3);
            helper.runAfterDelay(3, () -> {
                helper.assertTrue(level.getBlockState(pos).getLightEmission(level, pos) == 15, "put here in glowstone it gives light " + level.getBlockState(pos).getLightEmission(level, pos));
                helper.assertTrue(level.getBlockState(bare).equals(frame("cover_frame")), "bare, it is see-through: " + level.getBlockState(bare));
                level.setBlock(pos, ModBlocks.COVER_FRAMES.get("cover_frame").shaped().get().defaultBlockState(), 3);
                List<ItemEntity> left = dropped(level, pos);
                helper.assertTrue(left.size() == 1 && left.get(0).getItem().is(Items.GLOWSTONE) && left.get(0).getItem().getCount() == 1 && at(level, pos).cover() == null,
                        "in a new shape it looks like " + at(level, pos).cover() + ", and left " + left);
                left.forEach(net.minecraft.world.entity.Entity::discard);
                level.removeBlock(pos, false);
                level.removeBlock(bare, false);
                helper.succeed();
            });
        });
    }

    /** A print turned a quarter turns its covers with it; one that another mod refuses leaves nothing on the ground and is not paid for. */
    @GameTest(template = "empty", timeoutTicks = 100)
    public static void aTurnedPrintTurnsItsCoversAndARefusedOneGivesNone(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1_771_000, 80, 0);
        BlockPos anchor = pos.offset(4, 0, 0);
        TestAreas.inEntityTickingArea(helper, pos, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, anchor.getX() - 2.5, anchor.getY(), anchor.getZ() + 0.5);
            String owner = player.getGameProfile().getName();
            java.nio.file.Path path = com.voidreclaimer.blueprint.ShipBlueprints.folder(owner).resolve("covered_frame.nbt");
            try {
                level.setBlock(anchor, Blocks.AIR.defaultBlockState(), 3);
                dropped(level, anchor).forEach(net.minecraft.world.entity.Entity::discard);
                level.setBlock(pos, frame("cover_frame"), 3);
                at(level, pos).cover(Blocks.OAK_LOG.defaultBlockState().setValue(RotatedPillarBlock.AXIS, Direction.Axis.X), new ItemStack(Items.OAK_LOG));
                var template = new net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate();
                template.fillFromWorld(level, pos, new net.minecraft.core.Vec3i(1, 1, 1), false, Blocks.AIR);
                java.nio.file.Files.createDirectories(path.getParent());
                net.minecraft.nbt.NbtIo.writeCompressed(template.save(new CompoundTag()), path);
                at(level, pos).clearContent();
                level.removeBlock(pos, false);

                ItemStack schematic = SchematicPrintGameTests.deployedAt(level, path.getFileName().toString(), owner, anchor);
                schematic.set(com.simibubi.create.AllDataComponents.SCHEMATIC_ROTATION, net.minecraft.world.level.block.Rotation.CLOCKWISE_90);
                com.simibubi.create.content.schematics.SchematicInstances.clearHash(schematic);
                player.getInventory().clearContent();
                player.getInventory().setItem(9, schematic);
                player.getInventory().setItem(10, new ItemStack(ModBlocks.COVER_FRAMES.get("cover_frame").block().get()));
                player.getInventory().setItem(11, new ItemStack(Items.OAK_LOG));
                com.voidreclaimer.gametest.TestEventListeners.REFUSED_PLACES.add(anchor);
                com.voidreclaimer.nanite.SchematicPrint.use(player);
                helper.assertTrue(level.getBlockState(anchor).isAir() && dropped(level, anchor).isEmpty() && player.getInventory().countItem(Items.OAK_LOG) == 1,
                        "refused, a print left " + level.getBlockState(anchor) + " and " + dropped(level, anchor) + ", with " + player.getInventory().countItem(Items.OAK_LOG) + " logs in the pack");
                com.voidreclaimer.gametest.TestEventListeners.REFUSED_PLACES.remove(anchor);
                var printed = com.voidreclaimer.nanite.SchematicPrint.use(player);
                BlockState cover = CoverFrame.coverAt(level, anchor);
                helper.assertTrue(cover != null && cover.is(Blocks.OAK_LOG) && cover.getValue(RotatedPillarBlock.AXIS) == Direction.Axis.Z && player.getInventory().countItem(Items.OAK_LOG) == 0,
                        "a log along X printed a quarter turned (" + printed + ") lies " + cover + ", with " + player.getInventory().countItem(Items.OAK_LOG) + " logs left");
                at(level, anchor).clearContent();
            } catch (java.io.IOException e) {
                throw new IllegalStateException(e);
            } finally {
                com.voidreclaimer.gametest.TestEventListeners.REFUSED_PLACES.remove(anchor);
                level.removeBlock(anchor, false);
                try {
                    java.nio.file.Files.deleteIfExists(path);
                } catch (java.io.IOException e) {
                    VoidReclaimer.LOGGER.warn("Couldn't delete the test schematic {}", path, e);
                }
                TestPlayers.remove(player);
            }
            helper.succeed();
        });
    }
}
