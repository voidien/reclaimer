package com.voidreclaimer.gametest.debug;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.gametest.LeftBehind;
import com.voidreclaimer.gametest.TestAreas;
import com.voidreclaimer.gametest.TestPlayers;
import com.voidreclaimer.registry.ModAttachments;
import dev.ryanhcode.sable.api.SubLevelAssemblyHelper;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import dev.ryanhcode.sable.sublevel.storage.SubLevelRemovalReason;
import java.util.Comparator;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.TicketType;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** The lines after each batch that name the chunk tickets, ships and lit portal panes it left ({@link LeftBehind}, n1201a-i-tests). */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class LeftBehindGameTests {
    /** A ticket that never runs out, as a mod's chunk loader would hold. */
    private static final TicketType<ChunkPos> KEPT = TicketType.create("void_reclaimer_test_left", Comparator.comparingLong(ChunkPos::toLong));

    /**
     * Between two looks at the server, in one tick, a ship is made and named, a chunk gets a ticket that never runs out and a pane goes
     * on the deep space portal list: each kind gets its line, naming it. A forced chunk alone (the test's own) gets none. All three are
     * taken away before the checks.
     */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aShipAChunkTicketAndAPaneABatchLeavesEachGetALine(GameTestHelper helper) {
        BlockPos at = new BlockPos(619_000, 80, 0);
        ServerLevel space = TestPlayers.deepSpace(helper);
        TestAreas.inLoadedArea(helper, at, 2, () -> {
            ChunkPos far = new ChunkPos((at.getX() >> 4) + 40, at.getZ() >> 4);
            BlockPos pane = at.above(5);
            LeftBehind.Held before = LeftBehind.held(space.getServer());
            space.setBlock(at, Blocks.IRON_BLOCK.defaultBlockState(), 3);
            var gathered = SubLevelAssemblyHelper.gatherConnectedBlocks(at, space, 10, null);
            ServerSubLevel ship = SubLevelAssemblyHelper.assembleBlocks(space, at, gathered.blocks(), gathered.boundingBox());
            if (ship != null) {
                ship.setName("vr_test_" + at.getX());
            }
            space.getChunkSource().addRegionTicket(KEPT, far, 1, far);
            space.setData(ModAttachments.PORTAL_PANES, space.getData(ModAttachments.PORTAL_PANES).with(pane));
            List<String> lines = LeftBehind.lines("left_behind", before, LeftBehind.held(space.getServer()));
            List<String> none = LeftBehind.lines("left_behind", before, before);
            space.setData(ModAttachments.PORTAL_PANES, space.getData(ModAttachments.PORTAL_PANES).without(pane));
            space.getChunkSource().removeRegionTicket(KEPT, far, 1, far);
            if (ship != null && !ship.isRemoved()) {
                SubLevelContainer.getContainer(space).removeSubLevel(ship, SubLevelRemovalReason.REMOVED);
            }
            String all = String.join(" / ", lines);
            helper.assertTrue(ship != null, "the ship was not made");
            helper.assertTrue(none.isEmpty(), "nothing new still gave lines: " + none);
            helper.assertTrue(lines.stream().anyMatch(line -> line.startsWith("VR_LEFT_CHUNKS after batch left_behind: 1 newly held")
                    && line.contains("void_reclaimer:deep_space chunk at " + far.getMinBlockX() + " " + far.getMinBlockZ() + " (void_reclaimer_test_left)")),
                    "no chunks line names the kept chunk alone: " + all);
            helper.assertTrue(lines.stream().anyMatch(line -> line.startsWith("VR_LEFT_SHIPS after batch left_behind: 1 new still loaded")
                    && line.contains("vr_test_" + at.getX() + " (" + ship.getUniqueId().toString().substring(0, 8) + ") in void_reclaimer:deep_space")),
                    "no ships line names the ship: " + all);
            helper.assertTrue(lines.stream().anyMatch(line -> line.startsWith("VR_LEFT_PORTAL_PANES after batch left_behind: 1 new")
                    && line.contains("void_reclaimer:deep_space at " + pane.getX() + " " + pane.getY() + " " + pane.getZ())),
                    "no panes line names the pane: " + all);
            helper.succeed();
        });
    }

    /**
     * A test vessel Sable unloads with its chunk gets the saved vessels line, naming it and the tick (idea n1201c-left-vessels-check); a ship
     * of another name beside it does not. The chunk is then loaded again, Sable loads both ships with it, the watch forgets the vessel, and
     * the test removes both for good. The test holds its chunk itself, as the release is what it tests.
     */
    @GameTest(template = "empty", timeoutTicks = 600)
    public static void aTestVesselUnloadedWithItsChunkGetsTheSavedVesselsLine(GameTestHelper helper) {
        BlockPos at = new BlockPos(620_000, 80, 0);
        BlockPos other = at.east(4);
        ChunkPos chunk = new ChunkPos(at);
        String name = "vr_test_" + at.getX();
        ServerLevel space = TestPlayers.deepSpace(helper);
        LeftBehind.Held[] before = new LeftBehind.Held[1];
        String[] id = new String[1];
        space.setChunkForced(chunk.x, chunk.z, true);
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(space.shouldTickBlocksAt(chunk.toLong()), "the chunk does not tick yet"))
                .thenExecute(() -> {
                    before[0] = LeftBehind.held(space.getServer());
                    ServerSubLevel ship = shipOf(space, at, name);
                    ServerSubLevel unnamed = shipOf(space, other, "left_behind_other");
                    helper.assertTrue(ship != null && unnamed != null, "the ships were not made");
                    id[0] = ship.getUniqueId().toString().substring(0, 8);
                    space.setChunkForced(chunk.x, chunk.z, false);
                })
                .thenWaitUntil(() -> helper.assertTrue(back(space, name) == null && back(space, "left_behind_other") == null,
                        "Sable has not unloaded the ships with their chunk"))
                .thenExecute(() -> {
                    List<String> lines = LeftBehind.lines("left_behind", before[0], LeftBehind.held(space.getServer()));
                    space.setChunkForced(chunk.x, chunk.z, true);
                    String all = String.join(" / ", lines);
                    helper.assertTrue(lines.stream().anyMatch(line -> line.startsWith("VR_LEFT_SAVED_VESSELS after batch left_behind: 1 new test vessels")
                            && line.contains(name + " (" + id[0] + ") in void_reclaimer:deep_space at ") && line.contains(", unloaded in game tick ")),
                            "no saved vessels line names the unloaded test vessel alone: " + all);
                })
                .thenWaitUntil(() -> helper.assertTrue(back(space, name) != null && back(space, "left_behind_other") != null,
                        "Sable did not load the ships again with their chunk"))
                .thenExecute(() -> {
                    boolean forgot = LeftBehind.held(space.getServer()).vessels().stream().noneMatch(one -> one.id().equals(id[0]));
                    for (String each : new String[] {name, "left_behind_other"}) {
                        SubLevelContainer.getContainer(space).removeSubLevel(back(space, each), SubLevelRemovalReason.REMOVED);
                    }
                    space.setChunkForced(chunk.x, chunk.z, false);
                    helper.assertTrue(forgot, "the watch still lists the vessel Sable loaded again");
                    helper.assertTrue(LeftBehind.held(space.getServer()).vessels().stream().noneMatch(one -> one.id().equals(id[0])),
                            "the watch lists the vessel removed for good");
                })
                .thenSucceed();
    }

    /** A one-block ship of iron at {@code at}, named {@code name}, or null. */
    private static ServerSubLevel shipOf(ServerLevel space, BlockPos at, String name) {
        space.setBlock(at, Blocks.IRON_BLOCK.defaultBlockState(), 3);
        var gathered = SubLevelAssemblyHelper.gatherConnectedBlocks(at, space, 10, null);
        ServerSubLevel ship = SubLevelAssemblyHelper.assembleBlocks(space, at, gathered.blocks(), gathered.boundingBox());
        if (ship != null) {
            ship.setName(name);
        }
        return ship;
    }

    /** The loaded ship of this name in {@code space}, or null. */
    private static ServerSubLevel back(ServerLevel space, String name) {
        for (ServerSubLevel ship : SubLevelContainer.getContainer(space).getAllSubLevels()) {
            if (!ship.isRemoved() && name.equals(ship.getName())) {
                return ship;
            }
        }
        return null;
    }
}
