package com.voidreclaimer.gametest.control;

import com.voidreclaimer.Config;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.api.body.ModuleKind;
import com.voidreclaimer.api.body.UplinkStats;
import com.voidreclaimer.body.Bodies;
import com.voidreclaimer.body.BodyData;
import com.voidreclaimer.body.BuiltinBodies;
import com.voidreclaimer.body.Wear;
import com.voidreclaimer.debug.ShipSpeed;
import com.voidreclaimer.gametest.GameTestPack;
import com.voidreclaimer.gametest.HeldDecks;
import com.voidreclaimer.gametest.TestAreas;
import com.voidreclaimer.gametest.TestCommands;
import com.voidreclaimer.gametest.TestEventListeners;
import com.voidreclaimer.gametest.TestPlayers;
import com.voidreclaimer.gametest.WaitSpots;
import com.voidreclaimer.helper.HelperDrone;
import com.voidreclaimer.helper.HelperLinks;
import com.voidreclaimer.link.BodyHost;
import com.voidreclaimer.link.BodyUplink;
import com.voidreclaimer.link.HopPicker;
import com.voidreclaimer.link.HostRole;
import com.voidreclaimer.link.LinkState;
import com.voidreclaimer.link.Links;
import com.voidreclaimer.link.RelayList;
import com.voidreclaimer.link.Relays;
import com.voidreclaimer.link.ShellOrder;
import com.voidreclaimer.link.ShellRow;
import com.voidreclaimer.link.Signal;
import com.voidreclaimer.link.SignalMath;
import com.voidreclaimer.link.UplinkLamp;
import com.voidreclaimer.link.UplinkSeatBlockEntity;
import com.voidreclaimer.network.OrderShellPayload;
import com.voidreclaimer.network.ShellListPayload;
import com.voidreclaimer.registry.ModAttachments;
import com.voidreclaimer.registry.ModBlocks;
import com.voidreclaimer.registry.ModDataComponents;
import com.voidreclaimer.registry.ModItems;
import com.voidreclaimer.space.ModDimensions;
import com.voidreclaimer.space.hold.Holds;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import org.joml.Quaterniond;

