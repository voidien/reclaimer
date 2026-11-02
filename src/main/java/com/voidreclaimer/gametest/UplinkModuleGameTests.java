package com.voidreclaimer.gametest;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.api.body.ModuleKind;
import com.voidreclaimer.body.Bodies;
import com.voidreclaimer.body.BodyData;
import com.voidreclaimer.body.BodyRules;
import com.voidreclaimer.body.BuiltinBodies;
import com.voidreclaimer.link.BodyHost;
import com.voidreclaimer.link.BodyUplink;
import com.voidreclaimer.link.HostRole;
import com.voidreclaimer.link.LinkState;
import com.voidreclaimer.link.Links;
import com.voidreclaimer.registry.ModAttachments;
import com.voidreclaimer.registry.ModItems;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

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
            Bodies.store(player, Bodies.data(player).withSection(mount.socket(), com.voidreclaimer.body.Wear.withCondition(Bodies.data(player).section(mount.socket()), 0f)));
            helper.assertTrue(!BodyUplink.has(player), "a worn-out Uplink counted");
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
