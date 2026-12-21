package com.voidreclaimer.machine;

import com.google.common.collect.MapMaker;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

/**
 * What one of our fluids poured into the world does to whatever is in it, each tick (the owner's answer of 2026-12-21, n1221h-fluid-touch):
 * Liquid Silicon burns as lava does, Coolant Fluid slows and chills as powder snow does but chills at half its pace, Bio-Nutrient Slurry
 * slows as honey does. A fluid block calls it from {@code entityInside}, once for each of its blocks the entity is in; a touch acts once a
 * tick however many of those there are.
 */
@FunctionalInterface
public interface FluidTouch {
    /** Does nothing: water, the gases and Nebulite Propellant (which burns away by fire, not by touch). */
    FluidTouch NONE = (state, level, pos, entity) -> {};

    /** Liquid Silicon: as lava, it sets the entity on fire and hurts it (vanilla's own lava hurt; nothing fireproof is harmed). */
    FluidTouch BURNS = (state, level, pos, entity) -> {
        if (!level.isClientSide && Once.thisTick(entity)) {
            entity.lavaHurt();
        }
    };

    /** How much of its speed something in Coolant Fluid keeps each tick. */
    double COOLANT_KEEPS = 0.8;

    /** How much of its speed something in Bio-Nutrient Slurry keeps each tick: honey's 0.4. */
    double SLURRY_KEEPS = 0.4;

    /** Coolant Fluid: slows ({@link #COOLANT_KEEPS}) and chills at half powder snow's pace ({@link #frozenAfter}). */
    FluidTouch CHILLS = (state, level, pos, entity) -> {
        if (!Once.thisTick(entity)) {
            return;
        }
        entity.setDeltaMovement(entity.getDeltaMovement().scale(COOLANT_KEEPS));
        if (!level.isClientSide && entity instanceof LivingEntity living && living.canFreeze()) {
            living.setTicksFrozen(frozenAfter(living.getTicksFrozen(), living.getTicksRequiredToFreeze(), living.tickCount));
        }
    };

    /** Bio-Nutrient Slurry: slows as honey does ({@link #SLURRY_KEEPS}). */
    FluidTouch SLOWS = (state, level, pos, entity) -> {
        if (Once.thisTick(entity)) {
            entity.setDeltaMovement(entity.getDeltaMovement().scale(SLURRY_KEEPS));
        }
    };

    void touch(BlockState state, Level level, BlockPos pos, Entity entity);

    /**
     * The frozen ticks after a tick in Coolant Fluid, from {@code now}: powder snow adds one a tick up to {@code required}; coolant adds
     * one every other tick. Vanilla takes two a tick away from anything not in powder snow, before or after this in the same tick, so
     * this adds those two back and lets the count stand two past {@code required}, where that taking leaves it fully frozen.
     */
    static int frozenAfter(int now, int required, int tick) {
        return Math.min(required + 2, now + 2 + (tick % 2 == 0 ? 1 : 0));
    }

    /** Which entities a touch has acted on this tick, on each side apart. */
    final class Once {
        /**
         * Side: both. Keyed by identity (a singleplayer host's client and server copies of one entity are equal by id, and each ticks on
         * its own) and weakly, so a gone entity drops out; concurrent, as both threads ask.
         */
        private static final Map<Entity, Integer> LAST = new MapMaker().weakKeys().makeMap();

        private Once() {}

        /** True the first time it is asked for {@code entity} in a tick of its own. */
        static boolean thisTick(Entity entity) {
            Integer last = LAST.put(entity, entity.tickCount);
            return last == null || last != entity.tickCount;
        }
    }
}
