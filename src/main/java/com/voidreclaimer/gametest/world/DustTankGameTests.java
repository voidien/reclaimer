package com.voidreclaimer.gametest.world;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.api.dust.DustSource;
import com.voidreclaimer.api.dust.DustSources;
import com.voidreclaimer.dust.DustData;
import com.voidreclaimer.dust.DustKinds;
import com.voidreclaimer.dust.DustSpill;
import com.voidreclaimer.dust.DustSpills;
import com.voidreclaimer.dust.DustTankBlockEntity;
import com.voidreclaimer.gametest.HeldDecks;
import com.voidreclaimer.gametest.TestAreas;
import com.voidreclaimer.gametest.TestEventListeners;
import com.voidreclaimer.gametest.TestPlayers;
import com.voidreclaimer.registry.ModAttachments;
import com.voidreclaimer.registry.ModBlocks;
import com.voidreclaimer.registry.ModDataComponents;
import com.voidreclaimer.registry.ModItems;
import java.util.List;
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
import org.joml.Quaterniond;

/** The Dust Tank: a body stores its dust there and takes it back by hand, a Fabricator draws on it, and broken, it spills its dust for a body to gather. */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public class DustTankGameTests {
    /** A kind no mod here knows: the tank keeps it as it was given. */
    private static final ResourceLocation UNKNOWN = ResourceLocation.fromNamespaceAndPath("gone_mod", "plasma");

    /** A plain click stores all of the body's dust; a sneaking click takes it back, as much as the body's reserve has room for. */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aBodyStoresItsDustAndTakesItBack(GameTestHelper helper) {
        BlockPos pos = new BlockPos(287_000, 80, 0);
        TestAreas.inLoadedArea(helper, pos, 2, () -> {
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
        TestAreas.inLoadedArea(helper, pos, 2, () -> {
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

    /**
     * Broken, the tank spills its dust where it stood, a kind no mod knows too, and its item keeps none, so it stacks with a new one. An
     * empty tank spills nothing, nor does one a command replaces; an item from before tanks spilled still brings its dust back.
     */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aBrokenTankSpillsItsDust(GameTestHelper helper) {
        BlockPos pos = new BlockPos(289_000, 80, 0);
        Vec3 middle = Vec3.atCenterOf(pos);
        ServerLevel level = TestPlayers.deepSpace(helper);
        TestAreas.inEntityTickingArea(helper, level, pos, 1, () -> {
            try {
                DustTankBlockEntity tank = placeTank(level, pos);
                Map<ResourceLocation, Float> held = Map.of(DustKinds.METALLIC, 70f, DustKinds.ICE, 12.5f, UNKNOWN, 3f);
                helper.assertTrue(tank.dustSource().give(held, false), "the tank took no dust");
                // Through the path an explosion or a drill takes too: the loot is made before the block goes.
                ItemStack dropped = breakAndPickUp(level, pos);
                helper.assertTrue(!dropped.isEmpty() && !dropped.has(ModDataComponents.HELD_DUST.get())
                        && ItemStack.isSameItemSameComponents(dropped, new ItemStack(ModItems.DUST_TANK.get())), "the broken tank's item kept its dust: " + dropped.getComponents());
                List<DustSpill> here = spillsAt(level, middle);
                helper.assertTrue(here.size() == 1 && here.get(0).centre().equals(middle) && here.get(0).dust().amounts().equals(new DustData(held).amounts()),
                        "the tank spilled " + here);

                // Away from the puff, where an empty spill would be a row of its own.
                placeTank(level, pos.east(8));
                breakAndPickUp(level, pos.east(8));
                helper.assertTrue(spillsAt(level, middle.add(8, 0, 0)).isEmpty(), "breaking an empty tank spilled " + spillsAt(level, middle.add(8, 0, 0)));

                placeTank(level, pos).dustSource().give(Map.of(DustKinds.SILICATE, 5f), false);
                var server = level.getServer();
                server.getCommands().performPrefixedCommand(server.createCommandSourceStack().withLevel(level).withPermission(4).withSuppressedOutput(),
                        "setblock " + pos.getX() + " " + pos.getY() + " " + pos.getZ() + " minecraft:air");
                helper.assertTrue(level.getBlockState(pos).isAir(), "the command left the tank");
                helper.assertTrue(spillsAt(level, middle).get(0).dust().get(DustKinds.SILICATE) == 0f, "a tank a command replaced spilled: " + spillsAt(level, middle));

                // A Create contraption takes its blocks as a piston moves them (Contraption.removeBlocksFromWorld, flags 122): the tank goes along whole.
                placeTank(level, pos).dustSource().give(Map.of(DustKinds.SILICATE, 7f), false);
                level.setBlock(pos, Blocks.AIR.defaultBlockState(), net.minecraft.world.level.block.Block.UPDATE_MOVE_BY_PISTON | net.minecraft.world.level.block.Block.UPDATE_ALL);
                helper.assertTrue(spillsAt(level, middle).get(0).dust().get(DustKinds.SILICATE) == 0f, "a tank a contraption took spilled: " + spillsAt(level, middle));

                ItemStack old = new ItemStack(ModItems.DUST_TANK.get());
                old.set(ModDataComponents.HELD_DUST.get(), new DustData(held));
                DustTankBlockEntity again = placeTank(level, pos);
                again.applyComponentsFromItemStack(old);
                helper.assertTrue(again.held().amounts().equals(new DustData(held).amounts()), "placed from an item that kept its dust it holds " + again.held().amounts());
                again.dustSource().take(again.held().amounts(), false);
                helper.succeed();
            } finally {
                level.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
                level.setBlock(pos.east(8), Blocks.AIR.defaultBlockState(), 3);
                DustSpills.forget(level, middle);
                DustSpills.forget(level, middle.add(8, 0, 0));
            }
        });
    }

    /**
     * Whoever breaks a tank that spills is told how much in the action bar, so dust broken out by accident is known to be there still
     * ({@code n1115d-spill-shows}); breaking an empty tank says nothing.
     */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void whoeverBreaksASpillingTankIsTold(GameTestHelper helper) {
        BlockPos pos = new BlockPos(289_400, 80, 0);
        Vec3 middle = Vec3.atCenterOf(pos);
        ServerLevel level = TestPlayers.deepSpace(helper);
        TestAreas.inEntityTickingArea(helper, level, pos, 1, () -> {
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, pos.getX() + 0.5, pos.getY() + 1.5, pos.getZ() + 2.5);
            List<net.minecraft.network.protocol.Packet<?>> said = TestPlayers.recordPackets(player, net.minecraft.network.protocol.game.ClientboundSystemChatPacket.class);
            try {
                placeTank(level, pos).dustSource().give(Map.of(DustKinds.METALLIC, 70f, DustKinds.ICE, 10f), false);
                helper.assertTrue(player.gameMode.destroyBlock(pos), "the player could not break the tank");
                helper.assertTrue(spillsAt(level, middle).size() == 1, "the tank the player broke spilled " + spillsAt(level, middle));
                helper.assertTrue(said.size() == 1 && said.get(0) instanceof net.minecraft.network.protocol.game.ClientboundSystemChatPacket line && line.overlay()
                        && line.content().getContents() instanceof net.minecraft.network.chat.contents.TranslatableContents told
                        && told.getKey().equals("message.void_reclaimer.dust_tank.spilled")
                        && told.getArgs().length == 1 && com.voidreclaimer.dust.DustTransfer.shown(80f).equals(told.getArgs()[0]),
                        "the player who broke a tank of 80 dust was told " + said);
                said.clear();
                placeTank(level, pos);
                helper.assertTrue(player.gameMode.destroyBlock(pos), "the player could not break the empty tank");
                helper.assertTrue(said.isEmpty(), "breaking an empty tank told the player " + said);
                helper.succeed();
            } finally {
                TestPlayers.stopRecording(player);
                TestPlayers.remove(player);
                level.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
                level.getEntitiesOfClass(ItemEntity.class, new AABB(pos).inflate(4)).forEach(ItemEntity::discard);
                DustSpills.forget(level, middle);
            }
        });
    }

    /**
     * A body inside a spill gathers it: dust in the body is dust gone from the spill, kinds no mod knows stay, a full reserve takes no more,
     * a body outside gets none and none of it counts toward a milestone. Gathered whole, the row goes once the player's file is saved.
     */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aBodyGathersASpill(GameTestHelper helper) {
        BlockPos pos = new BlockPos(288_200, 80, 0);
        Vec3 middle = Vec3.atCenterOf(pos);
        TestAreas.inLoadedArea(helper, pos, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, middle.x, middle.y, middle.z);
            try {
                player.addTag(TestEventListeners.NO_DUST);
                player.setPos(middle.x, middle.y - player.getBbHeight() / 2.0, middle.z);
                player.setData(ModAttachments.DUST, DustData.EMPTY);
                DustData ledger = player.getData(ModAttachments.DUST_COLLECTED);
                DustSpills.spill(level, pos, middle, new DustData(Map.of(DustKinds.METALLIC, 100f, UNKNOWN, 2f)));
                for (int i = 0; i < 4; i++) {
                    player.doTick();
                }
                float body = player.getData(ModAttachments.DUST).get(DustKinds.METALLIC);
                DustSpill spill = spillsAt(level, middle).get(0);
                helper.assertTrue(body > 0f && Math.abs(body + spill.dust().get(DustKinds.METALLIC) - 100f) < 1.0E-3f,
                        "the body has " + body + " Metallic and the spill " + spill.dust().amounts() + ", of 100");
                helper.assertTrue(spill.dust().get(UNKNOWN) == 2f && player.getData(ModAttachments.DUST).get(UNKNOWN) == 0f, "a kind no mod knows was gathered");
                helper.assertTrue(player.getData(ModAttachments.DUST_COLLECTED).equals(ledger), "gathering a spill counted toward milestones: " + player.getData(ModAttachments.DUST_COLLECTED).amounts());

                float reserve = DustData.capacity(player);
                player.setData(ModAttachments.DUST, DustData.of(reserve, 0f, 0f, 0f));
                float left = spill.dust().get(DustKinds.METALLIC);
                player.doTick();
                helper.assertTrue(spillsAt(level, middle).get(0).dust().get(DustKinds.METALLIC) == left, "a full reserve took dust from the spill");

                player.setData(ModAttachments.DUST, DustData.EMPTY);
                player.setPos(middle.x + DustSpills.radius() + 1.0, middle.y - player.getBbHeight() / 2.0, middle.z);
                player.doTick();
                helper.assertTrue(player.getData(ModAttachments.DUST).total() == 0f, "a body outside the spill gathered " + player.getData(ModAttachments.DUST).amounts());

                // Two puffs that overlap: the first holds only a kind no mod knows, and the body between them gathers from the second.
                DustSpills.forget(level, middle);
                Vec3 second = middle.add(4, 0, 0);
                DustSpills.spill(level, pos, middle, new DustData(Map.of(UNKNOWN, 2f)));
                DustSpills.spill(level, pos.east(4), second, new DustData(Map.of(DustKinds.ICE, 10f)));
                player.setPos(middle.x + 2.0, middle.y - player.getBbHeight() / 2.0, middle.z);
                player.doTick();
                helper.assertTrue(player.getData(ModAttachments.DUST).get(DustKinds.ICE) > 0f, "a puff of a kind no mod knows kept the body from the one overlapping it");
                DustSpills.forget(level, second);
                player.setData(ModAttachments.DUST, DustData.EMPTY);

                DustSpills.forget(level, middle);
                DustSpills.spill(level, pos, middle, new DustData(Map.of(DustKinds.SILICATE, 0.3f)));
                player.setPos(middle.x, middle.y - player.getBbHeight() / 2.0, middle.z);
                for (int i = 0; i < 20 && !spillsAt(level, middle).get(0).empty(); i++) {
                    player.doTick();
                }
                helper.assertTrue(Math.abs(player.getData(ModAttachments.DUST).get(DustKinds.SILICATE) - 0.3f) < 1.0E-5f, "the body gathered " + player.getData(ModAttachments.DUST).amounts() + " of 0.3");
                helper.assertTrue(spillsAt(level, middle).size() == 1, "the gathered spill's row went before the player's file had the dust");
                level.getServer().getPlayerList().saveAll();
                helper.assertTrue(spillsAt(level, middle).isEmpty(), "the gathered spill stayed after the player's file was saved: " + spillsAt(level, middle));
                helper.succeed();
            } finally {
                player.removeTag(TestEventListeners.NO_DUST);
                TestPlayers.remove(player);
                DustSpills.forget(level, middle);
                DustSpills.forget(level, middle.add(4, 0, 0));
            }
        });
    }

    /**
     * A ship that takes a tank aboard takes its dust with it, and spills none where it stood; broken aboard, the tank spills where the
     * ship has it in the world. Its own batch: Sable may give a removed ship's plot to the next ship any test makes, and the tank's guard
     * is read 5 ticks after the removal, so in a shared batch another test's ship once took the plot and the tank, aboard a ship again,
     * spilled where that ship was (the full CI of bfc8ecc99, seed 103693587).
     */
    @GameTest(template = "empty", timeoutTicks = 300, batch = "dust_tank_ship")
    public static void aTankAboardAShipSpillsWhereTheShipIs(GameTestHelper helper) {
        BlockPos pos = new BlockPos(288_400, 80, 0);
        ServerLevel level = TestPlayers.deepSpace(helper);
        Map<ResourceLocation, Float> held = Map.of(DustKinds.CARBON, 40f);
        TestAreas.inEntityTickingArea(helper, level, pos, 2, () -> {
            HeldDecks.Deck deck = HeldDecks.build(level, pos, 1, new Quaterniond().rotateY(Math.toRadians(35)), (at, top) -> placeTank(at, top.east()).dustSource().give(held, false));
            Vec3 where = null;
            boolean removed = false;
            try {
                helper.assertTrue(DustSpills.of(level).stream().noneMatch(spill -> spill.centre().distanceTo(Vec3.atCenterOf(pos)) < 16.0),
                        "taking the tank aboard spilled it: " + DustSpills.of(level));
                BlockPos aboard = null;
                for (BlockPos at : com.voidreclaimer.ship.Ships.blocksOf(level, deck.ship())) {
                    if (level.getBlockEntity(at) instanceof DustTankBlockEntity tank) {
                        aboard = at.immutable();
                        helper.assertTrue(tank.held().amounts().equals(new DustData(held).amounts()), "the tank aboard holds " + tank.held().amounts());
                    }
                }
                helper.assertTrue(aboard != null, "no tank aboard the ship");
                // Off the deck's middle, so the ship's turn has moved it from where it was taken aboard. The block's going shifts the ship's
                // middle of mass as it spills, by a few thousandths of a block.
                where = deck.ship().logicalPose().transformPosition(Vec3.atCenterOf(aboard));
                helper.assertTrue(where.distanceTo(Vec3.atCenterOf(pos.above().east())) > 0.1, "the turned ship has the tank where it was taken aboard: " + where);
                level.destroyBlock(aboard, false);
                List<DustSpill> spills = spillsAt(level, where);
                Vec3 at = where;
                helper.assertTrue(spills.size() == 1 && spills.get(0).centre().distanceTo(at) < 0.05 && spills.get(0).dust().amounts().equals(new DustData(held).amounts()),
                        "broken aboard, the tank spilled " + spills + "; the ship has it at " + at);
                DustSpills.forget(level, where);

                // Taken away whole (through a portal, which carries the dust, into a black hole, or removed), the ship's tanks spill nothing.
                DustTankBlockEntity left = placeTank(level, aboard);
                left.dustSource().give(held, false);
                Vec3 plot = Vec3.atCenterOf(aboard);
                BlockPos plotBlock = aboard;
                deck.remove(level);
                removed = true;
                helper.runAfterDelay(5, () -> {
                    helper.assertTrue(spillsAt(level, at).isEmpty() && spillsAt(level, plot).isEmpty(),
                            "a tank aboard a ship taken away whole spilled " + spillsAt(level, at) + spillsAt(level, plot));
                    // Sable takes a whole ship's blocks without removing them one by one, so the tank's own guard is shown by its removal's
                    // spill, as a removal in the gone ship's lingering plot would call it: nothing spills and the tank keeps its dust.
                    var reused = com.voidreclaimer.ship.Ships.shipAt(level, plotBlock);
                    helper.assertTrue(reused == null, "the gone ship's plot was given to another ship before the tank's guard was read: " + reused);
                    left.spill(level);
                    helper.assertTrue(spillsAt(level, plot).isEmpty() && left.held().amounts().equals(new DustData(held).amounts()),
                            "a tank in a gone ship's plot spilled " + spillsAt(level, plot) + " and holds " + left.held().amounts());
                    helper.succeed();
                });
            } finally {
                if (!removed) {
                    deck.remove(level);
                }
                if (where != null) {
                    DustSpills.forget(level, where);
                }
            }
        });
    }

    /** {@code DustSpillEvent}: a listener halves a spill, or cancels it, and the tank is emptied either way. */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void theSpillEventChangesOrStopsASpill(GameTestHelper helper) {
        BlockPos halved = new BlockPos(288_600, 80, 0);
        BlockPos stopped = halved.east(8);
        ServerLevel level = TestPlayers.deepSpace(helper);
        TestAreas.inEntityTickingArea(helper, level, halved, 1, () -> {
            TestEventListeners.SPILLS_HALVED.add(halved);
            TestEventListeners.SPILLS_STOPPED.add(stopped);
            try {
                placeTank(level, halved).dustSource().give(Map.of(DustKinds.METALLIC, 40f, UNKNOWN, 6f), false);
                DustTankBlockEntity tank = placeTank(level, stopped);
                tank.dustSource().give(Map.of(DustKinds.METALLIC, 40f), false);
                level.destroyBlock(halved, false);
                level.destroyBlock(stopped, false);
                List<DustSpill> half = spillsAt(level, Vec3.atCenterOf(halved));
                helper.assertTrue(half.size() == 1 && half.get(0).dust().amounts().equals(Map.of(DustKinds.METALLIC, 20f, UNKNOWN, 3f)), "the halved spill holds " + half);
                helper.assertTrue(spillsAt(level, Vec3.atCenterOf(stopped)).isEmpty(), "a cancelled spill spilled " + spillsAt(level, Vec3.atCenterOf(stopped)));
                helper.assertTrue(tank.held().total() == 0f, "the tank whose spill was cancelled still holds " + tank.held().amounts());
                helper.succeed();
            } finally {
                TestEventListeners.SPILLS_HALVED.remove(halved);
                TestEventListeners.SPILLS_STOPPED.remove(stopped);
                level.setBlock(halved, Blocks.AIR.defaultBlockState(), 3);
                level.setBlock(stopped, Blocks.AIR.defaultBlockState(), 3);
                DustSpills.forget(level, Vec3.atCenterOf(halved));
                DustSpills.forget(level, Vec3.atCenterOf(stopped));
            }
        });
    }

    /** What the tank holds is saved and read back whole, a kind no mod knows included, and the update a client gets carries it too. */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void theTanksDustIsSaved(GameTestHelper helper) {
        BlockPos pos = new BlockPos(290_500, 80, 0);
        TestAreas.inLoadedArea(helper, pos, 2, () -> {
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

    /**
     * A flying body takes its dust back from a tank (replay 2026-11-26): the tank's sneaking use gives the dust back, and in flight Shift
     * is the down thruster, so the click never came as a sneaking one and the dust a plain click had stored stayed in the tank. The
     * tank, the Asteroid Tug and the Blueprint Printer are in {@code #void_reclaimer:sneak_use}: thrust down held, an empty-hand use
     * runs the tank's sneaking use; with no key held it does not.
     */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aFlyingBodyHoldingThrustDownTakesItsDustBack(GameTestHelper helper) {
        BlockPos pos = new BlockPos(288_800, 80, 0);
        TestAreas.inLoadedArea(helper, pos, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            for (var block : java.util.List.of(ModBlocks.DUST_TANK.get(), ModBlocks.ASTEROID_TUG.get(), ModBlocks.BLUEPRINT_PRINTER.get())) {
                helper.assertTrue(block.defaultBlockState().is(ModBlocks.SNEAK_USE), block.getName().getString() + " is not in #void_reclaimer:sneak_use");
            }
            DustTankBlockEntity tank = placeTank(level, pos);
            level.getCapability(DustSources.BLOCK, pos, null).give(Map.of(DustKinds.METALLIC, 10f), false);
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, pos.getX() + 0.5, pos.getY() + 1, pos.getZ() + 0.5);
            player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
            player.setItemInHand(InteractionHand.OFF_HAND, ItemStack.EMPTY);
            BlockHitResult top = new BlockHitResult(Vec3.atCenterOf(pos).add(0, 0.5, 0), Direction.UP, pos, false);
            player.gameMode.useItemOn(player, level, ItemStack.EMPTY, InteractionHand.MAIN_HAND, top);
            float plain = tank.held().get(DustKinds.METALLIC);
            player.setData(com.voidreclaimer.registry.ModAttachments.FLIGHT_INPUT, com.voidreclaimer.flight.FlightInput.of(false, false, false, false, false, true));
            player.gameMode.useItemOn(player, level, ItemStack.EMPTY, InteractionHand.MAIN_HAND, top);
            float held = tank.held().get(DustKinds.METALLIC);
            boolean sneakLeft = player.isShiftKeyDown();
            player.setData(com.voidreclaimer.registry.ModAttachments.FLIGHT_INPUT, com.voidreclaimer.flight.FlightInput.NONE);
            level.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
            TestPlayers.remove(player);
            helper.assertTrue(plain >= 10f, "with no key held an empty-hand click took dust from the tank: " + plain + " left of 10");
            helper.assertTrue(held < plain, "thrust down held, an empty-hand click took no dust back: the tank holds " + held + " of " + plain);
            helper.assertTrue(!sneakLeft, "the sneak was left set after the use");
            helper.succeed();
        });
    }

    /** The spills that hold {@code point}. */
    static List<DustSpill> spillsAt(ServerLevel level, Vec3 point) {
        return DustSpills.of(level).stream().filter(spill -> spill.holds(point, DustSpills.radius())).toList();
    }

    static DustTankBlockEntity placeTank(ServerLevel level, BlockPos pos) {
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