/** The Crew pack: a Diver is its own Uplink for 64 blocks, and nothing makes that more ({@code UplinkStats}). */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class CrewPackGameTests {
    private static final String BACK = "pack";
    /** How far west of its spot a scene's Diver stands: a body {@code HALF} east of it is 60 blocks off, in the pack's reach, all of it loaded. */
    private static final double HALF = 30.0;

    private CrewPackGameTests() {}

    /** A Diver with a Crew pack {@link #HALF} west of {@code origin}, and what the test spawns for it. */
    private record Scene(GameTestHelper helper, ServerPlayer player, ServerLevel level, BlockPos origin, Vec3 home) {
        /** A Drone shell of the player's {@code blocks} east of the Diver. */
        UUID shell(double blocks) {
            return BodyHost.spawn(level, home.add(blocks, 0.0, 0.0), HostRole.SHELL, Bodies.preset(BuiltinBodies.DRONE), player.getUUID()).getUUID();
        }

        LinkState.Link link() {
            return Links.state(player).link().orElseThrow();
        }

        boolean linked() {
            return Links.state(player).linked();
        }

        ItemStack pack() {
            return Bodies.data(player).section(BACK);
        }

        void store(ItemStack pack) {
            Bodies.store(player, Bodies.data(player).withSection(BACK, pack));
        }

        BodyHost mirror() {
            return level.getEntitiesOfClass(BodyHost.class, new AABB(home, home).inflate(4.0), host -> host.role() == HostRole.MIRROR).stream().findFirst().orElse(null);
        }

        /** The picker's row for {@code shell} through the Uplink worn now. */
        ShellRow row(UUID shell) {
            return Signal.rows(player, BodyUplink.shortRange(player)).stream().filter(row -> row.shell().equals(shell)).findFirst().orElseThrow();
        }

        void wake() {
            Links.Result result = Links.wake(player);
            helper.assertTrue(result == Links.Result.WOKEN, "it did not wake: " + result);
            helper.assertTrue(player.position().distanceTo(home) < 1.0, "it woke at " + player.position() + ", not at " + home);
            helper.assertTrue(pack().is(ModItems.CREW_PACK.get()), "the woken Diver wears " + pack());
        }

        void finish() {
            CrewPackGameTests.finish(helper, player, level, origin);
        }
    }

    private static void finish(GameTestHelper helper, ServerPlayer player, ServerLevel level, BlockPos origin) {
        player.setData(ModAttachments.LINK, LinkState.NONE);
        level.getEntitiesOfClass(BodyHost.class, new AABB(origin).inflate(120.0)).forEach(BodyHost::discard);
        level.getEntitiesOfClass(HelperDrone.class, new AABB(origin).inflate(120.0)).forEach(HelperDrone::discard);
        TestPlayers.remove(player);
        helper.succeed();
    }

    private static void scene(GameTestHelper helper, BlockPos origin, Consumer<Scene> test) {
        TestAreas.inEntityTickingArea(helper, origin, 2, () -> {
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, origin.getX() + 0.5 - HALF, origin.getY(), origin.getZ() + 0.5);
            Bodies.store(player, Bodies.preset(BuiltinBodies.DIVER).withSection(BACK, new ItemStack(ModItems.CREW_PACK.get())));
            test.accept(new Scene(helper, player, player.serverLevel(), origin, player.position()));
        });
    }

    /** A shell 60 blocks off is run from where the Diver stands; one 66 off is listed out of reach and refused. */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aDiverLinksWithin64BlocksAndNoFurther(GameTestHelper helper) {
        scene(helper, new BlockPos(1_729_008, 300, 8), scene -> {
            UUID near = scene.shell(60.0);
            UUID far = scene.shell(66.0);
            helper.assertTrue(BodyUplink.has(scene.player()) && BodyUplink.shortRange(scene.player()).equals(Optional.of(64.0)),
                    "the pack's reach is " + BodyUplink.shortRange(scene.player()));
            helper.assertTrue(scene.row(near).ready() && !scene.row(far).ready(), "at 60 and 66 blocks the rows are " + scene.row(near) + " and " + scene.row(far));
            helper.startSequence()
                    .thenExecute(() -> {
                        BodyUplink.connect(scene.player(), far);
                        // Told at once: no chunk is loaded to look for a shell the list has out of reach.
                        helper.assertTrue(!Links.linkOnItsWay(scene.player()), "it went looking for a shell 66 blocks off");
                    })
                    .thenExecuteAfter(30, () -> {
                        helper.assertTrue(!scene.linked(), "it linked to a shell 66 blocks off");
                        BodyUplink.connect(scene.player(), near);
                    })
                    .thenWaitUntil(() -> helper.assertTrue(scene.linked(), "no link to a shell 60 blocks off"))
                    .thenExecute(() -> helper.assertTrue(scene.link().shell().equals(near) && scene.link().seat().equals(Optional.of(scene.player().getUUID()))
                            && scene.link().reach().equals(Optional.of(64.0)), "the link is " + scene.link()))
                    .thenWaitUntil(() -> helper.assertTrue(scene.mirror() != null, "the Diver is not shown where it was left"))
                    .thenExecute(() -> {
                        scene.wake();
                        helper.assertTrue(scene.mirror() == null, "the picture stayed under the body");
                        scene.finish();
                    });
        });
    }

    /** A row as old as the last save says a shell is where it was: the list and the link go by where it stands. */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aShellThatFlewIntoReachSinceItWasListedIsReached(GameTestHelper helper) {
        scene(helper, new BlockPos(1_729_008, 300, 1_008), scene -> {
            UUID shell = scene.shell(66.0);
            ((BodyHost) scene.level().getEntity(shell)).setPos(scene.home().add(40.0, 0.0, 0.0));
            helper.assertTrue(!scene.row(shell).ready(), "the row was brought up to date by itself, so the test shows nothing");
            BodyUplink.connect(scene.player(), shell);
            helper.startSequence()
                    .thenWaitUntil(() -> helper.assertTrue(scene.linked(), "no link to a shell that flew into reach"))
                    .thenExecute(() -> {
                        scene.wake();
                        scene.finish();
                    });
        });
    }

    /** The list the player is sent has a shell that flew in as in reach though its row is old, and one 66 blocks off as out of it. */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void theListSentGoesByWhereAShellStandsAndThePacksReach(GameTestHelper helper) {
        scene(helper, new BlockPos(1_729_008, 300, 3_008), scene -> {
            UUID flewIn = scene.shell(68.0);
            UUID far = scene.shell(66.0);
            scene.level().getEntity(flewIn).setPos(scene.home().add(40.0, 0.0, 0.0));
            helper.assertTrue(!scene.row(flewIn).ready(), "the row was brought up to date by itself, so the test shows nothing");
            TestPlayers.Recorder sent = TestPlayers.record(scene.player(), ShellListPayload.TYPE);
            BodyUplink.showPicker(scene.player());
            helper.assertTrue(sent.count(ShellListPayload.class) == 1, "lists sent: " + sent.count(ShellListPayload.class));
            helper.assertTrue(ready(sent).equals(List.of(flewIn)), "of " + flewIn + " at 40 blocks and " + far + " at 66 the list has in reach " + ready(sent));
            TestPlayers.stopRecording(scene.player());
            scene.finish();
        });
    }

    /** The bodies the last list sent has in reach. */
    private static List<UUID> ready(TestPlayers.Recorder sent) {
        return sent.lastSent(ShellListPayload.class).rows().stream().filter(ShellRow::ready).map(ShellRow::shell).toList();
    }

    /** An order goes by where the shell stands, not by its old row. */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aShellThatFlewIntoReachHearsAnOrder(GameTestHelper helper) {
        scene(helper, new BlockPos(1_729_008, 300, 4_008), scene -> {
            UUID id = scene.shell(66.0);
            BodyHost shell = (BodyHost) scene.level().getEntity(id);
            shell.setPos(scene.home().add(56.0, 0.0, 0.0));
            helper.assertTrue(!scene.row(id).ready(), "the row was brought up to date by itself, so the test shows nothing");
            OrderShellPayload.apply(scene.player(), new OrderShellPayload(Optional.empty(), id, ShellOrder.FOLLOW));
            helper.startSequence()
                    .thenWaitUntil(() -> helper.assertTrue(shell.order() == ShellOrder.FOLLOW, "the order did not reach a shell that flew into reach"))
                    .thenExecute(scene::finish);
        });
    }

    /** At a station a hop, and the list of hops, go by where the shells stand too. */
    @GameTest(template = "empty", timeoutTicks = 400)
    public static void aHopGoesByWhereAShellStandsNow(GameTestHelper helper) {
        scene(helper, new BlockPos(1_733_008, 300, 2_008), scene -> {
            ServerPlayer player = scene.player();
            BlockPos core = BlockPos.containing(scene.home()).south(2);
            scene.level().setBlock(core, Blocks.AIR.defaultBlockState(), 3);
            scene.level().setBlock(core, ModBlocks.STATION_CORE.get().defaultBlockState(), 3);
            UUID first = scene.shell(20.0);
            UUID next = scene.shell(66.0);
            UUID last = scene.shell(68.0);
            Links.Result[] said = new Links.Result[1];
            TestPlayers.Recorder sent = TestPlayers.record(player, ShellListPayload.TYPE);
            helper.startSequence()
                    .thenWaitUntil(() -> helper.assertTrue(scene.level().getData(ModAttachments.STATIONS).seatShare(player.position(), Config.STATION_RANGE.get()) > 0.0,
                            "the Station Core was never listed"))
                    .thenExecute(() -> BodyUplink.connect(player, first))
                    .thenWaitUntil(() -> helper.assertTrue(scene.linked(), "no link"))
                    .thenExecute(() -> {
                        scene.level().getEntity(next).setPos(scene.home().add(50.0, 0.0, 0.0));
                        helper.assertTrue(Signal.hopRows(player).stream().noneMatch(ShellRow::ready), "a row was brought up to date by itself, so the test shows nothing");
                        Links.requestHop(player, next, result -> said[0] = result);
                    })
                    .thenWaitUntil(() -> helper.assertTrue(said[0] != null, "no answer to the hop"))
                    .thenExecute(() -> {
                        helper.assertTrue(said[0] == Links.Result.LINKED, "a hop to a shell that flew into reach said " + said[0]);
                        scene.level().getEntity(last).setPos(scene.home().add(40.0, 0.0, 0.0));
                        helper.assertTrue(Signal.hopRows(player).stream().filter(ShellRow::ready).noneMatch(row -> row.shell().equals(last)),
                                "the last row was brought up to date by itself, so the test shows nothing");
                        HopPicker.show(player);
                        helper.assertTrue(ready(sent).contains(last), "the list of hops has in reach " + ready(sent) + ", not " + last);
                        TestPlayers.stopRecording(player);
                        scene.wake();
                        scene.level().removeBlock(core, false);
                        scene.finish();
                    });
        });
    }

    /** The other way round: a shell that is gone from its row's place, out of reach, by the time it is found is not linked to. */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aShellThatLeftReachWhileItWasLookedForIsNotLinkedTo(GameTestHelper helper) {
        scene(helper, new BlockPos(1_729_008, 300, 2_008), scene -> {
            UUID shell = scene.shell(60.0);
            BodyUplink.connect(scene.player(), shell);
            ((BodyHost) scene.level().getEntity(shell)).setPos(scene.home().add(68.0, 0.0, 0.0));
            helper.startSequence().thenIdle(40).thenExecute(() -> {
                helper.assertTrue(!scene.linked(), "it linked to a shell 68 blocks off");
                scene.finish();
            });
        });
    }

    /** A lit Relay halfway and a shell that passes the signal on beside the Diver: a seat would reach the far shell over them, the pack does not. */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void neitherARelayNorARangeModuleCarriesAPacksSignalFurther(GameTestHelper helper) {
        scene(helper, new BlockPos(1_730_008, 300, 8), scene -> {
            UUID relay = new UUID(1_730_008L, 1L);
            ServerPlayer player = scene.player();
            BodyData diver = Bodies.data(player);
            // A shell spawned wearing a Range Module with the power for it goes on the list as passing the signal on.
            Bodies.store(player, Bodies.preset(BuiltinBodies.DRONE));
            TestPlayers.installModule(player, ModuleKind.SENSOR, 0, new ItemStack(ModItems.RANGE_MODULE.get()));
            UUID passing = BodyHost.spawn(scene.level(), scene.home().add(20.0, 0.0, 0.0), HostRole.SHELL, Bodies.data(player), player.getUUID()).getUUID();
            Bodies.store(player, diver);
            UUID far = scene.shell(66.0);
            helper.assertTrue(Links.state(player).known(passing).filter(LinkState.KnownShell::relays).isPresent(), "the near shell passes nothing on, so the test shows nothing");
            Relays.note(scene.level(), new RelayList.Entry(relay, new BlockPos(1_730_008, 80, 900_000), scene.home().add(33.0, 0.0, 0.0), true, Optional.empty()));
            try {
                LinkState.Place at = new LinkState.Place(scene.level().dimension(), scene.home().add(66.0, 0.0, 0.0), 0f, 0f);
                LinkState.Place here = new LinkState.Place(scene.level().dimension(), scene.home(), 0f, 0f);
                helper.assertTrue(Signal.read(scene.player().server, here, at).reachable(), "a seat does not reach it either, so the test shows nothing");
                helper.assertTrue(!Signal.read(scene.player().server, here, Optional.of(64.0), at, Signal.Shielding.NONE).reachable(), "a Relay carried the pack's signal");
                helper.assertTrue(!scene.row(far).ready(), "the list has it in reach: " + scene.row(far));
            } finally {
                scene.level().setData(ModAttachments.RELAYS, Relays.of(scene.level()).without(relay));
            }
            scene.finish();
        });
    }

    /**
     * Linked, the signal thins as it nears 64 blocks and is lost past it, a lit Relay beside the body or not: the usual count runs, back in
     * reach in time keeps the link, and when it runs out the player is the Diver again, with the shell where it was left.
     */
    @GameTest(template = "empty", timeoutTicks = 900)
    public static void aLinkPast64BlocksCountsDownAndEndsAtTheDiver(GameTestHelper helper) {
        BlockPos origin = new BlockPos(1_730_008, 300, 1_008);
        scene(helper, origin, scene -> {
            UUID relay = new UUID(1_730_008L, 2L);
            UUID shell = scene.shell(56.0);
            ServerPlayer player = scene.player();
            TestEventListeners.LINK_EVENTS.remove(player.getUUID());
            BodyUplink.connect(player, shell);
            float thin = (float) SignalMath.strength(56.0, 64.0, Config.LINK_STATIC_BAND.get());
            Vec3 out = scene.home().add(66.0, 0.0, 0.0);
            Vec3 in = scene.home().add(40.0, 0.0, 0.0);
            helper.startSequence()
                    .thenWaitUntil(() -> helper.assertTrue(scene.linked(), "no link"))
                    .thenExecute(() -> Relays.note(scene.level(), new RelayList.Entry(relay, new BlockPos(1_730_008, 80, 901_000), scene.home().add(58.0, 0.0, 0.0), true, Optional.empty())))
                    .thenWaitUntil(() -> helper.assertTrue(thin < 0.9f && Math.abs(player.getData(ModAttachments.LINK_SIGNAL) - thin) < 0.05f,
                            "at 56 blocks the signal is " + player.getData(ModAttachments.LINK_SIGNAL) + ", not " + thin))
                    .thenExecute(() -> player.teleportTo(out.x, out.y, out.z))
                    .thenWaitUntil(() -> helper.assertTrue(player.getData(ModAttachments.LINK_LOSING) > 0, "66 blocks off there is no count"))
                    .thenExecute(() -> {
                        helper.assertTrue(scene.linked(), "the link dropped with no warning");
                        player.teleportTo(in.x, in.y, in.z);
                    })
                    .thenWaitUntil(() -> helper.assertTrue(player.getData(ModAttachments.LINK_LOSING) == 0, "the count went on in reach"))
                    .thenExecuteAfter(Config.LINK_SIGNAL_GRACE.get() * 20 + 20, () -> {
                        helper.assertTrue(scene.linked(), "the link dropped after the signal came back");
                        List<String> status = TestCommands.run(player.server, "void_reclaimer link status " + player.getScoreboardName());
                        helper.assertTrue(status.stream().anyMatch(line -> line.contains("carries 64 blocks") && line.contains("no further") && line.contains("40.0 blocks off, signal")),
                                "link status does not say how far the pack carries: " + status);
                        player.teleportTo(out.x, out.y, out.z);
                    })
                    .thenWaitUntil(() -> helper.assertTrue(!scene.linked(), "the link outlived its signal"))
                    .thenExecuteAfter(2, () -> {
                        scene.level().setData(ModAttachments.RELAYS, Relays.of(scene.level()).without(relay));
                        helper.assertTrue(player.position().distanceTo(scene.home()) < 1.0 && scene.pack().is(ModItems.CREW_PACK.get()),
                                "it woke at " + player.position() + " wearing " + scene.pack());
                        helper.assertTrue(scene.level().getEntity(shell) instanceof BodyHost left && left.role() == HostRole.SHELL && left.position().distanceTo(out) < 1.0,
                                "the shell did not stay where the signal was lost");
                        List<String> heard = TestEventListeners.LINK_EVENTS.getOrDefault(player.getUUID(), List.of());
                        helper.assertTrue(heard.equals(List.of("started", "ended SIGNAL_LOST")), "heard " + heard);
                        scene.finish();
                    });
        });
    }

    /** What stands where the Diver was left is a picture: stripped of its pack, then killed, it changes nothing about the body that comes back. */
    @GameTest(template = "empty", timeoutTicks = 400)
    public static void aPictureStrippedAndKilledLeavesTheDiverWhole(GameTestHelper helper) {
        scene(helper, new BlockPos(1_731_008, 300, 8), scene -> {
            UUID shell = scene.shell(40.0);
            BodyUplink.connect(scene.player(), shell);
            helper.startSequence()
                    .thenWaitUntil(() -> helper.assertTrue(scene.linked() && scene.mirror() != null, "no link, or no picture of the Diver"))
                    .thenExecute(() -> {
                        BodyHost mirror = scene.mirror();
                        mirror.setData(ModAttachments.BODY, Bodies.data(mirror).withSection(BACK, ItemStack.EMPTY));
                        mirror.hurt(scene.level().damageSources().genericKill(), Float.MAX_VALUE);
                        helper.assertTrue(!mirror.isAlive(), "the picture was not killed, so the test shows nothing");
                    })
                    .thenExecuteAfter(40, () -> {
                        helper.assertTrue(scene.linked(), "the link ended with the picture");
                        scene.wake();
                        helper.assertTrue(scene.player().isAlive(), "the Diver came back dead");
                        scene.finish();
                    });
        });
    }

    /** The Diver's own chunk need not be loaded for the way back: here it was left 400 blocks off, so the signal is lost too. */
    @GameTest(template = "empty", timeoutTicks = 600)
    public static void aDiverLeftInAChunkNotLoadedIsComeBackTo(GameTestHelper helper) {
        BlockPos origin = new BlockPos(1_731_008, 300, 1_008);
        scene(helper, origin, scene -> {
            UUID shell = scene.shell(40.0);
            Vec3 away = scene.home().add(0.0, 0.0, 400.0);
            BodyUplink.connect(scene.player(), shell);
            WaitSpots.waitsOn(helper, scene.level(), away, "the Diver left behind");
            helper.startSequence()
                    .thenWaitUntil(() -> helper.assertTrue(scene.linked(), "no link"))
                    .thenExecute(() -> {
                        helper.assertTrue(!scene.level().isLoaded(BlockPos.containing(away)), "the far chunk is loaded already");
                        LinkState.Link link = scene.link();
                        LinkState.Place from = new LinkState.Place(link.from().dimension(), away, 0f, 0f);
                        scene.player().setData(ModAttachments.LINK, Links.state(scene.player()).withLink(new LinkState.Link(link.shell(), link.epoch(), link.home(), from,
                                link.seat(), link.since(), link.shielded(), link.seatEnd(), link.drone(), link.aboard(), link.reach())));
                    })
                    .thenWaitUntil(() -> helper.assertTrue(!scene.linked(), "the link outlived its signal"))
                    .thenExecute(() -> {
                        helper.assertTrue(scene.player().position().distanceTo(away) < 1.0 && scene.pack().is(ModItems.CREW_PACK.get()),
                                "it woke at " + scene.player().position() + " wearing " + scene.pack());
                        scene.finish();
                    });
        });
    }

    /** The pack taken off, or worn right out, while the shell is looked for: no link, and no body left behind without a way back. */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aPackTakenOffBeforeTheLinkIsMadeMakesNone(GameTestHelper helper) {
        scene(helper, new BlockPos(1_732_008, 300, 8), scene -> {
            UUID shell = scene.shell(40.0);
            ItemStack pack = scene.pack();
            helper.assertTrue(BodyUplink.connect(scene.player(), shell), "the pack asked for no link");
            scene.store(ItemStack.EMPTY);
            helper.startSequence()
                    .thenWaitUntil(() -> helper.assertTrue(!Links.linkOnItsWay(scene.player()), "it is still looking for the shell"))
                    .thenExecute(() -> {
                        helper.assertTrue(!scene.linked(), "it linked with the pack off");
                        scene.store(Wear.withCondition(pack, 0f));
                        helper.assertTrue(!BodyUplink.has(scene.player()) && BodyUplink.shortRange(scene.player()).isEmpty(), "a pack worn right out counted");
                        helper.assertTrue(!BodyUplink.connect(scene.player(), shell), "a pack worn right out asked for a link");
                        scene.store(pack);
                        BodyUplink.connect(scene.player(), shell);
                    })
                    .thenWaitUntil(() -> helper.assertTrue(scene.linked(), "no link with the pack back on"))
                    .thenExecute(() -> {
                        scene.wake();
                        scene.finish();
                    });
        });
    }

    /** With an Uplink Module as well the module's range holds, whatever the pack carries; with the module worn right out the pack's does. */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void anUplinkModuleWinsOverAPack(GameTestHelper helper) {
        scene(helper, new BlockPos(1_732_008, 300, 1_008), scene -> {
            ServerPlayer player = scene.player();
            Bodies.store(player, Bodies.preset(BuiltinBodies.MECH));
            BodyData mech = Bodies.data(player);
            // No Mech has a socket for a pack, so a datapack's part does it here: a section of its own with the component.
            String socket = mech.sections().keySet().stream().filter(name -> !name.equals(mech.coreSocket())).findFirst().orElseThrow();
            ItemStack part = mech.section(socket).copy();
            part.set(ModDataComponents.UPLINK.get(), new UplinkStats(64.0));
            Bodies.store(player, mech.withSection(socket, part));
            helper.assertTrue(BodyUplink.shortRange(player).equals(Optional.of(64.0)), "the part alone reaches " + BodyUplink.shortRange(player));
            BodyData.Mount mount = Bodies.view(player).mounts().stream()
                    .filter(found -> found.kind() == ModuleKind.UTILITY && !found.socket().equals(socket)).findFirst().orElseThrow();
            ItemStack module = new ItemStack(ModItems.UPLINK_MODULE.get());
            BodyData both = Bodies.data(player).withModule(mount, module);
            Bodies.store(player, both.withModule(mount, Wear.withCondition(module, 0f)));
            helper.assertTrue(BodyUplink.shortRange(player).equals(Optional.of(64.0)), "with the module worn right out it reaches " + BodyUplink.shortRange(player));
            Bodies.store(player, both);
            helper.assertTrue(BodyUplink.has(player) && BodyUplink.shortRange(player).isEmpty(), "the module did not win: " + BodyUplink.shortRange(player));
            UUID shell = scene.shell(66.0);
            BodyUplink.connect(player, shell);
            helper.startSequence()
                    .thenWaitUntil(() -> helper.assertTrue(scene.linked(), "the module did not reach 66 blocks"))
                    .thenExecute(() -> {
                        helper.assertTrue(scene.link().reach().isEmpty(), "the module's link carries only " + scene.link().reach());
                        helper.assertTrue(Links.wake(player) == Links.Result.WOKEN, "it did not wake");
                        scene.finish();
                    });
        });
    }

    /** At an Uplink Seat the seat's range holds, pack or no pack, for the link and for an order; the pack's own orders stop at 64 blocks. */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aSeatKeepsItsRangeForADiverWithAPack(GameTestHelper helper) {
        BlockPos origin = new BlockPos(1_733_008, 300, 8);
        scene(helper, origin, scene -> {
            ServerPlayer player = scene.player();
            BlockPos at = BlockPos.containing(scene.home()).south(2);
            scene.level().setBlock(at, ModBlocks.UPLINK_SEAT.get().defaultBlockState(), 3);
            UUID far = scene.shell(66.0);
            UUID near = scene.shell(56.0);
            BodyHost farShell = (BodyHost) scene.level().getEntity(far);
            BodyHost nearShell = (BodyHost) scene.level().getEntity(near);
            OrderShellPayload.apply(player, new OrderShellPayload(Optional.empty(), far, ShellOrder.FOLLOW));
            OrderShellPayload.apply(player, new OrderShellPayload(Optional.empty(), near, ShellOrder.FOLLOW));
            helper.startSequence()
                    .thenWaitUntil(() -> helper.assertTrue(nearShell.order() == ShellOrder.FOLLOW, "the pack's order did not reach 56 blocks"))
                    .thenExecuteAfter(20, () -> {
                        helper.assertTrue(farShell.order() == ShellOrder.HOLD, "the pack's order reached 66 blocks");
                        OrderShellPayload.apply(player, new OrderShellPayload(Optional.of(at), far, ShellOrder.COME_BACK));
                    })
                    .thenWaitUntil(() -> helper.assertTrue(farShell.order() == ShellOrder.COME_BACK, "the seat's order did not reach 66 blocks"))
                    .thenExecute(() -> {
                        farShell.setOrder(ShellOrder.HOLD);
                        farShell.setPos(scene.home().add(66.0, 0.0, 0.0));
                        ((UplinkSeatBlockEntity) scene.level().getBlockEntity(at)).connect(player, far);
                    })
                    .thenWaitUntil(() -> helper.assertTrue(scene.linked(), "the seat did not reach 66 blocks for a Diver with a pack"))
                    .thenExecute(() -> {
                        helper.assertTrue(scene.link().reach().isEmpty(), "the seat's link carries only " + scene.link().reach());
                        List<String> status = TestCommands.run(player.server, "void_reclaimer link status " + player.getScoreboardName());
                        helper.assertTrue(status.stream().anyMatch(line -> line.contains("over lit Relays")) && status.stream().noneMatch(line -> line.contains("no further")),
                                "link status reads a seat's link as a pack's: " + status);
                        helper.assertTrue(Links.wake(player) == Links.Result.WOKEN, "it did not wake");
                        scene.level().removeBlock(at, false);
                        scene.finish();
                    });
        });
    }

    /** At a station the pack hops as any Uplink does, within its own 64 blocks of the Diver. */
    @GameTest(template = "empty", timeoutTicks = 400)
    public static void aHopThroughAPackStaysWithin64Blocks(GameTestHelper helper) {
        BlockPos origin = new BlockPos(1_733_008, 300, 1_008);
        scene(helper, origin, scene -> {
            ServerPlayer player = scene.player();
            BlockPos core = BlockPos.containing(scene.home()).south(2);
            scene.level().setBlock(core, Blocks.AIR.defaultBlockState(), 3);
            scene.level().setBlock(core, ModBlocks.STATION_CORE.get().defaultBlockState(), 3);
            UUID first = scene.shell(20.0);
            UUID next = scene.shell(56.0);
            UUID far = scene.shell(66.0);
            Links.Result[] said = new Links.Result[2];
            helper.startSequence()
                    .thenWaitUntil(() -> helper.assertTrue(scene.level().getData(ModAttachments.STATIONS).seatShare(player.position(), Config.STATION_RANGE.get()) > 0.0,
                            "the Station Core was never listed"))
                    .thenExecute(() -> BodyUplink.connect(player, first))
                    .thenWaitUntil(() -> helper.assertTrue(scene.linked(), "no link"))
                    .thenExecute(() -> {
                        List<UUID> ready = Signal.hopRows(player).stream().filter(ShellRow::ready).map(ShellRow::shell).toList();
                        helper.assertTrue(ready.equals(List.of(next)), "in reach for a hop are " + ready);
                        Links.requestHop(player, far, result -> said[0] = result);
                        helper.assertTrue(said[0] != null, "it went looking for a shell 66 blocks from the Diver");
                    })
                    .thenExecute(() -> {
                        helper.assertTrue(said[0] == Links.Result.OUT_OF_RANGE, "a hop to a shell 66 blocks from the Diver said " + said[0]);
                        helper.assertTrue(Links.hop(player, (BodyHost) scene.level().getEntity(far)) == Links.Result.OUT_OF_RANGE, "the hop itself did not ask the reach");
                        Links.requestHop(player, next, result -> said[1] = result);
                    })
                    .thenWaitUntil(() -> helper.assertTrue(said[1] != null, "no answer to the near hop"))
                    .thenExecute(() -> {
                        helper.assertTrue(said[1] == Links.Result.LINKED && scene.link().shell().equals(next) && scene.link().reach().equals(Optional.of(64.0)),
                                "the hop said " + said[1] + ", the link is " + scene.link());
                        scene.wake();
                        scene.level().removeBlock(core, false);
                        scene.finish();
                    });
        });
    }

    /** A helper drone in reach is flown through the pack as a shell is, and one out of it is not. */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aPackFliesAHelperDroneInReach(GameTestHelper helper) {
        scene(helper, new BlockPos(1_734_008, 300, 8), scene -> {
            ServerPlayer player = scene.player();
            HelperDrone near = HelperDrone.spawn(scene.level(), scene.home().add(40.0, 0.0, 0.0), HelperLinks.EMPTY, player.getUUID());
            HelperDrone far = HelperDrone.spawn(scene.level(), scene.home().add(68.0, 0.0, 0.0), HelperLinks.EMPTY, player.getUUID());
            UUID id = near.getUUID();
            BodyUplink.connect(player, far.getUUID());
            helper.startSequence()
                    .thenExecuteAfter(30, () -> {
                        helper.assertTrue(!scene.linked(), "it took a drone 68 blocks off");
                        BodyUplink.connect(player, id);
                    })
                    .thenWaitUntil(() -> helper.assertTrue(scene.linked(), "no link to a drone in reach"))
                    .thenExecute(() -> {
                        helper.assertTrue(scene.link().flyingADrone() && scene.link().shell().equals(id) && scene.link().reach().equals(Optional.of(64.0)),
                                "the link is " + scene.link());
                        scene.wake();
                        scene.finish();
                    });
        });
    }

    /** An addon's pack with the component is an Uplink of its own range (the test pack's, 24 blocks); of two sections the longer range counts. */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void anAddonsSectionIsAnUplinkOfItsOwnRange(GameTestHelper helper) {
        scene(helper, new BlockPos(1_734_008, 300, 1_008), scene -> {
            ServerPlayer player = scene.player();
            LootTable table = player.server.reloadableRegistries().getLootTable(ResourceKey.create(Registries.LOOT_TABLE,
                    ResourceLocation.fromNamespaceAndPath(GameTestPack.NAMESPACE, "packs/signal_satchel")));
            ItemStack satchel = table.getRandomItems(new LootParams.Builder(scene.level()).withParameter(LootContextParams.ORIGIN, scene.home())
                    .create(LootContextParamSets.COMMAND)).get(0);
            scene.store(satchel);
            helper.assertTrue(BodyUplink.shortRange(player).equals(Optional.of(24.0)), "the addon's pack reaches " + BodyUplink.shortRange(player));
            UUID near = scene.shell(20.0);
            UUID far = scene.shell(30.0);
            helper.assertTrue(scene.row(near).ready() && !scene.row(far).ready(), "at 20 and 30 blocks the rows are " + scene.row(near) + " and " + scene.row(far));
            BodyData body = Bodies.data(player);
            String other = body.sections().keySet().stream().filter(name -> !name.equals(BACK) && !name.equals(body.coreSocket())).findFirst().orElseThrow();
            ItemStack longer = body.section(other).copy();
            longer.set(ModDataComponents.UPLINK.get(), new UplinkStats(40.0));
            Bodies.store(player, body.withSection(other, longer));
            helper.assertTrue(BodyUplink.shortRange(player).equals(Optional.of(40.0)), "of 24 and 40 blocks it reaches " + BodyUplink.shortRange(player));
            Bodies.store(player, body);
            BodyUplink.connect(player, near);
            helper.startSequence()
                    .thenWaitUntil(() -> helper.assertTrue(scene.linked(), "no link through the addon's pack"))
                    .thenExecute(() -> {
                        helper.assertTrue(scene.link().reach().equals(Optional.of(24.0)), "the link carries " + scene.link().reach());
                        helper.assertTrue(Links.wake(player) == Links.Result.WOKEN, "it did not wake");
                        scene.finish();
                    });
        });
    }

    /** A Diver held to a moving vessel's deck stays in its body, as with an Uplink Module; once the vessel is parked it can leave. */
    @GameTest(template = "empty", timeoutTicks = 600)
    public static void aDiverOnAMovingVesselCantLeaveThroughItsPack(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1_735_008, 300, 8);
        ServerLevel space = helper.getLevel().getServer().getLevel(ModDimensions.DEEP_SPACE);
        TestAreas.inEntityTickingArea(helper, space, pos, 2, () -> {
            HeldDecks.Deck deck = HeldDecks.build(space, pos, 4, new Quaterniond(), (level, top) -> {});
            helper.runAfterDelay(5, () -> {
                Vec3 on = deck.world(deck.local(1.5, 0.2, 1.5));
                ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, on.x, on.y, on.z);
                Bodies.store(player, Bodies.preset(BuiltinBodies.DIVER).withSection(BACK, new ItemStack(ModItems.CREW_PACK.get())));
                UUID shell = BodyHost.spawn(space, Vec3.atBottomCenterOf(pos).add(0.0, 0.0, -12.0), HostRole.SHELL, Bodies.preset(BuiltinBodies.DRONE), player.getUUID()).getUUID();
                Holds.hold(player, deck.ship(), Direction.UP, HeldDecks.PULL);
                ShipSpeed.set(deck.ship(), new Vec3(1.0, 0.0, 0.0));
                helper.startSequence()
                        .thenWaitUntil(() -> helper.assertTrue(BodyUplink.onMovingShip(player), "the vessel did not count as moving"))
                        .thenExecute(() -> {
                            helper.assertTrue(!BodyUplink.connect(player, shell), "the pack asked for a link from a moving vessel's deck");
                            ShipSpeed.set(deck.ship(), Vec3.ZERO);
                        })
                        .thenWaitUntil(() -> helper.assertTrue(!BodyUplink.onMovingShip(player), "a stopped vessel still counted as moving"))
                        .thenExecute(() -> helper.assertTrue(BodyUplink.connect(player, shell), "the pack refused a parked vessel's deck"))
                        .thenWaitUntil(() -> helper.assertTrue(Links.state(player).linked(), "no link from a parked vessel's deck"))
                        .thenExecute(() -> {
                            LinkState.Link link = Links.state(player).link().orElseThrow();
                            helper.assertTrue(link.reach().equals(Optional.of(64.0)) && link.aboard().filter(aboard -> aboard.ship().equals(deck.ship().getUniqueId())).isPresent(),
                                    "the link lost its reach, or the vessel the Diver was left on: " + link);
                            helper.assertTrue(Links.wake(player) == Links.Result.WOKEN, "it did not wake on the parked vessel");
                            Holds.release(player);
                            deck.remove(space);
                            finish(helper, player, space, pos);
                        });
            });
        });
    }

    /** The lamp: dark with nothing in reach, lit with a shell in it, and on the picture of the Diver the sign that its player is away. */
    @GameTest(template = "empty", timeoutTicks = 600)
    public static void theLampShowsWhetherABodyIsInReach(GameTestHelper helper) {
        scene(helper, new BlockPos(1_736_008, 300, 8), scene -> {
            ServerPlayer player = scene.player();
            UUID shell = scene.shell(66.0);
            BodyHost host = (BodyHost) scene.level().getEntity(shell);
            helper.startSequence()
                    .thenExecuteAfter(45, () -> {
                        helper.assertTrue(player.getData(ModAttachments.UPLINK_LAMP) == UplinkLamp.DARK, "lit with a shell 66 blocks off");
                        host.setPos(scene.home().add(60.0, 0.0, 0.0));
                    })
                    .thenWaitUntil(() -> helper.assertTrue(player.getData(ModAttachments.UPLINK_LAMP) == UplinkLamp.LIT, "dark with a shell 60 blocks off"))
                    .thenExecute(() -> scene.store(Wear.withCondition(scene.pack(), 0f)))
                    .thenWaitUntil(() -> helper.assertTrue(player.getData(ModAttachments.UPLINK_LAMP) == UplinkLamp.DARK, "a pack worn right out stayed lit"))
                    .thenExecute(() -> {
                        scene.store(new ItemStack(ModItems.CREW_PACK.get()));
                        BodyUplink.connect(player, shell);
                    })
                    .thenWaitUntil(() -> helper.assertTrue(scene.linked() && scene.mirror() != null, "no link, or no picture of the Diver"))
                    .thenExecute(() -> helper.assertTrue(scene.mirror().getData(ModAttachments.UPLINK_LAMP) == UplinkLamp.LINKED, "the Diver left behind does not show the link"))
                    .thenWaitUntil(() -> helper.assertTrue(player.getData(ModAttachments.UPLINK_LAMP) == UplinkLamp.DARK, "the body flown has the pack's lamp"))
                    .thenExecute(scene::wake)
                    .thenWaitUntil(() -> helper.assertTrue(player.getData(ModAttachments.UPLINK_LAMP) == UplinkLamp.LIT, "dark beside the shell just left"))
                    .thenExecute(() -> scene.level().getEntity(shell).setPos(scene.home().add(68.0, 0.0, 0.0)))
                    .thenWaitUntil(() -> helper.assertTrue(player.getData(ModAttachments.UPLINK_LAMP) == UplinkLamp.DARK, "lit with the shell 68 blocks off"))
                    .thenExecute(scene::finish);
        });
    }

    /** A log-out while linked, and back: the link and its 64 blocks are there, and so is the picture of the Diver. */
    @GameTest(template = "empty", timeoutTicks = 400)
    public static void aLogoutWhileLinkedKeepsTheReach(GameTestHelper helper) {
        scene(helper, new BlockPos(1_736_008, 300, 1_008), scene -> {
            UUID shell = scene.shell(40.0);
            UUID id = scene.player().getUUID();
            ServerPlayer[] back = new ServerPlayer[1];
            BodyUplink.connect(scene.player(), shell);
            helper.startSequence()
                    .thenWaitUntil(() -> helper.assertTrue(scene.linked() && scene.mirror() != null, "no link, or no picture of the Diver"))
                    .thenExecute(() -> TestPlayers.remove(scene.player()))
                    .thenWaitUntil(() -> helper.assertTrue(scene.mirror() == null, "the picture outlived its player"))
                    .thenExecute(() -> {
                        back[0] = TestPlayers.joinAs(helper, id);
                        helper.assertTrue(Links.state(back[0]).link().flatMap(LinkState.Link::reach).equals(Optional.of(64.0)), "back with " + Links.state(back[0]).link());
                    })
                    .thenWaitUntil(() -> helper.assertTrue(scene.mirror() != null, "the picture did not come back"))
                    .thenExecute(() -> {
                        Scene now = new Scene(helper, back[0], scene.level(), scene.origin(), scene.home());
                        now.wake();
                        now.finish();
                    });
        });
    }

    /** A link through a pack is no part of the network the player's far machines are heard over: only a seat's or a module's is. */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aPacksLinkPassesNoSignalToFarMachines(GameTestHelper helper) {
        scene(helper, new BlockPos(1_737_008, 300, 8), scene -> {
            UUID shell = scene.shell(40.0);
            BodyUplink.connect(scene.player(), shell);
            helper.startSequence()
                    .thenWaitUntil(() -> helper.assertTrue(scene.linked(), "no link"))
                    .thenExecute(() -> {
                        Vec3 machine = scene.home().add(10.0, 0.0, 0.0);
                        helper.assertTrue(!Signal.chainFromBody(scene.player(), scene.level().dimension(), machine).fromSeat(), "the pack's link carried a far machine's signal");
                        scene.player().setData(ModAttachments.LINK, Links.state(scene.player()).withLink(scene.link().withReach(Optional.empty())));
                        helper.assertTrue(Signal.chainFromBody(scene.player(), scene.level().dimension(), machine).fromSeat(), "an Uplink Module's does not either, so the test shows nothing");
                        scene.wake();
                        scene.finish();
                    });
        });
    }

    private static final UUID RESTARTED = UUID.fromString("7a1c6c0e-52f1-4b0e-9d0b-3f8a7be1c4e3");
    private static final BlockPos RESTART_SPOT = new BlockPos(1_737_008, 300, 1_008);
    private static final Vec3 RESTART_HOME = new Vec3(RESTART_SPOT.getX() + 0.5 - HALF, RESTART_SPOT.getY(), RESTART_SPOT.getZ() + 0.5);

    /** A stop and start while linked: the link still carries 64 blocks and no more, and ends at the Diver. */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aPacksReachOutlivesARestartBeforeRestart(GameTestHelper helper) {
        TestAreas.inEntityTickingArea(helper, RESTART_SPOT, 2, () -> {
            ServerPlayer player = TestPlayers.joinAs(helper, RESTARTED);
            player.setData(ModAttachments.LINK, LinkState.NONE);
            ServerLevel space = TestPlayers.deepSpace(helper);
            player.teleportTo(space, RESTART_HOME.x, RESTART_HOME.y, RESTART_HOME.z, 0f, 0f);
            player.gameMode.changeGameModeForPlayer(GameType.SURVIVAL);
            Bodies.store(player, Bodies.preset(BuiltinBodies.DIVER).withSection(BACK, new ItemStack(ModItems.CREW_PACK.get())));
            UUID shell = BodyHost.spawn(space, RESTART_HOME.add(40.0, 0.0, 0.0), HostRole.SHELL, Bodies.preset(BuiltinBodies.DRONE), RESTARTED).getUUID();
            BodyUplink.connect(player, shell);
            helper.startSequence()
                    .thenWaitUntil(() -> helper.assertTrue(Links.state(player).link().flatMap(LinkState.Link::reach).equals(Optional.of(64.0)), "no link through the pack"))
                    .thenSucceed();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 600)
    public static void aPacksReachOutlivesARestartAfterRestart(GameTestHelper helper) {
        TestAreas.inEntityTickingArea(helper, RESTART_SPOT, 2, () -> {
            ServerPlayer player = TestPlayers.joinAs(helper, RESTARTED);
            LinkState state = Links.state(player);
            helper.assertTrue(state.link().flatMap(LinkState.Link::reach).equals(Optional.of(64.0)), "after the restart the link is " + state.link());
            Vec3 out = RESTART_HOME.add(66.0, 0.0, 0.0);
            player.teleportTo(out.x, out.y, out.z);
            helper.startSequence()
                    .thenWaitUntil(() -> helper.assertTrue(!Links.state(player).linked(), "66 blocks off the link stands after the restart"))
                    .thenExecute(() -> {
                        Vec3 woke = player.position();
                        ItemStack pack = Bodies.data(player).section(BACK);
                        finish(helper, player, player.serverLevel(), RESTART_SPOT);
                        helper.assertTrue(woke.distanceTo(RESTART_HOME) < 1.0 && pack.is(ModItems.CREW_PACK.get()), "it woke at " + woke + " wearing " + pack);
                    });
        });
    }
}
