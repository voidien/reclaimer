package com.voidreclaimer.gametest.world;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.api.discovery.Discovery;
import com.voidreclaimer.api.discovery.DiscoveryRun;
import com.voidreclaimer.asteroid.DriftingRocks;
import com.voidreclaimer.discovery.DiscoveryTicker;
import com.voidreclaimer.discovery.comet.CometDiscovery;
import com.voidreclaimer.discovery.comet.CometHead;
import com.voidreclaimer.discovery.comet.CometPath;
import com.voidreclaimer.gametest.TestAreas;
import com.voidreclaimer.gametest.TestPlayers;
import com.voidreclaimer.station.StationAssembly;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import dev.ryanhcode.sable.sublevel.storage.SubLevelRemovalReason;
import java.util.List;
import java.util.Locale;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import org.joml.Vector3d;
import org.joml.Vector3dc;

/**
 * A comet's head (exploration phase, comet-head), with the built-in {@code void_reclaimer:comet} entry (the GameTest pack's copy comes only
 * by command). Each test makes its own run, outside the clock, whose path passes through its spot now, and calls the type itself.
 */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class CometHeadGameTests {
    private static final ResourceLocation COMET = VoidReclaimer.id("comet");

    private CometHeadGameTests() {}

    private static Discovery entry(ServerLevel space) {
        return DiscoveryTicker.registry(space).getOptional(COMET).orElseThrow(() -> new IllegalStateException("no built-in comet entry"));
    }

    private static void remove(ServerLevel space, ServerSubLevel ship) {
        if (ship != null && !ship.isRemoved()) {
            SubLevelContainer.getContainer(space).removeSubLevel(ship, SubLevelRemovalReason.REMOVED);
        }
    }

    /** A run of the comet, with {@code seed}, started now, whose path is at {@code where} now. */
    private static DiscoveryRun runThrough(ServerLevel space, Discovery entry, Vec3 where, long seed) {
        CometDiscovery comet = (CometDiscovery) entry.settings();
        long now = space.getGameTime();
        DiscoveryRun probe = new DiscoveryRun(COMET, now, now + entry.durationSeconds() * 20L, Vec3.ZERO, seed, new CompoundTag());
        Vec3 offset = comet.path(probe, entry).at(now);
        return new DiscoveryRun(COMET, now, now + entry.durationSeconds() * 20L, where.subtract(offset), seed, new CompoundTag());
    }

    /**
     * No head while the only player is past the comet's approach of its point now, and the HUD's place is that point; one within it forms
     * the head there, a Sable body of packed and blue ice named as a comet's head, which moves along the path's way at about its speed.
     */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aHeadFormsOnlyNearAPlayerAndFliesThePath(GameTestHelper helper) {
        ServerLevel space = TestPlayers.deepSpace(helper);
        BlockPos pos = new BlockPos(1_557_000, 230, 0);
        TestAreas.inEntityTickingArea(helper, space, pos, 10, () -> {
            Discovery entry = entry(space);
            CometDiscovery comet = (CometDiscovery) entry.settings();
            Vec3 middle = Vec3.atCenterOf(pos);
            DiscoveryRun run = runThrough(space, entry, middle, 4242L);
            CometPath path = comet.path(run, entry);
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, middle.x, middle.y, middle.z + comet.approach() + 30);
            comet.second(space, run, entry);
            ServerSubLevel none = CometDiscovery.head(space, run);
            if (none != null || run.state().hasUUID("head")) {
                remove(space, none);
                TestPlayers.remove(player);
                helper.fail("a head formed with the only player " + (comet.approach() + 30) + " blocks off");
            }
            Vec3 shown = comet.where(space, run, entry);
            helper.assertTrue(shown.distanceTo(path.at(space.getGameTime())) < 1e-6, "with no head the HUD's place is " + shown + ", not the path's");
            helper.assertTrue(path.at(space.getGameTime()).distanceTo(middle) < 1e-6, "the test's path is not at its spot now");

            player.setPos(middle.x, middle.y, middle.z + comet.approach() - 30);
            comet.second(space, run, entry);
            ServerSubLevel ship = CometDiscovery.head(space, run);
            if (ship == null) {
                TestPlayers.remove(player);
                helper.fail("no head formed with a player " + (comet.approach() - 30) + " blocks off");
            }
            int expected = CometHead.blob(comet.radius(), run.seed()).size();
            List<BlockPos> blocks = StationAssembly.blocksOf(space, ship);
            long ice = blocks.stream().filter(at -> space.getBlockState(at).is(Blocks.PACKED_ICE) || space.getBlockState(at).is(Blocks.BLUE_ICE)).count();
            long left = BlockPos.betweenClosedStream(pos.offset(-6, -6, -6), pos.offset(6, 6, 6)).filter(at -> !space.getBlockState(at).isAir()).count();
            Vector3dc start = new Vector3d(ship.logicalPose().position());
            Vec3 shownHead = comet.where(space, run, entry);
            helper.assertTrue(CometDiscovery.NAME.equals(ship.getName()), "the head is named " + ship.getName());
            helper.assertTrue(blocks.size() == expected && ice == expected, "the head has " + blocks.size() + " blocks, " + ice + " of ice, not " + expected);
            helper.assertTrue(left == 0, left + " blocks of the head stayed in the world");
            helper.assertTrue(new Vec3(start.x(), start.y(), start.z()).distanceTo(middle) < 2.5, "the head formed at " + start + ", not at " + middle);
            helper.assertTrue(shownHead.distanceTo(new Vec3(start.x(), start.y(), start.z())) < 1e-6, "with a head the HUD's place is " + shownHead);
            comet.second(space, run, entry);
            helper.assertTrue(CometDiscovery.head(space, run) == ship, "a second second made another head");
            helper.runAfterDelay(40, () -> {
                Vector3dc now = ship.logicalPose().position();
                Vec3 moved = new Vec3(now.x() - start.x(), now.y() - start.y(), now.z() - start.z());
                Vec3 meant = path.velocity().scale(40);
                Vec3 shownLater = comet.where(space, run, entry);
                boolean follows = shownLater.distanceTo(new Vec3(now.x(), now.y(), now.z())) < 1e-6;
                remove(space, ship);
                TestPlayers.remove(player);
                double along = moved.dot(meant.normalize());
                double aside = moved.subtract(meant.normalize().scale(along)).length();
                helper.assertTrue(along > meant.length() * 0.75 && along < meant.length() * 1.25 && aside < 1.5, String.format(Locale.ROOT,
                        "in 40 ticks the head went %.2f along the path and %.2f aside, not %.2f along", along, aside, meant.length()));
                helper.assertTrue(follows, "40 ticks on the HUD's place is " + shownLater + ", not the head's " + now);
                helper.succeed();
            });
        });
    }

    /** When its time is over a head with nobody within its keep is removed; one with a player near stays, as a drifting rock. */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void anEndedCometsHeadGoesWithNobodyNearAndStaysWithAPlayer(GameTestHelper helper) {
        ServerLevel space = TestPlayers.deepSpace(helper);
        BlockPos pos = new BlockPos(1_558_000, 230, 0);
        TestAreas.inEntityTickingArea(helper, space, pos, 10, () -> {
            Discovery entry = entry(space);
            CometDiscovery comet = (CometDiscovery) entry.settings();
            Vec3 middle = Vec3.atCenterOf(pos);
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, middle.x, middle.y, middle.z + 100);
            DiscoveryRun alone = runThrough(space, entry, middle, 77L);
            comet.second(space, alone, entry);
            ServerSubLevel gone = CometDiscovery.head(space, alone);
            if (gone == null) {
                TestPlayers.remove(player);
                helper.fail("no head formed for the first run");
            }
            player.setPos(middle.x, middle.y, middle.z + comet.keepWithin() + 40);
            comet.end(space, alone, entry);
            boolean removed = gone.isRemoved() && CometDiscovery.head(space, alone) == null;
            remove(space, gone);

            player.setPos(middle.x, middle.y, middle.z + 100);
            helper.runAfterDelay(2, () -> {
                DiscoveryRun kept = runThrough(space, entry, middle, 78L);
                comet.second(space, kept, entry);
                ServerSubLevel stays = CometDiscovery.head(space, kept);
                if (stays == null) {
                    TestPlayers.remove(player);
                    helper.fail("no head formed for the second run");
                }
                player.setPos(middle.x, middle.y, middle.z + comet.keepWithin() - 20);
                comet.end(space, kept, entry);
                boolean still = !stays.isRemoved();
                String name = stays.getName();
                remove(space, stays);
                TestPlayers.remove(player);
                helper.assertTrue(removed, "the head of a comet whose time was over stayed with nobody within " + comet.keepWithin());
                helper.assertTrue(still, "the head was removed with a player " + (comet.keepWithin() - 20) + " blocks off");
                helper.assertTrue(DriftingRocks.NAME.equals(name), "the head left behind is named " + name + ", not a drifting rock");
                helper.succeed();
            });
        });
    }
}
