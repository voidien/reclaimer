package com.voidreclaimer.machine;

import com.voidreclaimer.core.BackupCoreBlockEntity;
import com.voidreclaimer.ship.Ships;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** The sunlight a block at a position gets, shared by the Solar Panel, the Solar Trackers and the Backup Core's charging, and what a body or a Helper Drone charges by ({@link #litIn}). On either side. */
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

    /** The game's sky light at its brightest, under an open sky. */
    public static final int OPEN_SKY = 15;

    /** Ticks between a Solar Panel's or a Solar Tracker's looks at its light: a second. */
    public static final int LOOK_TICKS = 20;

    /**
     * Whether a Solar Panel or a Solar Tracker at {@code pos} looks at its light at game time {@code gameTime}: once in each
     * {@link #LOOK_TICKS}, at a tick of its own by where it stands, as Wired Plates step ({@code WirePower.stepsNow}), so the looks of a
     * field of them are spread over the second and not all made on one tick (2026-12-01, {@code sunlight-ray-to-build-top}).
     */
    public static boolean looksNow(long gameTime, BlockPos pos) {
        return Math.floorMod(gameTime + pos.getX() + pos.getY() + pos.getZ(), LOOK_TICKS) == 0;
    }

    /**
     * The sky light above {@code pos} as sunlight counts it, 0 to 15, before the time of day darkens it: the game's own, but one step
     * of shade is let off when nothing stands in the {@code sunShadeReach} blocks straight above (the owner's answer of 2026-11-26, row
     * n1126f-shaded-tracker-says-nothing). The game takes one step off the light of every block under a lone block at any height, so
     * a ring block ten blocks over a Solar Tracker cost it a tenth of its output, and Crushing Wheels that ask all of it stood still.
     * A wide cover far overhead takes more than one step in its middle and still shades what is under it, by one step less.
     */
    public static int lit(Level level, BlockPos pos) {
        return letOff(level.getBrightness(net.minecraft.world.level.LightLayer.SKY, pos.above()), coveredNear(level, pos));
    }

    /**
     * The same for something that stands in the cell {@code cell} itself, a body's eyes or a Helper Drone: the sky light of its own
     * cell, with the step let off unless something stands in the {@code sunShadeReach} blocks straight above it (the owner's answer
     * of 2026-11-27, row n1127d-body-charging-shade: one rule for all sunlight).
     */
    public static int litIn(Level level, BlockPos cell) {
        return letOff(level.getBrightness(net.minecraft.world.level.LightLayer.SKY, cell), coveredNear(level, cell));
    }

    /** {@code sky} with one step of shade let off unless something stands near above; an open sky and the dark stay as they are. Pure. */
    public static int letOff(int sky, boolean coveredNear) {
        return sky > 0 && sky < OPEN_SKY && !coveredNear ? sky + 1 : sky;
    }

    /** Whether a block that stops the sky's light stands in the {@code sunShadeReach} blocks straight above {@code pos}. */
    public static boolean coveredNear(Level level, BlockPos pos) {
        int reach = com.voidreclaimer.Config.SUN_SHADE_REACH.get();
        BlockPos.MutableBlockPos up = pos.mutable();
        for (int i = 0; i < reach && up.getY() < level.getMaxBuildHeight(); i++) {
            up.move(net.minecraft.core.Direction.UP);
            if (!level.getBlockState(up).propagatesSkylightDown(level, up)) {
                return true;
            }
        }
        return false;
    }

    /** Whether something takes part of the sky's light from {@code pos}, though not all of it: what a tracker's "shaded" line says. */
    public static boolean shaded(Level level, BlockPos pos) {
        int lit = lit(level, pos);
        return lit > 0 && lit < OPEN_SKY;
    }

    /**
     * Adds the "Shaded" line to the goggle lines of a block at {@code pos} that runs on sunlight, when something takes part of its
     * light: the Solar Trackers, the Solar Panel, the Greenhouse and the Backup Core all say it in the same words (the owner's answer of
     * 2026-11-26, row n1126h-shade-rule-for-all-sunlight). Read where the lines are made, on either side: both know the light.
     */
    public static void sayShaded(java.util.List<net.minecraft.network.chat.Component> lines, Level level, BlockPos pos) {
        if (level != null && shaded(level, pos)) {
            MachineGoggles.say(lines, net.minecraft.ChatFormatting.GOLD, SHADED_KEY);
        }
    }

    /** The lang key of the "Shaded" line, after {@code goggles.void_reclaimer.}. */
    public static final String SHADED_KEY = "shaded";

    /**
     * The effective sky light above {@code pos}, 0 to 15 ({@link #lit} less {@link #skyDarken}), or 0 when a ship's solid hull is
     * straight above a block in the world: a ship's blocks sit in its plot, so the world's light never sees their shade (the owner's
     * answer of 2026-11-08, "fix it"). A block aboard a ship reads its plot's light as it is.
     */
    public static int at(Level level, BlockPos pos) {
        int sky = Math.max(0, lit(level, pos) - skyDarken(level));
        if (sky <= 0 || Ships.inPlots(level, pos)) {
            return sky;
        }
        return Ships.hullOverhead(level, new Vec3(pos.getX() + 0.5, pos.getY() + 1.0, pos.getZ() + 0.5)) ? 0 : sky;
    }
}
