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
