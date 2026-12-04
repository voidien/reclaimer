package com.voidreclaimer.gametest.world;

import com.voidreclaimer.Config;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.blackhole.BlackHoleField;
import com.voidreclaimer.blackhole.BlackHoles;
import com.voidreclaimer.dust.DustBend;
import com.voidreclaimer.dust.DustField;
import com.voidreclaimer.gametest.TestPlayers;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Dust clouds bend toward a black hole ({@link DustBend}): the server's dust field bends by the real black hole nearest spawn. */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class DustBendGameTests {
    private DustBendGameTests() {}

    private static final Vec3[] WAYS = {new Vec3(1, 0, 0), new Vec3(-1, 0, 0), new Vec3(0, 1, 0), new Vec3(0, -1, 0), new Vec3(0, 0, 1),
            new Vec3(0, 0, -1), new Vec3(1, 1, 1).normalize(), new Vec3(-1, 0.5, 1).normalize()};

    /**
     * Within the reach of a black hole the server's field ({@link DustField#of}) reads each place at the bend's point and gives the
     * unbent field's density there, thickened; at the reach and beyond it is the field as it always was. The black hole within four regions
     * of spawn with the most dust in its reach, so the densities are not all nothing. The pull test's batch, so the mass test never changes
     * a black hole under it.
     */
    @GameTest(template = "empty", batch = "black_hole_pull")
    public static void aBlackHoleBendsTheDustAroundIt(GameTestHelper helper) {
        ServerLevel space = TestPlayers.deepSpace(helper);
        DustField field = DustField.of(space);
        helper.assertTrue(field != null, "no dust field in deep space");
        DustField plain = field.withBend(DustBend.Source.NONE);
        BlackHoleField holes = BlackHoles.fieldOf(space);
        helper.assertTrue(holes != null, "no black hole field in deep space");
        BlackHoles.Hole hole = null;
        int most = -1;
        int spawnX = Math.floorDiv(Config.SPAWN_X.get(), Config.BLACK_HOLE_REGION.get());
        int spawnZ = Math.floorDiv(Config.SPAWN_Z.get(), Config.BLACK_HOLE_REGION.get());
        for (int x = spawnX - 4; x <= spawnX + 4; x++) {
            for (int z = spawnZ - 4; z <= spawnZ + 4; z++) {
                BlackHoleField.Spot spot = holes.in(x, z);
                if (spot == null) {
                    continue;
                }
                BlackHoles.Hole candidate = BlackHoles.of(space, spot);
                int dust = 0;
                for (Vec3 way : WAYS) {
                    for (int step = 0; step < 20; step++) {
                        Vec3 at = candidate.centre().add(way.scale(step / 20.0 * candidate.reach()));
                        dust += plain.sample(DustBend.read(new DustBend.Hole(candidate.centre(), candidate.reach()), at)).density() > 0.0 ? 1 : 0;
                    }
                }
                if (dust > most) {
                    most = dust;
                    hole = candidate;
                }
            }
        }
        helper.assertTrue(hole != null, "no black hole within four regions of spawn");
        Vec3 centre = hole.centre();
        double reach = hole.reach();
        DustBend.Hole bend = new DustBend.Hole(centre, reach);
        int bent = 0, dusty = 0;
        for (Vec3 way : WAYS) {
            for (int step = 0; step <= 26; step++) {
                if (step == 20) {
                    continue; // the reach itself, where rounding decides the side
                }
                double share = step / 20.0;
                Vec3 at = centre.add(way.scale(share * reach));
                Vec3 read = field.read(at);
                double density = field.sample(at).density();
                if (step > 20) {
                    helper.assertTrue(read.equals(at) && field.bendAt(at) == null, "bent beyond the reach, " + share + " of it out: " + read);
                    helper.assertTrue(density == plain.sample(at).density(), "the dust beyond the reach changed, " + share + " of it out");
                    continue;
                }
                helper.assertTrue(bend.equals(field.bendAt(at)), "the field's bend at " + share + " of the reach is " + field.bendAt(at)
                        + ", not the black hole " + bend);
                Vec3 expected = DustBend.read(bend, at);
                helper.assertTrue(read.distanceTo(expected) < 1.0E-9, "read at " + read + ", not the bend's " + expected);
                double thick = Mth.clamp(plain.sample(expected).density() * DustBend.thicken(bend, at), 0.0, 1.0);
                helper.assertTrue(Math.abs(density - thick) < 1.0E-12, "density " + density + " at " + share + " of the reach, not the bent "
                        + thick);
                bent += read.distanceTo(at) > 1.0 ? 1 : 0;
                dusty += density > 0.0 ? 1 : 0;
            }
        }
        helper.assertTrue(bent > WAYS.length * 10, "the field bent only " + bent + " places within the reach");
        helper.assertTrue(dusty > 0, "no dust within the reach of any black hole near spawn, so the bent densities went unchecked");
        VoidReclaimer.LOGGER.info("DUST BEND: {} of reach {} at {}: {} places bent, {} with dust", hole.kindId(), reach, centre, bent, dusty);
        helper.succeed();
    }
}
