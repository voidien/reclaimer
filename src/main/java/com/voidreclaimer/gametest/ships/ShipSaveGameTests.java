package com.voidreclaimer.gametest.ships;

import static com.voidreclaimer.gametest.ships.AeronauticsGameTests.clearArea;
import static com.voidreclaimer.gametest.ships.AeronauticsGameTests.command;

import com.voidreclaimer.gametest.LeftBehind;
import com.voidreclaimer.link.WorldWrites;
import com.voidreclaimer.space.ModDimensions;
import com.voidreclaimer.station.DockingClampBlockEntity;
import com.voidreclaimer.station.StationAssembly;
import com.voidreclaimer.station.StationCoreBlockEntity;
import dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle;
import dev.ryanhcode.sable.api.sublevel.ServerSubLevelContainer;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import java.util.List;
import java.util.function.BiConsumer;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import org.joml.Quaterniond;
import org.joml.Vector3d;

/** A level's save and the ships on its list (Aeronautics suite). */
@GameTestHolder(AeronauticsGameTests.NAMESPACE)
@PrefixGameTestTemplate(false)
public final class ShipSaveGameTests {
    private ShipSaveGameTests() {}

    /**
     * A vessel docked in the tick a save falls on does not end the server (the full CI's crash of 2026-12-01, {@code ci-red-body-removed}).
     * The dock hands the vessel's blocks to the station and leaves the empty vessel to Sable, which marks it removed at once but keeps it on
     * the level's list until the level's next tick; its save asks every listed ship's body for its speed, and a removed one's is refused
     * ("Body has been removed"). Here the clamp docks after the level has ticked, as a clamp's own tick does, and the level saves in the same
     * tick, as an autosave would. A batch of its own: the save writes the whole level, and another test's ship emptied in that tick would
     * muddle the reading.
     */
    @GameTest(template = "empty", timeoutTicks = 300, batch = "ship_save_docked")
    public static void aVesselDockedInTheTickOfASaveDoesNotEndTheServer(GameTestHelper helper) {
        BlockPos pos = new BlockPos(167_000, 200, 3_000);
        MinecraftServer server = helper.getLevel().getServer();
        ServerLevel space = server.getLevel(ModDimensions.DEEP_SPACE);
        docked(helper, pos, "DockSaved", (vessel, docked) -> {
            ServerSubLevelContainer ships = SubLevelContainer.getContainer(space);
            // What the save meets: if Sable ever drops an emptied vessel at once, this says so, and the guard may be needless.
            boolean met = vessel.isRemoved() && ships.getAllSubLevels().contains(vessel);
            String crash = null;
            try {
                space.save(null, false, false);
            } catch (RuntimeException e) {
                crash = e.toString();
            }
            boolean listed = ships.getAllSubLevels().contains(vessel);
            StationGameTests.remove(server, space, pos, "DockSaved");
            helper.assertTrue(docked == DockingClampBlockEntity.Status.DOCKED, "the clamp did not dock: " + docked);
            helper.assertTrue(met, "the dock did not leave the vessel marked removed and still listed (removed " + vessel.isRemoved()
                    + "), so the save below proves nothing");
            helper.assertTrue(crash == null, "the level's save failed on the docked vessel still on its list: " + crash);
            helper.assertTrue(!listed, "the docked vessel is still on the level's list after the save");
            helper.succeed();
        });
    }

