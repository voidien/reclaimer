package com.voidreclaimer.gametest.control;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.gametest.TestAreas;
import com.voidreclaimer.gametest.TestPlayers;
import com.voidreclaimer.link.FarMenus;
import com.voidreclaimer.link.FarScreenPlaces;
import com.voidreclaimer.link.FarScreenRow;
import com.voidreclaimer.link.FarScreens;
import com.voidreclaimer.link.RelayList;
import com.voidreclaimer.link.Relays;
import com.voidreclaimer.link.Signal;
import com.voidreclaimer.network.AskFarScreensPayload;
import com.voidreclaimer.network.FarScreenListPayload;
import com.voidreclaimer.registry.ModAttachments;
import com.voidreclaimer.registry.ModBlocks;
import com.voidreclaimer.space.ModDimensions;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.AfterBatch;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * The far screens list as the client gets it (far machine screens, PR 3b): {@link FarMenus#rows} and {@link FarScreenListPayload}, and
 * how often the server answers {@link AskFarScreensPayload} ({@code far-ask-limit}).
 */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class FarScreenListGameTests {
    private static final String BATCH = "far_screens_list";
    private static final UUID NEAR_ROW = new UUID(177_700L, 1L);
    private static final UUID FAR_ROW = new UUID(177_700L, 2L);

    private FarScreenListGameTests() {
    }

    @AfterBatch(batch = BATCH)
    public static void afterList(ServerLevel level) {
        ServerLevel space = level.getServer().getLevel(ModDimensions.DEEP_SPACE);
        if (space != null) {
            space.setData(ModAttachments.RELAYS, Relays.of(space).without(NEAR_ROW).without(FAR_ROW));
        }
    }

    /**
     * Each row says what its machine is, how far it is and whether the network reaches it from the body now: a launcher over a chain of
     * relays is ready, a place no relay reaches is out of reach, one in a dimension that is not loaded is not loaded, and a machine broken
     * in a loaded chunk is gone from the list. The rows reach the client as they were sent.
     */
    @GameTest(template = "empty", timeoutTicks = 300, batch = BATCH)
    public static void theListTellsEachMachinesKindDistanceAndReach(GameTestHelper helper) {
        BlockPos pos = new BlockPos(177_700, 80, 0);
        BlockPos broken = pos.east(3);
        TestAreas.inLoadedArea(helper, pos, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            double r = Signal.relayRange(level.getServer());
            Vec3 body = Vec3.atCenterOf(pos).add(0, 0, -1.5 * r);
            BlockPos unloaded = new BlockPos(177_700, 80, 900_000);
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, body.x, body.y, body.z);
            player.setData(ModAttachments.FAR_SCREENS, FarScreens.NONE);
            try {
                level.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
                level.setBlock(pos, ModBlocks.PROBE_LAUNCHER.get().defaultBlockState(), 3);
                level.setBlock(broken, ModBlocks.STATION_CORE.get().defaultBlockState(), 3);
                GlobalPos launcher = GlobalPos.of(level.dimension(), pos);
                GlobalPos far = GlobalPos.of(level.dimension(), unloaded);
                GlobalPos nowhere = GlobalPos.of(ResourceKey.create(Registries.DIMENSION, VoidReclaimer.id("no_such_dimension")), pos);
                FarScreenPlaces.note(player, launcher);
                FarScreenPlaces.note(player, GlobalPos.of(level.dimension(), broken));
                FarScreenPlaces.note(player, far);
                FarScreenPlaces.note(player, nowhere);
                level.removeBlock(broken, false);

                List<FarScreenRow> alone = FarMenus.rows(player);
                helper.assertTrue(alone.size() == 3 && alone.get(0).place().equals(launcher) && alone.get(1).place().equals(far)
                        && alone.get(2).place().equals(nowhere), "the list is not the three machines left, oldest first: " + alone);
                helper.assertTrue(alone.get(0).status().equals(FarScreenRow.OUT_OF_REACH), "with no relay the launcher says " + alone.get(0).status());

                Relays.note(level, new RelayList.Entry(NEAR_ROW, unloaded, body.add(0, 0, 0.4 * r), true, Optional.empty()));
                Relays.note(level, new RelayList.Entry(FAR_ROW, unloaded.east(), body.add(0, 0, 1.1 * r), true, Optional.empty()));
                List<FarScreenRow> rows = FarMenus.rows(player);
                FarScreenRow first = rows.get(0);
                helper.assertTrue(first.ready() && first.strength() > 0f
                        && first.kind().equals(Optional.of(BuiltInRegistries.BLOCK.getKey(ModBlocks.PROBE_LAUNCHER.get())))
                        && Math.abs(first.distance() - Vec3.atCenterOf(pos).distanceTo(player.position())) < 1e-6,
                        "the launcher over the relays says " + first);
                helper.assertTrue(rows.get(1).status().equals(FarScreenRow.OUT_OF_REACH) && rows.get(1).kind().isEmpty() && rows.get(1).sameDimension(),
                        "a place no relay reaches says " + rows.get(1));
                helper.assertTrue(rows.get(2).status().equals(FarScreenRow.NOT_LOADED) && !rows.get(2).sameDimension(),
                        "a place in a dimension that is not loaded says " + rows.get(2));
                helper.assertTrue(!player.getData(ModAttachments.FAR_SCREENS).has(GlobalPos.of(level.dimension(), broken)),
                        "the broken machine stayed on the saved list");

                var buffer = new net.minecraft.network.RegistryFriendlyByteBuf(io.netty.buffer.Unpooled.buffer(), level.registryAccess());
                FarScreenListPayload.STREAM_CODEC.encode(buffer, new FarScreenListPayload(rows));
                FarScreenListPayload read = FarScreenListPayload.STREAM_CODEC.decode(buffer);
                helper.assertTrue(read.rows().equals(rows) && buffer.readableBytes() == 0, "the rows came through as " + read.rows());
                helper.succeed();
            } finally {
                level.setData(ModAttachments.RELAYS, Relays.of(level).without(NEAR_ROW).without(FAR_ROW));
                level.removeBlock(pos, false);
                level.removeBlock(broken, false);
                player.setData(ModAttachments.FAR_SCREENS, FarScreens.NONE);
                TestPlayers.remove(player);
            }
        });
    }

    /**
     * The server answers one player's asks at most once in {@link AskFarScreensPayload#ANSWER_TICKS} ticks and drops none: two asks in one
     * tick get one answer and nothing more as the window ends; an ask after the window is answered at once, and asks inside the next window
     * get one answer as it ends. A player who logs out is let go at once.
     */
    @GameTest(template = "empty", timeoutTicks = 200, batch = BATCH)
    public static void asksAreAnsweredAtMostOnceInTenTicksAndNoneIsDropped(GameTestHelper helper) {
        ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, 177_800.5, 80, 0.5);
        player.setData(ModAttachments.FAR_SCREENS, FarScreens.NONE);
        FarScreenPlaces.note(player, nowhere());
        TestPlayers.Recorder got = TestPlayers.record(player, FarScreenListPayload.TYPE);
        int window = AskFarScreensPayload.ANSWER_TICKS;
        // Phase 1, two asks in one tick: one answer, and no second one as the window ends.
        step(player, () -> {
            AskFarScreensPayload.ask(player);
            AskFarScreensPayload.ask(player);
            helper.assertTrue(got.count(FarScreenListPayload.class) == 1 && got.all(FarScreenListPayload.class).get(0).rows().size() == 1,
                    "two asks in one tick were answered " + got);
        }).run();
        helper.runAfterDelay(window + 2, step(player, () -> helper.assertTrue(got.count(FarScreenListPayload.class) == 1,
                "the second ask of an answer's tick got " + (got.count(FarScreenListPayload.class) - 1) + " answers of its own as the window ended, not none")));
        // Phase 2, from a closed window: an ask is answered at once, and two asks 3 ticks later get one answer as that window ends.
        int second = window + 4;
        helper.runAfterDelay(second, step(player, () -> {
            AskFarScreensPayload.ask(player);
            helper.assertTrue(got.count(FarScreenListPayload.class) == 2, "an ask after the window was not answered at once: " + got.count(FarScreenListPayload.class) + " answers");
        }));
        helper.runAfterDelay(second + 3, step(player, () -> {
            AskFarScreensPayload.ask(player);
            AskFarScreensPayload.ask(player);
            helper.assertTrue(got.count(FarScreenListPayload.class) == 2, "an ask 3 ticks after an answer was answered at once: " + got.count(FarScreenListPayload.class) + " answers");
        }));
        helper.runAfterDelay(second + window - 2, step(player, () -> helper.assertTrue(got.count(FarScreenListPayload.class) == 2,
                "an ask inside the window was answered before it ended")));
        helper.runAfterDelay(second + window + 2, step(player, () -> helper.assertTrue(got.count(FarScreenListPayload.class) == 3,
                "the asks inside the window got " + (got.count(FarScreenListPayload.class) - 2) + " answers as it ended, not one")));
        helper.runAfterDelay(second + 3 * window, step(player, () -> {
            helper.assertTrue(got.count(FarScreenListPayload.class) == 3, "the asks inside the window were answered twice");
            AskFarScreensPayload.ask(player);
            helper.assertTrue(got.count(FarScreenListPayload.class) == 4, "an ask after the window was not answered at once");
            helper.assertTrue(AskFarScreensPayload.held(player.getUUID()), "the limit forgot an open window");
            leave(player);
            helper.assertTrue(!AskFarScreensPayload.held(player.getUUID()), "the limit still holds a player who logged out");
            helper.succeed();
        }));
    }

    /** {@code body} as a test step that, should it fail, lets {@code player} go before the failure goes on, so no later test meets it. */
    private static Runnable step(ServerPlayer player, Runnable body) {
        return () -> {
            try {
                body.run();
            } catch (RuntimeException | Error failed) {
                leave(player);
                throw failed;
            }
        };
    }

    /** {@code player} logs out with no far screens left on it. */
    private static void leave(ServerPlayer player) {
        if (player.getServer().getPlayerList().getPlayer(player.getUUID()) == player) {
            player.setData(ModAttachments.FAR_SCREENS, FarScreens.NONE);
            TestPlayers.remove(player);
        }
    }

    /** A spectator is answered an empty list, so a screen that asked is not left waiting, and it shows none of the player's machines. */
    @GameTest(template = "empty", timeoutTicks = 100, batch = BATCH)
    public static void aSpectatorIsAnsweredAnEmptyList(GameTestHelper helper) {
        ServerPlayer playing = TestPlayers.survivalInDeepSpace(helper, 177_900.5, 80, 0.5);
        ServerPlayer watching = TestPlayers.survivalInDeepSpace(helper, 177_900.5, 80, 4.5);
        try {
            for (ServerPlayer player : List.of(playing, watching)) {
                player.setData(ModAttachments.FAR_SCREENS, FarScreens.NONE);
                FarScreenPlaces.note(player, nowhere());
            }
            watching.setGameMode(GameType.SPECTATOR);
            TestPlayers.Recorder toPlaying = TestPlayers.record(playing, FarScreenListPayload.TYPE);
            TestPlayers.Recorder toWatching = TestPlayers.record(watching, FarScreenListPayload.TYPE);
            AskFarScreensPayload.ask(playing);
            AskFarScreensPayload.ask(watching);
            helper.assertTrue(toPlaying.count(FarScreenListPayload.class) == 1 && toPlaying.all(FarScreenListPayload.class).get(0).rows().size() == 1,
                    "a player with one machine was answered " + toPlaying + ", so the spectator's empty list shows nothing");
            helper.assertTrue(toWatching.count(FarScreenListPayload.class) == 1, "a spectator's ask got " + toWatching.count(FarScreenListPayload.class) + " answers, not one");
            helper.assertTrue(toWatching.all(FarScreenListPayload.class).get(0).rows().isEmpty(),
                    "a spectator was answered its rows: " + toWatching.all(FarScreenListPayload.class).get(0));
            helper.succeed();
        } finally {
            for (ServerPlayer player : List.of(playing, watching)) {
                player.setData(ModAttachments.FAR_SCREENS, FarScreens.NONE);
                TestPlayers.remove(player);
            }
        }
    }

    /** A place in a dimension no world has: always on the list, as not loaded, with no block to set up or clear. */
    private static GlobalPos nowhere() {
        return GlobalPos.of(ResourceKey.create(Registries.DIMENSION, VoidReclaimer.id("no_such_dimension")), new BlockPos(177_800, 80, 0));
    }
}
