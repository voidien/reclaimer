package com.voidreclaimer.gametest.ships;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.gametest.TestAreas;
import com.voidreclaimer.gametest.TestPlayers;
import com.voidreclaimer.registry.ModAttachments;
import com.voidreclaimer.registry.ModBlocks;
import com.voidreclaimer.station.StationCoreBlockEntity;
import com.voidreclaimer.station.StationList;
import com.voidreclaimer.station.Stations;
import java.util.ArrayList;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.item.ItemStack;
import net.minecraft.nbt.Tag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.CompoundTag;
import java.util.Optional;
import io.netty.buffer.Unpooled;
import io.netty.buffer.ByteBuf;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** The Station Core in the world (no ship needed): the station list, and the Replicator's bonus at a station. */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class StationCoreGameTests {
    private StationCoreGameTests() {}

    /** A placed core shows up in the level's station list under its name, at its spot, not assembled. */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aPlacedCoreIsListed(GameTestHelper helper) {
        BlockPos pos = new BlockPos(66_000, 80, 0);
        TestAreas.inLoadedArea(helper, pos, 2, () -> {
            ServerLevel space = TestPlayers.deepSpace(helper);
            space.setBlock(pos, ModBlocks.STATION_CORE.get().defaultBlockState(), 3);
            StationCoreBlockEntity core = (StationCoreBlockEntity) space.getBlockEntity(pos);
            core.setStationName("Waypoint");
            helper.runAfterDelay(Stations.REFRESH_TICKS + 2, () -> {
                StationList list = space.getData(ModAttachments.STATIONS);
                StationList.Entry entry = list.stations().stream().filter(e -> e.name().equals("Waypoint")).findFirst().orElse(null);
                helper.assertTrue(entry != null, "Waypoint is not listed: " + list);
                helper.assertTrue(!entry.assembled() && entry.position().distanceTo(Vec3.atCenterOf(pos)) < 0.01, "listed wrongly: " + entry);
                space.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
                helper.runAfterDelay(Stations.REFRESH_TICKS + 2, () -> {
                    boolean gone = space.getData(ModAttachments.STATIONS).stations().stream().noneMatch(e -> e.name().equals("Waypoint"));
                    helper.assertTrue(gone, "a broken core is still listed");
                    helper.succeed();
                });
            });
        });
    }

    /**
     * A core placed by a player lists that player as its owner, and the entry keeps the owner through the stream codec the level's
     * station list is synced with and the codec it is saved with; an entry saved before owners were kept loads with none (the marks of
     * station-marks-own read it).
     */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aPlacedCoreListsItsBuilder(GameTestHelper helper) {
        BlockPos pos = new BlockPos(66_350, 80, 0);
        TestAreas.inLoadedArea(helper, pos, 2, () -> {
            ServerLevel space = TestPlayers.deepSpace(helper);
            ServerPlayer builder = TestPlayers.survivalInDeepSpace(helper, 66_350.5, 82, 3.5);
            BlockState state = ModBlocks.STATION_CORE.get().defaultBlockState();
            space.setBlock(pos, state, 3);
            state.getBlock().setPlacedBy(space, pos, state, builder, new ItemStack(ModBlocks.STATION_CORE.get()));
            ((StationCoreBlockEntity) space.getBlockEntity(pos)).setStationName("Builder's Rest");
            helper.runAfterDelay(Stations.REFRESH_TICKS + 2, () -> {
                StationList list = space.getData(ModAttachments.STATIONS);
                StationList.Entry entry = list.stations().stream().filter(e -> e.name().equals("Builder's Rest")).findFirst().orElse(null);
                helper.assertTrue(entry != null, "Builder's Rest is not listed: " + list);
                helper.assertTrue(entry.owner().equals(Optional.of(builder.getUUID())), "listed without its builder: " + entry);
                ByteBuf buf = Unpooled.buffer();
                StationList.Entry.STREAM_CODEC.encode(buf, entry);
                StationList.Entry synced = StationList.Entry.STREAM_CODEC.decode(buf);
                helper.assertTrue(synced.equals(entry), "the synced entry lost something: " + synced);
                Tag saved = StationList.Entry.CODEC.encodeStart(NbtOps.INSTANCE, entry).getOrThrow();
                helper.assertTrue(StationList.Entry.CODEC.parse(NbtOps.INSTANCE, saved).getOrThrow().equals(entry), "the saved entry lost something: " + saved);
                CompoundTag old = ((CompoundTag) saved).copy();
                old.remove("owner");
                helper.assertTrue(StationList.Entry.CODEC.parse(NbtOps.INSTANCE, old).getOrThrow().owner().isEmpty(), "an entry saved with no owner did not load as none");
                TestPlayers.remove(builder);
                space.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
                helper.succeed();
            });
        });
    }

    /**
     * A station whose chunk has unloaded stays listed where it was last seen, so its HUD marker stays; a listed station in a loaded chunk
     * with no heart of its id (broken, or its ship gone) goes. A drone looking for somewhere to charge passes over the one out of sight.
     */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aStationOutOfSightStaysListed(GameTestHelper helper) {
        BlockPos near = new BlockPos(66_100, 80, 0);
        TestAreas.inLoadedArea(helper, near, 1, () -> {
            ServerLevel space = TestPlayers.deepSpace(helper);
            Vec3 far = new Vec3(9_000_000.5, 80.5, 9_000_000.5);
            helper.assertTrue(!Stations.loaded(space, far), "the far spot is loaded");
            helper.assertTrue(Stations.loaded(space, Vec3.atCenterOf(near)), "the near spot is not loaded");
            StationList.Entry outOfSight = new StationList.Entry("Out of sight", UUID.randomUUID(), far, true, 1.5, StationList.Shares.FULL);
            StationList.Entry gone = new StationList.Entry("Gone", UUID.randomUUID(), Vec3.atCenterOf(near), false, 1.0, StationList.Shares.FULL);
            List<StationList.Entry> listed = new ArrayList<>(space.getData(ModAttachments.STATIONS).stations());
            listed.add(outOfSight);
            listed.add(gone);
            space.setData(ModAttachments.STATIONS, new StationList(listed));
            helper.runAfterDelay(Stations.REFRESH_TICKS + 2, () -> {
                StationList list = space.getData(ModAttachments.STATIONS);
                helper.assertTrue(list.stations().contains(outOfSight), "the station out of sight was dropped: " + list);
                helper.assertTrue(list.stations().stream().noneMatch(e -> e.id().equals(gone.id())), "the station with no heart is still listed: " + list);
                helper.assertTrue(list.nearest(far, 1.0).isPresent(), "nearest misses the station out of sight");
                helper.assertTrue(list.nearest(far, 1.0, e -> Stations.loaded(space, e.position())).isEmpty(),
                        "a drone would fly to the station out of sight");
                // The test world is kept: take it off the list again, for good, as no heart will claim it.
                space.setData(ModAttachments.STATIONS, new StationList(list.stations().stream().filter(e -> !e.equals(outOfSight)).toList()));
                helper.succeed();
            });
        });
    }

    /**
     * A core keeps its station's id through a save, as a chunk saves it (with its type under "id"): the id was once saved under "id" too,
     * so the type overwrote it and every load made a new one.
     */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aCoreKeepsItsStationIdThroughASave(GameTestHelper helper) {
        BlockPos pos = new BlockPos(67_000, 80, 300);
        TestAreas.inLoadedArea(helper, pos, 2, () -> {
            ServerLevel space = TestPlayers.deepSpace(helper);
            space.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
            space.setBlock(pos, ModBlocks.STATION_CORE.get().defaultBlockState(), 3);
            StationCoreBlockEntity core = (StationCoreBlockEntity) space.getBlockEntity(pos);
            net.minecraft.nbt.CompoundTag saved = core.saveWithFullMetadata(space.registryAccess());
            var loaded = net.minecraft.world.level.block.entity.BlockEntity.loadStatic(pos, core.getBlockState(), saved, space.registryAccess());
            space.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
            helper.assertTrue(loaded instanceof StationCoreBlockEntity again && again.id().equals(core.id()),
                    "the station's id did not come back from its save: " + saved);
            helper.succeed();
        });
    }

    /** Within range of a station the Replicator makes the configured steps of progress per tick; away from it, one. */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void theReplicatorIsFasterAtAStation(GameTestHelper helper) {
        BlockPos pos = new BlockPos(67_000, 80, 0);
        TestAreas.inLoadedArea(helper, pos, 2, () -> {
            ServerLevel space = TestPlayers.deepSpace(helper);
            space.setBlock(pos, ModBlocks.STATION_CORE.get().defaultBlockState(), 3);
            ServerPlayer near = TestPlayers.survivalInDeepSpace(helper, pos.getX() + 2.5, pos.getY(), pos.getZ() + 0.5);
            ServerPlayer far = TestPlayers.survivalInDeepSpace(helper, pos.getX() + 60.5, pos.getY(), pos.getZ() + 0.5);
            helper.runAfterDelay(Stations.REFRESH_TICKS + 2, () -> {
                try {
                    ServerPlayer nearNow = space.getServer().getPlayerList().getPlayer(near.getUUID());
                    ServerPlayer farNow = space.getServer().getPlayerList().getPlayer(far.getUUID());
                    helper.assertTrue(Stations.replicatorSteps(nearNow) == com.voidreclaimer.Config.STATION_REPLICATOR_SPEED.get(), "no bonus at the station");
                    helper.assertTrue(Stations.replicatorSteps(farNow) == 1, "a bonus far from any station");
                    helper.succeed();
                } finally {
                    space.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
                    TestPlayers.remove(near);
                    TestPlayers.remove(far);
                }
            });
        });
    }

    /**
     * A creative pick-block copy of a Station Core carries the original's station id; placed beside the original it takes a new id (the
     * owner's answer to {@code n1118g-core-copy}) and the original keeps its own. A copy placed once the original is gone is the same
     * station put back and keeps its id.
     */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aCopiedCoreTakesANewIdBesideItsOriginal(GameTestHelper helper) {
        BlockPos pos = new BlockPos(66_600, 80, 0);
        TestAreas.inLoadedArea(helper, pos, 2, () -> {
            ServerLevel space = TestPlayers.deepSpace(helper);
            BlockPos beside = pos.east(3);
            BlockPos again = pos.east(6);
            for (BlockPos at : List.of(pos, beside, again)) {
                space.setBlock(at.below(), Blocks.STONE.defaultBlockState(), 3);
                space.setBlock(at, Blocks.AIR.defaultBlockState(), 3);
            }
            space.setBlock(pos, ModBlocks.STATION_CORE.get().defaultBlockState(), 3);
            StationCoreBlockEntity original = (StationCoreBlockEntity) space.getBlockEntity(pos);
            UUID id = original.id();
            net.minecraft.nbt.CompoundTag data = original.saveWithoutMetadata(space.registryAccess());
            // Placing with no player uses the stack up, so each placement gets a copy of its own.
            java.util.function.Supplier<net.minecraft.world.item.ItemStack> copies = () -> {
                net.minecraft.world.item.ItemStack stack = new net.minecraft.world.item.ItemStack(ModBlocks.STATION_CORE.get());
                net.minecraft.world.item.BlockItem.setBlockEntityData(stack, original.getType(), data.copy());
                return stack;
            };
            helper.runAfterDelay(3, () -> {
                // The dispenser's way of placing it: no player, so the owner is not the test.
                net.minecraft.world.item.ItemStack first = copies.get();
                var placed = first.useOn(new net.minecraft.world.item.context.UseOnContext(space, null, net.minecraft.world.InteractionHand.MAIN_HAND, first,
                        new net.minecraft.world.phys.BlockHitResult(Vec3.atCenterOf(beside.below()), net.minecraft.core.Direction.UP, beside.below(), false)));
                var second = space.getBlockEntity(beside) instanceof StationCoreBlockEntity core ? core : null;
                UUID secondId = second == null ? null : second.id();
                UUID originalNow = original.id();
                // The original goes; the same copy placed again is the station put back.
                space.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
                space.setBlock(beside, Blocks.AIR.defaultBlockState(), 3);
                net.minecraft.world.item.ItemStack second2 = copies.get();
                var again2 = second2.useOn(new net.minecraft.world.item.context.UseOnContext(space, null, net.minecraft.world.InteractionHand.MAIN_HAND, second2,
                        new net.minecraft.world.phys.BlockHitResult(Vec3.atCenterOf(again.below()), net.minecraft.core.Direction.UP, again.below(), false)));
                UUID putBack = space.getBlockEntity(again) instanceof StationCoreBlockEntity core ? core.id() : null;
                space.setBlock(again, Blocks.AIR.defaultBlockState(), 3);
                helper.assertTrue(placed.consumesAction() && second != null, "the copy was not placed beside the original: " + placed);
                helper.assertTrue(originalNow.equals(id), "the original's id changed: " + id + " now " + originalNow);
                helper.assertTrue(!secondId.equals(id), "the copy kept the original's station id " + id);
                helper.assertTrue(again2.consumesAction() && id.equals(putBack), "a copy put back with no original near lost its id: " + again2 + " " + putBack);
                helper.succeed();
            });
        });
    }
}
