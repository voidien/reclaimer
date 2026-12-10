package com.voidreclaimer.gametest.control;

import com.voidreclaimer.control.BlockFinder;
import com.voidreclaimer.control.BlockIdentity;
import com.voidreclaimer.gametest.HeldDecks;
import com.voidreclaimer.gametest.TestAreas;
import com.voidreclaimer.gametest.TestPlayers;
import com.voidreclaimer.gametest.ships.AeronauticsGameTests;
import com.voidreclaimer.gametest.ships.StationGameTests;
import com.voidreclaimer.registry.ModAttachments;
import com.voidreclaimer.ship.ShipTickets;
import com.voidreclaimer.ship.Ships;
import com.voidreclaimer.station.StationAssembly;
import com.voidreclaimer.station.StationCoreBlockEntity;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import org.joml.Quaterniond;

/**
 * A block's stable id through a ship's assembly and back ({@link BlockFinder}; the owner's answer {@code cp-pin-identity}): a reference
 * that kept a block's place and world point finds it aboard, in the ship's plot, and again once the ship is set down. Part of the
 * Aeronautics suite; the world's tests are {@code BlockIdentityGameTests}.
 */
@GameTestHolder(AeronauticsGameTests.NAMESPACE)
@PrefixGameTestTemplate(false)
public final class BlockIdentityShipGameTests {
    private BlockIdentityShipGameTests() {}

    /**
     * A chest with an id on a station's deck: assembled, it is found aboard from its old place and world point, near that point; set down,
     * it is found in the world again from its place aboard and its world point there.
     */
    @GameTest(template = "empty", timeoutTicks = 500)
    public static void anIdBlockIsFoundAboardAndAgainOnceSetDown(GameTestHelper helper) {
        BlockPos pos = new BlockPos(855_000, 200, 3_000);
        MinecraftServer server = helper.getLevel().getServer();
        ServerLevel space = TestPlayers.deepSpace(helper);
        space.setChunkForced(pos.getX() >> 4, pos.getZ() >> 4, true);
        helper.runAfterDelay(5, () -> {
            AeronauticsGameTests.clearArea(server, space, pos);
            int x = pos.getX(), y = pos.getY(), z = pos.getZ();
            AeronauticsGameTests.command(server, space, pos, "setblock " + x + " " + y + " " + z + " void_reclaimer:station_core[facing=north]");
            AeronauticsGameTests.command(server, space, pos, "fill " + x + " " + y + " " + (z + 1) + " " + x + " " + y + " " + (z + 3) + " minecraft:stone");
            BlockPos chest = pos.offset(0, 1, 2);
            space.setBlock(chest, Blocks.CHEST.defaultBlockState(), 3);
            UUID id = BlockIdentity.idOf(space.getBlockEntity(chest)).orElseThrow();
            Vec3 world = Vec3.atCenterOf(chest);
            StationCoreBlockEntity core = (StationCoreBlockEntity) space.getBlockEntity(pos);
            core.setStationName("Id Hull");
            helper.assertTrue(StationAssembly.assemble(core) == StationAssembly.Result.ASSEMBLED, "assembly failed");
            helper.runAfterDelay(10, () -> {
                List<String> problems = new ArrayList<>();
                StationCoreBlockEntity moved = StationGameTests.coreOf(space, "Id Hull");
                if (moved == null || moved.ship() == null) {
                    AeronauticsGameTests.clearArea(server, space, pos);
                    helper.fail("no assembled core named Id Hull");
                    return;
                }
                Optional<BlockFinder.Found> aboard = BlockFinder.find(space, id, chest, world);
                if (aboard.isEmpty() || Ships.shipAt(space, aboard.get().place()) == null || aboard.get().world().distanceTo(world) > 1.0) {
                    problems.add("assembled, the chest was found as " + aboard);
                }
                StationAssembly.Result result = StationAssembly.disassemble(moved);
                helper.runAfterDelay(10, () -> {
                    if (result != StationAssembly.Result.DISASSEMBLED) {
                        StationGameTests.remove(server, space, pos, "\"Id Hull\"");
                        problems.add("setting down: " + result);
                    } else if (aboard.isPresent()) {
                        Optional<BlockFinder.Found> down = BlockFinder.find(space, id, aboard.get().place(), aboard.get().world());
                        if (down.isEmpty() || Ships.inPlots(space, down.get().place()) || down.get().blockEntity() != space.getBlockEntity(down.get().place())) {
                            problems.add("set down, the chest was found as " + down);
                        }
                    }
                    AeronauticsGameTests.clearArea(server, space, pos);
                    helper.assertTrue(problems.isEmpty(), String.join("; ", problems));
                    helper.succeed();
                });
            });
        });
    }

