package com.voidreclaimer.monolith;

import com.voidreclaimer.Config;
import com.voidreclaimer.api.VoidReclaimerRegistries;
import com.voidreclaimer.api.monolith.HouseDesign;
import com.voidreclaimer.weather.DebrisRock;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.Vec3;

/**
 * The debris belt over a village: now and then a rock falls on a house, and the villagers mend it ({@link VillageBuilder}). The Climate Shield will
 * end this. It only happens where entities tick, which is to say where somebody can see it.
 */
public final class VillageRocks {
    private static final double FALL_FROM = 48.0;
    /** Blocks a tick: quick enough to be gone before anyone can do anything about it, slow enough to be seen coming. */
    private static final double FALL_SPEED = 1.2;
    private static final double SECONDS_A_DAY = 1200.0;

    private VillageRocks() {}

    /** One second of the belt over {@code monolith}'s village. */
    public static void second(ServerLevel level, MonolithBlockEntity monolith) {
        if (!com.voidreclaimer.earth.ClimateShield.isUp(level) && level.getRandom().nextDouble() < Config.MONOLITH_ROCKS_A_DAY.get() / SECONDS_A_DAY) {
            strike(level, monolith);
        }
    }

    /** A rock on a house of this village, if there is one in sight. Returns whether one fell. */
    public static boolean strike(ServerLevel level, MonolithBlockEntity monolith) {
        List<Village.House> houses = monolith.village().houses().stream().filter(Village.House::finished).toList();
        if (houses.isEmpty()) {
            return false;
        }
        Village.House house = houses.get(level.getRandom().nextInt(houses.size()));
        HouseDesign design = level.registryAccess().registryOrThrow(VoidReclaimerRegistries.HOUSE_DESIGN).get(house.design());
        if (design == null) {
            return false;
        }
        BlockPos roof = house.corner().offset(design.width() / 2, design.layers().size(), design.depth() / 2);
        if (!level.isPositionEntityTicking(roof)) {
            return false;
        }
        Vec3 target = Vec3.atCenterOf(roof);
        DebrisRock.fall(level, target.add(0.0, FALL_FROM, 0.0), new Vec3(0.0, -FALL_SPEED, 0.0));
        return true;
    }
}
