package com.voidreclaimer.gametest.ships;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.gametest.TestAreas;
import com.voidreclaimer.gametest.TestPlayers;
import com.voidreclaimer.network.StationSharePayload;
import com.voidreclaimer.network.StationSharesPayload;
import com.voidreclaimer.registry.ModAttachments;
import com.voidreclaimer.registry.ModBlocks;
import com.voidreclaimer.station.StationCoreBlockEntity;
import com.voidreclaimer.station.StationList;
import com.voidreclaimer.station.Stations;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Station-mark sharing (the owner's answers of 2026-12-14): a station's builder puts other players on its list at its heart's screen,
 * and those players are marked the station too. Only the builder (or an operator), not a spectator, edits it; the list is saved with
 * the heart; a station with no builder has no list.
 */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class StationShareGameTests {
    private StationShareGameTests() {}

    /**
     * The builder ticks a friend at the Core's screen: the friend is on the list and is marked the station, a third player is not. The
     * third player, at the same screen, can't change the list, nor can the builder as a spectator. The list is the same after the Core
     * is saved and read again, and the friend loses the marker once the builder takes them off.
     */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void theBuilderSharesTheMarkerAtTheScreen(GameTestHelper helper) {
        BlockPos pos = new BlockPos(66_350, 80, 400);
        TestAreas.inLoadedArea(helper, pos, 2, () -> {
            ServerLevel space = TestPlayers.deepSpace(helper);
            ServerPlayer builder = TestPlayers.survivalInDeepSpace(helper, 66_350.5, 82, 403.5);
            ServerPlayer friend = TestPlayers.joinAs(helper, UUID.nameUUIDFromBytes("vr_share_friend".getBytes()), "vr_share_friend");
            ServerPlayer stranger = TestPlayers.joinAs(helper, UUID.nameUUIDFromBytes("vr_share_stranger".getBytes()), "vr_share_stranger");
            stranger.teleportTo(space, 66_351.5, 82, 403.5, 0f, 0f);
            stranger.gameMode.changeGameModeForPlayer(GameType.SURVIVAL);
            BlockState state = ModBlocks.STATION_CORE.get().defaultBlockState();
            space.setBlock(pos, state, 3);
            state.getBlock().setPlacedBy(space, pos, state, builder, new ItemStack(ModBlocks.STATION_CORE.get()));
            StationCoreBlockEntity core = (StationCoreBlockEntity) space.getBlockEntity(pos);
            core.setStationName("Open House");
            Runnable end = () -> {
                List.of(builder, friend, stranger).forEach(TestPlayers::remove);
                space.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
            };
            stranger.openMenu(core);
            boolean strangerRefused = !new StationSharePayload(pos, stranger.getUUID(), true).apply(stranger) && core.sharedWith().isEmpty();
            stranger.closeContainer();
            builder.openMenu(core);
            builder.gameMode.changeGameModeForPlayer(GameType.SPECTATOR);
            boolean spectatorRefused = !new StationSharePayload(pos, friend.getUUID(), true).apply(builder) && core.sharedWith().isEmpty();
            builder.gameMode.changeGameModeForPlayer(GameType.SURVIVAL);
            builder.openMenu(core);
            boolean shared = new StationSharePayload(pos, friend.getUUID(), true).apply(builder);
            boolean elsewhere = !new StationSharePayload(pos.east(), stranger.getUUID(), true).apply(builder);
            boolean self = !new StationSharePayload(pos, builder.getUUID(), true).apply(builder);
            builder.closeContainer();
            CompoundTag saved = core.saveWithFullMetadata(space.registryAccess());
            BlockEntity read = BlockEntity.loadStatic(pos, state, saved, space.registryAccess());
            List<UUID> reread = read instanceof StationCoreBlockEntity again ? again.sharedWith() : List.of();
            helper.runAfterDelay(Stations.REFRESH_TICKS + 2, () -> {
                StationList.Entry entry = entry(space);
                boolean marked = entry != null && entry.shownTo(friend.getUUID()) && entry.shownTo(builder.getUUID()) && !entry.shownTo(stranger.getUUID());
                List<String> readout = com.voidreclaimer.debug.StationsReadout.lines(space, builder.position());
                boolean named = readout.stream().anyMatch(line -> line.startsWith("  Open House: ")
                        && line.contains(", marked to " + builder.getGameProfile().getName() + " (builder), vr_share_friend, chest "));
                builder.openMenu(core);
                boolean unshared = new StationSharePayload(pos, friend.getUUID(), false).apply(builder);
                builder.closeContainer();
                helper.runAfterDelay(Stations.REFRESH_TICKS + 2, () -> {
                    StationList.Entry after = entry(space);
                    // An operator who did not build it may edit the list too.
                    op(stranger, true);
                    stranger.openMenu(core);
                    boolean opShared = new StationSharePayload(pos, friend.getUUID(), true).apply(stranger) && core.sharedWith().equals(List.of(friend.getUUID()));
                    stranger.closeContainer();
                    op(stranger, false);
                    UUID gone = UUID.nameUUIDFromBytes("vr_share_never_joined".getBytes());
                    builder.openMenu(core);
                    boolean offlineRefused = !new StationSharePayload(pos, gone, true).apply(builder) && !core.sharedWith().contains(gone);
                    builder.closeContainer();
                    end.run();
                    helper.assertTrue(strangerRefused, "a player who did not build it changed the list: " + core.sharedWith());
                    helper.assertTrue(spectatorRefused, "the builder as a spectator changed the list: " + core.sharedWith());
                    helper.assertTrue(shared, "the builder could not share the station with a friend");
                    helper.assertTrue(elsewhere, "a share for another block went through the open screen");
                    helper.assertTrue(self, "the builder was put on their own list");
                    helper.assertTrue(reread.equals(List.of(friend.getUUID())), "the list read back from the save as " + reread);
                    helper.assertTrue(marked, "the friend should be marked the station and the stranger not: " + entry);
                    helper.assertTrue(named, "debug stations should name the builder and the friend: " + readout);
                    helper.assertTrue(unshared && after != null && !after.shownTo(friend.getUUID()) && after.shared().isEmpty(),
                            "taken off the list, the friend is still marked it: " + after);
                    helper.assertTrue(opShared, "an operator could not share the station: " + core.sharedWith());
                    helper.assertTrue(offlineRefused, "a player not online was put on the list: " + core.sharedWith());
                    helper.succeed();
                });
            });
        });
    }

    /** A core no player placed has no builder: no one can share it, and every player is marked it. */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aStationWithNoBuilderHasNoList(GameTestHelper helper) {
        BlockPos pos = new BlockPos(66_350, 80, 800);
        TestAreas.inLoadedArea(helper, pos, 2, () -> {
            ServerLevel space = TestPlayers.deepSpace(helper);
            ServerPlayer op = TestPlayers.survivalInDeepSpace(helper, 66_350.5, 82, 803.5);
            op(op, true);
            space.setBlock(pos, ModBlocks.STATION_CORE.get().defaultBlockState(), 3);
            StationCoreBlockEntity core = (StationCoreBlockEntity) space.getBlockEntity(pos);
            core.setStationName("Nobody's Rest");
            op.openMenu(core);
            UUID someone = UUID.nameUUIDFromBytes("vr_share_someone".getBytes());
            boolean refused = !new StationSharePayload(pos, someone, true).apply(op) && !core.share(someone, true) && core.sharedWith().isEmpty();
            op.closeContainer();
            helper.runAfterDelay(Stations.REFRESH_TICKS + 2, () -> {
                StationList.Entry entry = space.getData(ModAttachments.STATIONS).stations().stream()
                        .filter(e -> e.name().equals("Nobody's Rest")).findFirst().orElse(null);
                List<String> readout = com.voidreclaimer.debug.StationsReadout.lines(space, op.position());
                op(op, false);
                TestPlayers.remove(op);
                space.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
                helper.assertTrue(refused, "a station with no builder took a list: " + core.sharedWith());
                helper.assertTrue(entry != null && entry.shownTo(someone) && entry.shownTo(op.getUUID()), "every player should be marked it: " + entry);
                helper.assertTrue(readout.stream().anyMatch(line -> line.startsWith("  Nobody's Rest: ") && line.contains(", marked to everyone (no builder), chest ")),
                        "debug stations should say every player is marked it: " + readout);
                helper.succeed();
            });
        });
    }

    /**
     * The screen's panel is told who is on the list, by name, when the builder opens it and again when the list changes; a player who
     * may not edit it is told nothing but that, and sees no panel.
     */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void theScreenIsToldTheList(GameTestHelper helper) {
        BlockPos pos = new BlockPos(66_350, 80, 1_200);
        TestAreas.inLoadedArea(helper, pos, 2, () -> {
            ServerLevel space = TestPlayers.deepSpace(helper);
            ServerPlayer builder = TestPlayers.survivalInDeepSpace(helper, 66_350.5, 82, 1_203.5);
            ServerPlayer friend = TestPlayers.joinAs(helper, UUID.nameUUIDFromBytes("vr_share_told".getBytes()), "vr_share_told");
            friend.teleportTo(space, 66_351.5, 82, 1_203.5, 0f, 0f);
            friend.gameMode.changeGameModeForPlayer(GameType.SURVIVAL);
            BlockState state = ModBlocks.STATION_ANCHOR.get().defaultBlockState();
            space.setBlock(pos, state, 3);
            state.getBlock().setPlacedBy(space, pos, state, builder, new ItemStack(ModBlocks.STATION_ANCHOR.get()));
            var anchor = (com.voidreclaimer.station.StationAnchorBlockEntity) space.getBlockEntity(pos);
            List<net.minecraft.network.protocol.common.custom.CustomPacketPayload> toBuilder = TestPlayers.record(builder, StationSharesPayload.TYPE);
            List<net.minecraft.network.protocol.common.custom.CustomPacketPayload> toFriend = TestPlayers.record(friend, StationSharesPayload.TYPE);
            builder.openMenu(anchor);
            friend.openMenu(anchor);
            helper.runAfterDelay(2, () -> {
                anchor.share(friend.getUUID(), true);
                helper.runAfterDelay(2, () -> {
                    builder.closeContainer();
                    friend.closeContainer();
                    List.of(builder, friend).forEach(TestPlayers::remove);
                    space.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
                    List<StationSharesPayload> builderGot = toBuilder.stream().map(StationSharesPayload.class::cast).toList();
                    List<StationSharesPayload> friendGot = toFriend.stream().map(StationSharesPayload.class::cast).toList();
                    helper.assertTrue(builderGot.size() == 2 && builderGot.get(0).mayEdit() && builderGot.get(0).shared().isEmpty()
                            && builderGot.get(0).builder().equals(java.util.Optional.of(builder.getUUID()))
                            && builderGot.get(1).shared().equals(List.of(new StationSharesPayload.Named(friend.getUUID(), "vr_share_told"))),
                            "the builder should be told an empty list on opening, then the friend by name: " + builderGot);
                    helper.assertTrue(friendGot.size() == 1 && !friendGot.get(0).mayEdit() && friendGot.get(0).shared().isEmpty(),
                            "a player who may not edit the list should be told only that, once: " + friendGot);
                    helper.succeed();
                });
            });
        });
    }

    /**
     * Makes {@code player} an operator of level 4, or no longer one. {@code PlayerList.op} gives the server's operator level, which the
     * GameTest server has at 0, so the entry is added whole.
     */
    private static void op(ServerPlayer player, boolean on) {
        var ops = player.server.getPlayerList().getOps();
        if (on) {
            ops.add(new net.minecraft.server.players.ServerOpListEntry(player.getGameProfile(), 4, false));
        } else {
            ops.remove(player.getGameProfile());
        }
    }

    private static StationList.Entry entry(ServerLevel space) {
        return space.getData(ModAttachments.STATIONS).stations().stream().filter(e -> e.name().equals("Open House")).findFirst().orElse(null);
    }
}
