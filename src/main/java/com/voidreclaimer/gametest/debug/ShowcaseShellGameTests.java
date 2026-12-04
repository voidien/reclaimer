package com.voidreclaimer.gametest.debug;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.debug.showcase.Exhibit;
import com.voidreclaimer.debug.showcase.Plan;
import com.voidreclaimer.debug.showcase.Showcase;
import com.voidreclaimer.debug.showcase.ShowcaseBuilder;
import com.voidreclaimer.debug.showcase.ShowcaseGrid;
import com.voidreclaimer.debug.showcase.Site;
import com.voidreclaimer.gametest.TestPlayers;
import com.voidreclaimer.link.BodyHost;
import com.voidreclaimer.link.HostRole;
import com.voidreclaimer.link.Links;
import java.util.List;
import java.util.Set;
import java.util.concurrent.atomic.AtomicReference;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * A showcase shell is its builder's to link to, and stays so built again: a shell linked to and woken from comes back untagged and
 * wherever the player woke, and the owner's list remembers that link's number. The rebuild must still stand one shell, at its exhibit,
 * that takes a link (docs/showcase/bodies.md).
 */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public class ShowcaseShellGameTests {
    private static final ShowcaseGrid GRID = new ShowcaseGrid(new net.minecraft.core.BlockPos(470_000, 600, 0));

    @GameTest(template = "empty", timeoutTicks = 600)
    public static void aShowcaseShellTakesALinkAfterARebuild(GameTestHelper helper) {
        ServerLevel space = TestPlayers.deepSpace(helper);
        Exhibit mech = Showcase.byId("shell_mech").orElseThrow();
        Site probe = Showcase.site(space.getServer(), mech, GRID, null, Set.of());
        ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, probe.anchor().getX() + 0.5, probe.anchor().getY() + 4, probe.anchor().getZ() - 6.5);
        Site site = new Site(space, probe.anchor(), mech, player.getUUID(), Set.of());
        // A test player loads no chunks, and the builder lets its chunks go once it is done: the link and wake need them.
        hold(space, site, true);
        build(helper, site, 500, () -> {
            BodyHost shell = (BodyHost) space.getEntity(site.entityId(0));
            helper.assertTrue(shell != null && shell.owner() != null && shell.owner().equals(player.getUUID()), "the shell is not its builder's");
            Vec3 home = shell.position();
            helper.assertTrue(Links.link(player, shell) == Links.Result.LINKED, "no first link");
            // Woken a few blocks off, the shell is put back there, a new entity with no showcase tag and the link's number.
            player.teleportTo(space, home.x + 4, home.y, home.z, 0f, 0f);
            helper.assertTrue(Links.wake(player) == Links.Result.WOKEN, "no wake");
            BodyHost woken = (BodyHost) space.getEntity(site.entityId(0));
            helper.assertTrue(woken != null && !woken.getTags().contains(Plan.TAG), "the woken shell kept its tag, so this tests nothing");
            long linked = woken.epoch();
            build(helper, site, 500, () -> {
                List<BodyHost> shells = space.getEntitiesOfClass(BodyHost.class, AABB.of(site.bounds()).inflate(8), host -> host.role() == HostRole.SHELL);
                helper.assertTrue(shells.size() == 1, shells.size() + " shells after the rebuild, not 1");
                BodyHost again = shells.get(0);
                helper.assertTrue(again.getUUID().equals(site.entityId(0)), "the shell has another id: " + again.getUUID());
                helper.assertTrue(again.position().distanceTo(home) < 0.01, "the shell is at " + again.position() + ", not back at " + home);
                // Above every number on record, so an old copy that turns up later gives way to it (Links.onEntityJoin), and not the reverse.
                helper.assertTrue(again.epoch() > linked, "the rebuilt shell has link number " + again.epoch() + ", not above the link's " + linked);
                var known = Links.state(player).known(again.getUUID());
                helper.assertTrue(known.filter(entry -> entry.epoch() == again.epoch() && entry.at().position().distanceTo(home) < 0.01).isPresent(),
                        "the owner's list says " + known + ", not the rebuilt shell at " + home);
                helper.assertFalse(Links.stale(again), "the rebuilt shell reads as an old copy, number " + again.epoch() + ", list " + Links.state(player).known(again.getUUID()));
                helper.assertTrue(Links.link(player, again) == Links.Result.LINKED, "no link after the rebuild");
                helper.assertTrue(Links.wake(player) == Links.Result.WOKEN, "no wake after the rebuild");
                space.getEntity(site.entityId(0)).discard();
                TestPlayers.remove(player);
                hold(space, site, false);
                helper.succeed();
            });
        });
    }

    private static void hold(ServerLevel level, Site site, boolean held) {
        var box = site.bounds();
        for (int x = box.minX() >> 4; x <= box.maxX() >> 4; x++) {
            for (int z = box.minZ() >> 4; z <= box.maxZ() >> 4; z++) {
                level.setChunkForced(x, z, held);
            }
        }
    }

    private static void build(GameTestHelper helper, Site site, int most, Runnable then) {
        AtomicReference<String> said = new AtomicReference<>();
        ShowcaseBuilder.build(site, text -> {
            if (text.startsWith("Built ") || text.startsWith("Could not build ")) {
                said.set(text);
            }
        });
        waitFor(helper, said, most, then);
    }

    private static void waitFor(GameTestHelper helper, AtomicReference<String> said, int left, Runnable then) {
        if (said.get() != null) {
            helper.assertTrue(said.get().startsWith("Built "), said.get());
            then.run();
        } else if (left <= 0) {
            helper.fail("the showcase never finished building: still on " + ShowcaseBuilder.queue().working());
        } else {
            helper.runAfterDelay(1, () -> waitFor(helper, said, left - 1, then));
        }
    }
}
