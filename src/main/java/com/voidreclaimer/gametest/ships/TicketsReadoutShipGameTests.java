package com.voidreclaimer.gametest.ships;

import com.voidreclaimer.debug.TicketsReadout;
import com.voidreclaimer.registry.ModBlocks;
import com.voidreclaimer.ship.ShipTickets;
import com.voidreclaimer.ship.Ships;
import com.voidreclaimer.space.ModDimensions;
import com.voidreclaimer.station.StationAnchorBlockEntity;
import com.voidreclaimer.station.StationAssembly;
import com.voidreclaimer.station.StationChunks;
import com.voidreclaimer.station.StationCoreBlockEntity;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** {@code debug tickets} on ships: each ship Sable holds for us, by name, and who holds it: a loaded station heart, or nobody known. */
@GameTestHolder(AeronauticsGameTests.NAMESPACE)
@PrefixGameTestTemplate(false)
public final class TicketsReadoutShipGameTests {
    private TicketsReadoutShipGameTests() {}

    @GameTest(template = "empty", timeoutTicks = 400)
    public static void ticketsNameEachHeldShipAndWhoHoldsIt(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1_585_000, 200, 0);
        String name = "Tickets 1585";
        MinecraftServer server = helper.getLevel().getServer();
        ServerLevel space = server.getLevel(ModDimensions.DEEP_SPACE);
        space.setChunkForced(pos.getX() >> 4, pos.getZ() >> 4, true);
        UUID nobody = UUID.randomUUID();
        ServerSubLevel[] ship = {null};
        UUID[] id = {null};
        StationCoreBlockEntity[] heart = {null};
        BlockPos[] core = {null};
        Runnable cleanUp = () -> {
            if (ship[0] != null) {
                ShipTickets.release(space, ship[0], nobody);
            }
            if (id[0] != null) {
                StationChunks.release(space, id[0]);
            }
            StationRigs.remove(server, space, pos, name);
            space.setChunkForced(pos.getX() >> 4, pos.getZ() >> 4, false);
        };
        helper.runAfterDelay(5, () -> {
            try {
                helper.assertTrue(StationRigs.anchorStation(server, space, pos, name) == StationAssembly.Result.ASSEMBLED, "the station did not assemble");
                StationAnchorBlockEntity anchor = StationRigs.anchorOf(space, name);
                core[0] = anchor.getBlockPos().south().above();
                space.setBlock(core[0], ModBlocks.STATION_CORE.get().defaultBlockState(), 3);
                heart[0] = (StationCoreBlockEntity) space.getBlockEntity(core[0]);
                id[0] = heart[0].id();
                ship[0] = Ships.shipAt(space, core[0]);
                helper.assertTrue(ship[0] != null, "the core is not aboard a ship");
            } catch (RuntimeException | AssertionError e) {
                cleanUp.run();
                throw e;
            }
        });
        // A just-placed core is a loaded heart only from its block entity's first tick (its onLoad).
        helper.runAfterDelay(9, () -> {
            try {
                StationChunks.tickCore(space, core[0], id[0]);
                ShipTickets.hold(space, ship[0], nobody);
                List<String> lines = TicketsReadout.lines(space);
                String shipId = ship[0].getUniqueId().toString().substring(0, 8);
                String line = lines.stream().filter(each -> each.contains("(" + shipId + "): held by ")).findFirst().orElse(null);
                helper.assertTrue(line != null, "the held ship is not listed: " + lines);
                helper.assertTrue(line.contains("the loaded heart of " + heart[0].stationName() + " at " + core[0].toShortString()),
                        "the core's hold is not named as its loaded heart's: " + line);
                helper.assertTrue(line.contains("nobody known (" + nobody.toString().substring(0, 8) + ")"), "a hold by an unknown id is not said: " + line);
            } finally {
                cleanUp.run();
            }
            helper.succeed();
        });
    }
}
