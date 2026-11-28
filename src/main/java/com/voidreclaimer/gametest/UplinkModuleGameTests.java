package com.voidreclaimer.gametest;

import com.voidreclaimer.Config;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.api.body.ModuleKind;
import com.voidreclaimer.blackhole.BlackHoles;
import com.voidreclaimer.body.Bodies;
import com.voidreclaimer.body.BodyData;
import com.voidreclaimer.body.BodyRules;
import com.voidreclaimer.body.BuiltinBodies;
import com.voidreclaimer.debug.ShipSpeed;
import com.voidreclaimer.link.BodyHost;
import com.voidreclaimer.link.BodyUplink;
import com.voidreclaimer.link.HostRole;
import com.voidreclaimer.link.LinkState;
import com.voidreclaimer.link.Links;
import com.voidreclaimer.registry.ModAttachments;
import com.voidreclaimer.registry.ModItems;
import com.voidreclaimer.space.ModDimensions;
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

    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aBodyRunsAShellFromItsOwnUplink(GameTestHelper helper) {
        BlockPos origin = new BlockPos(180_400, 300, 0);
        NaniteGameTests.inEntityTickingArea(helper, origin, 2, () -> {
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, origin.getX() + 0.5, origin.getY(), origin.getZ() + 0.5);
            ServerLevel space = player.serverLevel();
            Vec3 home = player.position();
            Bodies.store(player, Bodies.preset(BuiltinBodies.SHIP));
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
        NaniteGameTests.inEntityTickingArea(helper, space, pos, 2, () -> {
            HeldDecks.Deck deck = HeldDecks.build(space, pos, 4, new Quaterniond(), (level, top) -> {});
            helper.runAfterDelay(5, () -> {
                Vec3 on = deck.world(deck.local(1.5, 0.2, 1.5));
                ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, on.x, on.y, on.z);
                Bodies.store(player, Bodies.preset(BuiltinBodies.SHIP));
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
        NaniteGameTests.inEntityTickingArea(helper, space, pos, 2, () -> {
            HeldDecks.Deck deck = HeldDecks.build(space, pos, 4, new Quaterniond(), (level, top) -> {});
            helper.runAfterDelay(5, () -> {
                Vec3 spot = deck.local(1.5, 0.2, 1.5);
                Vec3 left = deck.world(spot);
                ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, left.x, left.y, left.z);
                Bodies.store(player, Bodies.preset(BuiltinBodies.SHIP));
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
        NaniteGameTests.inEntityTickingArea(helper, space, pos, 2, () -> {
            HeldDecks.Deck deck = HeldDecks.build(space, pos, 4, new Quaterniond(), (level, top) -> {});
            helper.runAfterDelay(5, () -> {
                Vec3 spot = deck.local(1.5, 0.2, 1.5);
                Vec3 left = deck.world(spot);
                Vec3 off = left.add(0.0, 8.0, 0.0);
                ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, left.x, left.y, left.z);
                Bodies.store(player, Bodies.preset(BuiltinBodies.SHIP));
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
        NaniteGameTests.inEntityTickingArea(helper, space, pos, 2, () -> NaniteGameTests.inEntityTickingArea(helper, space, BlockPos.containing(inside), 2, () -> {
            HeldDecks.Deck deck = HeldDecks.build(space, pos, 4, new Quaterniond(), (level, top) -> {});
            helper.runAfterDelay(5, () -> {
                Vec3 spot = deck.local(1.5, 0.2, 1.5);
                Vec3 left = deck.world(spot);
                ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, left.x, left.y, left.z);
                Bodies.store(player, Bodies.preset(BuiltinBodies.SHIP));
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
        NaniteGameTests.inEntityTickingArea(helper, space, FACING_SPOT, 2, () -> {
            HeldDecks.Deck deck = HeldDecks.build(space, FACING_SPOT, 4, new Quaterniond(), (level, top) -> {});
            helper.runAfterDelay(5, () -> {
                helper.assertTrue(com.voidreclaimer.ship.ShipTickets.hold(space, deck.ship(), FACING_HOLDER), "the ticket was refused");
                Vec3 left = deck.world(deck.local(1.5, 0.2, 1.5));
                ServerPlayer player = TestPlayers.joinAs(helper, FACING_PLAYER);
                player.setData(ModAttachments.LINK, LinkState.NONE);
                player.teleportTo(space, left.x, left.y, left.z, 30f, 0f);
                Bodies.store(player, Bodies.preset(BuiltinBodies.SHIP));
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
        NaniteGameTests.inEntityTickingArea(helper, origin, 2, () -> {
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, origin.getX() + 0.5, origin.getY(), origin.getZ() + 0.5);
            ServerLevel space = player.serverLevel();
            Vec3 home = player.position();
            Bodies.store(player, Bodies.preset(BuiltinBodies.SHIP));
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
        NaniteGameTests.inLoadedArea(helper, origin, 1, () -> {
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, origin.getX() + 0.5, origin.getY(), origin.getZ() + 0.5);
            Bodies.store(player, Bodies.preset(BuiltinBodies.SHIP));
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

    /** A Ship and up, and a Drone can't carry one. */
    @GameTest(template = "empty", timeoutTicks = 100)
    public static void aDroneCantCarryAnUplink(GameTestHelper helper) {
        BlockPos origin = new BlockPos(180_800, 300, 0);
        NaniteGameTests.inLoadedArea(helper, origin, 1, () -> {
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, origin.getX() + 0.5, origin.getY(), origin.getZ() + 0.5);
            var check = BodyRules.canInstallModule(Bodies.view(player), utilityMount(player), new ItemStack(ModItems.UPLINK_MODULE.get()));
            helper.assertTrue(check != BodyRules.Check.OK, "a Drone took one");
            TestPlayers.remove(player);
            helper.succeed();
        });
    }
}
