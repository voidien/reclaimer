package com.voidreclaimer.gametest.ships;

import com.simibubi.create.AllBlocks;
import com.simibubi.create.AllItems;
import com.simibubi.create.content.contraptions.AssemblyException;
import com.simibubi.create.content.contraptions.StructureTransform;
import com.simibubi.create.content.contraptions.bearing.BearingContraption;
import com.simibubi.create.content.schematics.requirement.ItemRequirement;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.flight.FlightInput;
import com.voidreclaimer.gametest.TestAreas;
import com.voidreclaimer.gametest.TestPlayers;
import com.voidreclaimer.gametest.api.KeptItemsGameTests;
import com.voidreclaimer.hull.CarvedBlock;
import com.voidreclaimer.hull.CarvedBlockEntity;
import com.voidreclaimer.hull.Carving;
import com.voidreclaimer.registry.ModAttachments;
import com.voidreclaimer.registry.ModBlocks;
import com.voidreclaimer.registry.ModDataComponents;
import com.voidreclaimer.registry.ModItems;
import java.util.List;
import java.util.function.IntPredicate;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** The Carved Block (the owner's answers of 2026-12-22: 128 flat pieces, several blocks in one): that its pieces are kept, turned and given back as they are. */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public class CarvedBlockGameTests {
    private static final Carving PLACES = Carving.full(Direction.Axis.Y, Blocks.STONE.defaultBlockState());

    /** Thin up and down: stone in the lower north half, an oak log lying east to west in one piece of the top south-east corner, facing north. */
    static Carving stoneAndALog() {
        return Carving.empty(Direction.Axis.Y).with(half(0.5, 0.5), Blocks.STONE.defaultBlockState())
                .with(i -> i == Carving.PIECES - 1, Blocks.OAK_LOG.defaultBlockState().setValue(RotatedPillarBlock.AXIS, Direction.Axis.X));
    }

    private static IntPredicate half(double y, double z) {
        return i -> PLACES.place(i, Direction.Axis.Y) < y * Carving.DEEP && PLACES.place(i, Direction.Axis.Z) < z * Carving.WIDE;
    }

    static CarvedBlockEntity put(ServerLevel level, BlockPos pos, Carving carving) {
        level.setBlock(pos, CarvedBlock.of(ModBlocks.CARVED_BLOCK.get().defaultBlockState(), carving), 3);
        at(level, pos).carve(carving);
        return at(level, pos);
    }

    static CarvedBlockEntity at(ServerLevel level, BlockPos pos) {
        return (CarvedBlockEntity) level.getBlockEntity(pos);
    }

    private static List<ItemEntity> dropped(ServerLevel level, BlockPos pos) {
        return level.getEntitiesOfClass(ItemEntity.class, new AABB(pos).inflate(4));
    }

    private static void click(ServerPlayer player, BlockPos pos) {
        player.gameMode.useItemOn(player, player.serverLevel(), player.getMainHandItem(), InteractionHand.MAIN_HAND,
                new BlockHitResult(new Vec3(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ()), Direction.NORTH, pos, false));
    }

    /**
     * Broken, it is one item with every piece in it, which goes down again as it was, its front to the way the player looks; an item with no
     * pieces goes nowhere. A wrench turns it, a sneaking one takes it up. Two cut alike stack.
     */
    @GameTest(template = "empty", timeoutTicks = 100)
    public static void aCarvedBlocksItemHasItsPieces(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1_762_000, 80, 0);
        TestAreas.inEntityTickingArea(helper, pos, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() - 2.5);
            try {
                level.removeBlock(pos, false);
                dropped(level, pos).forEach(Entity::discard);
                Carving carving = stoneAndALog();
                put(level, pos, carving);
                helper.assertTrue(level.getBlockState(pos).getValue(CarvedBlock.HALVES) == carving.halves(), "its state is " + level.getBlockState(pos) + " for halves " + carving.halves());
                level.destroyBlock(pos, true);
                List<ItemEntity> left = dropped(level, pos);
                helper.assertTrue(left.size() == 1 && left.get(0).getItem().getCount() == 1 && carving.equals(left.get(0).getItem().get(ModDataComponents.CARVING.get())), "broken it left " + left);
                ItemStack item = left.get(0).getItem().copy();
                left.forEach(Entity::discard);

                // Down again on a block beside, looking east: its north side is to the east.
                level.setBlock(pos.south(), Blocks.STONE.defaultBlockState(), 3);
                player.setYRot(Direction.EAST.toYRot());
                player.setItemInHand(InteractionHand.MAIN_HAND, item);
                click(player, pos.south());
                helper.assertTrue(level.getBlockEntity(pos) instanceof CarvedBlockEntity down && carving.equals(down.carving()) && player.getMainHandItem().isEmpty(),
                        "set down it is " + level.getBlockState(pos) + ", and the hand holds " + player.getMainHandItem());
                helper.assertTrue(level.getBlockState(pos).getValue(CarvedBlock.FACING) == Direction.EAST && level.getBlockState(pos).getValue(CarvedBlock.HALVES) == carving.halves(),
                        "looking east it went down as " + level.getBlockState(pos));
                // What stood in the north half is in the east half: hit there, fly past on the west.
                AABB look = level.getBlockState(pos).getShape(level, pos).bounds();
                AABB bump = level.getBlockState(pos).getCollisionShape(level, pos).bounds();
                helper.assertTrue(bump.equals(new AABB(0.5, 0, 0, 1, 0.5, 1)) && look.equals(new AABB(0, 0, 0, 1, 1, 1)), "turned east its outline is " + look + ", and a ship bumps into " + bump);
                double west = level.getBlockState(pos).getCollisionShape(level, pos).max(Direction.Axis.Y, 0.25, 0.25); // z, then x
                double east = level.getBlockState(pos).getCollisionShape(level, pos).max(Direction.Axis.Y, 0.25, 0.75);
                helper.assertTrue(east == 0.5 && west < 0, "turned east it stands " + east + " high in the north-east and " + west + " in the north-west");

                player.setItemInHand(InteractionHand.MAIN_HAND, AllItems.WRENCH.asStack());
                click(player, pos);
                helper.assertTrue(level.getBlockState(pos).getValue(CarvedBlock.FACING) == Direction.SOUTH && carving.equals(at(level, pos).carving()), "a wrench left it " + level.getBlockState(pos));
                // As a flying body does it: Shift is its down thruster, and the game sees no sneak.
                player.setData(ModAttachments.FLIGHT_INPUT, FlightInput.of(false, false, false, false, false, true));
                click(player, pos);
                player.setData(ModAttachments.FLIGHT_INPUT, FlightInput.NONE);
                ItemStack back = player.getInventory().items.stream().filter(s -> s.is(ModItems.CARVED_BLOCK.get())).findFirst().orElse(ItemStack.EMPTY);
                helper.assertTrue(level.getBlockState(pos).isAir() && carving.equals(back.get(ModDataComponents.CARVING.get())), "a sneaking wrench gave " + back + " and left " + level.getBlockState(pos));

                ItemStack alike = new ItemStack(ModItems.CARVED_BLOCK.get());
                alike.set(ModDataComponents.CARVING.get(), Carving.empty(Direction.Axis.Y).with(i -> i == Carving.PIECES - 1, Blocks.OAK_LOG.defaultBlockState().setValue(RotatedPillarBlock.AXIS, Direction.Axis.X))
                        .with(half(0.5, 0.5), Blocks.STONE.defaultBlockState()));
                helper.assertTrue(ItemStack.isSameItemSameComponents(back, alike), "two cut alike in another order don't stack");

                player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModItems.CARVED_BLOCK.get()));
                click(player, pos.south());
                helper.assertTrue(level.getBlockState(pos).isAir(), "an item with no pieces went down as " + level.getBlockState(pos));

                player.getAbilities().mayBuild = false;
                put(level, pos, carving);
                player.setItemInHand(InteractionHand.MAIN_HAND, AllItems.WRENCH.asStack());
                click(player, pos);
                // The wrench itself stops that click; another mod's tool that asks the block does not.
                var asked = ((CarvedBlock) level.getBlockState(pos).getBlock()).onWrenched(level.getBlockState(pos), new net.minecraft.world.item.context.UseOnContext(player, InteractionHand.MAIN_HAND,
                        new BlockHitResult(Vec3.atCenterOf(pos), Direction.NORTH, pos, false)));
                helper.assertTrue(!asked.consumesAction() && level.getBlockState(pos).getValue(CarvedBlock.FACING) == Direction.NORTH, "a player who may not build turned it");
            } finally {
                TestPlayers.remove(player);
                level.removeBlock(pos, false);
                level.removeBlock(pos.south(), false);
            }
            helper.succeed();
        });
    }

    /** Its brightest pieces light it, glass and all let light through, and with its last piece gone it is gone; a client is told of each. */
    @GameTest(template = "empty", timeoutTicks = 100)
    public static void aCarvedBlockShinesAsItsPiecesDo(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1_764_000, 80, 0);
        TestAreas.inEntityTickingArea(helper, pos, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            var registries = level.registryAccess();
            Carving glow = stoneAndALog().with(i -> i == Carving.PIECES - 2, Blocks.GLOWSTONE.defaultBlockState());
            CarvedBlockEntity carved = put(level, pos, glow);
            helper.assertTrue(level.getBlockState(pos).getLightEmission(level, pos) == 15, "with a piece of glowstone it gives light " + level.getBlockState(pos).getLightEmission(level, pos));
            helper.assertTrue(!level.getBlockState(pos).isSolidRender(level, pos) && level.getBlockState(pos).propagatesSkylightDown(level, pos), "it blocks the light");
            CarvedBlockEntity client = new CarvedBlockEntity(pos, level.getBlockState(pos));
            client.onDataPacket(null, net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket.create(carved), registries);
            helper.assertTrue(glow.equals(client.carving()), "a client is told of " + client.carving());
            // Put here with its pieces already in it, as a structure is.
            CompoundTag saved = carved.saveWithFullMetadata(registries);
            level.removeBlock(pos, false);
            helper.assertTrue(level.getBlockState(pos).getLightEmission(level, pos) == 0, "gone, its place still shines");
            level.setBlock(pos, CarvedBlock.of(ModBlocks.CARVED_BLOCK.get().defaultBlockState(), glow), 3);
            level.setBlockEntity(BlockEntity.loadStatic(pos, level.getBlockState(pos), saved, registries));
            helper.runAfterDelay(3, () -> {
                helper.assertTrue(level.getBlockState(pos).getLightEmission(level, pos) == 15 && glow.equals(at(level, pos).carving()),
                        "put here with its pieces it gives light " + level.getBlockState(pos).getLightEmission(level, pos));
                at(level, pos).carve(stoneAndALog());
                helper.assertTrue(level.getBlockState(pos).getLightEmission(level, pos) == 0, "with its glowstone cut out it still shines");
                at(level, pos).carve(at(level, pos).carving().with(i -> true, null));
                helper.assertTrue(level.getBlockState(pos).isAir(), "with no piece left it is " + level.getBlockState(pos));
                helper.succeed();
            });
        });
    }

    /**
     * Pieces of a mod that is gone are kept, shown as plain ones, through a save and through the block's item, and can't be printed; a saved
     * carving that can't be read at all is saved again as it was. A print asks for a block of each kind for every 128 pieces, or part of them.
     */
    @GameTest(template = "empty", timeoutTicks = 100)
    public static void aGoneModsPiecesAreKeptAndAPrintPaysForWholeBlocks(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1_766_000, 80, 0);
        TestAreas.inEntityTickingArea(helper, pos, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            var registries = level.registryAccess();
            CarvedBlockEntity carved = put(level, pos, stoneAndALog());
            List<ItemRequirement.StackRequirement> needs = ItemRequirement.of(level.getBlockState(pos), carved).getRequiredItems();
            helper.assertTrue(needs.size() == 2 && needs.stream().allMatch(n -> n.stack.getCount() == 1) && needs.stream().anyMatch(n -> n.stack.is(Items.STONE))
                    && needs.stream().anyMatch(n -> n.stack.is(Items.OAK_LOG)), "a print asks for " + needs.stream().map(n -> n.stack).toList());
            // Logs lying two ways are one kind of block to pay for.
            put(level, pos, Carving.full(Direction.Axis.Y, Blocks.OAK_LOG.defaultBlockState()).with(i -> i < 64, Blocks.OAK_LOG.defaultBlockState().setValue(RotatedPillarBlock.AXIS, Direction.Axis.X)));
            needs = ItemRequirement.of(level.getBlockState(pos), at(level, pos)).getRequiredItems();
            helper.assertTrue(needs.size() == 1 && needs.get(0).stack.is(Items.OAK_LOG) && needs.get(0).stack.getCount() == 1, "logs both ways ask for " + needs.stream().map(n -> n.stack).toList());

            helper.assertTrue(ItemRequirement.of(level.getBlockState(pos), null).isInvalid(), "with no pieces known one is put down for nothing");

            carved = put(level, pos, stoneAndALog());
            CompoundTag saved = carved.saveWithoutMetadata(registries);
            // Saved before its log had the way it lies (as after an update that gave a block a property): one kind of piece with a log cut now.
            CompoundTag older = saved.copy();
            older.getCompound("carving").getList("materials", 10).forEach(material -> ((CompoundTag) material).getCompound("Properties").remove("axis"));
            carved.loadWithComponents(older, registries);
            Carving upright = carved.carving().with(i -> i == Carving.PIECES - 2, Blocks.OAK_LOG.defaultBlockState());
            helper.assertTrue(upright.materials().size() == 2 && upright.count() == 34, "a log saved without the way it lies is not one of today's: " + upright);
            carved.loadWithComponents(saved, registries);
            saved.getCompound("carving").getList("materials", 10).getCompound(0).putString("Name", "gone_mod:marble");
            carved.loadWithComponents(saved, registries);
            helper.assertTrue(carved.carving() != null && carved.carving().count() == 33 && carved.carving().at(0).state() == null, "with a gone mod's block it is " + carved.carving());
            helper.assertTrue(saved.equals(carved.saveWithoutMetadata(registries)), "saved again it is " + carved.saveWithoutMetadata(registries));
            helper.assertTrue(ItemRequirement.of(level.getBlockState(pos), carved).isInvalid(), "a gone mod's block can be printed");
            List<ItemStack> drops = Block.getDrops(level.getBlockState(pos), level, pos, carved);
            Carving carried = drops.size() == 1 ? drops.get(0).get(ModDataComponents.CARVING.get()) : null;
            helper.assertTrue(carved.carving().equals(carried), "it drops " + drops);
            // The item through a save and to a client.
            var ops = registries.createSerializationContext(NbtOps.INSTANCE);
            ItemStack read = ItemStack.CODEC.parse(ops, ItemStack.CODEC.encodeStart(ops, drops.get(0)).getOrThrow()).getOrThrow();
            var buffer = new net.minecraft.network.RegistryFriendlyByteBuf(io.netty.buffer.Unpooled.buffer(), registries, net.neoforged.neoforge.network.connection.ConnectionType.NEOFORGE);
            ItemStack.STREAM_CODEC.encode(buffer, drops.get(0));
            helper.assertTrue(carried.equals(read.get(ModDataComponents.CARVING.get())) && carried.equals(ItemStack.STREAM_CODEC.decode(buffer).get(ModDataComponents.CARVING.get())),
                    "its item, saved and sent, is " + read);

            // A block that looks like what it holds is no piece, or it would ask itself what it looks like, without end.
            for (Block block : List.of(ModBlocks.CARVED_BLOCK.get(), ModBlocks.COVER_FRAMES.get("cover_frame").block().get())) {
                CompoundTag loop = saved.copy();
                loop.getCompound("carving").getList("materials", 10).set(0, net.minecraft.nbt.NbtUtils.writeBlockState(block.defaultBlockState()));
                carved.loadWithComponents(loop, registries);
                helper.assertTrue(carved.carving().at(0).state() == null, "a piece of " + block + " is read as one");
            }
            CompoundTag broken = saved.copy();
            broken.getCompound("carving").putByteArray("pieces", new byte[] {1, 2, 3});
            carved.loadWithComponents(broken, registries);
            helper.assertTrue(carved.carving() == null && broken.equals(carved.saveWithoutMetadata(registries)), "a carving it can't read is saved as " + carved.saveWithoutMetadata(registries));
            // Broken and put down again it has them as they were saved; read again, as when its mod is back, they are pieces.
            drops = Block.getDrops(level.getBlockState(pos), level, pos, carved);
            helper.assertTrue(drops.size() == 1 && !drops.get(0).has(ModDataComponents.CARVING.get()), "with pieces it can't read it drops " + drops);
            level.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
            level.setBlock(pos.below(), Blocks.STONE.defaultBlockState(), 3);
            var up = new net.minecraft.world.phys.BlockHitResult(net.minecraft.world.phys.Vec3.atCenterOf(pos), Direction.UP, pos.below(), false);
            var down = new net.minecraft.world.item.context.BlockPlaceContext(level, null, net.minecraft.world.InteractionHand.MAIN_HAND, drops.get(0).copy(), up);
            ((net.minecraft.world.item.BlockItem) drops.get(0).getItem()).place(down);
            helper.assertTrue(level.getBlockEntity(pos) instanceof CarvedBlockEntity back && back.carving() == null
                    && broken.get("carving").equals(back.saveWithoutMetadata(registries).get("carving")), "put down again it is " + level.getBlockState(pos)
                    + (level.getBlockEntity(pos) == null ? "" : level.getBlockEntity(pos).saveWithoutMetadata(registries)));
            ItemStack mended = drops.get(0).copy();
            CompoundTag healed = new CompoundTag();
            var list = new net.minecraft.nbt.ListTag();
            list.add(saved.getCompound("carving").copy());
            healed.put("carving", list);
            mended.set(ModDataComponents.KEPT_UNREAD.get(), net.minecraft.world.item.component.CustomData.of(healed));
            carved = at(level, pos);
            carved.applyComponentsFromItemStack(mended);
            helper.assertTrue(carved.carving() == null, "a block that keeps pieces it can't read took others from an item");
            level.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
            ((net.minecraft.world.item.BlockItem) mended.getItem()).place(new net.minecraft.world.item.context.BlockPlaceContext(level, null, net.minecraft.world.InteractionHand.MAIN_HAND, mended, up));
            carved = at(level, pos);
            helper.assertTrue(carved.carving() != null && carved.carving().count() == 33, "pieces that can be read again are " + carved.carving());
            level.setBlock(pos.below(), Blocks.AIR.defaultBlockState(), 3);
            CompoundTag none = saved.copy();
            none.getCompound("carving").putByteArray("pieces", new byte[Carving.PIECES]);
            carved.loadWithComponents(none, registries);
            helper.assertTrue(carved.carving() == null && none.equals(carved.saveWithoutMetadata(registries)), "a carving with no pieces is read as " + carved.carving()
                    + " and saved as " + carved.saveWithoutMetadata(registries));
            CompoundTag past = saved.copy();
            byte[] pieces = past.getCompound("carving").getByteArray("pieces").clone();
            pieces[5] = 9;
            past.getCompound("carving").putByteArray("pieces", pieces);
            carved.loadWithComponents(past, registries);
            helper.assertTrue(carved.carving() == null, "a piece of a block it does not list is read as " + carved.carving());
            level.removeBlock(pos, false);
            helper.succeed();
        });
    }

    /**
     * On a contraption that stops turned, each piece is where the turn takes it, with its block turned too: about the vertical by the block's
     * state, tipped over or mirrored by the pieces themselves, whichever way they were thin.
     */
    @GameTest(template = "empty", timeoutTicks = 100)
    public static void aBearingTurnsThePiecesWithTheBlock(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1_769_000, 80, 0);
        TestAreas.inLoadedArea(helper, pos, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            BlockPos bearing = pos.below();
            Vec3 middle = new Vec3(0.5, 0.5, 0.5);
            for (Direction.Axis thin : new Direction.Axis[] {Direction.Axis.Y, Direction.Axis.Z}) {
                Carving places = Carving.empty(thin);
                Carving carving = places.with(i -> places.pieceAt(0.1, 0.3, 0.6) == i, Blocks.GOLD_BLOCK.defaultBlockState())
                        .with(i -> places.pieceAt(0.9, 0.9, 0.1) == i, Blocks.OAK_LOG.defaultBlockState().setValue(RotatedPillarBlock.AXIS, Direction.Axis.X));
                for (Direction facing : new Direction[] {Direction.NORTH, Direction.EAST, Direction.SOUTH}) {
                    for (Direction.Axis about : Direction.Axis.values()) {
                        for (int way = 0; way < 4; way++) {
                            Rotation turn = way % 2 == 0 ? Rotation.CLOCKWISE_90 : Rotation.CLOCKWISE_180;
                            Mirror mirror = way < 2 ? Mirror.NONE : Mirror.LEFT_RIGHT;
                            String what = "thin along " + thin + ", facing " + facing + ", mirrored " + mirror + ", turned " + turn + " about " + about;
                            level.setBlock(bearing, Blocks.AIR.defaultBlockState(), 3);
                            level.setBlock(bearing, AllBlocks.MECHANICAL_BEARING.getDefaultState().setValue(BlockStateProperties.FACING, Direction.UP), 3);
                            level.setBlock(pos, CarvedBlock.of(ModBlocks.CARVED_BLOCK.get().defaultBlockState(), carving).setValue(CarvedBlock.FACING, facing), 3);
                            at(level, pos).carve(carving);
                            Vec3 gold = shown(level, pos, Blocks.GOLD_BLOCK).middle();
                            Vec3 log = shown(level, pos, Blocks.OAK_LOG).middle();
                            Direction.Axis lies = shown(level, pos, Blocks.OAK_LOG).state().getValue(RotatedPillarBlock.AXIS);
                            BearingContraption contraption = new BearingContraption(false, Direction.UP);
                            try {
                                helper.assertTrue(contraption.assemble(level, bearing), "the bearing took nothing up");
                            } catch (AssemblyException e) {
                                helper.fail("the bearing could not take it up: " + e.getMessage());
                            }
                            contraption.removeBlocksFromWorld(level, BlockPos.ZERO);
                            contraption.getStorage().initialize();
                            StructureTransform transform = new StructureTransform(contraption.anchor, about, turn, mirror);
                            contraption.addBlocksToWorld(level, transform);
                            helper.assertTrue(level.getBlockEntity(pos) instanceof CarvedBlockEntity back && back.carving() != null && back.carving().count() == 2, what + ": it did not come back whole");
                            Vec3 goldNow = transform.applyWithoutOffsetUncentered(gold.subtract(middle)).add(middle);
                            Vec3 logNow = transform.applyWithoutOffsetUncentered(log.subtract(middle)).add(middle);
                            helper.assertTrue(goldNow.distanceTo(shown(level, pos, Blocks.GOLD_BLOCK).middle()) < 1e-6 && logNow.distanceTo(shown(level, pos, Blocks.OAK_LOG).middle()) < 1e-6,
                                    what + ": the gold went from " + gold + " to " + shown(level, pos, Blocks.GOLD_BLOCK).middle() + ", not " + goldNow);
                            Direction.Axis liesNow = Direction.getNearest(transform.applyWithoutOffsetUncentered(Vec3.atLowerCornerOf(Direction.get(Direction.AxisDirection.POSITIVE, lies).getNormal()))).getAxis();
                            helper.assertTrue(shown(level, pos, Blocks.OAK_LOG).state().getValue(RotatedPillarBlock.AXIS) == liesNow, what + ": the log lay along " + lies + " and lies along "
                                    + shown(level, pos, Blocks.OAK_LOG).state().getValue(RotatedPillarBlock.AXIS) + ", not " + liesNow);
                            helper.assertTrue(level.getBlockState(pos).getValue(CarvedBlock.HALVES) == at(level, pos).carving().halves(), what + ": its state is " + level.getBlockState(pos));
                        }
                    }
                }
            }
            level.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
            level.setBlock(bearing, Blocks.AIR.defaultBlockState(), 3);
            helper.succeed();
        });
    }

    /** What a contraption can't set down where it stops, as at bedrock (it breaks any other block to make room), drops with what it held, once: a carved block's pieces, a frame's cover, also one it can't read. */
    @GameTest(template = "empty", timeoutTicks = 100)
    public static void whatABearingHasNoRoomForDropsWhole(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1_889_000, 80, 0);
        TestAreas.inLoadedArea(helper, pos, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            BlockPos bearing = pos.below();
            BlockState frame = ModBlocks.COVER_FRAMES.values().iterator().next().block().get().defaultBlockState();
            Carving carving = stoneAndALog();
            ItemStack named = new ItemStack(Items.STONE);
            named.set(DataComponents.CUSTOM_NAME, Component.literal("keepsake"));
            for (String what : new String[] {"a carved block", "a covered frame", "a frame whose cover left its item", "a frame with a gone mod's cover"}) {
                level.setBlock(bearing, AllBlocks.MECHANICAL_BEARING.getDefaultState().setValue(BlockStateProperties.FACING, Direction.UP), 3);
                if (what.equals("a carved block")) {
                    put(level, pos, carving);
                } else {
                    level.setBlock(pos, frame, 3);
                    CompoundTag cover = new CompoundTag();
                    cover.put("state", NbtUtils.writeBlockState(Blocks.STONE.defaultBlockState()));
                    cover.put("item", named.save(level.registryAccess()));
                    if (what.startsWith("a frame")) {
                        cover.getCompound("state").putString("Name", "gone_mod:marble");
                    }
                    if (what.endsWith("mod's cover")) {
                        cover.put("item", KeptItemsGameTests.gone("gone_mod:marble"));
                    }
                    CompoundTag saved = new CompoundTag();
                    saved.put("cover", cover);
                    level.getBlockEntity(pos).loadWithComponents(saved, level.registryAccess());
                }
                BearingContraption contraption = new BearingContraption(false, Direction.UP);
                try {
                    helper.assertTrue(contraption.assemble(level, bearing), "the bearing took nothing up");
                } catch (AssemblyException e) {
                    helper.fail("the bearing could not take it up: " + e.getMessage());
                }
                contraption.removeBlocksFromWorld(level, BlockPos.ZERO);
                contraption.getStorage().initialize();
                helper.assertTrue(dropped(level, pos).isEmpty(), what + " dropped " + dropped(level, pos) + " as it was taken up");
                level.setBlock(pos, Blocks.BEDROCK.defaultBlockState(), 3);
                contraption.addBlocksToWorld(level, new StructureTransform(contraption.anchor, Direction.Axis.Y, Rotation.NONE, Mirror.NONE));
                helper.assertTrue(level.getBlockState(pos).is(Blocks.BEDROCK), what + " took the place of the bedrock");
                List<ItemStack> fell = dropped(level, pos).stream().map(ItemEntity::getItem).toList();
                switch (what) {
                    case "a carved block" -> helper.assertTrue(fell.size() == 1 && fell.get(0).getCount() == 1 && carving.equals(fell.get(0).get(ModDataComponents.CARVING.get())),
                            what + " dropped as " + fell);
                    case "a covered frame", "a frame whose cover left its item" -> helper.assertTrue(fell.size() == 2 && fell.stream().filter(s -> ItemStack.matches(s, named)).count() == 1
                            && fell.stream().filter(s -> s.is(frame.getBlock().asItem()) && s.getCount() == 1).count() == 1, what + " dropped as " + fell);
                    default -> helper.assertTrue(fell.size() == 1 && fell.get(0).is(frame.getBlock().asItem())
                            && fell.get(0).has(ModDataComponents.KEPT_UNREAD.get()), what + " dropped as " + fell);
                }
                dropped(level, pos).forEach(Entity::discard);
                level.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
                level.setBlock(bearing, Blocks.AIR.defaultBlockState(), 3);
            }
            helper.succeed();
        });
    }

    /** Printed from a schematic that is turned, mirrored or both, its pieces go where Create takes the block's place, as on a contraption. */
    @GameTest(template = "empty", timeoutTicks = 100)
    public static void aSchematicTurnsThePiecesWithTheBlock(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1_780_000, 80, 0);
        TestAreas.inLoadedArea(helper, pos, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            Vec3 middle = new Vec3(0.5, 0.5, 0.5);
            for (Direction.Axis thin : new Direction.Axis[] {Direction.Axis.Y, Direction.Axis.Z}) {
                Carving places = Carving.empty(thin);
                Carving carving = places.with(i -> places.pieceAt(0.1, 0.3, 0.6) == i, Blocks.GOLD_BLOCK.defaultBlockState())
                        .with(i -> places.pieceAt(0.9, 0.9, 0.1) == i, Blocks.OAK_LOG.defaultBlockState());
                for (Direction facing : Direction.Plane.HORIZONTAL) {
                    level.setBlock(pos, CarvedBlock.of(ModBlocks.CARVED_BLOCK.get().defaultBlockState(), carving).setValue(CarvedBlock.FACING, facing), 3);
                    at(level, pos).carve(carving);
                    Vec3 gold = shown(level, pos, Blocks.GOLD_BLOCK).middle();
                    Vec3 log = shown(level, pos, Blocks.OAK_LOG).middle();
                    var cut = new net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate();
                    cut.fillFromWorld(level, pos, new net.minecraft.core.Vec3i(1, 1, 1), false, Blocks.AIR);
                    for (Rotation turn : Rotation.values()) {
                        for (Mirror mirror : Mirror.values()) {
                            // As Create loads a schematic (SchematicInstances): placed in a level of its own, then every block entity told of the turn.
                            var plan = new net.createmod.catnip.levelWrappers.SchematicLevel(pos, level);
                            var settings = new net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings().setRotation(turn).setMirror(mirror);
                            cut.placeInWorld(plan, pos, pos, settings, plan.getRandom(), Block.UPDATE_CLIENTS);
                            StructureTransform transform = new StructureTransform(settings.getRotationPivot(), Direction.Axis.Y, turn, mirror);
                            plan.getBlockEntities().forEach(transform::apply);
                            String what = "thin along " + thin + ", facing " + facing + ", mirrored " + mirror + ", turned " + turn;
                            Vec3 goldNow = transform.applyWithoutOffsetUncentered(gold.subtract(middle)).add(middle);
                            Vec3 logNow = transform.applyWithoutOffsetUncentered(log.subtract(middle)).add(middle);
                            helper.assertTrue(goldNow.distanceTo(shown(plan, pos, Blocks.GOLD_BLOCK).middle()) < 1e-6 && logNow.distanceTo(shown(plan, pos, Blocks.OAK_LOG).middle()) < 1e-6,
                                    what + ": the gold went from " + gold + " to " + shown(plan, pos, Blocks.GOLD_BLOCK).middle() + ", not " + goldNow);
                            helper.assertTrue(plan.getBlockState(pos).getValue(CarvedBlock.HALVES) == ((CarvedBlockEntity) plan.getBlockEntity(pos)).carving().halves(), what + ": its state is " + plan.getBlockState(pos));
                        }
                    }
                }
            }
            level.removeBlock(pos, false);
            helper.succeed();
        });
    }

    /** Where the one piece of a block is in the world, and how that block lies there. */
    private record Shown(BlockState state, Vec3 middle) {}

    private static Shown shown(net.minecraft.world.level.BlockGetter level, BlockPos pos, Block of) {
        CarvedBlockEntity carved = (CarvedBlockEntity) level.getBlockEntity(pos);
        Direction facing = level.getBlockState(pos).getValue(CarvedBlock.FACING);
        Carving only = carved.carving().with(i -> carved.carving().at(i) != null && !carved.carving().at(i).state().is(of), null);
        Vec3 middle = only.shape().bounds().getCenter();
        return new Shown(only.materials().get(0).state().rotate(com.voidreclaimer.hull.Turns.to(facing)), com.voidreclaimer.hull.Turns.turn(middle, com.voidreclaimer.hull.Turns.to(facing)));
    }
}
