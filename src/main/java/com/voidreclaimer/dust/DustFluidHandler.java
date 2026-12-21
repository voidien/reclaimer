package com.voidreclaimer.dust;

import com.voidreclaimer.api.dust.DustSource;
import com.voidreclaimer.api.dust.DustView;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;

/**
 * A dust store seen as fluid (the owner's answers of 2026-12-21, rows {@code n1221c-*}): each kind it holds is a tank of
 * {@code void_reclaimer:dust} carrying that kind, and one more empty tank shows there is room for another kind; every tank holds up to the
 * store's capacity of a kind. The store keeps saving dust: this only reads and changes it, {@link DustFluid#MB_PER_DUST} millibuckets a dust.
 * A store that only gives (a Matter Extractor) is not {@code fillable}.
 */
public final class DustFluidHandler implements IFluidHandler {
    private final DustSource source;
    private final float capacity;
    private final boolean fillable;

    public DustFluidHandler(DustSource source, float capacity, boolean fillable) {
        this.source = source;
        this.capacity = capacity;
        this.fillable = fillable;
    }

    private List<ResourceLocation> kinds() {
        List<ResourceLocation> kinds = new ArrayList<>();
        source.held().amounts().forEach((kind, amount) -> {
            if (DustFluid.millibuckets(amount) > 0) {
                kinds.add(kind);
            }
        });
        return kinds;
    }

    @Override
    public int getTanks() {
        return kinds().size() + 1;
    }

    @Override
    public FluidStack getFluidInTank(int tank) {
        List<ResourceLocation> kinds = kinds();
        if (tank < 0 || tank >= kinds.size()) {
            return FluidStack.EMPTY;
        }
        ResourceLocation kind = kinds.get(tank);
        return DustFluid.stack(kind, source.held().get(kind));
    }

    @Override
    public int getTankCapacity(int tank) {
        return DustFluid.millibuckets(capacity);
    }

    @Override
    public boolean isFluidValid(int tank, FluidStack stack) {
        return fillable && DustFluid.kindOf(stack).isPresent();
    }

    @Override
    public int fill(FluidStack resource, FluidAction action) {
        if (!fillable) {
            return 0;
        }
        ResourceLocation kind = DustFluid.kindOf(resource).orElse(null);
        if (kind == null) {
            return 0;
        }
        int room = DustFluid.millibuckets(capacity - source.held().get(kind));
        int mb = Math.min(resource.getAmount(), room);
        if (mb <= 0 || !source.give(Map.of(kind, DustFluid.dust(mb)), action.simulate())) {
            return 0;
        }
        return mb;
    }

    @Override
    public FluidStack drain(FluidStack resource, FluidAction action) {
        ResourceLocation kind = DustFluid.kindOf(resource).orElse(null);
        return kind == null ? FluidStack.EMPTY : drain(kind, resource.getAmount(), action);
    }

    /** Drains the kind it holds most of. */
    @Override
    public FluidStack drain(int maxDrain, FluidAction action) {
        DustView held = source.held();
        ResourceLocation most = null;
        for (ResourceLocation kind : kinds()) {
            if (most == null || held.get(kind) > held.get(most)) {
                most = kind;
            }
        }
        return most == null ? FluidStack.EMPTY : drain(most, maxDrain, action);
    }

    private FluidStack drain(ResourceLocation kind, int maxDrain, FluidAction action) {
        int mb = Math.min(maxDrain, DustFluid.millibuckets(source.held().get(kind)));
        if (mb <= 0 || !source.take(Map.of(kind, DustFluid.dust(mb)), action.simulate())) {
            return FluidStack.EMPTY;
        }
        return DustFluid.stack(kind, DustFluid.dust(mb));
    }
}
