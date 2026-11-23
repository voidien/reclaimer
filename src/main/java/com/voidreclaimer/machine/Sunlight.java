package com.voidreclaimer.machine;

import com.voidreclaimer.core.BackupCoreBlockEntity;
import com.voidreclaimer.ship.Ships;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** The sunlight a block at a position gets, shared by the Solar Panel, the Solar Trackers and the Backup Core's charging. On either side. */
public final class Sunlight {
    private Sunlight() {}

    /**
     * How much the sky's light is darkened in {@code level}, to take off its sky light: vanilla's number (the time of day, rain and
     * thunder), but in deep space the time of day alone. Vanilla's weather runs in deep space, where nothing shows it, so its rain
     * dims no sun there (the owner's answer of 2026-11-23, n1123h-space-rain-sun). Everything that runs on sunlight reads this.
     */
    public static int skyDarken(Level level) {
        return com.voidreclaimer.space.ModDimensions.isDeepSpace(level) ? SolarOutput.clearSkyDarken(level.getTimeOfDay(1.0F)) : level.getSkyDarken();
    }

    /**
     * The effective sky light above {@code pos}, 0 to 15 ({@link BackupCoreBlockEntity#skyLight}), or 0 when a ship's solid hull is
     * straight above a block in the world: a ship's blocks sit in its plot, so the world's light never sees their shade (the owner's
     * answer of 2026-11-08, "fix it"). A block aboard a ship reads its plot's light as it is.
     */
    public static int at(Level level, BlockPos pos) {
        int sky = BackupCoreBlockEntity.skyLight(level, pos);
        if (sky <= 0 || Ships.inPlots(level, pos)) {
            return sky;
        }
        return Ships.hullOverhead(level, new Vec3(pos.getX() + 0.5, pos.getY() + 1.0, pos.getZ() + 0.5)) ? 0 : sky;
    }
}
