package com.voidreclaimer.gametest.ships;

import static com.voidreclaimer.gametest.ships.AeronauticsGameTests.clearArea;
import static com.voidreclaimer.gametest.ships.AeronauticsGameTests.command;

import com.voidreclaimer.ship.ShipTickets;
import com.voidreclaimer.space.ModDimensions;
import com.voidreclaimer.station.StationAssembly;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Sable's force-load tickets, proved before anything relies on them. */
@GameTestHolder(AeronauticsGameTests.NAMESPACE)
@PrefixGameTestTemplate(false)
public final class ShipTicketGameTests {
    private static final BlockPos RESTART_SPOT = new BlockPos(107_000, 200, 3_000);
    private static final UUID RESTART_HOLDER = new UUID(1L, 2L);
    /** Well past the 25 ticks a ship took to unload once it was let go. */
    private static final int HELD_TICKS = 200;

    private ShipTicketGameTests() {}

    /** The same ship both ways: held, it stays loaded and readable; let go, it unloads, so the ticket is what kept it. */
    @GameTest(template = "empty", timeoutTicks = 1400)
    public static void aHeldShipStaysLoadedWithNothingNearIt(GameTestHelper helper) {
        // Before anything here touches ShipTickets. Sable looks the type up by name when it loads its tickets; with no such type
        // it drops them and the ship stays unloaded after a restart. Seen with a real restart; a GameTest cannot do one.
        helper.assertTrue(dev.ryanhcode.sable.api.sublevel.ticket.SubLevelLoadingTicketType.byName(com.voidreclaimer.VoidReclaimer.id("hold")) != null,
                "the ticket type was not made when the mod started");
        BlockPos pos = new BlockPos(106_000, 200, 3_000);
        String name = "vr_test_" + pos.getX();
        UUID holder = UUID.randomUUID();
        MinecraftServer server = helper.getLevel().getServer();
        ServerLevel space = server.getLevel(ModDimensions.DEEP_SPACE);
        int chunkX = pos.getX() >> 4, chunkZ = pos.getZ() >> 4;
        space.setChunkForced(chunkX, chunkZ, true);
        helper.runAfterDelay(5, () -> {
            clearArea(server, space, pos);
            command(server, space, pos, "fill " + pos.getX() + " " + pos.getY() + " " + pos.getZ() + " " + pos.getX() + " " + pos.getY() + " " + (pos.getZ() + 2) + " minecraft:stone");
            command(server, space, pos, "sable assemble connected " + pos.getX() + " " + pos.getY() + " " + pos.getZ());
            helper.runAfterDelay(2, () -> {
                AeronauticsGameTests.nameShip(server, space, pos.south());
                var ship = StationGameTests.shipNamed(space, name);
                helper.assertTrue(ship != null, "the ship was not built");
                BlockPos block = StationAssembly.blocksOf(space, ship).get(0);
                helper.assertTrue(ShipTickets.hold(space, ship, holder), "the ticket was refused");
                helper.assertFalse(ShipTickets.hold(space, ship, holder), "the same holder held it twice");
                space.setChunkForced(chunkX, chunkZ, false);
                helper.runAfterDelay(HELD_TICKS, () -> {
                    var held = StationGameTests.shipNamed(space, name);
                    boolean readable = space.getBlockState(block).is(Blocks.STONE);
                    helper.assertTrue(held != null, "the ship unloaded while it was held");
                    helper.assertTrue(readable, "the ship stayed but its blocks cannot be read");
                    helper.assertTrue(ShipTickets.release(space, held, holder), "the holder did not hold it");
                    helper.assertFalse(ShipTickets.release(space, held, holder), "let go of twice");
                    StationGameTests.whenShip(helper, space, name, false, 80, () -> {
                        space.setChunkForced(chunkX, chunkZ, true);
                        StationGameTests.whenShip(helper, space, name, true, 80, () -> {
                            StationGameTests.remove(server, space, pos, name);
                            helper.succeed();
                        });
                    });
                });
            });
        });
    }

