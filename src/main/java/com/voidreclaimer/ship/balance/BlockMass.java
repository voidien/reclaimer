package com.voidreclaimer.ship.balance;

import dev.ryanhcode.sable.physics.config.block_properties.PhysicsBlockPropertyHelper;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.EmptyBlockGetter;
import net.minecraft.world.level.block.state.BlockState;

/**
 * What one block weighs to Sable's physics, for the advanced tooltip's mass line ({@code client/MassTooltips}; docs/design/ui.md, "The
 * balance view"). Read through Sable's public {@code PhysicsBlockPropertyHelper.getMass}, the same call the hull tests weigh blocks by,
 * for the block's default state in an empty world, so the line never depends on what lies at some place in the world. Its unit is the
 * mass tracker's, the "kg" of the ship readouts.
 */
public final class BlockMass {
    private BlockMass() {}

    /** The mass Sable gives {@code state}, on its own in an empty world. */
    public static double of(BlockState state) {
        return PhysicsBlockPropertyHelper.getMass(EmptyBlockGetter.INSTANCE, BlockPos.ZERO, state);
    }

    /**
     * The number as the tooltip shows it: 2 decimals under 10, 1 under 100, none from 100 up, trailing zeros dropped ({@code 0.5},
     * {@code 2.25}, {@code 12.5}, {@code 1000}); none for a mass that is not a number, infinite or below zero.
     */
    public static Optional<String> format(double mass) {
        if (!Double.isFinite(mass) || mass < 0) {
            return Optional.empty();
        }
        int places = mass < 10 ? 2 : mass < 100 ? 1 : 0;
        BigDecimal rounded = BigDecimal.valueOf(mass).setScale(places, RoundingMode.HALF_UP).stripTrailingZeros();
        return Optional.of(rounded.signum() == 0 ? "0" : rounded.toPlainString());
    }
}
