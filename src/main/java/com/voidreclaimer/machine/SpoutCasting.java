package com.voidreclaimer.machine;

import com.simibubi.create.api.behaviour.spouting.BlockSpoutingBehaviour;
import com.simibubi.create.content.fluids.spout.SpoutBlockEntity;
import com.simibubi.create.content.kinetics.belt.behaviour.TransportedItemStackHandlerBehaviour;
import com.simibubi.create.content.kinetics.belt.behaviour.TransportedItemStackHandlerBehaviour.TransportedResult;
import com.simibubi.create.content.kinetics.belt.transport.TransportedItemStack;
import com.simibubi.create.content.logistics.depot.DepotBehaviour;
import com.simibubi.create.content.logistics.depot.DepotBlockEntity;
import com.voidreclaimer.Config;
import com.voidreclaimer.registry.ModFluids;
import com.voidreclaimer.registry.ModMaterials;
import com.voidreclaimer.registry.ModTags;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.fluids.FluidStack;

/**
 * Spout casting: a Spout of Liquid Silicon over a Depot that holds a Wafer Mould ({@code #void_reclaimer:wafer_moulds}) casts a Quartz
 * Wafer. The mould stays on the Depot, never used up, and the wafer comes out of the Depot as any result of a Create machine does, for a
 * hand, a funnel or an arm to take (the owner's answer of 2026-11-26, n1126a-spout-casts-on-empty: it cast on any empty Depot, and the
 * moment a payload was lifted off one the Spout's Liquid Silicon was gone). An empty Depot casts nothing, so a Spout keeps its fluid until
 * something lies under it. Create's own spouts only fill an item that is already there; with any other item on the Depot this does
 * nothing, so normal spout filling and Sequenced Assembly are untouched. One wafer waits at a time: the next cast comes when it is taken.
 */
public final class SpoutCasting implements BlockSpoutingBehaviour {
    @Override
    public int fillBlock(Level level, BlockPos pos, SpoutBlockEntity spout, FluidStack available, boolean simulate) {
        int amount = Config.CASTING_AMOUNT.get();
        if (!Config.isEnabled("spoutCasting") || !available.is(ModFluids.LIQUID_SILICON.source().get()) || available.getAmount() < amount) {
            return 0;
        }
        if (!(level.getBlockEntity(pos) instanceof DepotBlockEntity depot)) {
            return 0;
        }
        DepotBehaviour behaviour = depot.getBehaviour(DepotBehaviour.TYPE);
        if (behaviour == null || !behaviour.getHeldItemStack().is(ModTags.WAFER_MOULDS) || !behaviour.isOutputEmpty()) {
            return 0;
        }
        TransportedItemStackHandlerBehaviour handler = depot.getBehaviour(TransportedItemStackHandlerBehaviour.TYPE);
        if (handler == null) {
            return 0;
        }
        if (!simulate) {
            // The wafer is an output and the mould is left held, as a Deployer leaves the rest of a stack held.
            handler.handleProcessingOnAllItems(held -> held.stack.is(ModTags.WAFER_MOULDS)
                    ? TransportedResult.convertToAndLeaveHeld(List.of(new TransportedItemStack(new ItemStack(ModMaterials.QUARTZ_WAFER.get()))), held)
                    : TransportedResult.doNothing());
        }
        return amount;
    }
}
