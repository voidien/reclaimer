package com.voidreclaimer.gametest.world;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.body.Bodies;
import com.voidreclaimer.body.BuiltinBodies;
import com.voidreclaimer.gametest.TestAreas;
import com.voidreclaimer.gametest.TestPlayers;
import com.voidreclaimer.link.BodyHost;
import com.voidreclaimer.link.HostRole;
import com.voidreclaimer.link.LinkState;
import com.voidreclaimer.link.WreckFinder;
import com.voidreclaimer.registry.ModAttachments;
import com.voidreclaimer.registry.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** What a Wreck Finder marks. */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class WreckFinderGameTests {
    private WreckFinderGameTests() {}

    @GameTest(template = "empty", timeoutTicks = 100)
    public static void aFinderMarksShellsWhereTheyAreAndNotTheGone(GameTestHelper helper) {
        BlockPos origin = new BlockPos(185_600, 300, 0);
        TestAreas.inEntityTickingArea(helper, origin, 2, () -> {
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, origin.getX() + 0.5, origin.getY(), origin.getZ() + 0.5);
            ServerLevel space = player.serverLevel();
            helper.assertTrue(!WreckFinder.has(player), "a Drone has a Finder from nowhere");
            var mount = Bodies.view(player).mounts().stream().filter(found -> found.kind() == com.voidreclaimer.api.body.ModuleKind.SENSOR).findFirst().orElseThrow();
            Bodies.store(player, Bodies.view(player).data().withModule(mount, new ItemStack(ModItems.WRECK_FINDER.get())));
            helper.assertTrue(WreckFinder.has(player), "the module did not count");
            helper.assertTrue(WreckFinder.marks(player).isEmpty(), "marks with nothing out there: " + WreckFinder.marks(player));

            Vec3 was = player.position().add(0.0, 0.0, 16.0);
            BodyHost shell = BodyHost.spawn(space, was, HostRole.SHELL, Bodies.preset(BuiltinBodies.DRONE), player.getUUID());
            var marks = WreckFinder.marks(player);
            helper.assertTrue(marks.size() == 1 && !marks.get(0).wreck() && marks.get(0).at().distanceTo(was) < 0.01, "the shell's mark: " + marks);

            // A loaded one says for itself: the list only hears when the level saves.
            Vec3 now = was.add(8.0, 0.0, 0.0);
            shell.setPos(now);
            helper.assertTrue(WreckFinder.marks(player).get(0).at().distanceTo(now) < 0.01, "the mark did not follow it: " + WreckFinder.marks(player));

            // In another level, it isn't here to be marked.
            LinkState state = com.voidreclaimer.link.Links.state(player);
            var known = state.known(shell.getUUID()).orElseThrow();
            var elsewhere = new LinkState.Place(com.voidreclaimer.earth.RuinedEarth.DIMENSION, was, 0f, 0f);
            player.setData(ModAttachments.LINK, state.withKnown(new LinkState.KnownShell(known.shell(), known.epoch(), elsewhere, true, false)));
            helper.assertTrue(WreckFinder.marks(player).isEmpty(), "it marked a wreck in another level");

            // The shell a player is in is them, not something to find.
            player.setData(ModAttachments.LINK, state);
            helper.assertTrue(!WreckFinder.marks(player).isEmpty(), "the shell went missing before the link");
            helper.assertTrue(com.voidreclaimer.link.Links.link(player, shell) == com.voidreclaimer.link.Links.Result.LINKED, "no link");
            // Its only mark is the body left at home.
            var flying = WreckFinder.marks(player);
            helper.assertTrue(flying.size() == 1 && flying.get(0).home() && flying.get(0).at().distanceTo(com.voidreclaimer.link.Links.state(player).link().orElseThrow().from().position()) < 0.01,
                    "with the player in the shell it marked " + flying);
            helper.assertTrue(com.voidreclaimer.link.Links.wake(player) == com.voidreclaimer.link.Links.Result.WOKEN, "no wake");
            shell = (BodyHost) space.getEntity(known.shell());
            state = com.voidreclaimer.link.Links.state(player);

            var here = new LinkState.Place(space.dimension(), was, 0f, 0f);
            player.setData(ModAttachments.LINK, state.withKnown(new LinkState.KnownShell(known.shell(), known.epoch(), here, true, false)));
            helper.assertTrue(WreckFinder.marks(player).get(0).wreck(), "a wreck is not marked as one");

            // The death marker points at this wreck already, and low power stops the Finder.
            var marker = player.getData(ModAttachments.DEATH_MARKER);
            player.setData(ModAttachments.DEATH_MARKER, new com.voidreclaimer.core.DeathMarker(marker.pos(), java.util.Optional.of(known.shell())));
            helper.assertTrue(WreckFinder.marks(player).isEmpty(), "a second dot on the death marker's wreck: " + WreckFinder.marks(player));
            player.setData(ModAttachments.DEATH_MARKER, marker);
            var energy = player.getData(ModAttachments.ENERGY);
            player.setData(ModAttachments.ENERGY, new com.voidreclaimer.energy.EnergyData(0f, energy.capacity(), true));
            boolean dark = WreckFinder.marks(player).isEmpty();
            player.setData(ModAttachments.ENERGY, energy);
            helper.assertTrue(dark, "a Finder ran with no power");

            player.setData(ModAttachments.LINK, state.withKnown(new LinkState.KnownShell(known.shell(), known.epoch(), here, false, true)));
            helper.assertTrue(WreckFinder.marks(player).isEmpty(), "it marked one that is gone");

            shell.discard();
            player.setData(ModAttachments.LINK, LinkState.NONE);
            TestPlayers.remove(player);
            helper.succeed();
        });
    }
}
