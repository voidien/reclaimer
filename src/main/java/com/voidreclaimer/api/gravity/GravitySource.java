package com.voidreclaimer.api.gravity;

import javax.annotation.Nullable;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;

/**
 * A block entity that makes a gravity field in deep space, as the Gravity Generator and the Dense Core do (the owner's answer of
 * 2026-11-10: addons may make fields). The field is the block's own: at its middle, turning and moving with the ship it is on. Everything
 * a generator's field does, an addon's does: it pulls what fields pull, holds bodies in its frame ({@code BodyHoldEvent}) and shows in
 * the debug overlay.
 *
 * <p>A source tells the mod when it comes and goes, on both sides, as a block entity's {@code onLoad}, {@code setRemoved} and
 * {@code onChunkUnloaded} do: {@link #add} when it is loaded, {@link #remove} when it is removed or its chunk unloads, and
 * {@link #changed} whenever what {@link #made} returns changes (the fields are worked out once and kept until then). Its {@link #made}
 * is read on the level's own thread and must not change the world.
 */
public interface GravitySource {
    /** The field it makes now, or null while it makes none: switched off, out of power. */
    @Nullable
    Made made();

    /**
     * A field as its block makes it, in the block's own coordinates.
     *
     * @param point    true for a field that pulls toward the block's middle from every side, a sphere; false for one that pulls
     *                 straight onto the face the block stands on
     * @param facing   the face the block stands on points this way: a plane field's up; not read for a point field
     * @param radius   a sphere's radius in blocks, up to 256; not read for a box
     * @param strength a share of normal gravity, from -1 to 1; a negative field pushes
     * @param sides    a box's width, height and depth, for a plane field only, or null for a sphere
     */
    record Made(boolean point, Direction facing, double radius, double strength, @Nullable Sides sides) {
        /** A sphere that pulls toward the block's middle. */
        public static Made point(double radius, double strength) {
            return new Made(true, Direction.UP, radius, strength, null);
        }

        /** A sphere that pulls straight onto the face the block stands on, on the side {@code facing} points to. */
        public static Made plane(Direction facing, double radius, double strength) {
            return new Made(false, facing, radius, strength, null);
        }

        /** A box that pulls straight onto the face the block stands on. */
        public static Made box(Direction facing, Sides sides, double strength) {
            return new Made(false, facing, 0.0, strength, sides);
        }
    }

    /** A box field's sides, in blocks, each up to 256: width and depth across the face its block stands on, height out of it. */
    record Sides(double width, double height, double depth) {}

    /** {@code source} came into its level: placed, or its chunk loaded. Only deep space keeps fields; elsewhere this does nothing. */
    static <T extends BlockEntity & GravitySource> void add(T source) {
        com.voidreclaimer.space.GravityFields.add(source);
    }

    /** {@code source} left: broken, or its chunk unloaded. */
    static <T extends BlockEntity & GravitySource> void remove(T source) {
        com.voidreclaimer.space.GravityFields.remove(source);
    }

    /** A source in {@code level} was switched or set anew: the fields are worked out again. */
    static void changed(@Nullable Level level) {
        com.voidreclaimer.space.GravityFields.changed(level);
    }
}
