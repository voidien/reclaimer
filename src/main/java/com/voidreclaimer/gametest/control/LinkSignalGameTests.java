package com.voidreclaimer.gametest.control;

import com.voidreclaimer.Config;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.body.Bodies;
import com.voidreclaimer.body.BuiltinBodies;
import com.voidreclaimer.dyson.Dyson;
import com.voidreclaimer.dyson.DysonSphereData;
import com.voidreclaimer.gametest.TestAreas;
import com.voidreclaimer.gametest.TestEventListeners;
import com.voidreclaimer.gametest.TestPlayers;
import com.voidreclaimer.link.BodyHost;
import com.voidreclaimer.link.HostRole;
import com.voidreclaimer.link.LinkState;
import com.voidreclaimer.link.Links;
import com.voidreclaimer.link.Signal;
import com.voidreclaimer.link.SignalMath;
import com.voidreclaimer.link.UplinkSeatBlockEntity;
import com.voidreclaimer.network.UnlinkPayload;
import com.voidreclaimer.registry.ModAttachments;
import com.voidreclaimer.registry.ModBlocks;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** A link from a seat lives by its signal. */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class LinkSignalGameTests {
    private static final Vec3 AWAY = new Vec3(0.0, 0.0, 4.0);

    private LinkSignalGameTests() {}

    private static UplinkSeatBlockEntity seat(ServerLevel level, BlockPos pos) {
        level.setBlock(pos, ModBlocks.UPLINK_SEAT.get().defaultBlockState(), 3);
        return (UplinkSeatBlockEntity) level.getBlockEntity(pos);
    }

    private static ServerPlayer player(GameTestHelper helper, BlockPos origin) {
        return TestPlayers.survivalInDeepSpace(helper, origin.getX() + 0.5, origin.getY() + 2, origin.getZ() + 0.5);
    }

    private static UUID shell(ServerPlayer player) {
        return BodyHost.spawn(player.serverLevel(), player.position().add(AWAY), HostRole.SHELL, Bodies.preset(BuiltinBodies.DRONE), player.getUUID()).getUUID();
    }

    private static void finish(GameTestHelper helper, ServerPlayer player, ServerLevel level, BlockPos pos, UUID id) {
        if (level.getEntity(id) != null) {
            level.getEntity(id).discard();
        }
        level.removeBlock(pos, false);
        player.setData(ModAttachments.LINK, LinkState.NONE);
        TestPlayers.remove(player);
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 900)
    public static void aSeatWillNotReachAShellOutOfRange(GameTestHelper helper) {
        BlockPos pos = new BlockPos(148_000, 80, 0);
        double beyond = Config.LINK_SEAT_RANGE.get() + 200.0;
        LinkReachGameTests.farShell(helper, pos, new Vec3(pos.getX() + beyond, 80, 0.5), (player, id) -> {
            ServerLevel level = player.serverLevel();
            UplinkSeatBlockEntity seat = seat(level, pos);
            seat.connect(player, id);
            helper.runAfterDelay(60, () -> {
                helper.assertFalse(Links.state(player).linked(), "linked out of range");
                finish(helper, player, level, pos, id);
            });
        });
    }

    /** Puts a player in a shell from a seat, with chunks ready {@code distance} blocks off, and then runs {@code test}. */
    public static void linked(GameTestHelper helper, BlockPos pos, double distance, java.util.function.BiConsumer<ServerPlayer, UUID> test) {
        TestAreas.inEntityTickingArea(helper, pos, 1, () -> {
            ServerPlayer player = player(helper, pos);
            ServerLevel level = player.serverLevel();
            ChunkPos far = new ChunkPos(BlockPos.containing(pos.getX() + distance, pos.getY(), pos.getZ()));
            level.setChunkForced(far.x, far.z, true);
            UUID[] id = new UUID[1];
            // The far chunk loaded first: a shell put back there before it loads is out of sight, so finish() can't discard it, and a
            // run with chunk saves keeps it on the disk for a later test there to find (red main on d9d4811b6).
            helper.startSequence()
                    .thenWaitUntil(() -> helper.assertTrue(level.areEntitiesLoaded(far.toLong()), "the far chunk did not load"))
                    .thenExecute(() -> {
                        id[0] = shell(player);
                        seat(level, pos).connect(player, id[0]);
                    })
                    .thenWaitUntil(() -> helper.assertTrue(Links.state(player).linked(), "the seat made no link"))
                    .thenExecute(() -> test.accept(player, id[0]));
        });
    }

    @GameTest(template = "empty", timeoutTicks = 400)
    public static void aShellOutOfRangeLosesItsSignal(GameTestHelper helper) {
        BlockPos pos = new BlockPos(148_200, 80, 0);
        double beyond = Config.LINK_SEAT_RANGE.get() + 200.0;
        linked(helper, pos, beyond, (player, id) -> {
            ServerLevel level = player.serverLevel();
            player.teleportTo(pos.getX() + beyond, pos.getY(), pos.getZ());
            Vec3 left = player.position();
            helper.startSequence()
                    .thenWaitUntil(() -> helper.assertFalse(Links.state(player).linked(), "the link outlived its signal"))
                    .thenExecuteAfter(2, () -> {
                        helper.assertTrue(level.getEntity(id) instanceof BodyHost shell && shell.role() == HostRole.SHELL, "the shell did not stay");
                        helper.assertTrue(level.getEntity(id).position().distanceTo(left) < 1.0, "the shell moved");
                        helper.assertTrue(player.position().distanceTo(Vec3.atCenterOf(pos)) < 4.0, "woke at " + player.position());
                        var heard = TestEventListeners.LINK_EVENTS.getOrDefault(player.getUUID(), java.util.List.of());
                        helper.assertTrue(heard.equals(java.util.List.of("started", "ended SIGNAL_LOST")), "heard " + heard);
                        finish(helper, player, level, pos, id);
                    });
        });
    }

    /** Back in range before the count ends, the link stands. */
    @GameTest(template = "empty", timeoutTicks = 900)
    public static void aLostSignalGivesYouTimeToComeBack(GameTestHelper helper) {
        BlockPos pos = new BlockPos(265_200, 80, 0);
        double beyond = Config.LINK_SEAT_RANGE.get() + 200.0;
        linked(helper, pos, beyond, (player, id) -> {
            ServerLevel level = player.serverLevel();
            Vec3 inRange = new Vec3(pos.getX() + 8.5, pos.getY(), pos.getZ() + 0.5);
            player.teleportTo(pos.getX() + beyond, pos.getY(), pos.getZ());
            helper.startSequence()
                    .thenWaitUntil(() -> helper.assertTrue(player.getData(ModAttachments.LINK_LOSING) > 0, "no countdown"))
                    .thenExecute(() -> {
                        helper.assertTrue(Links.state(player).linked(), "the link dropped with no warning");
                        helper.assertTrue(player.getData(ModAttachments.LINK_SIGNAL) == 0f, "a lost signal shows no static");
                        player.teleportTo(inRange.x, inRange.y, inRange.z);
                    })
                    .thenWaitUntil(() -> helper.assertTrue(player.getData(ModAttachments.LINK_LOSING) == 0, "the countdown went on"))
                    .thenExecuteAfter(Config.LINK_SIGNAL_GRACE.get() * 20 + 20, () -> {
                        helper.assertTrue(Links.state(player).linked(), "the link dropped after the signal came back");
                        helper.assertTrue(Links.wake(player) == Links.Result.WOKEN, "no wake");
                        finish(helper, player, level, pos, id);
                    });
        });
    }

    /** A storm loses a weak link, and Ion Shielding on the body at the far end holds it as under a clear sky, until the section holding it breaks. */
    @GameTest(template = "empty", timeoutTicks = 900, batch = "ion_shielding")
    public static void ionShieldingHoldsAWeakLinkThroughAStorm(GameTestHelper helper) {
        BlockPos pos = new BlockPos(148_800, 80, 0);
        double range = Signal.range(helper.getLevel().getServer(), new LinkState.Place(TestPlayers.deepSpace(helper).dimension(), Vec3.atCenterOf(pos), 0f, 0f));
        double weak = range * 0.97;
        linked(helper, pos, weak, (player, id) -> {
            ServerLevel level = player.serverLevel();
            player.teleportTo(pos.getX() + weak, pos.getY(), pos.getZ());
            float clear = (float) SignalMath.strength(weak, range, Config.LINK_STATIC_BAND.get());
            var view = Bodies.view(player);
            var mount = view.mounts().stream().filter(found -> found.kind() == com.voidreclaimer.api.body.ModuleKind.UTILITY).findFirst().orElseThrow();
            var shielded = view.data().withModule(mount, new net.minecraft.world.item.ItemStack(com.voidreclaimer.registry.ModItems.ION_SHIELDING.get()));
            Bodies.store(player, shielded);
            helper.assertTrue(com.voidreclaimer.link.IonShields.of(player) == 1.0, "the module did not count: " + com.voidreclaimer.link.IonShields.of(player));
            level.setData(ModAttachments.WEATHER, new com.voidreclaimer.weather.WeatherState(java.util.Optional.of(VoidReclaimer.id("ion_storm")), 0, 600, 1f, -1));
            helper.startSequence()
                    .thenExecuteAfter(30, () -> {
                        helper.assertTrue(player.getData(ModAttachments.LINK_LOSING) == 0, "a shielded link started to go");
                        helper.assertTrue(Math.abs(player.getData(ModAttachments.LINK_SIGNAL) - clear) < 0.05f, "strength " + player.getData(ModAttachments.LINK_SIGNAL) + ", not " + clear);
                        var section = shielded.section(mount.socket());
                        Bodies.store(player, shielded.withSection(mount.socket(), com.voidreclaimer.body.Wear.withCondition(section, 0f)));
                        helper.assertTrue(com.voidreclaimer.link.IonShields.of(player) == 0.0, "a broken section still shields");
                        Bodies.store(player, shielded.withModule(mount, com.voidreclaimer.body.Wear.withCondition(shielded.module(mount), 0f)));
                        helper.assertTrue(com.voidreclaimer.link.IonShields.of(player) == 0.0, "a shield worn right out on a sound section still shields");
                    })
                    .thenWaitUntil(() -> helper.assertTrue(player.getData(ModAttachments.LINK_LOSING) > 0, "the storm took nothing from a broken shield"))
                    .thenExecute(() -> {
                        level.setData(ModAttachments.WEATHER, com.voidreclaimer.weather.WeatherState.NONE);
                        helper.assertTrue(Links.wake(player) == Links.Result.WOKEN, "no wake");
                        finish(helper, player, level, pos, id);
                    });
        });
    }

    /** A seat tells the link it has an upgrade, and with no relay on the way that keeps a storm off a weak link. */
    @GameTest(template = "empty", timeoutTicks = 900, batch = "ion_shielding_seat")
    public static void aShieldedSeatHoldsADirectLinkThroughAStorm(GameTestHelper helper) {
        BlockPos pos = new BlockPos(149_000, 80, 0);
        double range = Signal.range(helper.getLevel().getServer(), new LinkState.Place(TestPlayers.deepSpace(helper).dimension(), Vec3.atCenterOf(pos), 0f, 0f));
        double weak = range * 0.97;
        linked(helper, pos, weak, (player, id) -> {
            ServerLevel level = player.serverLevel();
            player.teleportTo(pos.getX() + weak, pos.getY(), pos.getZ());
            UplinkSeatBlockEntity seat = (UplinkSeatBlockEntity) level.getBlockEntity(pos);
            seat.setIonShield(new net.minecraft.world.item.ItemStack(com.voidreclaimer.registry.ModItems.ION_SHIELD_UPGRADE.get()));
            helper.startSequence()
                    .thenWaitUntil(() -> helper.assertTrue(Links.state(player).link().filter(LinkState.Link::shielded).isPresent(), "the link never heard"))
                    .thenExecute(() -> level.setData(ModAttachments.WEATHER, new com.voidreclaimer.weather.WeatherState(java.util.Optional.of(VoidReclaimer.id("ion_storm")), 0, 600, 1f, -1)))
                    .thenExecuteAfter(30, () -> {
                        helper.assertTrue(player.getData(ModAttachments.LINK_LOSING) == 0, "a shielded seat's link started to go");
                        seat.setIonShield(net.minecraft.world.item.ItemStack.EMPTY);
                    })
                    .thenWaitUntil(() -> helper.assertTrue(player.getData(ModAttachments.LINK_LOSING) > 0, "the storm took nothing from a bare seat"))
                    .thenExecute(() -> {
                        level.setData(ModAttachments.WEATHER, com.voidreclaimer.weather.WeatherState.NONE);
                        helper.assertTrue(Links.wake(player) == Links.Result.WOKEN, "no wake");
                        finish(helper, player, level, pos, id);
                    });
        });
    }

    /** The map shows the seat a link runs from, by how far a seat reaches, and a lit relay by how far a relay does; a dark one reaches nothing. */
    @GameTest(template = "empty", timeoutTicks = 400, batch = "signal_map")
    public static void aSignalMapperShowsTheSeatAndTheRelays(GameTestHelper helper) {
        BlockPos pos = new BlockPos(149_400, 80, 0);
        linked(helper, pos, 8.0, (player, id) -> {
            ServerLevel level = player.serverLevel();
            // The map zooms out to show every relay of the level, and others' tests leave theirs (the showcase's exhibits): set them aside.
            var others = com.voidreclaimer.link.Relays.of(level);
            level.setData(ModAttachments.RELAYS, com.voidreclaimer.link.RelayList.EMPTY);
            var view = Bodies.view(player);
            var mount = view.mounts().stream().filter(found -> found.kind() == com.voidreclaimer.api.body.ModuleKind.SENSOR).findFirst().orElseThrow();
            Bodies.store(player, view.data().withModule(mount, new net.minecraft.world.item.ItemStack(com.voidreclaimer.registry.ModItems.DUST_SENSOR.get())));
            helper.assertTrue(!com.voidreclaimer.link.SignalMapper.has(player), "another sensor counts as a Mapper");
            Bodies.store(player, view.data().withModule(mount, new net.minecraft.world.item.ItemStack(com.voidreclaimer.registry.ModItems.SIGNAL_MAPPER.get())));
            helper.assertTrue(com.voidreclaimer.link.SignalMapper.has(player), "the module did not count");

            var colours = com.voidreclaimer.display.HoloProjectorBlockEntity.NETWORK_COLOURS;
            int reach = colours.reach() & 0xFF;
            double seatRange = Signal.range(level.getServer(), new LinkState.Place(level.dimension(), Vec3.atCenterOf(pos), 0f, 0f));
            double relayRange = Signal.relayRange(level.getServer());
            var shown = com.voidreclaimer.link.SignalMapper.of(player);
            int size = com.voidreclaimer.display.HoloMapImage.SIZE;
            java.util.function.BiFunction<Double, Double, Integer> at = (east, south) -> {
                int x = com.voidreclaimer.display.HoloMapImage.pixel(east, shown.radius());
                int y = com.voidreclaimer.display.HoloMapImage.pixel(south, shown.radius());
                return shown.image()[y * size + x] & 0xFF;
            };
            helper.assertTrue(at.apply(shown.radius() * 0.25, shown.radius() * 0.25) == reach, "the seat's reach is not on the map: radius " + shown.radius() + ", seat range " + seatRange);

            UUID lit = new UUID(149_400L, 1L);
            UUID dark = new UUID(149_400L, 2L);
            Vec3 litAt = player.position().add(relayRange * 3.0, 0.0, 0.0);
            Vec3 darkAt = player.position().add(-relayRange * 3.0, 0.0, 0.0);
            com.voidreclaimer.link.Relays.note(level, new com.voidreclaimer.link.RelayList.Entry(lit, new BlockPos(149_400, 80, 900_000), litAt, true, java.util.Optional.empty()));
            com.voidreclaimer.link.Relays.note(level, new com.voidreclaimer.link.RelayList.Entry(dark, new BlockPos(149_400, 80, 900_100), darkAt, false, java.util.Optional.empty()));
            var both = com.voidreclaimer.link.SignalMapper.of(player);
            int byLit = com.voidreclaimer.display.HoloMapImage.pixel(relayRange * 2.6, both.radius());
            int byDark = com.voidreclaimer.display.HoloMapImage.pixel(-relayRange * 2.6, both.radius());
            int row = com.voidreclaimer.display.HoloMapImage.pixel(0.0, both.radius());
            helper.assertTrue((both.image()[row * size + byLit] & 0xFF) == reach, "a lit relay reaches nothing on the map");
            helper.assertTrue((both.image()[row * size + byDark] & 0xFF) != reach, "a dark relay reaches something on the map");

            level.setData(ModAttachments.RELAYS, others);
            helper.assertTrue(Links.wake(player) == Links.Result.WOKEN, "no wake");
            finish(helper, player, level, pos, id);
        });
    }

    @GameTest(template = "empty", timeoutTicks = 400)
    public static void theSignalFadesTowardsTheEdge(GameTestHelper helper) {
        BlockPos pos = new BlockPos(148_400, 80, 0);
        double range = Signal.range(helper.getLevel().getServer(), new LinkState.Place(TestPlayers.deepSpace(helper).dimension(), Vec3.atCenterOf(pos), 0f, 0f));
        double near = range * 0.9;
        linked(helper, pos, near, (player, id) -> {
            ServerLevel level = player.serverLevel();
            helper.assertTrue(player.getData(ModAttachments.LINK_SIGNAL) == 1f, "a link next to its seat shows static");
            player.teleportTo(pos.getX() + near, pos.getY(), pos.getZ());
            float expected = (float) SignalMath.strength(near, range, Config.LINK_STATIC_BAND.get());
            helper.startSequence()
                    .thenWaitUntil(() -> helper.assertTrue(Math.abs(player.getData(ModAttachments.LINK_SIGNAL) - expected) < 0.05f,
                            "strength " + player.getData(ModAttachments.LINK_SIGNAL) + ", not " + expected + ": linked " + Links.state(player).linked()
                                    + ", range was " + range + " and is " + Signal.range(level.getServer(), new LinkState.Place(level.dimension(), Vec3.atCenterOf(pos), 0f, 0f))
                                    + ", player at " + player.position()))
                    .thenExecute(() -> {
                        helper.assertTrue(Links.state(player).linked(), "the link dropped inside the range");
                        helper.assertTrue(Links.wake(player) == Links.Result.WOKEN, "no wake");
                        finish(helper, player, level, pos, id);
                    });
        });
    }

    @GameTest(template = "empty", timeoutTicks = 900)
    public static void theLeaveKeyWakesYou(GameTestHelper helper) {
        BlockPos pos = new BlockPos(151_000, 80, 0);
        linked(helper, pos, 0.0, (player, id) -> {
            ServerLevel level = player.serverLevel();
            UnlinkPayload.apply(player);
            helper.startSequence()
                    .thenWaitUntil(() -> helper.assertFalse(Links.state(player).linked(), "the key did nothing"))
                    .thenExecute(() -> finish(helper, player, level, pos, id));
        });
    }

    @GameTest(template = "empty", timeoutTicks = 900)
    public static void aLinkWithNoSeatHasNoSignalRules(GameTestHelper helper) {
        BlockPos pos = new BlockPos(148_600, 80, 0);
        TestAreas.inEntityTickingArea(helper, pos, 1, () -> {
            ServerPlayer player = player(helper, pos);
            ServerLevel level = player.serverLevel();
            double beyond = Config.LINK_SEAT_RANGE.get() + 200.0;
            ChunkPos far = new ChunkPos(BlockPos.containing(pos.getX() + beyond, pos.getY(), pos.getZ()));
            level.setChunkForced(far.x, far.z, true);
            UUID[] id = new UUID[1];
            Vec3[] left = new Vec3[1];
            // The wake puts the shell back in the far chunk: loaded first, or the shell is out of sight there and outlives the test
            // (1,200 blocks on, at 149_824, 80, 0, aRemoteShellUnfoldsIntoItsBody found it: red main on d9d4811b6).
            helper.startSequence()
                    .thenWaitUntil(() -> helper.assertTrue(level.areEntitiesLoaded(far.toLong()), "the wake's far chunk did not load"))
                    .thenExecute(() -> {
                        id[0] = shell(player);
                        helper.assertTrue(Links.link(player, (BodyHost) level.getEntity(id[0])) == Links.Result.LINKED, "no link");
                        player.teleportTo(pos.getX() + beyond, pos.getY(), pos.getZ());
                        left[0] = player.position();
                    })
                    .thenExecuteAfter(45, () -> {
                        helper.assertTrue(Links.state(player).linked(), "a debug link has a signal");
                        helper.assertTrue(Links.wake(player) == Links.Result.WOKEN, "no wake");
                        helper.assertTrue(level.getEntity(id[0]) instanceof BodyHost back && back.position().distanceTo(left[0]) < 1.0,
                                "the shell is not back in sight where the link left it: " + level.getEntity(id[0]));
                        finish(helper, player, level, pos, id[0]);
                    });
        });
    }

    /** One tick, so that no other test sees this sphere. */
    @GameTest(template = "empty")
    public static void theDysonSphereAddsRange(GameTestHelper helper) {
        var server = helper.getLevel().getServer();
        LinkState.Place place = new LinkState.Place(TestPlayers.deepSpace(helper).dimension(), new Vec3(148_800.5, 80, 0.5), 0f, 0f);
        DysonSphereData before = DysonSphereData.of(server);
        double bare = Signal.range(server, place);
        Dyson.set(server, before.withTrusses(before.trusses() + 100_000L).withSatellites(before.satellites() + 100_000L));
        double more = Signal.range(server, place);
        boolean raised = DysonSphereData.of(server).tier() > before.tier();
        Dyson.set(server, before);
        helper.assertTrue(raised, "the test did not raise the tier");
        helper.assertTrue(more > bare, "a higher tier left the range at " + more);
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 900)
    public static void aSeatAtAStationReachesFarther(GameTestHelper helper) {
        BlockPos pos = new BlockPos(149_000, 80, 0);
        TestAreas.inLoadedArea(helper, pos, 3, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            var server = level.getServer();
            UplinkSeatBlockEntity seat = seat(level, pos);
            double bare = seat.range();
            level.setBlock(pos.east(2), ModBlocks.STATION_CORE.get().defaultBlockState(), 3);
            helper.runAfterDelay(25, () -> {
                double at = seat.range();
                level.removeBlock(pos.east(2), false);
                level.removeBlock(pos, false);
                helper.assertTrue(Math.abs(at - bare * Config.LINK_STATION_RANGE.get()) < 0.5, "at a station it reaches " + at + ", away " + bare);
                helper.succeed();
            });
        });
    }
}
