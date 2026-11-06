package com.voidreclaimer.gametest;

import com.voidreclaimer.Config;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.registry.ModAttachments;
import com.voidreclaimer.registry.ModBlocks;
import com.voidreclaimer.station.StationAnchorBlockEntity;
import com.voidreclaimer.station.StationList;
import com.voidreclaimer.station.Stations;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** The Station Anchor in the world (no ship needed): listed as a station with its own Replicator speed, and its save. */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class StationAnchorGameTests {
    private StationAnchorGameTests() {}

    /**
     * A placed anchor is listed under its name with the anchor's Replicator speed, and a player beside it makes 1.5 steps a tick:
     * three over two ticks. A player far off makes one.
     */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void anAnchorIsAStationWithItsOwnReplicatorSpeed(GameTestHelper helper) {
        BlockPos pos = new BlockPos(68_000, 80, 0);
        NaniteGameTests.inLoadedArea(helper, pos, 2, () -> {
            ServerLevel space = TestPlayers.deepSpace(helper);
            space.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
            space.setBlock(pos, ModBlocks.STATION_ANCHOR.get().defaultBlockState(), 3);
            ((StationAnchorBlockEntity) space.getBlockEntity(pos)).setStationName("Waystone");
            ServerPlayer near = TestPlayers.survivalInDeepSpace(helper, pos.getX() + 2.5, pos.getY(), pos.getZ() + 0.5);
            ServerPlayer far = TestPlayers.survivalInDeepSpace(helper, pos.getX() + 60.5, pos.getY(), pos.getZ() + 0.5);
            helper.runAfterDelay(Stations.REFRESH_TICKS + 2, () -> {
                StationList list = space.getData(ModAttachments.STATIONS);
                StationList.Entry entry = list.stations().stream().filter(e -> e.name().equals("Waystone")).findFirst().orElse(null);
                int first = Stations.replicatorSteps(near);
                helper.runAfterDelay(1, () -> {
                    try {
                        helper.assertTrue(entry != null && !entry.assembled(), "Waystone is not listed: " + list);
                        helper.assertTrue(entry.replicatorSpeed() == Config.ANCHOR_REPLICATOR_SPEED.get(), "listed with speed " + entry.replicatorSpeed());
                        int second = Stations.replicatorSteps(near);
                        helper.assertTrue(first + second == 3, "beside the anchor two ticks made " + first + " and " + second + " steps");
                        helper.assertTrue(Stations.replicatorSteps(far) == 1, "a bonus far from any station");
                        helper.succeed();
                    } finally {
                        space.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
                        TestPlayers.remove(near);
                        TestPlayers.remove(far);
                    }
                });
            });
        });
    }

    /** The anchor keeps its station's id, name and owner through a save, as a chunk saves it. */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void anAnchorKeepsItsStationThroughASave(GameTestHelper helper) {
        BlockPos pos = new BlockPos(68_000, 80, 300);
        NaniteGameTests.inLoadedArea(helper, pos, 2, () -> {
            ServerLevel space = TestPlayers.deepSpace(helper);
            space.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
            space.setBlock(pos, ModBlocks.STATION_ANCHOR.get().defaultBlockState(), 3);
            StationAnchorBlockEntity anchor = (StationAnchorBlockEntity) space.getBlockEntity(pos);
            anchor.setStationName("Waystone");
            anchor.setOwner(java.util.UUID.nameUUIDFromBytes("owner".getBytes()));
            CompoundTag saved = anchor.saveWithFullMetadata(space.registryAccess());
            BlockEntity loaded = BlockEntity.loadStatic(pos, anchor.getBlockState(), saved, space.registryAccess());
            space.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
            helper.assertTrue(loaded instanceof StationAnchorBlockEntity again && again.id().equals(anchor.id())
                    && "Waystone".equals(again.stationName()) && anchor.owner().equals(again.owner()), "the anchor did not come back from its save: " + saved);
            helper.succeed();
        });
    }
}
