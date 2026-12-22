package com.voidreclaimer.gametest.world;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.api.discovery.Discovery;
import com.voidreclaimer.api.discovery.DiscoveryRun;
import com.voidreclaimer.api.relic.RelicSignal;
import com.voidreclaimer.asteroid.DriftingRocks;
import com.voidreclaimer.discovery.DiscoveryClock;
import com.voidreclaimer.discovery.DiscoveryTicker;
import com.voidreclaimer.discovery.RogueWreckDiscovery;
import com.voidreclaimer.gametest.TestAreas;
import com.voidreclaimer.gametest.TestCommands;
import com.voidreclaimer.gametest.TestPlayers;
import com.voidreclaimer.relic.RelicScanner;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Rogue wrecks (exploration phase, rogue-wreck), with the test pack's {@code test_rogue_wreck}: an escape pod on a 6 s path at a block a
 * second through the place it was started. A batch of its own: a level has one clock, and the other discovery tests end every run.
 */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class RogueWreckGameTests {
    private static final ResourceLocation ROGUE = ResourceLocation.fromNamespaceAndPath("void_reclaimer_test", "test_rogue_wreck");

    private RogueWreckGameTests() {}

    private static Optional<DiscoveryRun> run(ServerLevel level) {
        return DiscoveryClock.of(level).runs().stream().filter(run -> run.entry().equals(ROGUE)).findFirst();
    }

    private static ServerSubLevel body(ServerLevel level) {
        List<ServerSubLevel> bodies = RogueWreckDiscovery.bodies(level);
        return bodies.isEmpty() ? null : bodies.get(0);
    }

    /**
     * Started near a player, the run builds its wreck within a second as a Sable body named as a rogue wreck, going along its path at its
     * speed; its HUD place is the body's; the Relic Scanner marks it as a small wreck with its design's signal; and when the run ends the body
     * stays, and the scanner still hears it.
     */
    @GameTest(template = "empty", timeoutTicks = 400, batch = "discovery_rogue_wreck")
    public static void aRogueWreckIsBuiltNearAPlayerDriftsAndStays(GameTestHelper helper) {
        BlockPos origin = new BlockPos(1_559_000, 200, 0);
        ServerLevel space = TestPlayers.deepSpace(helper);
        TestAreas.inEntityTickingArea(helper, space, origin, 10, () -> {
            DiscoveryTicker.endAll(space);
            RogueWreckDiscovery.bodies(space).forEach(ship -> DriftingRockGameTests.remove(space, ship));
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, origin.getX() + 0.5, origin.getY() + 9, origin.getZ() + 0.5);
            DiscoveryRun started = DiscoveryTicker.start(space, ROGUE, Vec3.atCenterOf(origin)).orElse(null);
            helper.assertTrue(started != null, "the test rogue wreck did not start");
            Discovery entry = DiscoveryTicker.registry(space).get(ROGUE);
            RogueWreckDiscovery rogue = (RogueWreckDiscovery) entry.settings();
            Vec3 velocity = rogue.path(started).velocity().scale(20.0);
            Vec3[] first = new Vec3[1];
            helper.startSequence()
                    .thenWaitUntil(() -> helper.assertTrue(body(space) != null, "no rogue wreck body yet: " + run(space)))
                    .thenExecute(() -> {
                        ServerSubLevel ship = body(space);
                        DiscoveryRun now = run(space).orElseThrow();
                        helper.assertTrue(RogueWreckDiscovery.NAME.equals(ship.getName()), "the body is named " + ship.getName());
                        helper.assertTrue(now.state().hasUUID("body") && now.state().getUUID("body").equals(ship.getUniqueId()),
                                "the run does not hold its body: " + now.state());
                        helper.assertTrue(rogue.where(space, now, entry).distanceTo(DriftingRocks.where(ship)) < 0.01,
                                "the HUD place " + rogue.where(space, now, entry) + " is not the body's " + DriftingRocks.where(ship));
                        List<RelicScanner.Mark> marks = RelicScanner.scan(space, origin, 1_000);
                        helper.assertTrue(marks.stream().anyMatch(mark -> mark.size() == RelicScanner.Size.SMALL.ordinal()
                                        && mark.signal().equals(RelicSignal.DISTRESS) && Vec3.atCenterOf(mark.at()).distanceTo(DriftingRocks.where(ship)) < 2),
                                "the scanner does not mark the rogue wreck at " + DriftingRocks.where(ship) + ": " + marks);
                        first[0] = DriftingRocks.where(ship);
                        List<String> listed = TestCommands.run(space.getServer().createCommandSourceStack().withLevel(space)
                                .withPermission(Commands.LEVEL_GAMEMASTERS), "void_reclaimer debug discovery list");
                        Vec3 at = first[0];
                        String place = String.format(Locale.ROOT, "now at %.0f %.0f %.0f", at.x, at.y, at.z);
                        String planned = String.format(Locale.ROOT, "now at %.0f %.0f %.0f", now.spot().x, now.spot().y, now.spot().z);
                        helper.assertTrue(!place.equals(planned) && listed.stream().anyMatch(line -> line.startsWith("under way: " + ROGUE)
                                && line.endsWith(", " + place)), "debug discovery list does not end with \"" + place + "\", planned at " + now.spot() + ": " + listed);
                    })
                    .thenIdle(40)
                    .thenExecute(() -> {
                        Vec3 moved = DriftingRocks.where(body(space)).subtract(first[0]);
                        double along = moved.dot(velocity.normalize());
                        double aside = moved.subtract(velocity.normalize().scale(along)).length();
                        helper.assertTrue(along > 1.2 && along < 2.8 && aside < 0.5, String.format(Locale.ROOT,
                                "in 40 ticks at a block a second the wreck went %.3f along its path and %.3f aside", along, aside));
                    })
                    .thenWaitUntil(() -> helper.assertTrue(run(space).isEmpty(), "the run is still under way"))
                    .thenExecute(() -> {
                        ServerSubLevel ship = body(space);
                        helper.assertTrue(ship != null, "the rogue wreck went when its run ended");
                        boolean heard = RogueWreckDiscovery.heard(space).stream().anyMatch(h -> ship.getUniqueId().equals(h.body()));
                        DriftingRockGameTests.remove(space, ship);
                        TestPlayers.remove(player);
                        helper.assertTrue(heard, "the scanner no longer hears the wreck its run left");
                    })
                    .thenSucceed();
        });
    }
}
