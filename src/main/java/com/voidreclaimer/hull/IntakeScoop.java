package com.voidreclaimer.hull;

import com.voidreclaimer.dust.DustFluid;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;

/** How much an Intake scoops, and how it goes into a fluid tank: it needs no world, so it is tested without one. */
public final class IntakeScoop {
    /** A way longer than this between two looks, in blocks, is a jump or a portal and not flown. */
    static final double FARTHEST = 512;

    private IntakeScoop() {}

    /**
     * Dust scooped between two looks.
     *
     * @param moved    blocks moved, whichever way
     * @param ahead    how much of it was the way its mouth looks, negative when it flew the other way
     * @param density  the cloud's, 0 to 1
     * @param perBlock dust a block at full density
     */
    static float dust(double moved, double ahead, double density, double perBlock) {
        return ahead > 0 && moved <= FARTHEST ? (float) (ahead * density * perBlock) : 0f;
    }

    /** What went into a tank, and what of it was too little for a whole millibucket and waits for the next time. */
    public record Put(float in, float crumb) {
        private static final Put NONE = new Put(0f, 0f);
    }

    /**
     * Puts {@code dust} of {@code kind} into a fluid tank, with the {@code crumb} left from the time before. A tank takes whole millibuckets
     * only: less than one waits as the next crumb and counts as in, but only while the tank would take that kind.
     */
    public static Put fill(IFluidHandler tank, ResourceLocation kind, float dust, float crumb) {
        float all = dust + crumb;
        FluidStack stack = DustFluid.stack(kind, all);
        if (stack.isEmpty()) {
            FluidStack least = DustFluid.stack(kind, DustFluid.dust(1) * 1.5f);
            return tank.fill(least, IFluidHandler.FluidAction.SIMULATE) > 0 ? new Put(dust, all) : Put.NONE;
        }
        int filled = tank.fill(stack, IFluidHandler.FluidAction.EXECUTE);
        if (filled <= 0) {
            return Put.NONE;
        }
        float left = filled == stack.getAmount() ? all - DustFluid.dust(filled) : 0f;
        return new Put(Math.min(dust, DustFluid.dust(filled) + left), left);
    }
}
