package com.voidreclaimer.gametest.control;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.gametest.RestartTests;
import com.voidreclaimer.gametest.TestAreas;
import com.voidreclaimer.gametest.TestPlayers;
import com.voidreclaimer.helper.HelperDrone;
import com.voidreclaimer.helper.HelperLinks;
import com.voidreclaimer.link.DroneRows;
import com.voidreclaimer.link.LinkState;
import com.voidreclaimer.link.Links;
import com.voidreclaimer.link.Outboxes;
import com.voidreclaimer.registry.ModAttachments;
import com.voidreclaimer.registry.ModEntities;
import com.voidreclaimer.registry.ModItems;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * A helper drone's link number and its outbox (drone takeover, PR 2a): a copy of a drone that a crash left on disk gives way to the
 * newer one its owner's link, outbox or list holds, and a drone's outbox rebuilds it. Nothing takes a drone over yet, so these set the
 * owner's state directly, as a takeover and its end will leave it.
 */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class DroneEpochGameTests {
    private DroneEpochGameTests() {}

    /** {@code drone}'s whole saved tag, as a takeover keeps it, at link number {@code epoch}. */
    private static CompoundTag tagOf(HelperDrone drone, long epoch) {
        CompoundTag tag = drone.saveWithoutId(new CompoundTag());
        tag.putLong("link_epoch", epoch);
        return tag;
    }

    private static LinkState.Place at(ServerLevel level, Vec3 position) {
        return new LinkState.Place(level.dimension(), position, 0f, 0f);
    }

    private static void done(GameTestHelper helper, ServerPlayer player, BlockPos origin) {
        player.setData(ModAttachments.LINK, LinkState.NONE);
        player.getInventory().clearContent();
        player.serverLevel().getEntitiesOfClass(ItemEntity.class, new AABB(origin).inflate(32.0)).forEach(Entity::discard);
        player.serverLevel().getEntitiesOfClass(HelperDrone.class, new AABB(origin).inflate(32.0)).forEach(Entity::discard);
        TestPlayers.remove(player);
        helper.succeed();
    }

    /**
     * A link or an outbox holding a newer copy of a drone replaces the one in the world, and one of the same number does not. The
     * outbox's copy is then made again where the outbox says, with its stack and its number, and its row follows it.
     */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void anOldDroneCopyGivesWayToALinkOrAnOutboxThatHoldsANewerOne(GameTestHelper helper) {
        BlockPos origin = new BlockPos(161_000, 80, 0);
        TestAreas.inEntityTickingArea(helper, origin, 1, () -> {
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, origin.getX() + 0.5, origin.getY(), origin.getZ() + 0.5);
            player.setData(ModAttachments.LINK, LinkState.NONE);
            ServerLevel level = player.serverLevel();
            Vec3 first = player.position().add(0.0, 0.0, 3.0);
            HelperDrone old = HelperDrone.spawn(level, first, HelperLinks.EMPTY, player.getUUID());
            UUID id = old.getUUID();
            old.setCarried(new ItemStack(Items.COBBLESTONE, 5));
            CompoundTag newer = tagOf(old, 1L);
            helper.assertTrue(old.linkEpoch() == 0L && !DroneRows.stale(old), "a drone never flown passed for an old copy");
            // Only looked at in this tick: a link left on over ticks would be acted on as a real one.
            LinkState plain = Links.state(player);
            player.setData(ModAttachments.LINK, plain.withLink(new LinkState.Link(id, 1L, new CompoundTag(), at(level, player.position()),
                    Optional.empty(), 0L, false, 0L, Optional.of(newer))));
            helper.assertTrue(DroneRows.replaced(old) && DroneRows.stale(old), "a drone the link holds a newer copy of passed for the drone");
            player.setData(ModAttachments.LINK, plain.withLink(new LinkState.Link(id, 0L, new CompoundTag(), at(level, player.position()),
                    Optional.empty(), 0L, false, 0L, Optional.of(newer))));
            helper.assertFalse(DroneRows.replaced(old) || DroneRows.stale(old), "a link of the same number took the drone for an old copy");
            Vec3 second = first.add(3.0, 1.0, 0.0);
            Outboxes.lookAgain(id);
            // As the end of a takeover leaves it: the row at the new number, where the drone was put back, and the outbox.
            player.setData(ModAttachments.LINK, plain.withKnown(LinkState.KnownShell.drone(id, 1L, at(level, second)))
                    .withOutbox(new LinkState.Outbox(id, 1L, new CompoundTag(), at(level, second), false, false, Optional.of(newer))));
            helper.assertTrue(DroneRows.replaced(old), "a drone an outbox holds a newer copy of passed for the drone");
            helper.startSequence()
                    .thenWaitUntil(() -> helper.assertTrue(old.isRemoved() && level.getEntity(id) instanceof HelperDrone back && back != old,
                            "the old copy is still there, or the outbox did not make the drone again"))
                    .thenExecute(() -> {
                        HelperDrone back = (HelperDrone) level.getEntity(id);
                        helper.assertTrue(back.linkEpoch() == 1L, "the drone came back with link number " + back.linkEpoch());
                        helper.assertTrue(back.position().distanceTo(second) < 0.01, "the drone came back at " + back.position() + ", not " + second);
                        helper.assertTrue(back.carried().is(Items.COBBLESTONE) && back.carried().getCount() == 5, "the drone came back carrying " + back.carried());
                        helper.assertTrue(player.getUUID().equals(back.owner()) && !DroneRows.stale(back), "the drone came back as someone else's, or as an old copy");
                        LinkState.KnownShell row = Links.state(player).known(id).orElse(null);
                        helper.assertTrue(row != null && row.drone() && row.epoch() == 1L && row.at().position().distanceTo(second) < 0.01,
                                "the row did not follow the drone made again: " + row);
                        done(helper, player, origin);
                    });
        });
    }

    /**
     * A row newer than the drone, with no outbox, does not prove a newer copy is left: the drone stays, but does no work (its battery
     * does not charge), gives nothing up (no pick-up, no knock-down) and does not bring the row back to itself, and its end leaves the
     * row. So does one whose row is a wreck's, as a drone body lost will leave. A drone whose row is gone removes itself.
     */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void anOldDroneCopyWaitsWhenOnlyItsRowIsNewerAndAGoneRowRemovesIt(GameTestHelper helper) {
        BlockPos origin = new BlockPos(161_200, 80, 0);
        TestAreas.inEntityTickingArea(helper, origin, 1, () -> {
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, origin.getX() + 0.5, origin.getY(), origin.getZ() + 0.5);
            player.setData(ModAttachments.LINK, LinkState.NONE);
            ServerLevel level = player.serverLevel();
            Vec3 first = player.position().add(0.0, 0.0, 3.0);
            HelperDrone old = HelperDrone.spawn(level, first, HelperLinks.EMPTY, player.getUUID());
            HelperDrone lost = HelperDrone.spawn(level, first.add(2.0, 0.0, 0.0), HelperLinks.EMPTY, player.getUUID());
            HelperDrone fresh = HelperDrone.spawn(level, first.add(-2.0, 0.0, 0.0), HelperLinks.EMPTY, player.getUUID());
            HelperDrone wrecked = HelperDrone.spawn(level, first.add(0.0, 2.0, 0.0), HelperLinks.EMPTY, player.getUUID());
            old.setBattery(0.5f);
            fresh.setBattery(0.5f);
            UUID id = old.getUUID();
            LinkState.KnownShell newer = LinkState.KnownShell.drone(id, 2L, at(level, first.add(0.0, 5.0, 0.0)));
            player.setData(ModAttachments.LINK, Links.state(player).withKnown(newer).withKnown(new LinkState.KnownShell(lost.getUUID(), 0L,
                    at(level, lost.position()), false, true, Optional.empty(), false, false, true))
                    .withKnown(new LinkState.KnownShell(wrecked.getUUID(), 0L, at(level, wrecked.position()), true, false)));
            helper.assertTrue(DroneRows.stale(old) && !DroneRows.replaced(old), "a drone only its row is newer than is not a waiting old copy");
            helper.assertTrue(DroneRows.replaced(lost), "a drone whose row is gone is not left over");
            helper.assertTrue(DroneRows.stale(wrecked) && !DroneRows.replaced(wrecked), "a drone whose row is a wreck's is not a waiting old copy");
            player.setShiftKeyDown(true);
            old.interact(player, InteractionHand.MAIN_HAND);
            player.setShiftKeyDown(false);
            helper.assertFalse(old.isRemoved(), "an old copy was picked up");
            helper.assertFalse(old.hurt(player.damageSources().playerAttack(player), 1f) || old.isRemoved(), "an old copy was knocked down");
            helper.assertTrue(player.getInventory().countItem(ModItems.HELPER_DRONE.get()) == 0, "an old copy gave its item up");
            DroneRows.note(old);
            helper.assertTrue(Links.state(player).known(id).filter(newer::equals).isPresent(), "an old copy brought its row back to itself");
            helper.runAfterDelay(60, () -> {
                helper.assertTrue(lost.isRemoved(), "a drone whose row is gone stayed");
                helper.assertFalse(old.isRemoved() || wrecked.isRemoved(), "an old copy only its row is newer than removed itself: the newer one may be lost");
                helper.assertTrue(fresh.battery() > 0.5f, "the drone beside it did not charge, so the test shows nothing: " + fresh.battery());
                helper.assertTrue(old.battery() == 0.5f, "an old copy went on working: its battery is " + old.battery());
                old.discard();
                helper.assertTrue(Links.state(player).known(id).filter(newer::equals).isPresent(), "an old copy's end took the newer row off");
                done(helper, player, origin);
            });
        });
    }

    /** A newer copy of a drone arriving where an older one is held takes its place, as a shell's does. */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aNewerDroneCopyArrivingTakesTheOlderOnesPlace(GameTestHelper helper) {
        BlockPos origin = new BlockPos(161_400, 80, 0);
        TestAreas.inEntityTickingArea(helper, origin, 1, () -> {
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, origin.getX() + 0.5, origin.getY(), origin.getZ() + 0.5);
            player.setData(ModAttachments.LINK, LinkState.NONE);
            ServerLevel level = player.serverLevel();
            HelperDrone held = HelperDrone.spawn(level, player.position().add(0.0, 0.0, 3.0), HelperLinks.EMPTY, player.getUUID());
            UUID id = held.getUUID();
            HelperDrone newer = new HelperDrone(ModEntities.HELPER_DRONE.get(), level);
            newer.load(tagOf(held, 1L));
            newer.setPos(held.position().add(1.0, 0.0, 0.0));
            level.addFreshEntity(newer);
            helper.assertTrue(held.isRemoved(), "the older copy kept its place");
            helper.assertTrue(level.getEntity(id) == newer, "the newer copy is not the one in the level");
            helper.assertTrue(Links.state(player).known(id).filter(row -> row.epoch() == 1L).isPresent(), "the row is not the newer copy's");
            done(helper, player, origin);
        });
    }

    private static final UUID RESTART_PLAYER = new UUID(0x7E57L, 0xD20E2L);
    private static final BlockPos RESTART_SPOT = new BlockPos(161_600, 80, 0);
    /** Where the drone was put back: the next chunk, so the old copy's chunk and the new one's save apart. */
    private static final Vec3 PUT_BACK = Vec3.atCenterOf(RESTART_SPOT).add(20.0, 0.0, 0.0);

    /**
     * A drone on disk for real, then taken over and put back in another chunk, as a takeover will, and a crash before either chunk
     * saves: the old copy is on disk, and only the player file knows the newer one.
     */
    @GameTest(template = "empty", timeoutTicks = 900)
    public static void aDroneOutboxOutlivesACrashBeforeRestart(GameTestHelper helper) {
        ServerLevel space = TestPlayers.deepSpace(helper);
        TestAreas.inEntityTickingArea(helper, space, RESTART_SPOT, 1, () -> {
            ServerPlayer player = TestPlayers.joinAs(helper, RESTART_PLAYER);
            player.setData(ModAttachments.LINK, LinkState.NONE);
            HelperDrone drone = HelperDrone.spawn(space, Vec3.atCenterOf(RESTART_SPOT), HelperLinks.EMPTY, player.getUUID());
            drone.setCarried(new ItemStack(Items.COBBLESTONE, 5));
            space.save(null, true, false);
            UUID id = drone.getUUID();
            player.setData(ModAttachments.LINK, Links.state(player).withKnown(LinkState.KnownShell.drone(id, 1L, at(space, PUT_BACK)))
                    .withOutbox(new LinkState.Outbox(id, 1L, new CompoundTag(), at(space, PUT_BACK), false, false, Optional.of(tagOf(drone, 1L)))));
            drone.discard();
            helper.assertTrue(Links.state(player).known(id).filter(row -> row.epoch() == 1L).isPresent(), "taking the drone out took its row off");
            player.server.getPlayerList().saveAll();
            RestartTests.crash();
        });
    }

    /** After the crash there is one drone, the newer one, where it was put back with its stack; the old copy on disk has gone. */
    @GameTest(template = "empty", timeoutTicks = 900)
    public static void aDroneOutboxOutlivesACrashAfterRestart(GameTestHelper helper) {
        ServerLevel space = TestPlayers.deepSpace(helper);
        ServerPlayer player = TestPlayers.joinAs(helper, RESTART_PLAYER);
        List<LinkState.Outbox> outboxes = Links.state(player).outboxes();
        helper.assertTrue(outboxes.size() == 1 && outboxes.get(0).drone().isPresent(), "the player file came back without the drone's outbox: " + outboxes);
        UUID id = outboxes.get(0).shell();
        AABB both = new AABB(RESTART_SPOT).inflate(32.0);
        TestAreas.inEntityTickingArea(helper, space, RESTART_SPOT, 1, () -> helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(space.getEntity(id) instanceof HelperDrone drone && drone.linkEpoch() == 1L,
                        "the newer drone is not there"))
                .thenIdle(40)
                .thenExecute(() -> {
                    HelperDrone drone = (HelperDrone) space.getEntity(id);
                    List<HelperDrone> drones = space.getEntitiesOfClass(HelperDrone.class, both);
                    helper.assertTrue(drones.size() == 1, "there are " + drones.size() + " drones, not 1");
                    helper.assertTrue(drone.position().distanceTo(PUT_BACK) < 0.01, "the drone is at " + drone.position() + ", not where it was put back");
                    helper.assertTrue(drone.carried().is(Items.COBBLESTONE) && drone.carried().getCount() == 5, "the drone carries " + drone.carried());
                    helper.assertTrue(player.getUUID().equals(drone.owner()) && !DroneRows.stale(drone), "the drone came back as someone else's, or an old copy");
                    done(helper, player, RESTART_SPOT);
                }));
    }
}
