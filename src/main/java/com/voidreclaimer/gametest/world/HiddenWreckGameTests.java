package com.voidreclaimer.gametest.world;

import com.voidreclaimer.Config;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.asteroid.AsteroidBody;
import com.voidreclaimer.asteroid.AsteroidChunkGenerator;
import com.voidreclaimer.asteroid.AsteroidField;
import com.voidreclaimer.asteroid.AsteroidHollows;
import com.voidreclaimer.gametest.TestPlayers;
import com.voidreclaimer.relic.RelicBeacons;
import com.voidreclaimer.relic.RelicField;
import com.voidreclaimer.relic.Relics;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** A wreck hidden in a hollow giant (hollow-hidden-wreck). */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class HiddenWreckGameTests {
    private static final int ROW = 40;

    private HiddenWreckGameTests() {}

    /** Whether some hollow giant in the cells round {@code near} has {@code at} carved out of it. */
    private static boolean inACavern(AsteroidField field, BlockPos near, BlockPos at) {
        int cx = Math.floorDiv(near.getX(), AsteroidField.CELL);
        int cy = Math.floorDiv(near.getY(), AsteroidField.CELL);
        int cz = Math.floorDiv(near.getZ(), AsteroidField.CELL);
        for (int dx = -1; dx <= 1; dx++) {
            for (int dy = -1; dy <= 1; dy++) {
                for (int dz = -1; dz <= 1; dz++) {
                    for (AsteroidBody body : field.bodiesIn(cx + dx, cy + dy, cz + dz)) {
                        AsteroidHollows.Hollow hollow = AsteroidHollows.of(body, Config.HOLLOW_SHARE.get());
                        if (hollow != null && hollow.carves(body, at.getX() + 0.5, at.getY() + 0.5, at.getZ() + 0.5)) {
                            return true;
                        }
                    }
                }
            }
        }
        return false;
    }

    /**
     * With every giant hollow, some regions' wrecks lie in a cavern: inside their region's margin, carved out of a hollow giant, with the
     * seed (so the design) they had in the open, and their beacon blinks where they now lie. With no giant hollow every wreck is in the open.
     */
    @GameTest(template = "empty", timeoutTicks = 100, batch = "hidden_wreck")
    public static void aWreckHidesInAHollowGiantAndItsBeaconFollows(GameTestHelper helper) {
        ServerLevel space = TestPlayers.deepSpace(helper);
        Vec3 spawn = new Vec3(Config.SPAWN_X.get() + 0.5, Config.SPAWN_Y.get(), Config.SPAWN_Z.get() + 0.5);
        AsteroidField asteroids = new AsteroidField(space.getSeed(), spawn, AsteroidChunkGenerator.SPAWN_CLEARANCE);
        double share = Config.HOLLOW_SHARE.get();
        try {
            Config.HOLLOW_SHARE.set(1.0);
            RelicField field = Relics.fieldOf(space);
            RelicField open = Relics.fieldOf(space).hidingIn(null);
            int hidden = 0;
            for (int rx = -60; rx <= 60; rx++) {
                RelicField.Spot spot = field.in(rx, ROW);
                RelicField.Spot plain = open.in(rx, ROW);
                if (spot == null || plain == null || spot.at().equals(plain.at())) {
                    continue;
                }
                hidden++;
                helper.assertTrue(spot.seed() == plain.seed() && spot.turns() == plain.turns(), "hiding changed region " + rx + "'s wreck");
                helper.assertTrue(field.regionOf(spot.at().getX()) == rx && field.regionOf(spot.at().getZ()) == ROW, "region " + rx + "'s wreck hid outside its region: " + spot.at());
                helper.assertTrue(inACavern(asteroids, plain.at(), spot.at()), "region " + rx + "'s wreck hid at " + spot.at() + ", not in a cavern");
                if (hidden == 1) {
                    helper.assertTrue(RelicBeacons.lit(space, spot.at()).contains(spot.at()), "no beacon where region " + rx + "'s hidden wreck lies");
                }
            }
            helper.assertTrue(hidden > 0, "no wreck hid in 121 regions with every giant hollow");
            Config.HOLLOW_SHARE.set(0.0);
            RelicField none = Relics.fieldOf(space);
            for (int rx = -60; rx <= 60; rx++) {
                RelicField.Spot spot = none.in(rx, ROW);
                RelicField.Spot plain = open.in(rx, ROW);
                helper.assertTrue(spot == null ? plain == null : spot.equals(plain), "region " + rx + "'s wreck hid with no hollow giant");
            }
        } finally {
            Config.HOLLOW_SHARE.set(share);
        }
        helper.succeed();
    }
}
