package com.voidreclaimer.gametest;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.api.body.ModuleKind;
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
