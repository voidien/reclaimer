package com.voidreclaimer.gametest.world;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.api.discovery.Discovery;
import com.voidreclaimer.api.discovery.DiscoveryRun;
import com.voidreclaimer.asteroid.DriftingRocks;
import com.voidreclaimer.discovery.DiscoveryTicker;
import com.voidreclaimer.discovery.RockBodies;
import com.voidreclaimer.discovery.shower.RockShowerDiscovery;
import com.voidreclaimer.discovery.shower.ShowerPlan;
import com.voidreclaimer.gametest.TestAreas;
import com.voidreclaimer.gametest.TestPlayers;
import com.voidreclaimer.registry.ModBlocks;
import com.voidreclaimer.station.StationAssembly;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import dev.ryanhcode.sable.sublevel.storage.SubLevelRemovalReason;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * A rock shower (exploration phase, rock-shower), with the built-in {@code void_reclaimer:rock_shower} entry for who may see it and a
 * shower of its type made small enough for a test's loaded chunks: six rocks starting 6 blocks upstream within 10 of the way's line.
 */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class RockShowerGameTests {
    private static final RockShowerDiscovery SMALL = new RockShowerDiscovery(6, 6, 1.5, 2.0, VoidReclaimer.id("asteroid_silicate"),
            ModBlocks.ASTEROID_ORES, 0.3, 6, 10, 2.0, 160, 128);

    private RockShowerGameTests() {}

    private static void remove(ServerLevel space, List<ServerSubLevel> ships) {
        for (ServerSubLevel ship : ships) {
            if (!ship.isRemoved()) {
                SubLevelContainer.getContainer(space).removeSubLevel(ship, SubLevelRemovalReason.REMOVED);
            }
        }
    }

    /** A run at {@code spot} started now, with the first seed from {@code from} whose rocks lie apart from each other (so none jostles). */
    private static DiscoveryRun run(ServerLevel space, Discovery entry, Vec3 spot, long from) {
        long now = space.getGameTime();
        for (long seed = from; ; seed++) {
            DiscoveryRun run = new DiscoveryRun(VoidReclaimer.id("rock_shower"), now, now + entry.durationSeconds() * 20L, spot, seed, new CompoundTag());
            List<ShowerPlan.Rock> rocks = SMALL.plan(run);
            boolean apart = true;
            for (int i = 0; i < rocks.size() && apart; i++) {
                for (int j = i + 1; j < rocks.size(); j++) {
                    if (rocks.get(i).start().distanceTo(rocks.get(j).start()) < rocks.get(i).radius() + rocks.get(j).radius() + 3) {
                        apart = false;
                        break;
                    }
                }
            }
            if (apart) {
                return run;
            }
        }
    }

    /**
     * No rock forms while the only player is past the approach; one near forms all six, each a body named as a shower's rock of silicate
     * rock and ore of the tag, which drift side by side at the shower's speed, with the HUD at their middle. When the run is over, rocks
     * with nobody within the keep are removed; with a player near they stay, renamed drifting rocks.
     */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aShowerFormsNearAPlayerDriftsPastAndGoesOrStays(GameTestHelper helper) {
        ServerLevel space = TestPlayers.deepSpace(helper);
        BlockPos pos = new BlockPos(1_564_008, 230, 8);
        TestAreas.inEntityTickingArea(helper, space, pos, 20, () -> {
            Discovery entry = DiscoveryTicker.registry(space).getOptional(VoidReclaimer.id("rock_shower")).orElseThrow();
            Vec3 spot = Vec3.atCenterOf(pos);
            DiscoveryRun gone = run(space, entry, spot, 1L);
            Vec3 way = SMALL.plan(gone).get(0).velocity().normalize();
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, spot.x, spot.y, spot.z + 200);
            DiscoveryRun goneRun = gone.withState(SMALL.start(space, gone, entry, space.getRandom()));
            List<ServerSubLevel> none = RockShowerDiscovery.rocks(space, goneRun);
            if (!none.isEmpty()) {
                remove(space, none);
                TestPlayers.remove(player);
                helper.fail(none.size() + " rocks formed with the only player 200 blocks off");
            }
            Vec3 near = spot.add(way.scale(14));
            player.setPos(near.x, near.y, near.z);
            SMALL.second(space, goneRun, entry);
            List<ServerSubLevel> first = RockShowerDiscovery.rocks(space, goneRun);
            player.setPos(spot.x, spot.y, spot.z + SMALL.keepWithin() + 60);
            SMALL.end(space, goneRun, entry);
            long left = first.stream().filter(ship -> !ship.isRemoved()).count();
            remove(space, first);
            helper.assertTrue(first.size() == 6, first.size() + " rocks formed with a player near, not 6");
            helper.assertTrue(left == 0, left + " rocks stayed with nobody within " + SMALL.keepWithin());

            player.setPos(near.x, near.y, near.z);
            helper.runAfterDelay(2, () -> {
                DiscoveryRun kept = run(space, entry, spot, gone.seed() + 1);
                DiscoveryRun keptRun = kept.withState(SMALL.start(space, kept, entry, space.getRandom()));
                List<ServerSubLevel> rocks = RockShowerDiscovery.rocks(space, keptRun);
                if (rocks.size() != 6) {
                    remove(space, rocks);
                    TestPlayers.remove(player);
                    helper.fail(rocks.size() + " rocks formed as the run started with a player near, not 6");
                }
                long ore = 0;
                for (ServerSubLevel ship : rocks) {
                    helper.assertTrue(RockShowerDiscovery.NAME.equals(ship.getName()), "a rock is named " + ship.getName());
                    for (BlockPos at : StationAssembly.blocksOf(space, ship)) {
                        BlockState state = space.getBlockState(at);
                        if (state.is(ModBlocks.ASTEROID_ORES)) {
                            ore++;
                        } else {
                            helper.assertTrue(state.is(ModBlocks.ASTEROID_SILICATE.get()), "a rock holds " + state);
                        }
                    }
                }
                helper.assertTrue(ore > 0, "no rock holds ore");
                long stray = BlockPos.betweenClosedStream(pos.offset(-20, -20, -20), pos.offset(20, 20, 20)).filter(at -> !space.getBlockState(at).isAir()).count();
                helper.assertTrue(stray == 0, stray + " blocks of the rocks stayed in the world");
                Vec3 shown = SMALL.where(space, keptRun, entry);
                Vec3 middle = middle(rocks);
                helper.assertTrue(shown.distanceTo(middle) < 1e-6, "the HUD's place is " + shown + ", not the rocks' middle " + middle);
                List<Vec3> starts = rocks.stream().map(RockBodies::position).toList();
                helper.runAfterDelay(40, () -> {
                    List<String> wrong = new ArrayList<>();
                    for (int i = 0; i < rocks.size(); i++) {
                        Vec3 moved = RockBodies.position(rocks.get(i)).subtract(starts.get(i));
                        double along = moved.dot(way);
                        double meant = SMALL.speed() * 2;
                        if (along < meant * 0.7 || along > meant * 1.3 || moved.subtract(way.scale(along)).length() > 1.0) {
                            wrong.add(String.format(Locale.ROOT, "%.2f along, %.2f aside", along, moved.subtract(way.scale(along)).length()));
                        }
                    }
                    SMALL.end(space, keptRun, entry);
                    long stayed = rocks.stream().filter(ship -> !ship.isRemoved() && DriftingRocks.NAME.equals(ship.getName())).count();
                    remove(space, rocks);
                    TestPlayers.remove(player);
                    helper.assertTrue(wrong.isEmpty(), "in 40 ticks at 2 blocks a second rocks went " + wrong);
                    helper.assertTrue(stayed == 6, stayed + " of 6 rocks stayed as drifting rocks with a player near");
                    helper.succeed();
                });
            });
        });
    }

    private static Vec3 middle(List<ServerSubLevel> ships) {
        Vec3 sum = Vec3.ZERO;
        for (ServerSubLevel ship : ships) {
            sum = sum.add(RockBodies.position(ship));
        }
        return sum.scale(1.0 / ships.size());
    }
}
