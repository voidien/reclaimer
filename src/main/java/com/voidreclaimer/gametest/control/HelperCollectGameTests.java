package com.voidreclaimer.gametest.control;

import com.voidreclaimer.Config;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.dust.DustCloud;
import com.voidreclaimer.dust.DustData;
import com.voidreclaimer.dust.DustField;
import com.voidreclaimer.gametest.TestAreas;
import com.voidreclaimer.gametest.TestEventListeners;
import com.voidreclaimer.gametest.TestPlayers;
import com.voidreclaimer.gametest.earth.SpireGameTests;
import com.voidreclaimer.helper.Collecting;
import com.voidreclaimer.helper.HelperDrone;
import com.voidreclaimer.helper.HelperLinks;
import com.voidreclaimer.registry.ModAttachments;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Helper drones collecting cloud dust. The tests run with a tiny tank and a fast collect rate (config set for the test
 * and restored) so a fill takes seconds, not minutes.
 */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class HelperCollectGameTests {
    private HelperCollectGameTests() {}

    /** The cloud nearest a fixed far-off spot, so a test always uses the same one; each test has its own spot and cloud. */
    private static DustCloud cloud(ServerLevel space, Vec3 from) {
        DustField field = DustField.of(space);
        if (field == null) {
            throw new IllegalStateException("deep space has no dust field");
        }
        return field.nearest(from, 4000, false).orElseThrow(() -> new IllegalStateException("no dust cloud within 4000 blocks of " + from));
    }

    private static void removeDrones(ServerLevel level, BlockPos around) {
        level.getEntitiesOfClass(HelperDrone.class, new AABB(around).inflate(64)).forEach(HelperDrone::discard);
    }

    private interface Body {
        void run(ServerLevel space, DustCloud cloud, BlockPos centre);
    }

    private static void withFastCollecting(GameTestHelper helper, Vec3 from, Body body) {
        ServerLevel space = TestPlayers.deepSpace(helper);
        DustCloud cloud = cloud(space, from);
        BlockPos centre = BlockPos.containing(cloud.center());
        double tank = Config.HELPER_TANK.get(), rate = Config.HELPER_COLLECT_RATE.get();
        Config.HELPER_TANK.set(0.5);
        Config.HELPER_COLLECT_RATE.set(40.0);
        TestAreas.inEntityTickingArea(helper, centre, 2, () -> body.run(space, cloud, centre));
        // The bodies restore the values when they finish; this covers a body that never gets that far.
        helper.runAfterDelay(590, () -> {
            Config.HELPER_TANK.set(tank);
            Config.HELPER_COLLECT_RATE.set(rate);
        });
    }

    /** Its own batch: the others here run at the same time with a tiny tank, which would fill this test's two drones alike. */
    @GameTest(template = "empty", timeoutTicks = 300, batch = "flatCollector")
    public static void aFlatCollectorGathersSlowly(GameTestHelper helper) {
        ServerLevel space = TestPlayers.deepSpace(helper);
        BlockPos centre = BlockPos.containing(cloud(space, new Vec3(91_000, 80, 20_000)).center());
        TestAreas.inEntityTickingArea(helper, centre, 2, () -> {
            removeDrones(space, centre);
            HelperLinks links = new HelperLinks(Optional.empty(), Optional.empty(), Optional.empty(), Optional.of(centre));
            Vec3 spot = Vec3.atCenterOf(centre.above());
            HelperDrone full = HelperDrone.spawn(space, spot, links, null);
            HelperDrone flat = HelperDrone.spawn(space, spot, links, null);
            flat.setBattery(0f);
            helper.runAfterDelay(40, () -> {
                float gotFull = full.tank().total(), gotFlat = flat.tank().total();
                helper.assertTrue(gotFull > 0f, "the full drone gathered nothing, " + full.collectPhase());
                helper.assertTrue(gotFlat > 0f && gotFlat < gotFull * 0.5f, "flat " + gotFlat + ", full " + gotFull);
                removeDrones(space, centre);
                helper.succeed();
            });
        });
    }

    @GameTest(template = "empty", timeoutTicks = 600, batch = "fastCollector")
    public static void aCollectorFillsItsTankInTheCloudAndHandsTheDustToItsOwner(GameTestHelper helper) {
        withFastCollecting(helper, new Vec3(91_000, 80, 0), (space, cloud, centre) -> {
            removeDrones(space, centre);
            ServerPlayer owner = TestPlayers.survivalInDeepSpace(helper, centre.getX() + 3.5, centre.getY(), centre.getZ() + 0.5);
            owner.setData(ModAttachments.DUST, DustData.EMPTY);
            owner.addTag(TestEventListeners.NO_DUST);
            HelperDrone drone = HelperDrone.spawn(space, Vec3.atCenterOf(centre).add(0, 2, 0),
                    new HelperLinks(Optional.empty(), Optional.empty(), Optional.empty(), Optional.of(centre)), owner.getUUID());
            helper.assertTrue(drone.links().collecting(), "a drone with a collect point does not collect");
            helper.runAfterDelay(200, () -> {
                float got = owner.getData(ModAttachments.DUST).get(cloud.kind());
                helper.assertTrue(got > 0.4f, "the owner got " + got + " " + cloud.kind() + "; drone " + drone.collectPhase() + " tank " + drone.tank().total());
                helper.assertTrue(drone.tank().total() < 0.5f, "the drone kept its dust: " + drone.tank().total());
                removeDrones(space, centre);
                owner.discard();
                Config.HELPER_TANK.set(50.0);
                Config.HELPER_COLLECT_RATE.set(1.0);
                helper.succeed();
            });
        });
    }

    /**
     * Its own batch, as {@link #aFullCollectorWhoseOwnerHasNoRoomWaitsAtItsPointAndSaysSoOnce}: it shared one with
     * {@link #aCollectorFillsItsTankInTheCloudAndHandsTheDustToItsOwner}, which puts the tank's size back at its own tick 200. Each starts
     * once its chunk ticks entities, which takes longer or shorter by what ran before, so in some orders the other finished first and this
     * drone, no longer full in a tank of 50, flew back out to its point (the full CI on 81b903ee8, seed 227147431: "TO_POINT").
     */
    @GameTest(template = "empty", timeoutTicks = 600, batch = "farOwnerCollector")
    public static void aFullCollectorWithItsOwnerFarAwayWaits(GameTestHelper helper) {
        // Its own cloud: two tests on one cloud would discard each other's drones when they clean up.
        withFastCollecting(helper, new Vec3(-91_000, 80, 0), (space, cloud, centre) -> {
            removeDrones(space, centre);
            ServerPlayer owner = TestPlayers.survivalInDeepSpace(helper, centre.getX() + 500.5, centre.getY(), centre.getZ() + 0.5);
            owner.setData(ModAttachments.DUST, DustData.EMPTY);
            owner.addTag(TestEventListeners.NO_DUST);
            HelperDrone drone = HelperDrone.spawn(space, Vec3.atCenterOf(centre).add(0, 2, 0),
                    new HelperLinks(Optional.empty(), Optional.empty(), Optional.empty(), Optional.of(centre)), owner.getUUID());
            helper.runAfterDelay(200, () -> {
                helper.assertTrue(drone.collectPhase() == Collecting.Phase.WAITING, "owner 500 blocks away: " + drone.collectPhase());
                helper.assertTrue(drone.tank().total() >= 0.5f, "the tank should be full: " + drone.tank().total());
                helper.assertTrue(owner.getData(ModAttachments.DUST).total() == 0f, "dust reached an owner out of reach");
                removeDrones(space, centre);
                owner.discard();
                Config.HELPER_TANK.set(50.0);
                Config.HELPER_COLLECT_RATE.set(1.0);
                helper.succeed();
            });
        });
    }

    /**
     * Replay finding 77 (2026-11-26): a full collector whose owner is near with no room for its dust does not fly to the owner and stay
     * on them; it waits at its collect point and tells the owner once. When the store has room again it brings the dust.
     * Its own batch: the others put the tank's size back at their tick 200, while this one still needs the small tank.
     */
    @GameTest(template = "empty", timeoutTicks = 600, batch = "fullOwnerCollector")
    public static void aFullCollectorWhoseOwnerHasNoRoomWaitsAtItsPointAndSaysSoOnce(GameTestHelper helper) {
        withFastCollecting(helper, new Vec3(0, 80, 91_000), (space, cloud, centre) -> {
            removeDrones(space, centre);
            ServerPlayer owner = TestPlayers.survivalInDeepSpace(helper, centre.getX() + 20.5, centre.getY(), centre.getZ() + 0.5);
            owner.addTag(TestEventListeners.NO_DUST);
            float top = DustData.capacity(owner);
            owner.setData(ModAttachments.DUST, DustData.EMPTY.add(cloud.kind(), top, top));
            var said = TestPlayers.recordPackets(owner, net.minecraft.network.protocol.game.ClientboundSystemChatPacket.class);
            HelperDrone drone = HelperDrone.spawn(space, Vec3.atCenterOf(centre).add(0, 2, 0),
                    new HelperLinks(Optional.empty(), Optional.empty(), Optional.empty(), Optional.of(centre)), owner.getUUID());
            Runnable tidy = () -> {
                removeDrones(space, centre);
                owner.discard();
                Config.HELPER_TANK.set(50.0);
                Config.HELPER_COLLECT_RATE.set(1.0);
            };
            helper.runAfterDelay(200, () -> {
                try {
                    long told = said.stream().filter(packet -> packet instanceof net.minecraft.network.protocol.game.ClientboundSystemChatPacket line && line.overlay()
                            && line.content().getContents() instanceof net.minecraft.network.chat.contents.TranslatableContents words
                            && words.getKey().equals("message.void_reclaimer.helper.owner_full")).count();
                    helper.assertTrue(drone.tank().total() >= 0.5f, "the tank should be full: " + drone.tank().total());
                    helper.assertTrue(drone.collectPhase() == Collecting.Phase.WAITING, "an owner with no room: " + drone.collectPhase());
                    double fromPoint = Math.sqrt(drone.distanceToSqr(Vec3.atCenterOf(centre))), fromOwner = drone.distanceTo(owner);
                    helper.assertTrue(fromPoint < 6.0 && fromOwner > 12.0, "the drone waits " + fromPoint + " from its point and " + fromOwner + " from its owner");
                    helper.assertTrue(told == 1, "the owner was told " + told + " times in 200 ticks");
                    helper.assertTrue(Math.abs(owner.getData(ModAttachments.DUST).get(cloud.kind()) - top) < 1.0e-3f, "a full store changed");
                } catch (RuntimeException e) {
                    tidy.run();
                    throw e;
                }
                owner.setData(ModAttachments.DUST, DustData.EMPTY);
                SpireGameTests.until(helper, 200, () -> owner.getData(ModAttachments.DUST).get(cloud.kind()) > 0.4f, () -> {
                    tidy.run();
                    helper.succeed();
                }, tidy);
            });
        });
    }

    /**
     * Replay finding 78 (2026-11-26): a collector taken back gives its taker what fits of its tank and keeps the rest in its item
     * ({@code helper_tank}); set down again, the drone holds that dust. Before, the tank was lost with the drone, and nothing said so.
     */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aCollectorTakenBackGivesWhatFitsAndItsItemKeepsTheRest(GameTestHelper helper) {
        BlockPos pos = new BlockPos(0, 80, 93_000);
        TestAreas.inEntityTickingArea(helper, pos, 2, () -> {
            ServerLevel space = TestPlayers.deepSpace(helper);
            removeDrones(space, pos);
            ServerPlayer owner = TestPlayers.survivalInDeepSpace(helper, pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5);
            owner.addTag(TestEventListeners.NO_DUST);
            net.minecraft.resources.ResourceLocation kind = VoidReclaimer.id("metallic");
            float top = DustData.capacity(owner);
            owner.setData(ModAttachments.DUST, DustData.EMPTY.add(kind, top - 10f, top));
            HelperDrone drone = HelperDrone.spawn(space, Vec3.atCenterOf(pos.east(2)), HelperLinks.EMPTY, owner.getUUID());
            drone.setTank(DustData.EMPTY.add(kind, 30f, 50f));
            owner.getInventory().clearContent();
            owner.setShiftKeyDown(true);
            drone.interact(owner, net.minecraft.world.InteractionHand.MAIN_HAND);
            owner.setShiftKeyDown(false);
            try {
                helper.assertTrue(drone.isRemoved(), "the drone was not taken back");
                float has = owner.getData(ModAttachments.DUST).get(kind);
                helper.assertTrue(Math.abs(has - top) < 1.0e-3f, "the taker's store of " + top + " holds " + has);
                net.minecraft.world.item.ItemStack item = owner.getInventory().getItem(owner.getInventory().selected);
                helper.assertTrue(item.getItem() instanceof com.voidreclaimer.helper.HelperDroneItem, "no Helper Drone in the hand: " + item);
                float kept = com.voidreclaimer.helper.HelperDroneItem.tank(item).get(kind);
                helper.assertTrue(Math.abs(kept - 20f) < 1.0e-3f, "the item's tank holds " + kept + ", not the 20 that did not fit");
                helper.assertTrue(!new net.minecraft.world.item.ItemStack(item.getItem()).has(com.voidreclaimer.registry.ModDataComponents.HELPER_TANK.get())
                        && !HelperDrone.spawn(space, Vec3.atCenterOf(pos.east(4)), HelperLinks.EMPTY, null).toItem().has(com.voidreclaimer.registry.ModDataComponents.HELPER_TANK.get()),
                        "an empty tank makes a component");
                removeDrones(space, pos);
                item.use(space, owner, net.minecraft.world.InteractionHand.MAIN_HAND);
                java.util.List<HelperDrone> out = space.getEntitiesOfClass(HelperDrone.class, new AABB(pos).inflate(16));
                helper.assertTrue(out.size() == 1 && Math.abs(out.get(0).tank().get(kind) - 20f) < 1.0e-3f,
                        "set down again: " + out.size() + " drones, tank " + (out.isEmpty() ? "none" : out.get(0).tank().get(kind)));
            } finally {
                removeDrones(space, pos);
                owner.discard();
            }
            helper.succeed();
        });
    }

    /**
     * The owner's answers of 2026-12-21 (rows n1221b-drone-tank-link, n1221b-drone-tank-or-owner): a collector linked to a Dust Tank brings
     * its dust there and never to its owner, near as the owner is; with the tank full it waits at its point and says so once; and one whose
     * tank is in an unloaded chunk waits without loading it. Its own batch, for the tiny tank.
     */
    @GameTest(template = "empty", timeoutTicks = 600, batch = "tankCollector")
    public static void aCollectorLinkedToADustTankFillsItNotItsOwnerAndWaitsWhenItIsFull(GameTestHelper helper) {
        withFastCollecting(helper, new Vec3(0, 80, -91_000), (space, cloud, centre) -> {
            removeDrones(space, centre);
            BlockPos tankAt = centre.east(5);
            BlockPos far = centre.offset(3000, 0, 0);
            helper.assertTrue(!space.hasChunk(far.getX() >> 4, far.getZ() >> 4), "the far chunk was loaded before the test");
            space.setBlockAndUpdate(tankAt, com.voidreclaimer.registry.ModBlocks.DUST_TANK.get().defaultBlockState());
            com.voidreclaimer.dust.DustTankBlockEntity dustTank = (com.voidreclaimer.dust.DustTankBlockEntity) space.getBlockEntity(tankAt);
            ServerPlayer owner = TestPlayers.survivalInDeepSpace(helper, centre.getX() + 3.5, centre.getY(), centre.getZ() + 0.5);
            owner.setData(ModAttachments.DUST, DustData.EMPTY);
            owner.addTag(TestEventListeners.NO_DUST);
            var said = TestPlayers.recordPackets(owner, net.minecraft.network.protocol.game.ClientboundSystemChatPacket.class);
            HelperDrone drone = HelperDrone.spawn(space, Vec3.atCenterOf(centre).add(0, 2, 0),
                    new HelperLinks(Optional.empty(), Optional.of(tankAt), Optional.empty(), Optional.of(centre)), owner.getUUID());
            HelperDrone farTank = HelperDrone.spawn(space, Vec3.atCenterOf(centre).add(0, 2, 0),
                    new HelperLinks(Optional.empty(), Optional.of(far), Optional.empty(), Optional.of(centre)), null);
            Runnable tidy = () -> {
                removeDrones(space, centre);
                space.removeBlock(tankAt, false);
                TestPlayers.remove(owner);
                Config.HELPER_TANK.set(50.0);
                Config.HELPER_COLLECT_RATE.set(1.0);
            };
            java.util.function.LongSupplier told = () -> said.stream().filter(packet -> packet instanceof net.minecraft.network.protocol.game.ClientboundSystemChatPacket line
                    && line.overlay() && line.content().getContents() instanceof net.minecraft.network.chat.contents.TranslatableContents words
                    && words.getKey().equals("message.void_reclaimer.helper.tank_full")).count();
            helper.runAfterDelay(200, () -> {
                try {
                    float inTank = dustTank.held().get(cloud.kind());
                    helper.assertTrue(inTank > 0.4f, "the Dust Tank got " + inTank + "; drone " + drone.collectPhase() + " tank " + drone.tank().total());
                    helper.assertTrue(owner.getData(ModAttachments.DUST).total() == 0f, "dust reached the owner of a tank-linked drone");
                    helper.assertTrue(farTank.collectPhase() == Collecting.Phase.WAITING && farTank.tank().total() >= 0.5f,
                            "a drone whose tank is not loaded: " + farTank.collectPhase() + " holding " + farTank.tank().total());
                    helper.assertTrue(!space.hasChunk(far.getX() >> 4, far.getZ() >> 4), "a drone loaded its unloaded tank's chunk");
                    helper.assertTrue(told.getAsLong() == 0, "the owner was told of a full tank before it was full");
                    float room = com.voidreclaimer.dust.DustTankBlockEntity.capacity() - inTank;
                    helper.assertTrue(dustTank.dustSource().give(java.util.Map.of(cloud.kind(), room), false), "the tank could not be filled");
                } catch (RuntimeException e) {
                    tidy.run();
                    throw e;
                }
                float top = com.voidreclaimer.dust.DustTankBlockEntity.capacity();
                SpireGameTests.until(helper, 300, () -> told.getAsLong() > 0 && drone.collectPhase() == Collecting.Phase.WAITING, () -> {
                    try {
                        helper.assertTrue(told.getAsLong() == 1, "the owner was told " + told.getAsLong() + " times");
                        helper.assertTrue(drone.tank().total() >= 0.5f, "a waiting drone's tank should be full: " + drone.tank().total());
                        helper.assertTrue(Math.abs(dustTank.held().get(cloud.kind()) - top) < 1.0e-2f, "a full tank changed: " + dustTank.held().get(cloud.kind()));
                        helper.assertTrue(owner.getData(ModAttachments.DUST).total() == 0f, "a full tank sent its drone's dust to the owner");
                        helper.assertTrue(Math.sqrt(drone.distanceToSqr(Vec3.atCenterOf(centre))) < 6.0, "the drone does not wait at its point");
                    } finally {
                        tidy.run();
                    }
                    helper.succeed();
                }, tidy);
            });
        });
    }

    /**
     * Linking a collector to a Dust Tank (row n1221b-drone-tank-link): sneak-use on a tank sets it, and a collect point set after keeps it;
     * a ferry's chest is no tank, so a collect point set on a ferry's links drops it.
     */
    @GameTest(template = "empty", timeoutTicks = 100)
    public static void aSneakUseOnADustTankLinksACollectorAndAFerrysChestIsDropped(GameTestHelper helper) {
        BlockPos pos = new BlockPos(0, 80, 95_000);
        TestAreas.inEntityTickingArea(helper, pos, 1, () -> {
            ServerLevel space = TestPlayers.deepSpace(helper);
            BlockPos tankAt = pos.east(2), chestAt = pos.west(2);
            space.setBlockAndUpdate(tankAt, com.voidreclaimer.registry.ModBlocks.DUST_TANK.get().defaultBlockState());
            space.setBlockAndUpdate(chestAt, net.minecraft.world.level.block.Blocks.CHEST.defaultBlockState());
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5);
            try {
                net.minecraft.world.item.ItemStack stack = new net.minecraft.world.item.ItemStack(com.voidreclaimer.registry.ModItems.HELPER_DRONE.get());
                player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, stack);
                player.setShiftKeyDown(true);
                stack.useOn(new net.minecraft.world.item.context.UseOnContext(player, net.minecraft.world.InteractionHand.MAIN_HAND,
                        new net.minecraft.world.phys.BlockHitResult(Vec3.atCenterOf(tankAt), net.minecraft.core.Direction.UP, tankAt, false)));
                HelperLinks linked = com.voidreclaimer.helper.HelperDroneItem.links(stack);
                helper.assertTrue(linked.destination().equals(Optional.of(tankAt)) && !linked.collecting(), "sneak-use on a Dust Tank: " + linked);
                stack.use(space, player, net.minecraft.world.InteractionHand.MAIN_HAND);
                linked = com.voidreclaimer.helper.HelperDroneItem.links(stack);
                helper.assertTrue(linked.collecting() && linked.destination().equals(Optional.of(tankAt)), "a collect point after the tank: " + linked);

                net.minecraft.world.item.ItemStack ferry = new net.minecraft.world.item.ItemStack(com.voidreclaimer.registry.ModItems.HELPER_DRONE.get());
                ferry.set(com.voidreclaimer.registry.ModDataComponents.HELPER_LINKS.get(),
                        new HelperLinks(Optional.of(pos.north(2)), Optional.of(chestAt), Optional.empty(), Optional.empty()).madeIn(space.dimension()));
                player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, ferry);
                ferry.use(space, player, net.minecraft.world.InteractionHand.MAIN_HAND);
                linked = com.voidreclaimer.helper.HelperDroneItem.links(ferry);
                helper.assertTrue(linked.collecting() && linked.destination().isEmpty(), "a ferry made a collector kept its chest: " + linked);
            } finally {
                player.setShiftKeyDown(false);
                space.removeBlock(tankAt, false);
                space.removeBlock(chestAt, false);
                TestPlayers.remove(player);
            }
            helper.succeed();
        });
    }
}
