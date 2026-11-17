package com.voidreclaimer.gametest;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.helper.HelperDrone;
import com.voidreclaimer.helper.HelperLinks;
import com.voidreclaimer.link.LinkState;
import com.voidreclaimer.link.Links;
import com.voidreclaimer.link.ShellRow;
import com.voidreclaimer.link.Signal;
import com.voidreclaimer.registry.ModAttachments;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** A player's helper drones on their shell list (drone takeover, PR 1, {@code link/DroneRows}). */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class DroneRowsGameTests {
    private DroneRowsGameTests() {}

    static Optional<LinkState.KnownShell> row(ServerPlayer player, UUID drone) {
        return Links.state(player).known(drone);
    }

    private static HelperDrone drone(ServerPlayer player, Vec3 at, UUID owner) {
        return HelperDrone.spawn(player.serverLevel(), at, HelperLinks.EMPTY, owner);
    }

    private static void done(GameTestHelper helper, ServerPlayer player) {
        player.setData(ModAttachments.LINK, LinkState.NONE);
        TestPlayers.remove(player);
        helper.succeed();
    }

    /**
     * A drone placed by its owner goes on their list as a drone, where it stands, and the seat's picker leaves it out (nothing flies one
     * yet); a drone with no owner goes on nobody's. Picked up by hand, or knocked down to its item, it comes off the list.
     */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void anOwnedDroneIsListedUntilItIsPickedUpOrKnockedDown(GameTestHelper helper) {
        BlockPos origin = new BlockPos(151_200, 80, 0);
        NaniteGameTests.inEntityTickingArea(helper, origin, 1, () -> {
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, origin.getX() + 0.5, origin.getY(), origin.getZ() + 0.5);
            player.setData(ModAttachments.LINK, LinkState.NONE);
            Vec3 at = player.position().add(0.0, 0.0, 3.0);
            HelperDrone picked = drone(player, at, player.getUUID());
            HelperDrone knocked = drone(player, at.add(2.0, 0.0, 0.0), player.getUUID());
            HelperDrone stray = drone(player, at.add(-2.0, 0.0, 0.0), null);
            LinkState.KnownShell row = row(player, picked.getUUID()).orElse(null);
            helper.assertTrue(row != null && row.drone(), "a placed drone is not on its owner's list as a drone: " + row);
            helper.assertTrue(row.at().position().distanceTo(picked.position()) < 0.01 && row.at().dimension() == player.level().dimension(),
                    "the list has the drone at " + row.at().position() + ", not " + picked.position());
            helper.assertTrue(row.epoch() == 0L && !row.wrecked() && !row.gone(), "a drone's row is not a fresh one: " + row);
            helper.assertTrue(row(player, knocked.getUUID()).filter(LinkState.KnownShell::drone).isPresent(), "the second drone is not on the list");
            helper.assertTrue(row(player, stray.getUUID()).isEmpty(), "a drone with no owner went on the list");
            helper.assertTrue(Signal.rows(player).stream().map(ShellRow::shell).noneMatch(id -> id.equals(picked.getUUID()) || id.equals(knocked.getUUID())),
                    "the seat's picker offers a drone, which nothing can fly yet");
            helper.assertTrue(com.voidreclaimer.probe.ProbeChart.points(player, player.position(), 64.0).stream()
                    .noneMatch(point -> point.kind() == com.voidreclaimer.probe.ProbeChart.SHELL), "the probe chart shows a drone as a shell");
            helper.assertTrue(com.voidreclaimer.link.WreckFinder.marks(player).stream().noneMatch(mark -> !mark.home()), "the wreck finder marks a drone");
            player.setShiftKeyDown(true);
            picked.interact(player, InteractionHand.MAIN_HAND);
            player.setShiftKeyDown(false);
            helper.assertTrue(picked.isRemoved(), "the drone was not picked up");
            helper.assertTrue(row(player, picked.getUUID()).isEmpty(), "a drone picked up stayed on the list");
            knocked.hurt(player.damageSources().playerAttack(player), 1f);
            helper.assertTrue(knocked.isRemoved(), "the drone was not knocked down");
            helper.assertTrue(row(player, knocked.getUUID()).isEmpty(), "a drone knocked down stayed on the list");
            stray.discard();
            player.getInventory().clearContent();
            player.serverLevel().getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, new net.minecraft.world.phys.AABB(origin).inflate(8.0))
                    .forEach(Entity::discard);
            done(helper, player);
        });
    }

    /** A drone whose chunk unloads is not gone: it keeps its row, and coming back brings the row up to where it is. */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aDroneUnloadedKeepsItsRow(GameTestHelper helper) {
        BlockPos origin = new BlockPos(151_400, 80, 0);
        NaniteGameTests.inEntityTickingArea(helper, origin, 1, () -> {
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, origin.getX() + 0.5, origin.getY(), origin.getZ() + 0.5);
            player.setData(ModAttachments.LINK, LinkState.NONE);
            HelperDrone drone = drone(player, player.position().add(0.0, 0.0, 3.0), player.getUUID());
            UUID id = drone.getUUID();
            drone.remove(Entity.RemovalReason.UNLOADED_TO_CHUNK);
            helper.assertTrue(row(player, id).filter(LinkState.KnownShell::drone).isPresent(), "a drone that only unloaded came off the list");
            HelperDrone back = new HelperDrone(com.voidreclaimer.registry.ModEntities.HELPER_DRONE.get(), player.serverLevel());
            back.load(drone.saveWithoutId(new net.minecraft.nbt.CompoundTag()));
            back.setPos(drone.position().add(1.0, 0.0, 0.0));
            player.serverLevel().addFreshEntity(back);
            helper.assertTrue(row(player, id).orElseThrow().at().position().distanceTo(back.position()) < 0.01, "the drone came back and its row did not follow");
            back.discard();
            helper.assertTrue(row(player, id).isEmpty(), "a drone ended for good stayed on the list");
            done(helper, player);
        });
    }

    /** A save of its level brings a drone's row up to where it is. Its own batch: a save counts for every player's list. */
    @GameTest(template = "empty", timeoutTicks = 300, batch = "drone_rows_save")
    public static void aSaveKeepsTrackOfADrone(GameTestHelper helper) {
        BlockPos origin = new BlockPos(151_600, 80, 0);
        NaniteGameTests.inEntityTickingArea(helper, origin, 1, () -> {
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, origin.getX() + 0.5, origin.getY(), origin.getZ() + 0.5);
            player.setData(ModAttachments.LINK, LinkState.NONE);
            ServerLevel level = player.serverLevel();
            HelperDrone drone = drone(player, player.position().add(0.0, 0.0, 3.0), player.getUUID());
            drone.setPos(drone.position().add(2.0, 0.0, 0.0));
            level.save(null, false, false);
            Vec3 listed = row(player, drone.getUUID()).orElseThrow().at().position();
            helper.assertTrue(listed.distanceTo(drone.position()) < 0.01, "the list lost track of the drone: " + listed + ", not " + drone.position());
            drone.discard();
            done(helper, player);
        });
    }

    private static final UUID RESTART_PLAYER = new UUID(0x7E57L, 0xD20EL);
    private static final BlockPos RESTART_SPOT = new BlockPos(151_800, 80, 0);

    /** A drone placed and saved, on disk for real, then a crash: its row is in the player file the save wrote. */
    @GameTest(template = "empty", timeoutTicks = 900)
    public static void aDroneRowOutlivesACrashBeforeRestart(GameTestHelper helper) {
        ServerLevel space = TestPlayers.deepSpace(helper);
        NaniteGameTests.inEntityTickingArea(helper, space, RESTART_SPOT, 1, () -> {
            ServerPlayer player = TestPlayers.joinAs(helper, RESTART_PLAYER);
            player.setData(ModAttachments.LINK, LinkState.NONE);
            HelperDrone drone = HelperDrone.spawn(space, Vec3.atCenterOf(RESTART_SPOT), HelperLinks.EMPTY, player.getUUID());
            helper.assertTrue(row(player, drone.getUUID()).filter(LinkState.KnownShell::drone).isPresent(), "the drone is not on the list");
            space.save(null, true, false);
            player.server.getPlayerList().saveAll();
            RestartTests.crash();
        });
    }

    /** After the crash the list still names the drone as a drone, where it was saved, and the drone is there; picked up, it comes off. */
    @GameTest(template = "empty", timeoutTicks = 900)
    public static void aDroneRowOutlivesACrashAfterRestart(GameTestHelper helper) {
        ServerLevel space = TestPlayers.deepSpace(helper);
        ServerPlayer player = TestPlayers.joinAs(helper, RESTART_PLAYER);
        java.util.List<LinkState.KnownShell> drones = Links.state(player).shells().stream().filter(LinkState.KnownShell::drone).toList();
        helper.assertTrue(drones.size() == 1, "the list came back with " + drones.size() + " drone rows, not 1");
        UUID id = drones.get(0).shell();
        helper.assertTrue(drones.get(0).at().position().distanceTo(Vec3.atCenterOf(RESTART_SPOT)) < 0.01, "the row came back at " + drones.get(0).at().position());
        NaniteGameTests.inEntityTickingArea(helper, space, RESTART_SPOT, 1, () -> helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(space.getEntity(id) instanceof HelperDrone, "the drone is not back"))
                .thenExecute(() -> {
                    HelperDrone drone = (HelperDrone) space.getEntity(id);
                    helper.assertTrue(player.getUUID().equals(drone.owner()), "the drone came back with another owner");
                    player.setShiftKeyDown(true);
                    drone.interact(player, InteractionHand.MAIN_HAND);
                    player.setShiftKeyDown(false);
                    helper.assertTrue(row(player, id).isEmpty(), "the drone picked up after the restart stayed on the list");
                    player.getInventory().clearContent();
                    done(helper, player);
                }));
    }
}
