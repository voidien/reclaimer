package com.voidreclaimer.gametest.control;

import com.voidreclaimer.Config;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.api.body.ModuleKind;
import com.voidreclaimer.blackhole.BlackHoles;
import com.voidreclaimer.body.Bodies;
import com.voidreclaimer.body.BodyData;
import com.voidreclaimer.body.BodyRules;
import com.voidreclaimer.body.BuiltinBodies;
import com.voidreclaimer.debug.ShipSpeed;
import com.voidreclaimer.gametest.HeldDecks;
import com.voidreclaimer.gametest.TestBodies;
import com.voidreclaimer.gametest.ships.StationGameTests;
import com.voidreclaimer.gametest.TestAreas;
import com.voidreclaimer.gametest.TestEventListeners;
import com.voidreclaimer.gametest.TestPlayers;
import com.voidreclaimer.gametest.VesselReloads;
import com.voidreclaimer.link.BodyHost;
import com.voidreclaimer.link.BodyUplink;
import com.voidreclaimer.link.HostRole;
import com.voidreclaimer.link.LinkState;
import com.voidreclaimer.link.Links;
import com.voidreclaimer.registry.ModAttachments;
import com.voidreclaimer.registry.ModItems;
import com.voidreclaimer.space.ModDimensions;
import com.voidreclaimer.space.hold.Hold;
import com.voidreclaimer.space.hold.Holds;
import dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import org.joml.Quaterniond;
import org.joml.Vector3d;