    /**
     * The mod's own write of the vessels ({@code WorldWrites.vessels}: a block lifted, a logout, after a dock) does not fail for a vessel docked
     * in the same tick, which is listed then as above. It said no, so a chest was not lifted, and after a logout no vessel was written. A batch
     * of its own, as above.
     */
    @GameTest(template = "empty", timeoutTicks = 300, batch = "vessels_written_docked")
    public static void aVesselDockedInTheTickOfAWriteDoesNotStopIt(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1_895_000, 200, 3_000);
        MinecraftServer server = helper.getLevel().getServer();
        ServerLevel space = server.getLevel(ModDimensions.DEEP_SPACE);
        docked(helper, pos, "DockWritten", (vessel, docked) -> {
            ServerSubLevelContainer ships = SubLevelContainer.getContainer(space);
            boolean met = vessel.isRemoved() && ships.getAllSubLevels().contains(vessel);
            boolean written = WorldWrites.vessels(space);
            boolean listed = ships.getAllSubLevels().contains(vessel);
            StationGameTests.remove(server, space, pos, "DockWritten");
            helper.assertTrue(docked == DockingClampBlockEntity.Status.DOCKED, "the clamp did not dock: " + docked);
            helper.assertTrue(met, "the dock did not leave the vessel marked removed and still listed (removed " + vessel.isRemoved()
                    + "), so the write below proves nothing");
            helper.assertTrue(written && !listed, "the vessels were written: " + written + ", the docked one is still listed: " + listed);
            helper.succeed();
        });
    }

    /**
     * The batch's look at each tick's start ({@link LeftBehind}, idea n1201h-marked-ships-check) names a vessel a dock left listed while
     * marked removed: at once, and in the batch's sightings at the next tick's start, by its name and the tick, in the
     * {@code VR_LEFT_MARKED_SHIPS} line. No save here, so the level's next tick takes the vessel off its list. A batch of its own, so no other
     * test's save takes the vessel off first.
     */
    @GameTest(template = "empty", timeoutTicks = 300, batch = "left_marked_ships")
    public static void aVesselLeftMarkedRemovedOverATickIsNamedAfterTheBatch(GameTestHelper helper) {
        BlockPos pos = new BlockPos(166_000, 200, 3_000);
        MinecraftServer server = helper.getLevel().getServer();
        ServerLevel space = server.getLevel(ModDimensions.DEEP_SPACE);
        docked(helper, pos, "DockMarked", (vessel, docked) -> {
            String id = vessel.getUniqueId().toString().substring(0, 8);
            long tick = space.getGameTime();
            boolean now = LeftBehind.markedNow(server).stream().anyMatch(one -> one.id().equals(id));
            helper.runAfterDelay(2, () -> {
                List<LeftBehind.Marked> seen = LeftBehind.seen().stream().filter(one -> one.id().equals(id)).toList();
                String line = LeftBehind.markedLine("left_marked_ships", seen);
                boolean listed = SubLevelContainer.getContainer(space).getAllSubLevels().contains(vessel);
                StationGameTests.remove(server, space, pos, "DockMarked");
                helper.assertTrue(docked == DockingClampBlockEntity.Status.DOCKED, "the clamp did not dock: " + docked);
                helper.assertTrue(now, "the look did not find the docked vessel listed while marked removed (removed " + vessel.isRemoved() + ")");
                helper.assertTrue(seen.size() == 1 && seen.get(0).tick() == tick, "the next tick's look did not note the vessel once, at the dock's game tick "
                        + tick + ": " + seen);
                helper.assertTrue(line != null && line.contains("vr_test_" + pos.getX() + " (" + id + ") in void_reclaimer:deep_space at game tick "),
                        "the line does not name the vessel: " + line);
                helper.assertTrue(!listed, "the level's tick did not take the docked vessel off its list");
                helper.succeed();
            });
        });
    }

    /**
     * A bar of three stones south of a station's Docking Clamp, as in {@code StationGameTests.aClampTellsOfAShipDockedAndLetGo}, named
     * {@code vr_test_<X>}, brought to the clamp and docked from the test, after the level has ticked as a clamp's own tick does; then
     * {@code then} gets the vessel and the dock's status in the same tick. It removes nothing: {@code then} removes the station.
     */
    private static void docked(GameTestHelper helper, BlockPos pos, String station,
            BiConsumer<ServerSubLevel, DockingClampBlockEntity.Status> then) {
        MinecraftServer server = helper.getLevel().getServer();
        ServerLevel space = server.getLevel(ModDimensions.DEEP_SPACE);
        space.setChunkForced(pos.getX() >> 4, pos.getZ() >> 4, true);
        helper.runAfterDelay(5, () -> {
            clearArea(server, space, pos);
            int x = pos.getX(), y = pos.getY(), z = pos.getZ();
            command(server, space, pos, "fill " + x + " " + y + " " + (z + 5) + " " + x + " " + y + " " + (z + 7) + " minecraft:stone");
            command(server, space, pos, "sable assemble connected " + x + " " + y + " " + (z + 5));
            helper.runAfterDelay(2, () -> {
                AeronauticsGameTests.nameShip(server, space, pos.south(6));
                command(server, space, pos, "setblock " + x + " " + y + " " + z + " void_reclaimer:station_core[facing=north]");
                command(server, space, pos, "setblock " + x + " " + y + " " + (z + 1) + " minecraft:stone");
                command(server, space, pos, "setblock " + x + " " + y + " " + (z + 2) + " void_reclaimer:docking_clamp[facing=south]");
                StationCoreBlockEntity core = (StationCoreBlockEntity) space.getBlockEntity(pos);
                core.setStationName(station);
                helper.assertTrue(StationAssembly.assemble(core) == StationAssembly.Result.ASSEMBLED, "station assembly failed");
                helper.runAfterDelay(5, () -> {
                    ServerSubLevel vessel = StationGameTests.shipNamed(space, "vr_test_" + x);
                    DockingClampBlockEntity clamp = StationGameTests.clampOf(space, station);
                    helper.assertTrue(vessel != null && clamp != null, "no vessel or clamp");
                    RigidBodyHandle.of(vessel).teleport(new Vector3d(vessel.logicalPose().position()).add(0, 0, -1.9),
                            new Quaterniond(vessel.logicalPose().orientation()));
                    helper.runAfterDelay(5, () -> then.accept(vessel, clamp.dock()));
                });
            });
        });
    }
}