    /** Sable finds a ticket's type by name when it loads, so this is what breaks if the type is not made at start-up. */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aHeldShipLoadsItselfBeforeRestart(GameTestHelper helper) {
        BlockPos pos = RESTART_SPOT;
        MinecraftServer server = helper.getLevel().getServer();
        ServerLevel space = server.getLevel(ModDimensions.DEEP_SPACE);
        int chunkX = pos.getX() >> 4, chunkZ = pos.getZ() >> 4;
        space.setChunkForced(chunkX, chunkZ, true);
        helper.runAfterDelay(5, () -> {
            clearArea(server, space, pos);
            command(server, space, pos, "fill " + pos.getX() + " " + pos.getY() + " " + pos.getZ() + " " + pos.getX() + " " + pos.getY() + " " + (pos.getZ() + 2) + " minecraft:stone");
            command(server, space, pos, "sable assemble connected " + pos.getX() + " " + pos.getY() + " " + pos.getZ());
            helper.runAfterDelay(2, () -> {
                AeronauticsGameTests.nameShip(server, space, pos.south());
                var ship = StationGameTests.shipNamed(space, "vr_test_" + pos.getX());
                helper.assertTrue(ship != null, "the ship was not built");
                helper.assertTrue(ShipTickets.hold(space, ship, RESTART_HOLDER), "the ticket was refused");
                space.setChunkForced(chunkX, chunkZ, false);
                helper.runAfterDelay(60, helper::succeed);
            });
        });
    }

    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aHeldShipLoadsItselfAfterRestart(GameTestHelper helper) {
        MinecraftServer server = helper.getLevel().getServer();
        ServerLevel space = server.getLevel(ModDimensions.DEEP_SPACE);
        String name = "vr_test_" + RESTART_SPOT.getX();
        StationGameTests.whenShip(helper, space, name, true, 40, () -> {
            ShipTickets.release(space, StationGameTests.shipNamed(space, name), RESTART_HOLDER);
            StationGameTests.remove(server, space, RESTART_SPOT, name);
            helper.succeed();
        });
    }

    private static final BlockPos WORN_SPOT = new BlockPos(233_000, 200, 3_000);
    private static final UUID WORN_HOLDER = new UUID(1L, 3L);

    /**
     * Block wear lives in a block's state (block wear PR 1), and a vessel's blocks are saved by Sable with their states, which the world-only
     * pair {@code aWornHullOutlivesARestart} does not cover: a damaged gondola hull aboard a held vessel is read back from the disk, in the
     * vessel's plot, as damaged.
     */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aWornVesselOutlivesARestartBeforeRestart(GameTestHelper helper) {
        BlockPos pos = WORN_SPOT;
        MinecraftServer server = helper.getLevel().getServer();
        ServerLevel space = server.getLevel(ModDimensions.DEEP_SPACE);
        int chunkX = pos.getX() >> 4, chunkZ = pos.getZ() >> 4;
        space.setChunkForced(chunkX, chunkZ, true);
        helper.runAfterDelay(5, () -> {
            clearArea(server, space, pos);
            command(server, space, pos, "fill " + pos.getX() + " " + pos.getY() + " " + pos.getZ() + " " + pos.getX() + " " + pos.getY() + " " + (pos.getZ() + 2) + " minecraft:stone");
            space.setBlock(pos.south(), com.voidreclaimer.registry.ModBlocks.GONDOLA_HULL.get().defaultBlockState()
                    .setValue(com.voidreclaimer.api.blockwear.BlockWearStage.STAGE, com.voidreclaimer.api.blockwear.BlockWearStage.DAMAGED), 3);
            command(server, space, pos, "sable assemble connected " + pos.getX() + " " + pos.getY() + " " + pos.getZ());
            helper.runAfterDelay(2, () -> {
                AeronauticsGameTests.nameShip(server, space, pos.south());
                var ship = StationGameTests.shipNamed(space, "vr_test_" + pos.getX());
                helper.assertTrue(ship != null, "the ship was not built");
                helper.assertTrue(hullAboard(space, ship) == com.voidreclaimer.api.blockwear.BlockWearStage.DAMAGED, "aboard, before the restart, the hull is at stage " + hullAboard(space, ship));
                helper.assertTrue(ShipTickets.hold(space, ship, WORN_HOLDER), "the ticket was refused");
                space.setChunkForced(chunkX, chunkZ, false);
                helper.runAfterDelay(60, helper::succeed);
            });
        });
    }

    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aWornVesselOutlivesARestartAfterRestart(GameTestHelper helper) {
        MinecraftServer server = helper.getLevel().getServer();
        ServerLevel space = server.getLevel(ModDimensions.DEEP_SPACE);
        String name = "vr_test_" + WORN_SPOT.getX();
        StationGameTests.whenShip(helper, space, name, true, 40, () -> {
            var ship = StationGameTests.shipNamed(space, name);
            int hull = hullAboard(space, ship);
            ShipTickets.release(space, ship, WORN_HOLDER);
            StationGameTests.remove(server, space, WORN_SPOT, name);
            helper.assertTrue(hull == com.voidreclaimer.api.blockwear.BlockWearStage.DAMAGED, "aboard, after the restart, the hull is at stage " + hull + " (-1: none aboard)");
            helper.succeed();
        });
    }

    /** The wear stage of the gondola hull aboard {@code ship} as the vessel's plot has it, or -1 for none. */
    private static int hullAboard(ServerLevel space, dev.ryanhcode.sable.sublevel.ServerSubLevel ship) {
        int found = -1;
        for (BlockPos aboard : com.voidreclaimer.station.StationAssembly.blocksOf(space, ship)) {
            var state = space.getBlockState(aboard);
            if (state.is(com.voidreclaimer.registry.ModBlocks.GONDOLA_HULL.get())) {
                found = com.voidreclaimer.api.blockwear.BlockWearStage.of(state);
            }
        }
        return found;
    }
}