/** A body with an Uplink Module is its own seat. */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class UplinkModuleGameTests {
    private UplinkModuleGameTests() {}

    private static BodyData.Mount utilityMount(ServerPlayer player) {
        return Bodies.view(player).mounts().stream().filter(mount -> mount.kind() == ModuleKind.UTILITY).findFirst().orElseThrow();
    }

    private static long mirrors(ServerLevel level, Vec3 at) {
        return level.getEntitiesOfClass(BodyHost.class, new AABB(at, at).inflate(8.0), host -> host.role() == HostRole.MIRROR).size();
    }

    /** A Mech, the smallest body that carries one, leaves through its Uplink Module and wakes where it stood. */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aBodyRunsAShellFromItsOwnUplink(GameTestHelper helper) {
        BlockPos origin = new BlockPos(180_400, 300, 0);
        TestAreas.inEntityTickingArea(helper, origin, 2, () -> {
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, origin.getX() + 0.5, origin.getY(), origin.getZ() + 0.5);
            ServerLevel space = player.serverLevel();
            Vec3 home = player.position();
            Bodies.store(player, Bodies.preset(BuiltinBodies.MECH));
            UUID shell = BodyHost.spawn(space, home.add(0.0, 0.0, 16.0), HostRole.SHELL, Bodies.preset(BuiltinBodies.DRONE), player.getUUID()).getUUID();

            BodyUplink.connect(player, shell);
            helper.startSequence()
                    .thenExecuteAfter(30, () -> {
                        helper.assertTrue(!Links.state(player).linked(), "it linked with no Uplink");
                        Bodies.store(player, Bodies.view(player).data().withModule(utilityMount(player), new ItemStack(ModItems.UPLINK_MODULE.get())));
                        helper.assertTrue(BodyUplink.has(player), "the module did not count");
                        BodyUplink.connect(player, shell);
                    })
                    .thenWaitUntil(() -> helper.assertTrue(Links.state(player).linked(), "no link"))
                    .thenExecute(() -> helper.assertTrue(Links.state(player).link().flatMap(LinkState.Link::seat).filter(player.getUUID()::equals).isPresent(),
                            "the link is not from the body's own seat, so it has no signal"))
                    .thenWaitUntil(() -> helper.assertTrue(mirrors(space, home) == 1, "the body is not shown where it was left"))
                    .thenExecute(() -> {
                        helper.assertTrue(Links.wake(player) == Links.Result.WOKEN, "it did not wake");
                        helper.assertTrue(mirrors(space, home) == 0, "the mirror stayed under the body");
                        helper.assertTrue(player.position().distanceTo(home) < 1.0, "it woke at " + player.position());
                    })
                    .thenExecute(() -> {
                        space.getEntity(shell).discard();
                        player.setData(ModAttachments.LINK, LinkState.NONE);
                        TestPlayers.remove(player);
                    })
                    .thenSucceed();
        });
    }

    /**
     * A body held to a moving ship's deck can't leave through its Uplink (i046): the ship would carry the body off from under the mirror.
     * Held to the same ship once it is parked, it can (the owner's answer of 2026-11-14, Running page row {@code n1113h-i046-aboard}), and
     * so it can held among the world's own blocks, which don't move.
     */
    @GameTest(template = "empty", timeoutTicks = 600)
    public static void aBodyOnAMovingShipCantLeaveThroughItsUplink(GameTestHelper helper) {
        BlockPos pos = new BlockPos(183_200, 300, 1_200);
        ServerLevel space = helper.getLevel().getServer().getLevel(ModDimensions.DEEP_SPACE);
        TestAreas.inEntityTickingArea(helper, space, pos, 2, () -> {
            HeldDecks.Deck deck = HeldDecks.build(space, pos, 4, new Quaterniond(), (level, top) -> {});
            helper.runAfterDelay(5, () -> {
                Vec3 on = deck.world(deck.local(1.5, 0.2, 1.5));
                ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, on.x, on.y, on.z);
                TestBodies.wear(helper, player, TestBodies.FREIGHTER);
                Bodies.store(player, Bodies.view(player).data().withModule(utilityMount(player), new ItemStack(ModItems.UPLINK_MODULE.get())));
                UUID shell = BodyHost.spawn(space, Vec3.atBottomCenterOf(pos).add(0.0, 0.0, -12.0), HostRole.SHELL, Bodies.preset(BuiltinBodies.DRONE),
                        player.getUUID()).getUUID();
                Holds.hold(player, deck.ship(), Direction.UP, HeldDecks.PULL);
                helper.assertTrue(BodyUplink.aboard(player), "held to a ship's deck, the body was not aboard");
                ShipSpeed.set(deck.ship(), new Vec3(1.0, 0.0, 0.0));
                helper.startSequence()
                        .thenWaitUntil(() -> helper.assertTrue(BodyUplink.onMovingShip(player), "a ship going a block a second did not count as moving"))
                        .thenExecute(() -> helper.assertTrue(!BodyUplink.connect(player, shell), "the Uplink asked for a link from a moving ship's deck"))
                        .thenIdle(30)
                        .thenExecute(() -> {
                            helper.assertTrue(!Links.state(player).linked(), "it left a body held to a moving ship's deck");
                            ShipSpeed.set(deck.ship(), Vec3.ZERO);
                        })
                        .thenWaitUntil(() -> helper.assertTrue(!BodyUplink.onMovingShip(player), "a stopped ship still counted as moving"))
                        .thenExecute(() -> {
                            helper.assertTrue(BodyUplink.aboard(player), "the body was no longer held to the parked deck");
                            helper.assertTrue(BodyUplink.connect(player, shell), "the Uplink refused a parked ship's deck");
                        })
                        .thenWaitUntil(() -> helper.assertTrue(Links.state(player).linked(), "no link from a parked ship's deck"))
                        .thenExecute(() -> {
                            helper.assertTrue(Links.wake(player) == Links.Result.WOKEN, "it did not wake on the parked ship");
                            Holds.release(player);
                            Vec3 away = Vec3.atBottomCenterOf(pos).add(0.0, 0.0, 12.0);
                            player.teleportTo(away.x, away.y, away.z);
                            Holds.holdInWorld(player, Direction.UP, HeldDecks.PULL, new Vec3(0.0, 1.0, 0.0));
                            helper.assertTrue(!BodyUplink.aboard(player), "held among the world's own blocks, the body counted as aboard");
                            helper.assertTrue(!BodyUplink.onMovingShip(player), "held among the world's own blocks, the body counted as on a moving ship");
                            BodyUplink.connect(player, shell);
                        })
                        .thenWaitUntil(() -> helper.assertTrue(Links.state(player).linked(), "no link from a hold in the world"))
                        .thenExecute(() -> {
                            helper.assertTrue(Links.wake(player) == Links.Result.WOKEN, "it did not wake");
                            Holds.release(player);
                            space.getEntity(shell).discard();
                            player.setData(ModAttachments.LINK, LinkState.NONE);
                            TestPlayers.remove(player);
                            deck.remove(space);
                        })
                        .thenSucceed();
            });
        });
    }

    /**
     * The Uplink takes flight's "on a ship" rule ({@link com.voidreclaimer.ship.Aboard#shipOf}; the owner's answer of 2026-12-03, row
     * {@code n1203g-cp2-uplink-aboard}): a moving ship Sable counts the body as on holds the body within {@code flight.shipFrameRange} of
     * it, and not from past it, however long Sable goes on counting (replay finding 69: a tumbling rock that had brushed the body, sixty
     * blocks off, would have kept it from leaving through its Uplink). The test says what Sable would through {@code Aboard.trackedBy}.
     */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aMovingShipSableStillCountsTheBodyAsOnHoldsItOnlyWithinRange(GameTestHelper helper) {
        BlockPos pos = new BlockPos(183_200, 300, 12_400);
        ServerLevel space = helper.getLevel().getServer().getLevel(ModDimensions.DEEP_SPACE);
        TestAreas.inEntityTickingArea(helper, space, pos, 2, () -> {
            HeldDecks.Deck deck = HeldDecks.build(space, pos, 2, new Quaterniond(), (level, top) -> {});
            helper.runAfterDelay(5, () -> {
                double range = Config.SHIP_FRAME_RANGE.get();
                Vec3 middle = deck.world(deck.local(0.0, 0.0, 0.0));
                ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, middle.x, middle.y + 1.0, middle.z - 2.5 - range * 0.5);
                TestBodies.wear(helper, player, TestBodies.FREIGHTER);
                Bodies.store(player, Bodies.view(player).data().withModule(utilityMount(player), new ItemStack(ModItems.UPLINK_MODULE.get())));
                ShipSpeed.set(deck.ship(), new Vec3(1.0, 0.0, 0.0));
                helper.startSequence()
                        .thenWaitUntil(() -> helper.assertTrue(com.voidreclaimer.ship.motion.ShipHistory.pointVelocity(deck.ship(), middle).length() > 0.5,
                                "the deck did not get going"))
                        .thenExecute(() -> {
                            java.util.function.Function<net.minecraft.world.entity.player.Player, dev.ryanhcode.sable.sublevel.SubLevel> sables =
                                    com.voidreclaimer.ship.Aboard.trackedBy;
                            com.voidreclaimer.ship.Aboard.trackedBy = who -> who == player ? deck.ship() : sables.apply(who);
                            try {
                                double near = com.voidreclaimer.ship.Aboard.distance(deck.ship().boundingBox(), player.position());
                                helper.assertTrue(near > 1.0 && near < range, "the near spot is " + near + " blocks off, not within the range " + range);
                                helper.assertTrue(BodyUplink.aboard(player), "a ship Sable counts the body as on, " + near + " blocks off, did not hold it");
                                helper.assertTrue(BodyUplink.onMovingShip(player),
                                        "a moving ship Sable counts the body as on, " + near + " blocks off, did not count as moving under it");
                                player.setPos(player.getX(), player.getY(), middle.z - 2.5 - range - 40.0);
                                double far = com.voidreclaimer.ship.Aboard.distance(deck.ship().boundingBox(), player.position());
                                helper.assertTrue(far > range, "the far spot is " + far + " blocks off, within the range " + range);
                                helper.assertTrue(!BodyUplink.aboard(player), "a ship " + far + " blocks off still held the body because Sable counts it as on it");
                                helper.assertTrue(!BodyUplink.onMovingShip(player),
                                        "a moving ship " + far + " blocks off still kept the body from leaving because Sable counts it as on it");
                            } finally {
                                com.voidreclaimer.ship.Aboard.trackedBy = sables;
                                TestPlayers.remove(player);
                                deck.remove(space);
                            }
                        })
                        .thenSucceed();
            });
        });
    }

    /** Runs {@code link status} for the player and returns each line it sends, as read. */
    private static java.util.List<String> linkStatus(ServerPlayer player) {
        java.util.List<String> lines = new java.util.ArrayList<>();
        net.minecraft.commands.CommandSource capture = new net.minecraft.commands.CommandSource() {
            @Override
            public void sendSystemMessage(net.minecraft.network.chat.Component message) {
                lines.add(message.getString());
            }

            @Override
            public boolean acceptsSuccess() {
                return true;
            }

            @Override
            public boolean acceptsFailure() {
                return true;
            }

            @Override
            public boolean shouldInformAdmins() {
                return false;
            }
        };
        var source = player.createCommandSourceStack().withSource(capture).withPermission(net.minecraft.commands.Commands.LEVEL_GAMEMASTERS);
        player.getServer().getCommands().performPrefixedCommand(source, "void_reclaimer link status " + player.getScoreboardName());
        return lines;
    }

    /**
     * A body left on a parked ship rides it: when the ship moves later (here 20 blocks and a quarter turn), the link's place and the
     * same mirror go where the body's spot on the deck went, and waking puts the player there, not where the deck was (the known issue
     * "A parked ship that moves after an Uplink link", fixed 2026-11-19); and the quarter turn turns the way the body faces with it, the
     * link's, the mirror's and the woken player's (fixed 2026-11-28: it kept the facing it had in the world).
     */
    @GameTest(template = "empty", timeoutTicks = 600)
    public static void aBodyLeftOnAParkedShipRidesItWhenItMoves(GameTestHelper helper) {
        BlockPos pos = new BlockPos(183_200, 300, 2_000);
        ServerLevel space = helper.getLevel().getServer().getLevel(ModDimensions.DEEP_SPACE);
        TestAreas.inEntityTickingArea(helper, space, pos, 2, () -> {
            HeldDecks.Deck deck = HeldDecks.build(space, pos, 4, new Quaterniond(), (level, top) -> {});
            helper.runAfterDelay(5, () -> {
                Vec3 spot = deck.local(1.5, 0.2, 1.5);
                Vec3 left = deck.world(spot);
                ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, left.x, left.y, left.z);
                TestBodies.wear(helper, player, TestBodies.FREIGHTER);
                Bodies.store(player, Bodies.view(player).data().withModule(utilityMount(player), new ItemStack(ModItems.UPLINK_MODULE.get())));
                UUID shell = BodyHost.spawn(space, Vec3.atBottomCenterOf(pos).add(0.0, 0.0, -12.0), HostRole.SHELL, Bodies.preset(BuiltinBodies.DRONE),
                        player.getUUID()).getUUID();
                Holds.hold(player, deck.ship(), Direction.UP, HeldDecks.PULL);
                player.setYRot(30f);
                player.setYHeadRot(30f);
                UUID[] mirror = new UUID[1];
                float[] leftYaw = new float[1];
                LinkState.Link[] parked = new LinkState.Link[1];
                helper.startSequence()
                        .thenWaitUntil(() -> helper.assertTrue(!BodyUplink.onMovingShip(player), "the parked deck counted as moving"))
                        .thenExecute(() -> helper.assertTrue(BodyUplink.connect(player, shell), "the Uplink refused a parked ship's deck"))
                        .thenWaitUntil(() -> helper.assertTrue(Links.state(player).linked(), "no link from a parked ship's deck"))
                        .thenExecute(() -> helper.assertTrue(Links.state(player).link().flatMap(LinkState.Link::aboard)
                                .filter(aboard -> aboard.ship().equals(deck.ship().getUniqueId())).isPresent(), "the link does not know the ship the body was left on"))
                        .thenExecute(() -> {
                            leftYaw[0] = Links.state(player).link().orElseThrow().from().yaw();
                            helper.assertTrue(Links.state(player).link().flatMap(LinkState.Link::aboard).flatMap(LinkState.Aboard::facing).isPresent(),
                                    "the link does not keep the way the body faced on the ship");
                        })
                        .thenIdle(2)
                        .thenExecute(() -> parked[0] = Links.state(player).link().orElseThrow())
                        .thenIdle(5)
                        // A deck standing still writes the link no more: a facing within TURNED of the kept one is not a turn.
                        .thenExecute(() -> helper.assertTrue(Links.state(player).link().orElseThrow() == parked[0],
                                "the link was written again while the deck stood still"))
                        .thenExecute(() -> {
                            helper.assertTrue(BodyUplink.standsOn(space, deck.ship(), spot), "a body on the deck does not stand on it");
                            helper.assertTrue(!BodyUplink.standsOn(space, deck.ship(), spot.add(0.0, 6.0, 0.0)), "a body six blocks over the deck stands on it");
                        })
                        .thenWaitUntil(() -> {
                            BodyHost shown = mirrorNear(space, left);
                            helper.assertTrue(shown != null, "the body is not shown where it was left");
                            mirror[0] = shown.getUUID();
                        })
                        .thenExecute(() -> RigidBodyHandle.of(deck.ship()).teleport(new Vector3d(deck.ship().logicalPose().position()).add(20.0, 0.0, 0.0),
                                new Quaterniond().rotateY(Math.PI / 2)))
                        .thenWaitUntil(() -> {
                            Vec3 now = deck.world(spot);
                            helper.assertTrue(now.distanceTo(left) > 15.0, "the deck has not moved yet");
                            Vec3 from = Links.state(player).link().orElseThrow().from().position();
                            helper.assertTrue(from.distanceTo(now) < 0.01, "the body stayed at " + from + " and its spot on the deck is at " + now);
                            helper.assertTrue(space.getEntity(mirror[0]) instanceof BodyHost shown && !shown.isRemoved() && shown.position().distanceTo(now) < 0.01,
                                    "the mirror did not go with the deck to " + now);
                            // The game's yaw grows clockwise seen from above; the deck turned a quarter counter-clockwise.
                            float turned = net.minecraft.util.Mth.wrapDegrees(leftYaw[0] - 90f);
                            float linkYaw = Links.state(player).link().orElseThrow().from().yaw();
                            helper.assertTrue(Math.abs(net.minecraft.util.Mth.wrapDegrees(linkYaw - turned)) < 1f,
                                    "the body left facing " + leftYaw[0] + " faces " + linkYaw + " after the deck's quarter turn, not " + turned);
                            helper.assertTrue(space.getEntity(mirror[0]) instanceof BodyHost shown && Math.abs(net.minecraft.util.Mth.wrapDegrees(shown.getYRot() - turned)) < 1f,
                                    "the mirror did not turn with the deck to " + turned);
                        })
                        .thenExecute(() -> {
                            // link status names the vessel ridden and where the spot on it is now (n1119n-link-status-aboard).
                            Vec3 now = deck.world(spot);
                            String line = linkStatus(player).stream().filter(said -> said.startsWith("Rides vessel")).findFirst().orElse(String.join(" / ", linkStatus(player)));
                            String id = deck.ship().getUniqueId().toString().substring(0, 8);
                            var said = java.util.regex.Pattern.compile("now at (\\S+) (\\S+) (\\S+)\\.$").matcher(line);
                            helper.assertTrue(line.startsWith("Rides vessel " + id) && said.find()
                                            && new Vec3(Double.parseDouble(said.group(1)), Double.parseDouble(said.group(2)), Double.parseDouble(said.group(3))).distanceTo(now) < 0.1,
                                    "link status says \"" + line + "\", not vessel " + id + " now at " + now);
                            // and the facing kept on it, which after the deck's quarter turn looks the way the link now faces (n1128o-link-status-facing).
                            String facing = linkStatus(player).stream().filter(each -> each.startsWith("Facing kept on the vessel")).findFirst()
                                    .orElse(String.join(" / ", linkStatus(player)));
                            float linkYaw = Links.state(player).link().orElseThrow().from().yaw();
                            var looks = java.util.regex.Pattern.compile("as it lies now yaw (\\S+), pitch").matcher(facing);
                            helper.assertTrue(looks.find() && Math.abs(net.minecraft.util.Mth.wrapDegrees(Float.parseFloat(looks.group(1)) - linkYaw)) < 1f,
                                    "link status says \"" + facing + "\", not a facing kept on the vessel that looks along yaw " + linkYaw);
                        })
                        .thenExecute(() -> {
                            helper.assertTrue(Links.wake(player) == Links.Result.WOKEN, "it did not wake");
                            Vec3 now = deck.world(spot);
                            helper.assertTrue(player.position().distanceTo(now) < 1.0, "it woke at " + player.position() + ", not on the deck at " + now);
                            float turned = net.minecraft.util.Mth.wrapDegrees(leftYaw[0] - 90f);
                            helper.assertTrue(Math.abs(net.minecraft.util.Mth.wrapDegrees(player.getYRot() - turned)) < 1f,
                                    "it woke facing " + player.getYRot() + ", not " + turned + " as the turned deck has it");
                            helper.assertTrue(mirrorNear(space, now) == null, "the mirror stayed under the body");
                            Holds.release(player);
                            space.getEntity(shell).discard();
                            player.setData(ModAttachments.LINK, LinkState.NONE);
                            TestPlayers.remove(player);
                            deck.remove(space);
                        })
                        .thenSucceed();
            });
        });
    }

    /**
     * The ship a body is left on is the one it still stands on when the link is made, which is at the end of the tick at the soonest
     * and can wait a few seconds for a far shell's chunks: a body that went off the deck meanwhile was left where it went, on no ship
     * ({@link BodyUplink#standsOn} through the link's own callback, not by itself).
     */
    @GameTest(template = "empty", timeoutTicks = 600)
    public static void aBodyOffTheDeckWhenTheLinkIsMadeIsLeftOnNoShip(GameTestHelper helper) {
        BlockPos pos = new BlockPos(183_200, 300, 2_600);
        ServerLevel space = helper.getLevel().getServer().getLevel(ModDimensions.DEEP_SPACE);
        TestAreas.inEntityTickingArea(helper, space, pos, 2, () -> {
            HeldDecks.Deck deck = HeldDecks.build(space, pos, 4, new Quaterniond(), (level, top) -> {});
            helper.runAfterDelay(5, () -> {
                Vec3 spot = deck.local(1.5, 0.2, 1.5);
                Vec3 left = deck.world(spot);
                Vec3 off = left.add(0.0, 8.0, 0.0);
                ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, left.x, left.y, left.z);
                TestBodies.wear(helper, player, TestBodies.FREIGHTER);
                Bodies.store(player, Bodies.view(player).data().withModule(utilityMount(player), new ItemStack(ModItems.UPLINK_MODULE.get())));
                UUID shell = BodyHost.spawn(space, Vec3.atBottomCenterOf(pos).add(0.0, 0.0, -12.0), HostRole.SHELL, Bodies.preset(BuiltinBodies.DRONE),
                        player.getUUID()).getUUID();
                Holds.hold(player, deck.ship(), Direction.UP, HeldDecks.PULL);
                helper.startSequence()
                        .thenWaitUntil(() -> helper.assertTrue(!BodyUplink.onMovingShip(player), "the parked deck counted as moving"))
                        .thenExecute(() -> {
                            helper.assertTrue(BodyUplink.connect(player, shell), "the Uplink refused a parked ship's deck");
                            // Off the deck in the same tick, before the link is made.
                            Holds.release(player);
                            player.teleportTo(off.x, off.y, off.z);
                        })
                        .thenWaitUntil(() -> helper.assertTrue(Links.state(player).linked(), "no link"))
                        .thenExecute(() -> {
                            LinkState.Link link = Links.state(player).link().orElseThrow();
                            helper.assertTrue(link.from().position().distanceTo(off) < 0.5, "the link was made from " + link.from().position() + ", not " + off);
                            helper.assertTrue(link.aboard().isEmpty(), "a body that went off the deck before the link was made was left on the ship: " + link.aboard());
                            helper.assertTrue(Links.wake(player) == Links.Result.WOKEN, "it did not wake");
                            space.getEntity(shell).discard();
                            player.setData(ModAttachments.LINK, LinkState.NONE);
                            TestPlayers.remove(player);
                            deck.remove(space);
                        })
                        .thenSucceed();
            });
        });
    }

    /**
     * A body left on a parked deck does not follow it into a black hole's pull, where the edge may take the ship whole and a body put
     * where it was taken would be lost on waking: it waits at its last spot outside, and rides on once the deck comes out.
     */
    @GameTest(template = "empty", timeoutTicks = 600)
    public static void aBodyLeftAboardWaitsOutsideABlackHolesPull(GameTestHelper helper) {
        ServerLevel space = helper.getLevel().getServer().getLevel(ModDimensions.DEEP_SPACE);
        BlackHoles.Hole hole = BlackHoles.nearest(space, new Vec3(Config.SPAWN_X.get() + 0.5, Config.SPAWN_Y.get(), Config.SPAWN_Z.get() + 0.5), 3);
        helper.assertTrue(hole != null, "no black hole within three regions of spawn");
        double inner = Math.max(hole.edge(), hole.innerBand());
        helper.assertTrue(hole.reach() > inner + 20.0, "the black hole's pull reaches only " + hole.reach() + " past its inner band at " + inner);
        BlockPos pos = BlockPos.containing(hole.centre().add(0.0, 0.0, -(hole.reach() + 40.0)));
        Vec3 inside = hole.centre().add(0.0, 0.0, -(inner + hole.reach()) / 2.0);
        // Both ends loaded, as for the black hole's own tests: a ship moved into chunks nobody keeps is unloaded, and would stand still
        // for that reason alone.
        TestAreas.inEntityTickingArea(helper, space, pos, 2, () -> TestAreas.inEntityTickingArea(helper, space, BlockPos.containing(inside), 2, () -> {
            HeldDecks.Deck deck = HeldDecks.build(space, pos, 4, new Quaterniond(), (level, top) -> {});
            helper.runAfterDelay(5, () -> {
                Vec3 spot = deck.local(1.5, 0.2, 1.5);
                Vec3 left = deck.world(spot);
                ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, left.x, left.y, left.z);
                TestBodies.wear(helper, player, TestBodies.FREIGHTER);
                Bodies.store(player, Bodies.view(player).data().withModule(utilityMount(player), new ItemStack(ModItems.UPLINK_MODULE.get())));
                UUID shell = BodyHost.spawn(space, Vec3.atBottomCenterOf(pos).add(0.0, 0.0, -12.0), HostRole.SHELL, Bodies.preset(BuiltinBodies.DRONE),
                        player.getUUID()).getUUID();
                Holds.hold(player, deck.ship(), Direction.UP, HeldDecks.PULL);
                helper.startSequence()
                        .thenWaitUntil(() -> helper.assertTrue(!BodyUplink.onMovingShip(player), "the parked deck counted as moving"))
                        .thenExecute(() -> helper.assertTrue(BodyUplink.connect(player, shell), "the Uplink refused a parked ship's deck"))
                        .thenWaitUntil(() -> helper.assertTrue(Links.state(player).link().flatMap(LinkState.Link::aboard).isPresent(), "no link aboard the deck"))
                        // The mirror comes at the Uplink's next check, not with the link: the deck moves only once it is there.
                        .thenWaitUntil(() -> helper.assertTrue(mirrorNear(space, left) != null, "the body is not shown where it was left"))
                        .thenExecute(() -> {
                            helper.assertTrue(!BodyUplink.inPull(space, left), "the deck was parked in the black hole's pull");
                            helper.assertTrue(BodyUplink.inPull(space, inside), "the spot the deck goes to is not in the pull");
                            moveBy(deck, inside.subtract(left));
                        })
                        .thenIdle(10)
                        .thenExecute(() -> {
                            helper.assertTrue(Holds.ship(space, deck.ship().getUniqueId()) != null, "the deck in the pull is not loaded");
                            helper.assertTrue(deck.world(spot).distanceTo(left) > 30.0, "the deck did not go into the pull");
                            Vec3 from = Links.state(player).link().orElseThrow().from().position();
                            helper.assertTrue(from.distanceTo(left) < 0.01, "the body followed the deck into the pull, to " + from);
                            helper.assertTrue(mirrorNear(space, left) != null, "the mirror left the spot outside the pull");
                            moveBy(deck, left.add(20.0, 0.0, 0.0).subtract(deck.world(spot)));
                            // Still again: the test looks before the tick's carry, so a deck still drifting from the pull would leave the body a
                            // tick behind it.
                            ShipSpeed.set(deck.ship(), Vec3.ZERO);
                            ShipSpeed.spin(deck.ship(), Vec3.ZERO);
                        })
                        .thenWaitUntil(() -> {
                            Vec3 now = deck.world(spot);
                            Vec3 from = Links.state(player).link().orElseThrow().from().position();
                            helper.assertTrue(from.distanceTo(now) < 0.01 && now.distanceTo(left) > 15.0, "the body did not ride on once the deck came out: it is at " + from + ", its spot at " + now + ", left at " + left + ", "
                                    + now.distanceTo(hole.centre()) + " from the hole, reach " + hole.reach() + ", in the pull " + BodyUplink.inPull(space, now));
                        })
                        .thenExecute(() -> {
                            Holds.release(player);
                            if (space.getEntity(shell) instanceof BodyHost host) {
                                host.discard();
                            }
                            player.setData(ModAttachments.LINK, LinkState.NONE);
                            TestPlayers.remove(player);
                            deck.remove(space);
                        })
                        .thenSucceed();
            });
        }));
    }

    private static final UUID FACING_PLAYER = new UUID(0x7E57L, 0xF4C1L);
    private static final UUID FACING_HOLDER = new UUID(0x7E57L, 0xF4C2L);
    private static final BlockPos FACING_SPOT = new BlockPos(185_400, 300, 2_000);

    /**
     * A body left facing 30 degrees on a parked deck through its own Uplink, the deck held loaded by a ticket, when the server stops: the
     * facing in the ship's frame goes into the player file with the link (fixed 2026-11-28).
     */
    @GameTest(template = "empty", timeoutTicks = 600)
    public static void aBodyLeftOnAParkedShipKeepsItsFacingThroughARestartBeforeRestart(GameTestHelper helper) {
        ServerLevel space = helper.getLevel().getServer().getLevel(ModDimensions.DEEP_SPACE);
        TestAreas.inEntityTickingArea(helper, space, FACING_SPOT, 2, () -> {
            HeldDecks.Deck deck = HeldDecks.build(space, FACING_SPOT, 4, new Quaterniond(), (level, top) -> {});
            helper.runAfterDelay(5, () -> {
                helper.assertTrue(com.voidreclaimer.ship.ShipTickets.hold(space, deck.ship(), FACING_HOLDER), "the ticket was refused");
                Vec3 left = deck.world(deck.local(1.5, 0.2, 1.5));
                ServerPlayer player = TestPlayers.joinAs(helper, FACING_PLAYER);
                player.setData(ModAttachments.LINK, LinkState.NONE);
                player.teleportTo(space, left.x, left.y, left.z, 30f, 0f);
                TestBodies.wear(helper, player, TestBodies.FREIGHTER);
                Bodies.store(player, Bodies.view(player).data().withModule(utilityMount(player), new ItemStack(ModItems.UPLINK_MODULE.get())));
                UUID shell = BodyHost.spawn(space, Vec3.atBottomCenterOf(FACING_SPOT).add(0.0, 0.0, -12.0), HostRole.SHELL, Bodies.preset(BuiltinBodies.DRONE),
                        player.getUUID()).getUUID();
                Holds.hold(player, deck.ship(), Direction.UP, HeldDecks.PULL);
                player.setYRot(30f);
                player.setYHeadRot(30f);
                helper.startSequence()
                        .thenWaitUntil(() -> helper.assertTrue(!BodyUplink.onMovingShip(player), "the parked deck counted as moving"))
                        .thenExecute(() -> helper.assertTrue(BodyUplink.connect(player, shell), "the Uplink refused a parked ship's deck"))
                        .thenWaitUntil(() -> helper.assertTrue(Links.state(player).link().flatMap(LinkState.Link::aboard).flatMap(LinkState.Aboard::facing).isPresent(),
                                "no link from the deck that keeps the way the body faced on it"))
                        .thenSucceed();
            });
        });
    }

    /**
     * After the restart the link still has the facing on the ship, and a quarter turn of the deck then turns the body left on it: a quarter
     * counter-clockwise takes 90 off the game's yaw. Then everything goes.
     */
    @GameTest(template = "empty", timeoutTicks = 600)
    public static void aBodyLeftOnAParkedShipKeepsItsFacingThroughARestartAfterRestart(GameTestHelper helper) {
        ServerLevel space = helper.getLevel().getServer().getLevel(ModDimensions.DEEP_SPACE);
        String name = "Held deck " + FACING_SPOT.getX();
        ServerPlayer player = TestPlayers.joinAs(helper, FACING_PLAYER);
        LinkState.Link link = Links.state(player).link().orElse(null);
        helper.assertTrue(link != null && link.aboard().flatMap(LinkState.Aboard::facing).isPresent(),
                "the player file came back without the facing on the ship: " + link);
        float turned = net.minecraft.util.Mth.wrapDegrees(link.from().yaw() - 90f);
        AABB around = new AABB(FACING_SPOT).inflate(32.0);
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(StationGameTests.shipNamed(space, name) != null, "the deck did not load"))
                .thenExecute(() -> {
                    var ship = StationGameTests.shipNamed(space, name);
                    RigidBodyHandle.of(ship).teleport(new Vector3d(ship.logicalPose().position()), new Quaterniond().rotateY(Math.PI / 2));
                })
                .thenWaitUntil(() -> {
                    float yaw = Links.state(player).link().orElseThrow().from().yaw();
                    helper.assertTrue(Math.abs(net.minecraft.util.Mth.wrapDegrees(yaw - turned)) < 1f,
                            "after the restart the deck's quarter turn left the body facing " + yaw + ", not " + turned);
                })
                .thenExecute(() -> {
                    var ship = StationGameTests.shipNamed(space, name);
                    com.voidreclaimer.ship.ShipTickets.release(space, ship, FACING_HOLDER);
                    dev.ryanhcode.sable.api.sublevel.SubLevelContainer.getContainer(space).removeSubLevel(ship,
                            dev.ryanhcode.sable.sublevel.storage.SubLevelRemovalReason.REMOVED);
                    space.getEntitiesOfClass(BodyHost.class, around).forEach(net.minecraft.world.entity.Entity::discard);
                    Holds.release(player);
                    player.setData(ModAttachments.LINK, LinkState.NONE);
                    TestPlayers.remove(player);
                    // The first half forced the 3 x 3 of chunks around the spot, and forced chunks are saved with the level.
                    for (int dx = -1; dx <= 1; dx++) {
                        for (int dz = -1; dz <= 1; dz++) {
                            space.setChunkForced((FACING_SPOT.getX() >> 4) + dx, (FACING_SPOT.getZ() >> 4) + dz, false);
                        }
                    }
                })
                .thenSucceed();
    }

    /**
     * A freighter left on a parked ship's deck through its Uplink, switched off over the deck's field, wakes after the ship has turned over
     * standing on the deck as the deck is (known issue L126): held in the ship's frame, parked at its spot, and none of its boxes in the
     * hull, which its box standing upright as the world is would be, the deck being over its head. The wake asks the hold event once and
     * the hold stands: one {@code Enter}, no {@code Leave}.
     */
    @GameTest(template = "empty", timeoutTicks = 600)
    public static void aBodyLeftOnAShipTurnedOverWakesHeldOnItsDeck(GameTestHelper helper) {
        wakeOnTurnedShip(helper, new BlockPos(183_200, 300, 3_400), TestBodies.FREIGHTER, turnedX(180.0), true, Vec3.ZERO, null, UplinkModuleGameTests::countHolds,
                (space, player, deck, spot) -> {
            Hold hold = Holds.of(player);
            helper.assertTrue(hold != null && hold.ship.equals(deck.ship().getUniqueId()), "the body woken on a ship turned over is not held to it: " + hold);
            helper.assertTrue(hold.big() && hold.up == Direction.UP, "it is not parked on the deck's top: " + hold);
            helper.assertTrue(hold.feet.distanceTo(spot) < 0.75, "it is held at " + hold.feet + " in the ship, not at its spot " + spot);
            String in = inHull(space, deck, player);
            helper.assertTrue(in == null, "the body woken on a ship turned over is in its hull: " + in);
            assertHoldEvents(helper, player, 1, 0);
        });
    }

    private static final BlockPos LATE_SPOT = new BlockPos(1_623_000, 300, 0);
    /** Far enough that neither the player in the shell nor its forced chunk keeps the ship's chunks, and within an Uplink's reach. */
    private static final BlockPos LATE_SHELL = LATE_SPOT.east(500);

    /**
     * A freighter left on a parked ship's deck through its Uplink, the ship then turned over and unloaded, as it is while the player is in a
     * far shell: the body wakes before the ship is there, and is left as it woke; loaded again, the ship has it held on its deck at its spot
     * in the tick it is there, with none of its boxes in the hull (known issue L126). The player is not ticked, so the hold rule can't be
     * what takes it.
     */
    @GameTest(template = "empty", timeoutTicks = 900, batch = "uplink_wake_late")
    public static void aBodyWokenBeforeItsShipIsLoadedStandsOnItsDeckOnceItIs(GameTestHelper helper) {
        ServerLevel space = helper.getLevel().getServer().getLevel(ModDimensions.DEEP_SPACE);
        TestAreas.inEntityTickingArea(helper, space, LATE_SHELL, 2, () -> TestAreas.inEntityTickingArea(helper, space, LATE_SPOT, 2, () -> {
            HeldDecks.Deck deck = HeldDecks.build(space, LATE_SPOT, 8, new Quaterniond(), UplinkModuleGameTests::fieldOnTop);
            UUID id = deck.ship().getUniqueId();
            Vec3 spot = deck.local(2.5, 0.5, 2.5);
            Vec3 left = deck.world(spot);
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, left.x, left.y, left.z);
            TestBodies.wear(helper, player, TestBodies.FREIGHTER);
            Bodies.store(player, Bodies.view(player).data().withModule(utilityMount(player), new ItemStack(ModItems.UPLINK_MODULE.get())));
            player.setData(ModAttachments.FLIGHT_SETTINGS, player.getData(ModAttachments.FLIGHT_SETTINGS).withThrustersOff(true));
            UUID shell = BodyHost.spawn(space, Vec3.atBottomCenterOf(LATE_SHELL), HostRole.SHELL, Bodies.preset(BuiltinBodies.DRONE),
                    player.getUUID()).getUUID();
            var steps = helper.startSequence()
                    .thenIdle(5)
                    .thenExecute(() -> Holds.hold(player, deck.ship(), Direction.UP, HeldDecks.PULL))
                    .thenWaitUntil(() -> helper.assertTrue(!BodyUplink.onMovingShip(player), "the parked deck counted as moving"))
                    .thenExecute(() -> helper.assertTrue(BodyUplink.connect(player, shell), "the Uplink refused a parked ship's deck"))
                    .thenWaitUntil(() -> helper.assertTrue(Links.state(player).link().flatMap(LinkState.Link::aboard).isPresent(),
                            "the link does not know the ship the body was left on"))
                    // The player's own chunk tickets follow it to the shell when its client answers the teleport, which a test player has none to do.
                    .thenExecute(() -> space.getChunkSource().move(player))
                    .thenExecute(() -> RigidBodyHandle.of(deck.ship()).teleport(new Vector3d(deck.ship().logicalPose().position()), turnedX(180.0)))
                    .thenWaitUntil(() -> {
                        helper.assertTrue(HeldDecks.turnedSince(deck, new Quaterniond()) > 179.0, "the deck has not turned yet");
                        Vec3 from = Links.state(player).link().orElseThrow().from().position();
                        helper.assertTrue(from.distanceTo(deck.world(spot)) < 0.01, "the link is at " + from + ", not yet at the spot " + deck.world(spot));
                    });
            VesselReloads.away(helper, steps, space, deck::ship, () -> {
                helper.assertTrue(Links.wake(player) == Links.Result.WOKEN, "it did not wake");
                helper.assertTrue(Holds.ship(space, id) == null, "the ship was loaded in the tick of the wake, so this shows nothing");
                helper.assertTrue(!Holds.isHeld(player), "the wake held it to a ship that is not there: " + Holds.of(player));
            });
            steps.thenWaitUntil(() -> helper.assertTrue(VesselReloads.loaded(space, id) != null, "Sable has not loaded the ship again"))
                    .thenIdle(1)
                    .thenExecute(() -> {
                        HeldDecks.Deck back = new HeldDecks.Deck(VesselReloads.loaded(space, id), deck.top());
                        Hold hold = Holds.of(player);
                        String in = inHull(space, back, player);
                        double turned = HeldDecks.turnedSince(back, new Quaterniond());
                        Vec3 at = player.position();
                        tidyLate(space);
                        player.setData(ModAttachments.LINK, LinkState.NONE);
                        TestPlayers.remove(player);
                        helper.assertTrue(turned > 179.0, "the ship came back turned " + turned + " degrees, not over");
                        helper.assertTrue(hold != null && hold.ship.equals(id), "the body is not held to the ship that came in after it: " + hold
                                + ", at " + at + ", in the hull: " + in);
                        helper.assertTrue(hold.big() && hold.up == Direction.UP, "it is not parked on the deck's top: " + hold);
                        helper.assertTrue(hold.feet.distanceTo(spot) < 0.75, "it is held at " + hold.feet + " in the ship, not at its spot " + spot);
                        helper.assertTrue(in == null, "the body is in the hull of the ship that came in after it: " + in);
                    })
                    .thenSucceed();
        }));
    }

    /** Loads the chunks of the late ship and of the far shell and removes the ship and the bodies, after a failure too. */
    private static void tidyLate(ServerLevel space) {
        space.getChunkAt(LATE_SPOT);
        HeldDecks.removeShipsNear(space, LATE_SPOT, 64.0);
        space.getChunkAt(LATE_SHELL);
        for (BlockPos at : java.util.List.of(LATE_SPOT, LATE_SHELL)) {
            space.getEntitiesOfClass(BodyHost.class, new AABB(at).inflate(64.0)).forEach(net.minecraft.world.entity.Entity::discard);
        }
    }

    @net.minecraft.gametest.framework.AfterBatch(batch = "uplink_wake_late")
    public static void afterUplinkWakeLate(ServerLevel level) {
        ServerLevel space = level.getServer().getLevel(ModDimensions.DEEP_SPACE);
        if (space != null) {
            tidyLate(space);
        }
    }

    /**
     * A deck pitched 10° bow up under the freighter, which leaves all its boxes clear of the deck (its ventral fin, under its feet aft, goes
     * down with the deck there), keeps the wake it had: the body wakes at its spot standing upright as the world is, and the wake holds it
     * to nothing (the rule may take it on its own next tick, as it takes any body on a tilted deck). A field is over the deck here, so a
     * wake that held the body on any turned deck would show.
     */
    @GameTest(template = "empty", timeoutTicks = 600)
    public static void aBodyLeftOnAShipTurnedALittleWakesUprightAsBefore(GameTestHelper helper) {
        wakeOnTurnedShip(helper, new BlockPos(183_200, 300, 4_000), TestBodies.FREIGHTER, turnedX(-10.0), true, Vec3.ZERO, null, (player, link, deck) -> link,
                (space, player, deck, spot) -> {
            helper.assertTrue(!Holds.isHeld(player), "the wake held a body on a deck turned only 10°: " + Holds.of(player));
            helper.assertTrue(player.position().distanceTo(deck.world(spot)) < 0.01, "it woke at " + player.position() + ", not at its spot " + deck.world(spot));
        });
    }

    /**
     * A deck rolled 25° under a freighter's wing, with no field: its real box and its fin at its spot are clear of the deck, but its port
     * wingtip, nine blocks out, is half a block into it. The wake sees that by every box it has and sets it down clear along the deck's up, wing and all; an angle's limit, or
     * a check of its real box alone, would leave the wing in the hull.
     */
    @GameTest(template = "empty", timeoutTicks = 600)
    public static void aBodyLeftOnAShipRolledUnderItsWingWithNoFieldWakesClearOfItsHull(GameTestHelper helper) {
        wakeOnTurnedShip(helper, new BlockPos(183_200, 300, 8_200), TestBodies.FREIGHTER, new Quaterniond().rotateZ(Math.toRadians(-25.0)), false,
                Vec3.ZERO, null, (player, link, deck) -> link, (space, player, deck, spot) -> {
            helper.assertTrue(!Holds.isHeld(player), "a body no field holds was held: " + Holds.of(player));
            assertSetDownClear(helper, space, deck, player, spot);
        });
    }

    /**
     * With no field on a ship turned over, nothing holds the freighter: it wakes set down clear of the hull, moved from its spot along the
     * deck's up (down in the world, out from under the deck), with none of its boxes in a block of the ship.
     */
    @GameTest(template = "empty", timeoutTicks = 600)
    public static void aBodyLeftOnAShipTurnedOverWithNoFieldWakesClearOfItsHull(GameTestHelper helper) {
        wakeOnTurnedShip(helper, new BlockPos(183_200, 300, 4_600), TestBodies.FREIGHTER, 180.0, false, (space, player, deck, spot) -> {
            helper.assertTrue(!Holds.isHeld(player), "a body no field holds was held: " + Holds.of(player));
            assertSetDownClear(helper, space, deck, player, spot);
        });
    }

    /**
     * A leviathan on a ship turned over with no field: its neck runs from its feet to ten blocks up and its saucer from 9.5 to 17.5, so all of
     * the deck is inside its reach. It is set down along the deck's up until every box is clear, the saucer too, which its real box (a
     * player's, 1.8 tall) alone would leave in the hull. The wake's time is in the log ({@code VR_WAKE_TIME}).
     */
    @GameTest(template = "empty", timeoutTicks = 600)
    public static void aLeviathanLeftOnAShipTurnedOverWithNoFieldWakesClearOfItsHull(GameTestHelper helper) {
        wakeOnTurnedShip(helper, new BlockPos(183_200, 300, 7_000), TestBodies.LEVIATHAN, 180.0, false, (space, player, deck, spot) -> {
            helper.assertTrue(!Holds.isHeld(player), "a leviathan no field holds was held: " + Holds.of(player));
            assertSetDownClear(helper, space, deck, player, spot);
            Vec3 local = deck.ship().logicalPose().transformPositionInverse(player.position());
            helper.assertTrue(local.y > spot.y + 15.0, "the leviathan was set down only " + (local.y - spot.y) + " along the deck's up: its saucer reaches 17.5");
            // The stand alone, warm, three times over: put back on its spot and stood again (the wake's time above has the save in it).
            for (int run = 0; run < 3; run++) {
                Vec3 back = deck.world(spot);
                player.teleportTo(back.x, back.y, back.z);
                long began = System.nanoTime();
                Holds.standOn(player, deck.ship(), Direction.UP);
                com.voidreclaimer.VoidReclaimer.LOGGER.info("VR_TALL_STAND {} ms", String.format(java.util.Locale.ROOT, "%.2f", (System.nanoTime() - began) / 1.0e6));
            }
            assertSetDownClear(helper, space, deck, player, spot);
        });
    }

    /**
     * A Colossus walks, so it is held as one box, and the rule says whether it keeps it: on a ship turned over with no field, its thrusters
     * not switched off (so its Mag Boots are off too), the hold the wake takes is let go at once, and it is set down clear of the hull. The
     * hold event pairs: one {@code Enter} as the wake holds it, one {@code Leave} as the rule lets it go.
     */
    @GameTest(template = "empty", timeoutTicks = 600)
    public static void aWalkerLeftOnAShipTurnedOverWithNoFieldIsLetGoClearOfItsHull(GameTestHelper helper) {
        wakeOnTurnedShip(helper, new BlockPos(183_200, 300, 5_200), BuiltinBodies.COLOSSUS, turnedX(180.0), false, Vec3.ZERO, null, UplinkModuleGameTests::countHolds,
                (space, player, deck, spot) -> {
            helper.assertTrue(!Holds.isHeld(player), "the rule kept a walker no field, boots or spin holds: " + Holds.of(player));
            assertSetDownClear(helper, space, deck, player, spot);
            assertHoldEvents(helper, player, 1, 1);
        });
    }

    /**
     * A freighter left on a deck turned over that still drifts at three blocks a second when the body wakes (flown from its Helm through the
     * shell, say) wakes held at rest on the deck: the hold's speed in the ship's frame is nothing, not the deck's speed the other way, which
     * would slide it along the deck or ram it into whatever is ahead. The wake comes a step behind the ride here (the link where the spot was
     * before the ship's last step, as a wake between that step and the ride finds it), and the body is carried to its spot first. The word
     * that tells its client of the hold is marked as the server's placing (n1201f-held-server-bit), so the client stands it at the server's
     * feet on the deck, however many of its flight ticks fall between the wake's teleport and that word.
     */
    @GameTest(template = "empty", timeoutTicks = 600)
    public static void aBodyLeftOnAMovingShipTurnedOverWakesAtRestOnItsDeck(GameTestHelper helper) {
        java.util.concurrent.atomic.AtomicReference<TestPlayers.Recorder> told = new java.util.concurrent.atomic.AtomicReference<>();
        wakeOnTurnedShip(helper, new BlockPos(183_200, 300, 7_600), TestBodies.FREIGHTER, turnedX(180.0), true, new Vec3(0.0, 0.0, 3.0), deck -> {}, (player, link, deck) -> {
            told.set(TestPlayers.record(player, com.voidreclaimer.network.HeldStatePayload.TYPE));
            // Where the spot is now: the link may already trail it by the step the ship took since the ride.
            Vec3 at = deck.world(link.aboard().orElseThrow().local());
            Vec3 step = com.voidreclaimer.ship.motion.ShipHistory.pointVelocity(deck.ship(), at).scale(1.0 / 20.0);
            Vec3 frame = com.voidreclaimer.body.ShipMotion.speedAt(deck.ship().getLevel(), deck.ship(), at);
            // Both speeds the wake goes by: the hold's (read over a second) and Sable's own, a tick of the drift each.
            helper.assertTrue(step.length() > 0.1 && frame.length() > 0.1, "the deck is not drifting at the wake: " + step + " a step, " + frame + " a tick as read");
            return placed(link, at.subtract(step), link.aboard());
        }, (space, player, deck, spot) -> {
            Hold hold = Holds.of(player);
            helper.assertTrue(hold != null && hold.ship.equals(deck.ship().getUniqueId()), "the body woken on a moving ship is not held to it: " + hold);
            helper.assertTrue(hold.velocity.length() < 0.01, "it was held moving at " + hold.velocity + " blocks a tick in the ship's frame, not at rest on the deck");
            helper.assertTrue(hold.feet.distanceTo(spot) < 0.02, "it is held at " + hold.feet + " in the ship, not carried to its spot " + spot);
            java.util.List<com.voidreclaimer.network.HeldStatePayload> words = (told.get() == null ? java.util.List.<com.voidreclaimer.network.HeldStatePayload>of() : told.get().all(com.voidreclaimer.network.HeldStatePayload.class)).stream()
                    .filter(word -> word.entity() == player.getId() && word.held() && !word.markOnly()).toList();
            TestPlayers.stopRecording(player);
            helper.assertTrue(!words.isEmpty() && words.stream().allMatch(com.voidreclaimer.network.HeldStatePayload::placed),
                    "the wake's hold word was not marked as the server's placing: " + words);
        });
    }

    /**
     * The same drifting deck with no field, its speed read at three blocks a second and then doubled two ticks before the wake: the freighter
     * is set down clear of the hull, not held, and goes on at the ship's own speed there (Sable's, six blocks a second), not the speed read
     * over the last second, which lags it, nor left at rest for the deck to drift away from.
     */
    @GameTest(template = "empty", timeoutTicks = 600)
    public static void aBodySetDownOffAMovingShipGoesOnWithIt(GameTestHelper helper) {
        wakeOnTurnedShip(helper, new BlockPos(183_200, 300, 10_000), TestBodies.FREIGHTER, turnedX(180.0), false, new Vec3(0.0, 0.0, 3.0),
                deck -> HeldDecks.setMoving(deck, 0.0, new Vec3(0.0, 0.0, 3.0)),
                (player, link, deck) -> link, (space, player, deck, spot) -> {
            helper.assertTrue(!Holds.isHeld(player), "a body no field holds was held: " + Holds.of(player));
            Vec3 ship = com.voidreclaimer.ship.motion.ShipHistory.pointVelocity(deck.ship(), deck.world(spot)).scale(1.0 / 20.0);
            helper.assertTrue(ship.length() > 0.25, "the deck is not drifting at its doubled speed: " + ship + " a tick");
            helper.assertTrue(player.getDeltaMovement().distanceTo(ship) < 0.01, "it goes on at " + player.getDeltaMovement() + " a tick, not the ship's " + ship);
        });
    }

    /**
     * Known issue {@code held-server-moved-wake}: a freighter left on a level deck that drifts at three blocks a second, a field over it, wakes
     * clear of the hull, so the wake does not stand it on the deck itself; it takes the ship's speed at its spot, and the hold rule, a tick
     * later, takes it at rest in the ship's frame. Left at rest in the world, the rule took it in at the deck's speed backwards, and it slid
     * along the deck and off it.
     */
    @GameTest(template = "empty", timeoutTicks = 600)
    public static void aBodyWokenOnALevelMovingDeckIsTakenInAtRest(GameTestHelper helper) {
        wakeOnTurnedShip(helper, new BlockPos(183_200, 300, 11_200), TestBodies.FREIGHTER, new Quaterniond(), true, new Vec3(0.0, 0.0, 3.0), deck -> {},
                (player, link, deck) -> link, (space, player, deck, spot) -> {
            helper.assertTrue(!Holds.isHeld(player), "the wake stood a body clear of a level deck on it itself: " + Holds.of(player));
            Vec3 frame = com.voidreclaimer.body.ShipMotion.speedAt(space, deck.ship(), player.position());
            helper.assertTrue(frame.length() > 0.1, "the deck is not drifting at the wake: " + frame + " a tick as read");
            // The rule's next pass, which the entity tick event runs and a test player's own tick does not post.
            Holds.decide(player);
            Hold hold = Holds.of(player);
            helper.assertTrue(hold != null && hold.ship.equals(deck.ship().getUniqueId()), "the rule did not take the body woken on the level deck: " + hold);
            helper.assertTrue(hold.velocity.length() < 0.01, "the rule took it moving at " + hold.velocity + " blocks a tick in the ship's frame, not at rest on the deck"
                    + " (the deck goes " + frame + " a tick; the body woke going " + player.getDeltaMovement() + ")");
        });
    }

    /**
     * A Colossus left on a deck turned over that still drifts at three blocks a second, with no field over the deck's top but a generator
     * beside the spot facing east, whose field pulls the body to the east: the wake holds it on the top face, and the rule takes it to the
     * east face in the same tick. It is held there at rest on the moving ship: the switch keeps the speed the wake gave it, where a fresh
     * hold's own speed in the world (none, until it is placed) would have it taken at the ship's speed less.
     */
    @GameTest(template = "empty", timeoutTicks = 600)
    public static void aBodyTheRuleTakesToAWallAtTheWakeKeepsTheShipsSpeed(GameTestHelper helper) {
        wakeOnTurnedShip(helper, new BlockPos(183_200, 300, 10_600), BuiltinBodies.COLOSSUS, turnedX(180.0),
                (level, top) -> fieldFacing(level, top.offset(-2, 0, 2), Direction.EAST), new Vec3(0.0, 0.0, 3.0), deck -> {},
                (player, link, deck) -> link, (space, player, deck, spot) -> {
            Hold hold = Holds.of(player);
            helper.assertTrue(hold != null && hold.ship.equals(deck.ship().getUniqueId()) && hold.up == Direction.EAST,
                    "the rule did not take the body to the east face at the wake: " + hold + (hold == null ? "" : ", up " + hold.up));
            helper.assertTrue(hold.velocity.length() < 0.01, "it was taken to the east face moving at " + hold.velocity + " blocks a tick in the ship's frame, not at rest");
        });
    }

    /**
     * An addon that refuses the hold at the wake ({@code BodyHoldEvent.Enter} cancelled, a test listener) leaves the freighter not held,
     * though a field is over the deck: it is set down clear of the hull, as where nothing would hold it.
     */
    @GameTest(template = "empty", timeoutTicks = 600)
    public static void aWakeWhoseHoldIsRefusedSetsTheBodyDownClearOfItsHull(GameTestHelper helper) {
        wakeOnTurnedShip(helper, new BlockPos(183_200, 300, 8_800), TestBodies.FREIGHTER, turnedX(180.0), true, Vec3.ZERO, null, (player, link, deck) -> {
            player.addTag(TestEventListeners.REFUSE_HOLD);
            return link;
        }, (space, player, deck, spot) -> {
            helper.assertTrue(!Holds.isHeld(player), "the wake held a body whose hold an addon refused: " + Holds.of(player));
            assertSetDownClear(helper, space, deck, player, spot);
        });
    }

    /**
     * An addon's hold listener that throws at the wake stops only the stand: the wake has already saved the player and told the link's
     * end ({@code ShellLinkEvent.Ended}, noted by a test listener) when the hold event is asked.
     */
    @GameTest(template = "empty", timeoutTicks = 600)
    public static void aHoldListenerThatThrowsAtTheWakeComesAfterTheLinksEnd(GameTestHelper helper) {
        wakeOnTurnedShip(helper, new BlockPos(183_200, 300, 9_400), TestBodies.FREIGHTER, turnedX(180.0), true, Vec3.ZERO, null, (player, link, deck) -> {
            player.addTag(TestEventListeners.THROW_HOLD);
            player.addTag(TestEventListeners.NOTE_ENDED);
            TestEventListeners.ENDED_LINKS.remove(player.getUUID());
            return link;
        }, (space, player, deck, spot) -> {
            helper.assertTrue(TestEventListeners.ENDED_LINKS.contains(player.getUUID()), "the link's end was not told before the hold event was asked");
            helper.assertTrue(Links.state(player).link().isEmpty(), "the link was not ended before the hold event was asked");
        });
    }

    /**
     * A body that wakes off its spot on the ship (here a block away, where a black hole's pull, which the link does not follow into,
     * would have left it waiting) is left as it woke, though the ship is turned over and a field is over its deck: only a body on its spot
     * is stood on the deck.
     */
    @GameTest(template = "empty", timeoutTicks = 600)
    public static void aBodyWokenOffItsSpotOnAShipTurnedOverIsLeftAsItWoke(GameTestHelper helper) {
        Vec3 off = new Vec3(1.0, 0.0, 0.0);
        wakeOnTurnedShip(helper, new BlockPos(183_200, 300, 5_800), TestBodies.FREIGHTER, turnedX(180.0), true, Vec3.ZERO, null,
                (player, link, deck) -> placed(link, link.from().position().add(off), link.aboard()), (space, player, deck, spot) -> {
            helper.assertTrue(!Holds.isHeld(player), "the wake held a body woken off its spot: " + Holds.of(player));
            Vec3 at = deck.world(spot).add(off);
            helper.assertTrue(player.position().distanceTo(at) < 0.01, "it woke at " + player.position() + ", not where its link was, " + at);
        });
    }

    /**
     * A freighter left with its feet a tenth of a block into its deck (as a body that leans over its deck can be, which the hold rule's park
     * allows for: its fin, 0.39 under its feet, is then half a block in), the ship then turned over: its boxes at that spot would be in the
     * deck, so it is lifted the least that fits before it is held, and wakes parked on the deck's top with none of its boxes in the hull.
     */
    @GameTest(template = "empty", timeoutTicks = 600)
    public static void aBodyLeftALittleLowOnAShipTurnedOverIsLiftedOntoItsDeck(GameTestHelper helper) {
        wakeOnTurnedShip(helper, new BlockPos(183_200, 300, 6_400), TestBodies.FREIGHTER, turnedX(180.0), true, Vec3.ZERO, null, (player, link, deck) -> {
            LinkState.Aboard aboard = link.aboard().orElseThrow();
            // The spot is 0.5 over the deck's top: 0.6 lower is a tenth into it.
            Vec3 low = aboard.local().subtract(0.0, 0.6, 0.0);
            return placed(link, deck.world(low), java.util.Optional.of(new LinkState.Aboard(aboard.ship(), low, aboard.facing())));
        }, (space, player, deck, spot) -> {
            Hold hold = Holds.of(player);
            helper.assertTrue(hold != null && hold.ship.equals(deck.ship().getUniqueId()) && hold.big(), "the body left low is not parked on the ship: " + hold);
            helper.assertTrue(hold.feet.y > spot.y - 0.6 + 0.05, "it was not lifted: its feet are at " + hold.feet + " in the ship, left at " + spot.subtract(0.0, 0.6, 0.0));
            String in = inHull(space, deck, player);
            helper.assertTrue(in == null, "the body left low on a ship turned over is in its hull: " + in);
        });
    }

    /** {@code link} with its place moved to {@code at} (its level and facing kept) and its spot aboard {@code aboard}. */
    private static LinkState.Link placed(LinkState.Link link, Vec3 at, java.util.Optional<LinkState.Aboard> aboard) {
        LinkState.Place from = link.from();
        return new LinkState.Link(link.shell(), link.epoch(), link.home(), new LinkState.Place(from.dimension(), at, from.yaw(), from.pitch()),
                link.seat(), link.since(), link.shielded(), link.seatEnd(), link.drone(), aboard);
    }

    private static Quaterniond turnedX(double degrees) {
        return new Quaterniond().rotateX(Math.toRadians(degrees));
    }

    /** For a wake's hook: {@code player} counts the hold events from here ({@code TestEventListeners.COUNT_HOLD}), from none. */
    private static LinkState.Link countHolds(ServerPlayer player, LinkState.Link link, HeldDecks.Deck deck) {
        player.addTag(TestEventListeners.COUNT_HOLD);
        player.getPersistentData().remove(TestEventListeners.ENTERS);
        player.getPersistentData().remove(TestEventListeners.LEAVES);
        return link;
    }

    private static void assertHoldEvents(GameTestHelper helper, ServerPlayer player, int enters, int leaves) {
        int entered = player.getPersistentData().getInt(TestEventListeners.ENTERS);
        int left = player.getPersistentData().getInt(TestEventListeners.LEAVES);
        helper.assertTrue(entered == enters && left == leaves, "the wake posted " + entered + " Enter and " + left + " Leave, not " + enters + " and " + leaves);
    }

    /** What a test of a wake on a turned ship checks, once the body has woken. */
    private interface TurnedWake {
        void check(ServerLevel space, ServerPlayer player, HeldDecks.Deck deck, Vec3 spot);
    }

    /** What a test of a wake on a turned ship does in the tick of the wake, before it: the link it wakes from, from the one there is. */
    private interface AtWake {
        LinkState.Link apply(ServerPlayer player, LinkState.Link link, HeldDecks.Deck deck);
    }

    /** {@link #wakeOnTurnedShip(GameTestHelper, BlockPos, net.minecraft.resources.ResourceKey, Quaterniond, boolean, Vec3, AtWake, TurnedWake)}, turned {@code degrees} about the world's x and still. */
    private static void wakeOnTurnedShip(GameTestHelper helper, BlockPos pos, net.minecraft.resources.ResourceKey<com.voidreclaimer.api.body.Chassis> chassis,
                                         double degrees, boolean field, TurnedWake check) {
        wakeOnTurnedShip(helper, pos, chassis, turnedX(degrees), field, Vec3.ZERO, null, (player, link, deck) -> link, check);
    }

    /**
     * Leaves a body of {@code chassis} with an Uplink on a parked deck at {@code pos}, 17 blocks square, with a running field over it when
     * {@code field}; a body that doesn't walk has its thrusters switched off, as a freighter is to park on a field (a walker keeps them, so
     * its Mag Boots stay off on the iron deck). Once the link is made the ship turns by {@code turn}, and then drifts at {@code drift} blocks
     * a second for a second and more when that is not zero; with {@code onceRead}, its speed is read each tick until it reads the drift (as
     * bodies near a ship have it read, {@code ShipMotion.watch}; unread, the speed a hold goes by has nothing to go on), and then
     * {@code onceRead} gets the deck two ticks before the wake; once the link has followed the body's spot, {@code atWake} rewrites the link in
     * the tick of the wake, before the ride can carry it back (the body wakes where that puts it), the body wakes, and {@code check} gets
     * it, the deck and the spot it was left at in the ship's coordinates. The wake's time goes to the log as {@code VR_WAKE_TIME}. Then it
     * all goes.
     */
    private static void wakeOnTurnedShip(GameTestHelper helper, BlockPos pos, net.minecraft.resources.ResourceKey<com.voidreclaimer.api.body.Chassis> chassis,
                                         Quaterniond turn, boolean field, Vec3 drift, @javax.annotation.Nullable java.util.function.Consumer<HeldDecks.Deck> onceRead,
                                         AtWake atWake, TurnedWake check) {
        java.util.function.BiConsumer<ServerLevel, BlockPos> extra = field ? UplinkModuleGameTests::fieldOnTop : (level, top) -> {};
        wakeOnTurnedShip(helper, pos, chassis, turn, extra, drift, onceRead, atWake, check);
    }

    /** A running field over the deck's top, pulling to it, that reaches all of a freighter parked at the spot (its wings 17 blocks across), and not the shell 40 blocks up. */
    private static void fieldOnTop(ServerLevel level, BlockPos top) {
        HeldDecks.generatorOn(level, top, new BlockPos(-5, 0, -5), 24);
    }

    /** A running plane-mode Gravity Generator at {@code at} facing {@code facing}, its field 24 blocks round, pulling toward that face. */
    private static void fieldFacing(ServerLevel level, BlockPos at, Direction facing) {
        level.setBlock(at, com.voidreclaimer.registry.ModBlocks.GRAVITY_GENERATOR.get().defaultBlockState().setValue(com.voidreclaimer.station.GravityGeneratorBlock.FACING, facing), 3);
        if (level.getBlockEntity(at) instanceof com.voidreclaimer.station.GravityGeneratorBlockEntity generator) {
            generator.setRadius(24);
            generator.energy().receiveEnergy(generator.energyCapacity(), false);
        }
    }

    /** {@link #wakeOnTurnedShip}, with {@code extra} laid on the deck's top before it is assembled ({@link HeldDecks#build}). */
    private static void wakeOnTurnedShip(GameTestHelper helper, BlockPos pos, net.minecraft.resources.ResourceKey<com.voidreclaimer.api.body.Chassis> chassis,
                                         Quaterniond turn, java.util.function.BiConsumer<ServerLevel, BlockPos> extra, Vec3 drift,
                                         @javax.annotation.Nullable java.util.function.Consumer<HeldDecks.Deck> onceRead, AtWake atWake, TurnedWake check) {
        ServerLevel space = helper.getLevel().getServer().getLevel(ModDimensions.DEEP_SPACE);
        double degrees = Math.toDegrees(turn.angle());
        TestAreas.inEntityTickingArea(helper, space, pos, 2, () -> {
            HeldDecks.Deck deck = HeldDecks.build(space, pos, 8, new Quaterniond(), extra);
            helper.runAfterDelay(5, () -> {
                // Half a block over the deck: a freighter's ventral fin hangs 0.39 below its feet, and parks clear of the deck there.
                Vec3 spot = deck.local(2.5, 0.5, 2.5);
                Vec3 left = deck.world(spot);
                ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, left.x, left.y, left.z);
                player.setYRot(0f);
                player.setYHeadRot(0f);
                TestBodies.wear(helper, player, chassis);
                Bodies.store(player, Bodies.view(player).data().withModule(utilityMount(player), new ItemStack(ModItems.UPLINK_MODULE.get())));
                if (!Bodies.walks(player)) {
                    player.setData(ModAttachments.FLIGHT_SETTINGS, player.getData(ModAttachments.FLIGHT_SETTINGS).withThrustersOff(true));
                }
                UUID shell = BodyHost.spawn(space, Vec3.atBottomCenterOf(pos).add(0.0, 40.0, 0.0), HostRole.SHELL, Bodies.preset(BuiltinBodies.DRONE),
                        player.getUUID()).getUUID();
                Holds.hold(player, deck.ship(), Direction.UP, HeldDecks.PULL);
                helper.startSequence()
                        .thenWaitUntil(() -> helper.assertTrue(!BodyUplink.onMovingShip(player), "the parked deck counted as moving"))
                        .thenExecute(() -> helper.assertTrue(BodyUplink.connect(player, shell), "the Uplink refused a parked ship's deck"))
                        .thenWaitUntil(() -> helper.assertTrue(Links.state(player).link().flatMap(LinkState.Link::aboard)
                                .filter(aboard -> aboard.ship().equals(deck.ship().getUniqueId())).isPresent(), "the link does not know the ship the body was left on"))
                        .thenExecute(() -> RigidBodyHandle.of(deck.ship()).teleport(new Vector3d(deck.ship().logicalPose().position()), turn))
                        .thenWaitUntil(() -> {
                            helper.assertTrue(HeldDecks.turnedSince(deck, new Quaterniond()) > degrees - 1.0, "the deck has not turned yet");
                            Vec3 from = Links.state(player).link().orElseThrow().from().position();
                            helper.assertTrue(from.distanceTo(deck.world(spot)) < 0.01, "the link is at " + from + ", not yet at the spot " + deck.world(spot));
                        })
                        .thenExecute(() -> {
                            if (drift.lengthSqr() > 0.0) {
                                HeldDecks.setMoving(deck, 0.0, drift);
                            }
                        })
                        // Long enough for the ship's speed read over a second to be the drift's alone, not the turn's.
                        .thenIdle(drift.lengthSqr() > 0.0 ? 25 : 1)
                        .thenWaitUntil(() -> {
                            if (onceRead != null) {
                                // Read each tick, as bodies near a ship have it read (ShipMotion.watch), until it reads the drift.
                                Vec3 read = com.voidreclaimer.body.ShipMotion.speedAt(space, deck.ship(), deck.world(spot));
                                helper.assertTrue(Math.abs(read.length() - drift.length() / 20.0) < drift.length() / 100.0,
                                        "the deck's speed reads " + read + " a tick, not its drift");
                            }
                        })
                        .thenExecute(() -> {
                            if (onceRead != null) {
                                onceRead.accept(deck);
                            }
                        })
                        .thenIdle(onceRead != null ? 2 : 1)
                        .thenWaitUntil(() -> {
                            // The link may trail the spot by a tick's travel of a deck that drifts, at its speed now.
                            Vec3 now = deck.world(spot);
                            double trail = com.voidreclaimer.ship.motion.ShipHistory.pointVelocity(deck.ship(), now).length() / 20.0 + 0.01;
                            Vec3 from = Links.state(player).link().orElseThrow().from().position();
                            helper.assertTrue(from.distanceTo(now) < trail, "the link is at " + from + ", not at the spot " + now);
                        })
                        .thenExecute(() -> {
                            try {
                                LinkState.Link link = Links.state(player).link().orElseThrow();
                                LinkState.Link rewritten = atWake.apply(player, link, deck);
                                if (rewritten != link) {
                                    player.setData(ModAttachments.LINK, Links.state(player).withLink(rewritten));
                                }
                                // What link status says a wake now would do (wake-dry-hold): its dry run of the hold rule must match the wake's own.
                                String said = com.voidreclaimer.debug.UplinkRideReadout.lines(player).stream().filter(line -> line.startsWith("A wake now"))
                                        .findFirst().orElse("");
                                long began = System.nanoTime();
                                Links.Result woke;
                                try {
                                    woke = Links.wake(player);
                                } catch (RuntimeException thrown) {
                                    // Only a test listener that throws on purpose: its test checks what the wake did before.
                                    helper.assertTrue(player.getTags().contains(TestEventListeners.THROW_HOLD), "the wake threw: " + thrown);
                                    woke = Links.Result.WOKEN;
                                }
                                com.voidreclaimer.VoidReclaimer.LOGGER.info("VR_WAKE_TIME {} {} ms", chassis.location().getPath(),
                                        String.format(java.util.Locale.ROOT, "%.2f", (System.nanoTime() - began) / 1.0e6));
                                helper.assertTrue(woke == Links.Result.WOKEN, "it did not wake");
                                if (said.contains("stood on the deck") && !player.getTags().contains(TestEventListeners.THROW_HOLD)
                                        && !player.getTags().contains(TestEventListeners.REFUSE_HOLD)) {
                                    boolean saidHeld = said.contains("held there by");
                                    helper.assertTrue(saidHeld == Holds.isHeld(player), "link status said \"" + said + "\", and the wake "
                                            + (Holds.isHeld(player) ? "held it: " + Holds.of(player) : "set it down"));
                                }
                                com.voidreclaimer.VoidReclaimer.LOGGER.info("VR_WAKE_SAID {}: {}", chassis.location().getPath(), said);
                                check.check(space, player, deck, spot);
                            } finally {
                                Holds.release(player);
                                net.minecraft.world.entity.Entity body = space.getEntity(shell);
                                if (body != null) {
                                    body.discard();
                                }
                                player.setData(ModAttachments.LINK, LinkState.NONE);
                                TestPlayers.remove(player);
                                deck.remove(space);
                            }
                        })
                        .thenSucceed();
            });
        });
    }

    /**
     * {@code player}, not held, was set down from its spot along the deck's up, as far as it took to have none of its boxes in the hull
     * and no further: 0.13 blocks short of where it is (the gap of 0.1 put on top, and more than the sweep's fine step), a box is still in.
     */
    private static void assertSetDownClear(GameTestHelper helper, ServerLevel space, HeldDecks.Deck deck, ServerPlayer player, Vec3 spot) {
        Vec3 local = deck.ship().logicalPose().transformPositionInverse(player.position());
        helper.assertTrue(Math.abs(local.x - spot.x) < 0.01 && Math.abs(local.z - spot.z) < 0.01 && local.y > spot.y + 1.0,
                "it was not set down along the deck's up from its spot " + spot + ": it is at " + local + " in the ship");
        String in = inHull(space, deck, player);
        helper.assertTrue(in == null, "the body woken on a ship turned over is in its hull: " + in);
        Vec3 at = player.position();
        Vec3 woke = deck.world(spot);
        player.setPos(woke.x, woke.y, woke.z);
        String atSpot = inHull(space, deck, player);
        player.setPos(at.x, at.y, at.z);
        helper.assertTrue(atSpot != null, "the test's hull check sees nothing even at the spot the body woke at, " + woke);
        Vec3 up = deck.ship().logicalPose().transformNormal(new Vec3(0.0, 1.0, 0.0)).normalize();
        double meets = Double.NaN;
        for (double back = 0.01; back < local.y - spot.y + 0.5 && Double.isNaN(meets); back += 0.01) {
            Vec3 shorter = at.subtract(up.scale(back));
            player.setPos(shorter.x, shorter.y, shorter.z);
            if (inHull(space, deck, player) != null) {
                meets = back;
            }
        }
        player.setPos(at.x, at.y, at.z);
        helper.assertTrue(meets <= 0.13, "it was set down further than it had to be: set down " + (local.y - spot.y) + ", it first meets the hull "
                + meets + " blocks short of where it is");
    }

    /**
     * Which of {@code player}'s boxes is in which of {@code deck}'s blocks, or null: its own box as it is now (turned with its frame while
     * held), and the boxes it meets blocks with where it is ({@code BoxCollision.footprint}: a big body's hit boxes at the heading it points,
     * a parked one's by the frame; a walker's arms beside its trunk while it is not held). Touching is not in.
     */
    @javax.annotation.Nullable
    private static String inHull(ServerLevel space, HeldDecks.Deck deck, ServerPlayer player) {
        java.util.List<com.voidreclaimer.body.BodyBoxes.Box> boxes = new java.util.ArrayList<>(com.voidreclaimer.body.BoxCollision.footprint(player));
        boxes.add(com.voidreclaimer.body.BodyBoxes.Box.of(player.getBoundingBox()));
        var pose = deck.ship().logicalPose();
        // Every block of the deck in its plot, the generator on it too (Ships.blocksOf lists block entities only, not an iron deck).
        BlockPos middle = BlockPos.containing(deck.top().x, deck.top().y - 0.5, deck.top().z);
        for (BlockPos at : BlockPos.betweenClosed(middle.offset(-12, -2, -12), middle.offset(12, 3, 12))) {
            if (space.getBlockState(at).isAir()) {
                continue;
            }
            com.voidreclaimer.body.BodyBoxes.Box block = com.voidreclaimer.body.BoxCollision.onShip(pose, new AABB(at));
            for (com.voidreclaimer.body.BodyBoxes.Box box : boxes) {
                if (com.voidreclaimer.body.BodyBoxes.push(box, block).isPresent()) {
                    return (box.socket().isEmpty() ? "its own box " : "its box " + box.socket() + " ") + box.bounds() + ", in the block at " + at.toShortString();
                }
            }
        }
        return null;
    }

    /** Moves {@code deck}'s ship by {@code by}, keeping its turn. */
    private static void moveBy(HeldDecks.Deck deck, Vec3 by) {
        RigidBodyHandle.of(deck.ship()).teleport(new Vector3d(deck.ship().logicalPose().position()).add(by.x, by.y, by.z),
                new Quaterniond(deck.ship().logicalPose().orientation()));
    }

    private static BodyHost mirrorNear(ServerLevel level, Vec3 at) {
        return level.getEntitiesOfClass(BodyHost.class, new AABB(at, at).inflate(2.0), host -> host.role() == HostRole.MIRROR).stream().findFirst().orElse(null);
    }

    /** The mirror is nobody's to keep while its player is away, and it is back when they are. */
    @GameTest(template = "empty", timeoutTicks = 400)
    public static void aMirrorGoesWithItsPlayerAndComesBack(GameTestHelper helper) {
        BlockPos origin = new BlockPos(181_000, 300, 400);
        TestAreas.inEntityTickingArea(helper, origin, 2, () -> {
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, origin.getX() + 0.5, origin.getY(), origin.getZ() + 0.5);
            ServerLevel space = player.serverLevel();
            Vec3 home = player.position();
            TestBodies.wear(helper, player, TestBodies.FREIGHTER);
            Bodies.store(player, Bodies.view(player).data().withModule(utilityMount(player), new ItemStack(ModItems.UPLINK_MODULE.get())));
            UUID shell = BodyHost.spawn(space, home.add(0.0, 0.0, 16.0), HostRole.SHELL, Bodies.preset(BuiltinBodies.DRONE), player.getUUID()).getUUID();
            UUID id = player.getUUID();
            BodyUplink.connect(player, shell);
            helper.startSequence()
                    .thenWaitUntil(() -> helper.assertTrue(mirrors(space, home) == 1, "no mirror"))
                    .thenExecute(() -> TestPlayers.remove(player))
                    .thenWaitUntil(() -> helper.assertTrue(mirrors(space, home) == 0, "the mirror outlived its player"))
                    .thenExecute(() -> {
                        ServerPlayer back = TestPlayers.joinAs(helper, id);
                        helper.assertTrue(Links.state(back).linked(), "the link was lost");
                    })
                    .thenWaitUntil(() -> helper.assertTrue(mirrors(space, home) == 1, "the mirror did not come back"))
                    .thenExecute(() -> {
                        ServerPlayer back = space.getServer().getPlayerList().getPlayer(id);
                        helper.assertTrue(Links.wake(back) == Links.Result.WOKEN, "it did not wake");
                        helper.assertTrue(mirrors(space, home) == 0, "the mirror stayed");
                        space.getEntity(shell).discard();
                        TestPlayers.remove(back);
                    })
                    .thenSucceed();
        });
    }

    /** A worn-out section's Uplink does nothing, and a pilot can't step out of a moving ship. */
    @GameTest(template = "empty", timeoutTicks = 100)
    public static void aWornOutUplinkDoesNothing(GameTestHelper helper) {
        BlockPos origin = new BlockPos(181_400, 300, 400);
        TestAreas.inLoadedArea(helper, origin, 1, () -> {
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, origin.getX() + 0.5, origin.getY(), origin.getZ() + 0.5);
            TestBodies.wear(helper, player, TestBodies.FREIGHTER);
            BodyData.Mount mount = utilityMount(player);
            Bodies.store(player, Bodies.view(player).data().withModule(mount, new ItemStack(ModItems.UPLINK_MODULE.get())));
            helper.assertTrue(BodyUplink.has(player), "a sound Uplink did not count");
            BodyData sound = Bodies.data(player);
            Bodies.store(player, sound.withSection(mount.socket(), com.voidreclaimer.body.Wear.withCondition(sound.section(mount.socket()), 0f)));
            helper.assertTrue(!BodyUplink.has(player), "a worn-out Uplink counted");
            Bodies.store(player, sound.withModule(mount, com.voidreclaimer.body.Wear.withCondition(sound.module(mount), 0f)));
            helper.assertTrue(!BodyUplink.has(player), "an Uplink worn right out on a sound section counted");
            TestPlayers.remove(player);
            helper.succeed();
        });
    }

    /** A Mech and up, and a Drone can't carry one. */
    @GameTest(template = "empty", timeoutTicks = 100)
    public static void aDroneCantCarryAnUplink(GameTestHelper helper) {
        BlockPos origin = new BlockPos(180_800, 300, 0);
        TestAreas.inLoadedArea(helper, origin, 1, () -> {
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, origin.getX() + 0.5, origin.getY(), origin.getZ() + 0.5);
            var check = BodyRules.canInstallModule(Bodies.view(player), utilityMount(player), new ItemStack(ModItems.UPLINK_MODULE.get()));
            helper.assertTrue(check != BodyRules.Check.OK, "a Drone took one");
            TestPlayers.remove(player);
            helper.succeed();
        });
    }
}
