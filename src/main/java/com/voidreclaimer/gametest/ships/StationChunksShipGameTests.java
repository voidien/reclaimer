package com.voidreclaimer.gametest.ships;

import com.voidreclaimer.registry.ModBlocks;
import com.voidreclaimer.ship.ShipTickets;
import com.voidreclaimer.ship.Ships;
import com.voidreclaimer.space.ModDimensions;
import com.voidreclaimer.station.StationAnchorBlockEntity;
import com.voidreclaimer.station.StationAssembly;
import com.voidreclaimer.station.StationChunks;
import com.voidreclaimer.station.StationCoreBlockEntity;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * A Station Core aboard a ship holds that ship with Sable's ticket, and only that one: a hold its id left on another ship (a core carried
 * off by a split or a contraption, which tells its old ship nothing) is let go at the core's next look, and breaking the core lets go of all.
 */
@GameTestHolder(AeronauticsGameTests.NAMESPACE)
@PrefixGameTestTemplate(false)
public final class StationChunksShipGameTests {
    private StationChunksShipGameTests() {}

    @GameTest(template = "empty", timeoutTicks = 400)
    public static void aCoreAboardHoldsItsOwnShipAndLetsGoOfOneItLeft(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1_578_000, 200, 0);
        BlockPos otherPos = pos.east(30);
        String name = "Chunks 1578";
        String other = "Chunks 1578b";
        MinecraftServer server = helper.getLevel().getServer();
        ServerLevel space = server.getLevel(ModDimensions.DEEP_SPACE);
        space.setChunkForced(pos.getX() >> 4, pos.getZ() >> 4, true);
        space.setChunkForced(otherPos.getX() >> 4, otherPos.getZ() >> 4, true);
        helper.runAfterDelay(5, () -> {
            try {
                helper.assertTrue(StationRigs.anchorStation(server, space, pos, name) == StationAssembly.Result.ASSEMBLED, "the station did not assemble");
                helper.assertTrue(StationRigs.anchorStation(server, space, otherPos, other) == StationAssembly.Result.ASSEMBLED, "the other did not assemble");
                StationAnchorBlockEntity anchor = StationRigs.anchorOf(space, name);
                StationAnchorBlockEntity otherAnchor = StationRigs.anchorOf(space, other);
                BlockPos core = anchor.getBlockPos().south().above();
                space.setBlock(core, ModBlocks.STATION_CORE.get().defaultBlockState(), 3);
                UUID id = ((StationCoreBlockEntity) space.getBlockEntity(core)).id();
                ServerSubLevel ship = Ships.shipAt(space, core);
                ServerSubLevel left = Ships.shipAt(space, otherAnchor.getBlockPos());
                helper.assertTrue(ship != null && left != null && ship != left, "the core is not aboard a ship of its own");
                ShipTickets.hold(space, left, id);

                StationChunks.tickCore(space, core, id);
                Set<UUID> held = ShipTickets.heldBy(space, id);
                helper.assertTrue(held.equals(Set.of(ship.getUniqueId())), "after the core's look its id holds " + held + ", not only its own ship "
                        + ship.getUniqueId());
                space.removeBlock(core, false);
                helper.assertTrue(ShipTickets.heldBy(space, id).isEmpty(), "a broken core's id still holds " + ShipTickets.heldBy(space, id));
            } finally {
                StationRigs.remove(server, space, pos, name);
                StationRigs.remove(server, space, otherPos, other);
                space.setChunkForced(pos.getX() >> 4, pos.getZ() >> 4, false);
                space.setChunkForced(otherPos.getX() >> 4, otherPos.getZ() >> 4, false);
            }
            helper.succeed();
        });
    }
}
