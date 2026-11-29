package com.voidreclaimer.gametest;

import com.voidreclaimer.Config;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.api.blackhole.VesselStanding;
import com.voidreclaimer.blackhole.BlackHoles;
import com.voidreclaimer.registry.ModBlocks;
import com.voidreclaimer.ship.HelmBlockEntity;
import com.voidreclaimer.ship.Ships;
import com.voidreclaimer.space.OrbitReadout;
import com.voidreclaimer.space.OrbitRules;
import com.voidreclaimer.station.StationAnchorBlockEntity;
import com.voidreclaimer.station.StationAssembly;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import org.joml.Quaterniond;

/** What a Helm's goggles say of its vessel's standing round a black hole (black holes Phase 5, bh5-helm-goggles-standing). */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class HelmStandingGameTests {
    private HelmStandingGameTests() {}

    /**
     * A station its charged Anchor holds 8 edge radii out from the black hole nearest spawn: its Helm's goggles say it is held, how many
     * blocks out it is and in which band, on the server, and the update tag a client reads them from carries the same. A pilot seated at
     * it is sent the same standing in the Helm's readout, with the farthest pass where it is and the inner band's side
     * (bh5-orbit-readout-sync).
     */
    @GameTest(template = "empty", timeoutTicks = 300, batch = "helm_standing")
    public static void aHeldStationsHelmSaysItIsHeldAndHowFarOut(GameTestHelper helper) {
        ServerLevel space = TestPlayers.deepSpace(helper);
        BlackHoles.Hole hole = BlackHoles.nearest(space, new Vec3(Config.SPAWN_X.get() + 0.5, Config.SPAWN_Y.get(), Config.SPAWN_Z.get() + 0.5), 3);
        helper.assertTrue(hole != null, "no black hole within three regions of spawn");
        BlockPos pos = BlockPos.containing(hole.centre().add(0, 0, 8 * hole.edge()));
        NaniteGameTests.inEntityTickingArea(helper, space, pos, 2, () -> {
            HeldDecks.Deck deck = HeldDecks.build(space, pos, 2, new Quaterniond(), (level, top) -> {
                level.setBlock(top, ModBlocks.STATION_ANCHOR.get().defaultBlockState(), 3);
                level.setBlock(top.east(2), ModBlocks.HELM.get().defaultBlockState(), 3);
            });
            helper.runAfterDelay(20, () -> {
                StationAnchorBlockEntity anchor = null;
                HelmBlockEntity helm = null;
                for (BlockPos at : Ships.blocksOf(space, deck.ship())) {
                    if (space.getBlockEntity(at) instanceof StationAnchorBlockEntity found) {
                        anchor = found;
                    } else if (space.getBlockEntity(at) instanceof HelmBlockEntity found) {
                        helm = found;
                    }
                }
                if (anchor == null || helm == null) {
                    deck.remove(space);
                    helper.fail("no Station Anchor and Helm aboard the deck: " + anchor + ", " + helm);
                    return;
                }
                StationAssembly.mark(deck.ship(), anchor);
                anchor.energy().receiveEnergy(anchor.energyCapacity(), false);
                HelmBlockEntity seated = helm;
                Vec3 chair = deck.ship().logicalPose().transformPosition(Vec3.atBottomCenterOf(helm.getBlockPos()));
                ServerPlayer pilot = TestPlayers.survivalInDeepSpace(helper, chair.x, chair.y + 1, chair.z);
                if (!helm.seat(pilot)) {
                    deck.remove(space);
                    helper.fail("the pilot could not sit at the Helm at " + helm.getBlockPos() + " (player at " + pilot.position() + ")");
                    return;
                }
                boolean[] once = new boolean[1];
                // Past orbitEnterSeconds of looks: the station has been judged, and held, for a while.
                helper.runAfterDelay(70, () -> {
                    // Scheduled from inside a scheduled step, a step can be run twice (the gametest skill, "Writing GameTests"): once is enough.
                    if (once[0]) {
                        return;
                    }
                    once[0] = true;
                    try {
                        var middle = deck.ship().logicalPose().position();
                        double out = new Vec3(middle.x(), middle.y(), middle.z()).distanceTo(hole.centre());
                        String band = OrbitRules.band(out, hole.edge(), hole.innerBand(), hole.workingBand(), hole.reach()).name().toLowerCase(Locale.ROOT);
                        List<Component> lines = new ArrayList<>();
                        seated.addMachineLines(lines);
                        CompoundTag told = seated.getUpdateTag(space.registryAccess()).getCompound("goggles");
                        String seen = String.format(Locale.ROOT, "%.1f blocks out (%s band); the goggles say %s; the tag carries %s, %d b, %s", out, band,
                                lines.stream().map(Component::getString).toList(), told.getString("standing"), told.getInt("hole_distance"), told.getString("band"));
                        VoidReclaimer.LOGGER.info("HELM goggles standing: {}", seen);
                        boolean said = lines.stream().anyMatch(one -> one.getContents() instanceof TranslatableContents words
                                && words.getKey().equals("goggles.void_reclaimer.helm.held") && words.getArgs().length == 2
                                && words.getArgs()[0] instanceof Integer b && Math.abs(b - out) <= 1.0
                                && words.getArgs()[1] instanceof Component where && where.getContents() instanceof TranslatableContents bandWords
                                && bandWords.getKey().equals("goggles.void_reclaimer.helm.band." + band));
                        helper.assertTrue(said, "the Helm of a held station does not say it is held, how far out and in which band: " + seen);
                        helper.assertTrue(told.getString("standing").equals("held") && Math.abs(told.getInt("hole_distance") - out) <= 1.0
                                && told.getString("band").equals(band), "the update tag does not carry the standing a client shows: " + seen);
                        OrbitReadout orbit = seated.readout().orbit();
                        String flown = orbit == null ? "no orbit readout" : String.format(Locale.ROOT, "%s, closest %.2f r, farthest %.2f r, lap %.1f s,"
                                + " inner band %.2f r, bound %s", orbit.standing(), orbit.periapsis(), orbit.apoapsis(), orbit.lap(), orbit.innerBand(), orbit.bound());
                        VoidReclaimer.LOGGER.info("HELM readout orbit: {} ({})", flown, seen);
                        // Held still, it would fall straight in were it let go: its farthest pass is where it is.
                        helper.assertTrue(orbit != null && orbit.standing() == VesselStanding.Standing.HELD && Math.abs(orbit.apoapsis() - out / hole.edge()) <= 0.2
                                && Math.abs(orbit.innerBand() - hole.innerBand() / hole.edge()) < 1e-3,
                                "the seated pilot is not sent the held station's standing and passes: " + flown + " (" + seen + ")");
                        helper.succeed();
                    } finally {
                        deck.remove(space);
                    }
                });
            });
        });
    }
}
