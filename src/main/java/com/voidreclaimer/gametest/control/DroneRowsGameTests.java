package com.voidreclaimer.gametest.control;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.gametest.RestartTests;
import com.voidreclaimer.gametest.TestAreas;
import com.voidreclaimer.gametest.TestPlayers;
import com.voidreclaimer.helper.HelperDrone;
import com.voidreclaimer.helper.HelperLinks;
import com.voidreclaimer.link.LinkState;
import com.voidreclaimer.link.Links;
import com.voidreclaimer.link.ShellRow;
import com.voidreclaimer.link.Signal;
import com.voidreclaimer.registry.ModAttachments;
import java.util.List;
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
     * A drone placed by its owner goes on their list as a drone, where it stands, and the seat's picker offers it as one; a drone with no
     * owner goes on nobody's. Picked up by hand, or knocked down to its item, it comes off the list.
     */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void anOwnedDroneIsListedUntilItIsPickedUpOrKnockedDown(GameTestHelper helper) {
        BlockPos origin = new BlockPos(151_200, 80, 0);
        TestAreas.inEntityTickingArea(helper, origin, 1, () -> {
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
            helper.assertTrue(Signal.rows(player).stream().filter(ShellRow::drone).map(ShellRow::shell).toList().equals(List.of(picked.getUUID(), knocked.getUUID())),
                    "the seat's picker does not offer both drones, as drones: " + Signal.rows(player));
            // Each loaded drone's row has its battery (drone takeover PR 4a), as the drone has it.
            picked.setBattery(0.3f);
            knocked.setBattery(0.75f);
            List<Float> batteries = Signal.rows(player).stream().filter(ShellRow::drone).map(ShellRow::battery).toList();
            helper.assertTrue(batteries.equals(List.of(0.3f, 0.75f)) && Signal.rows(player).stream().allMatch(ShellRow::showsBattery),
                    "the drones' rows show batteries " + batteries + ", not 0.3 and 0.75");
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
        TestAreas.inEntityTickingArea(helper, origin, 1, () -> {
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

    /**
     * A drone whose chunk really unloads (no removal reason when it leaves) has its row written at its last place (drone-index-3), not
     * left where the once-a-second look last moved it from chunk to chunk: its owner is online far away, and the drone stepped 3 blocks
     * within its chunk just before the unload.
     */
    @GameTest(template = "empty", timeoutTicks = 900)
    public static void aDroneWhoseChunkUnloadsHasItsRowAtItsLastPlace(GameTestHelper helper) {
        BlockPos origin = new BlockPos(152_400, 80, 0);
        BlockPos spot = new BlockPos(152_400, 80, 1_600);
        TestAreas.inEntityTickingArea(helper, origin, 1, () -> {
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, origin.getX() + 0.5, origin.getY(), origin.getZ() + 0.5);
            player.setData(ModAttachments.LINK, LinkState.NONE);
            ServerLevel space = player.serverLevel();
            TestAreas.inEntityTickingArea(helper, space, spot, 1, () -> {
                HelperDrone drone = drone(player, Vec3.atCenterOf(spot), player.getUUID());
                UUID id = drone.getUUID();
                Vec3 last = Vec3.atCenterOf(spot).add(3.0, 0.0, 0.0);
                helper.runAfterDelay(25, () -> {
                    drone.setPos(last);
                    net.minecraft.world.level.ChunkPos chunk = new net.minecraft.world.level.ChunkPos(spot);
                    for (long forced : space.getForcedChunks().toLongArray()) {
                        net.minecraft.world.level.ChunkPos at = new net.minecraft.world.level.ChunkPos(forced);
                        if (at.getChessboardDistance(chunk) <= 2) {
                            space.setChunkForced(at.x, at.z, false);
                        }
                    }
                    helper.startSequence()
                            .thenWaitUntil(() -> helper.assertTrue(space.getEntity(id) == null && !space.areEntitiesLoaded(chunk.toLong()), "the drone's chunk has not unloaded"))
                            .thenExecute(() -> {
                                Optional<LinkState.KnownShell> row = row(player, id);
                                helper.assertTrue(row.filter(LinkState.KnownShell::drone).isPresent(), "a drone whose chunk unloaded came off the list");
                                helper.assertTrue(row.get().at().position().distanceTo(last) < 0.01,
                                        "the unload did not write the drone's row at its last place " + last + ": " + row.get().at().position());
                                done(helper, player);
                            });
                });
            });
        });
    }

    /**
     * Drone takeover 2c's picker rows (the owner's answers {@code n1117g-drone-numbers} and {@code n1117g-drone-death-list}): a drone is
     * numbered among the shells in the order they went on the list, and offered at a seat and in the hop picker as a drone; the death screen
     * leaves it out but keeps the numbers, and its choice can't name it. The rows cross
     * the wire whole. A working drone's row follows it out of its chunk, so a link looks for it where it is.
     */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aDroneIsNumberedAmongTheShellsButNotOfferedAfterADeath(GameTestHelper helper) {
        BlockPos origin = new BlockPos(163_000, 80, 0);
        TestAreas.inEntityTickingArea(helper, origin, 2, () -> {
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, origin.getX() + 0.5, origin.getY(), origin.getZ() + 0.5);
            player.setData(ModAttachments.LINK, LinkState.NONE);
            LinkState.Place near = new LinkState.Place(player.level().dimension(), player.position().add(4.0, 0.0, 0.0), 0f, 0f);
            UUID first = new UUID(0x2C0L, 1L);
            UUID last = new UUID(0x2C0L, 3L);
            player.setData(ModAttachments.LINK, Links.state(player).withKnown(new LinkState.KnownShell(first, 0L, near, false, false)));
            HelperDrone drone = drone(player, player.position().add(0.0, 0.0, 3.0), player.getUUID());
            player.setData(ModAttachments.LINK, Links.state(player).withKnown(new LinkState.KnownShell(last, 0L, near, false, false)));
            List<ShellRow> rows = Signal.rows(player);
            helper.assertTrue(rows.stream().map(ShellRow::shell).toList().equals(List.of(first, drone.getUUID(), last))
                    && rows.stream().map(ShellRow::number).toList().equals(List.of(1, 2, 3)), "the seat does not number shells and drones together: " + rows);
            helper.assertTrue(!rows.get(0).showsBattery() && rows.get(0).battery() == ShellRow.NO_BATTERY && rows.get(1).showsBattery()
                    && rows.get(1).battery() == drone.battery() && !rows.get(2).showsBattery(), "a shell's row shows a battery, or the drone's doesn't: " + rows);
            helper.assertTrue(!rows.get(0).drone() && rows.get(1).drone() && !rows.get(2).drone(), "the seat's rows do not say which is the drone: " + rows);
            List<ShellRow> death = Links.deathRows(player);
            helper.assertTrue(death.stream().map(ShellRow::shell).toList().equals(List.of(first, last))
                    && death.stream().map(ShellRow::number).toList().equals(List.of(1, 3)), "the death screen offers a drone, or renumbers: " + death);
            Links.chooseWake(player, Optional.of(drone.getUUID()));
            helper.assertTrue(Links.wakeChoice(player).isEmpty(), "the death screen's choice took a drone");
            Links.chooseWake(player, Optional.of(last));
            helper.assertTrue(Links.wakeChoice(player).equals(Optional.of(last)), "the death screen's choice did not take a shell");
            Links.chooseWake(player, Optional.empty());
            player.setData(ModAttachments.LINK, Links.state(player).withLink(new LinkState.Link(first, 1L, new net.minecraft.nbt.CompoundTag(), near)));
            List<ShellRow> hop = Signal.hopRows(player);
            helper.assertTrue(hop.stream().map(ShellRow::shell).toList().equals(List.of(drone.getUUID(), last)) && hop.get(0).drone()
                    && hop.stream().map(ShellRow::number).toList().equals(List.of(2, 3)), "the hop picker does not offer the drone, offers the worn shell, or renumbers: " + hop);
            io.netty.buffer.ByteBuf wire = io.netty.buffer.Unpooled.buffer();
            try {
                rows.forEach(row -> ShellRow.STREAM_CODEC.encode(wire, row));
                List<ShellRow> read = new java.util.ArrayList<>();
                rows.forEach(row -> read.add(ShellRow.STREAM_CODEC.decode(wire)));
                helper.assertTrue(read.equals(rows) && !wire.isReadable(), "the rows do not cross the wire whole: " + read);
            } finally {
                wire.release();
            }
            drone.setPos(drone.position().add(20.0, 0.0, 0.0));
            com.voidreclaimer.link.DroneRows.moved(drone);
            Vec3 listed = row(player, drone.getUUID()).orElseThrow().at().position();
            helper.assertTrue(listed.distanceTo(drone.position()) < 0.01, "the row stayed behind a drone that left its chunk: " + listed + ", not " + drone.position());
            drone.discard();
            done(helper, player);
        });
    }

    /** A save of its level brings a drone's row up to where it is. Its own batch: a save counts for every player's list. */
    @GameTest(template = "empty", timeoutTicks = 300, batch = "drone_rows_save")
    public static void aSaveKeepsTrackOfADrone(GameTestHelper helper) {
        BlockPos origin = new BlockPos(151_600, 80, 0);
        TestAreas.inEntityTickingArea(helper, origin, 1, () -> {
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
        TestAreas.inEntityTickingArea(helper, space, RESTART_SPOT, 1, () -> {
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
        TestAreas.inEntityTickingArea(helper, space, RESTART_SPOT, 1, () -> helper.startSequence()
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