    /**
     * A chest with an id aboard a deck is found at its place in the plot; the moment the deck is removed its plot lingers, and the chest is
     * not found: its blocks are nowhere in the world now. (With Sable 2.0.6 the removed plot's chunk no longer lists the chest at once, so
     * {@code BlockFinder}'s lingering check is a guard this test cannot fault: block-identity's note.)
     */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void anIdBlockIsNotFoundOnceItsShipIsRemoved(GameTestHelper helper) {
        BlockPos pos = new BlockPos(857_000, 80, 23_000);
        ServerLevel space = TestPlayers.deepSpace(helper);
        TestAreas.inEntityTickingArea(helper, space, pos, 2, () -> {
            HeldDecks.Deck deck = HeldDecks.build(space, pos, 1, new Quaterniond(), (level, top) -> level.setBlock(top, Blocks.CHEST.defaultBlockState(), 3));
            boolean removed = false;
            try {
                BlockEntity chest = null;
                for (BlockEntity entity : Ships.entitiesOf(space, deck.ship())) {
                    if (entity instanceof ChestBlockEntity) {
                        chest = entity;
                    }
                }
                helper.assertTrue(chest != null, "no chest aboard the deck");
                BlockPos plot = chest.getBlockPos();
                UUID id = BlockIdentity.idOf(chest).orElseThrow();
                Vec3 world = Ships.worldCentre(space, plot);
                Optional<BlockFinder.Found> aboard = BlockFinder.find(space, id, plot, world);
                helper.assertTrue(aboard.isPresent() && aboard.get().place().equals(plot), "the chest was not found aboard: " + aboard);
                deck.remove(space);
                removed = true;
                // In the same tick: another test's new ship could take the freed plot a few ticks later.
                helper.assertTrue(Ships.lingering(space, plot), "the removed deck's plot is not lingering at " + plot);
                Optional<BlockFinder.Found> gone = BlockFinder.find(space, id, plot, world);
                helper.assertTrue(gone.isEmpty(), "a chest in a removed ship's lingering plot was found: " + gone);
                helper.succeed();
            } finally {
                if (!removed) {
                    deck.remove(space);
                }
            }
        });
    }

    /** Where {@link #aBlockIdOutlivesAssemblyAndARestartBeforeRestart}'s deck is built, and the ticket that keeps its ship loaded. */
    private static final BlockPos RESTART_SPOT = new BlockPos(856_000, 200, 3_000);
    private static final UUID RESTART_HOLDER = new UUID(46L, 856L);
    /** The id a reference kept for the chest, set as {@link BlockIdentity#idOf} would. */
    private static final UUID RESTART_ID = new UUID(46L, 8561L);

    /** Before: a chest holding a reference's id on a deck that is assembled into a ship, kept loaded by a ticket; found aboard. */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aBlockIdOutlivesAssemblyAndARestartBeforeRestart(GameTestHelper helper) {
        BlockPos pos = RESTART_SPOT;
        MinecraftServer server = helper.getLevel().getServer();
        ServerLevel space = TestPlayers.deepSpace(helper);
        int chunkX = pos.getX() >> 4, chunkZ = pos.getZ() >> 4;
        space.setChunkForced(chunkX, chunkZ, true);
        helper.runAfterDelay(5, () -> {
            AeronauticsGameTests.clearArea(server, space, pos);
            int x = pos.getX(), y = pos.getY(), z = pos.getZ();
            AeronauticsGameTests.command(server, space, pos, "fill " + x + " " + y + " " + z + " " + (x + 2) + " " + y + " " + (z + 2) + " minecraft:stone");
            BlockPos chest = pos.above();
            space.setBlock(chest, Blocks.CHEST.defaultBlockState(), 3);
            space.getBlockEntity(chest).setData(ModAttachments.BLOCK_ID.get(), RESTART_ID);
            List<String> log = new ArrayList<>(AeronauticsGameTests.command(server, space, pos, "sable assemble connected " + x + " " + y + " " + z));
            helper.runAfterDelay(1, () -> {
                AeronauticsGameTests.nameShip(server, space, pos);
                var ship = AeronauticsGameTests.shipNamed(space, pos);
                helper.assertTrue(ship != null, "the ship was not built: " + log);
                helper.assertTrue(ShipTickets.hold(space, ship, RESTART_HOLDER), "the ticket was refused");
                space.setChunkForced(chunkX, chunkZ, false);
                helper.runAfterDelay(5, () -> {
                    Optional<BlockFinder.Found> aboard = BlockFinder.find(space, RESTART_ID, chest, Vec3.atCenterOf(chest));
                    helper.assertTrue(aboard.isPresent() && Ships.shipAt(space, aboard.get().place()) == ship, "the chest was not found aboard: " + aboard);
                    helper.succeed();
                });
            });
        });
    }

    /** After: the ship back, the chest is found aboard by its id from its place and world point before the assembly. */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aBlockIdOutlivesAssemblyAndARestartAfterRestart(GameTestHelper helper) {
        BlockPos pos = RESTART_SPOT;
        MinecraftServer server = helper.getLevel().getServer();
        ServerLevel space = TestPlayers.deepSpace(helper);
        StationGameTests.whenShip(helper, space, "vr_test_" + pos.getX(), true, 40, () -> helper.runAfterDelay(5, () -> {
            var ship = AeronauticsGameTests.shipNamed(space, pos);
            BlockPos chest = pos.above();
            Optional<BlockFinder.Found> aboard = BlockFinder.find(space, RESTART_ID, chest, Vec3.atCenterOf(chest));
            boolean onShip = aboard.isPresent() && Ships.shipAt(space, aboard.get().place()) == ship;
            ShipTickets.release(space, ship, RESTART_HOLDER);
            AeronauticsGameTests.removeShip(server, space, pos);
            helper.assertTrue(onShip, "after the restart, the chest was found as " + aboard);
            helper.succeed();
        }));
    }
}
