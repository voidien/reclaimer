package com.voidreclaimer.shield;

import com.simibubi.create.content.kinetics.base.KineticBlockEntity;
import com.voidreclaimer.Config;
import com.voidreclaimer.api.event.PylonChargedEvent;
import com.voidreclaimer.api.monolith.MonolithShape;
import com.voidreclaimer.earth.Sectors;
import com.voidreclaimer.machine.MachineMath;
import com.voidreclaimer.monolith.MonolithList;
import com.voidreclaimer.monolith.Monoliths;
import com.voidreclaimer.monolith.Raised;
import com.voidreclaimer.registry.ModBlockEntities;
import com.voidreclaimer.registry.ModTags;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.fluids.capability.templates.FluidTank;
import net.neoforged.neoforge.items.IItemHandler;

/**
 * A pylon of the Climate Shield: a ghost until its shape is filled, then it takes its Shield Cells and Bio-Nutrient Slurry, then a shaft charges it.
 * A Quantum Receiver is the way to turn it, for what it asks in stress. The charge waits if the shaft stops. Once all four are full, a right-click
 * on a pylon or the button on a Monolith's screen raises the Shield.
 */
public class PylonBlockEntity extends KineticBlockEntity implements Raised {
    private static final String RAISED = "raised";
    private static final String CELLS = "cells";
    private static final String CHARGE = "charge";
    private static final String SLURRY = "slurry";
    private static final int LOOK_TICKS = 20;

    private final IItemHandler input = new CellInput();
    private final FluidTank slurry = new FluidTank(Config.PYLON_SLURRY.getDefault(), stack -> stack.is(ModTags.SPIRE_SLURRY)) {
        @Override
        protected void onContentsChanged() {
            setChanged();
        }
    };
    private boolean raised;
    private int cells;
    private float charge;

    public PylonBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.SHIELD_PYLON.get(), pos, state);
    }

    @Override
    public boolean raised() {
        return raised;
    }

    @Override
    public ResourceKey<MonolithShape> shapeKey() {
        return Pylons.SHAPE;
    }

    /** Where Shield Cells go in: any cell a raised pylon still wants, and nothing else, and nothing comes out. */
    public IItemHandler input() {
        return input;
    }

    /** Bio-Nutrient Slurry going in. A pylon needs a full tank before it can charge. */
    public FluidTank slurry() {
        // The size is a config value, which isn't loaded when the block entity is built.
        slurry.setCapacity(Config.PYLON_SLURRY.get());
        return slurry;
    }

    /** Whether it has all it needs to charge. */
    public boolean supplied() {
        return raised && cells >= cellsNeeded() && slurry().getFluidAmount() >= slurry().getCapacity();
    }

    public int cells() {
        return cells;
    }

    public int cellsNeeded() {
        return Config.PYLON_CELLS.get();
    }

    /** How far the charge has come, from 0 to 1. */
    public float charge() {
        return Math.min(1f, charge / Math.max(1, Config.PYLON_CHARGE_TICKS.get()));
    }

    public boolean charged() {
        return charge() >= 1f;
    }

    /** Puts one Shield Cell in, by hand. Whether it took it. */
    public boolean takeCell(ItemStack stack) {
        if (!raised || cells >= cellsNeeded() || !stack.is(ModTags.SHIELD_CELLS)) {
            return false;
        }
        cells++;
        setChanged();
        sendData();
        return true;
    }

    /** One tick of the charge with the shaft at {@code rpm}. Public for tests: a shaft with no source stops at once. */
    public void chargeAt(ServerLevel server, float rpm) {
        if (!supplied() || charged()) {
            return;
        }
        float step = MachineMath.progressPerTick(rpm, Config.PYLON_MIN_RPM.get());
        if (step <= 0f) {
            return;
        }
        charge += step;
        setChanged();
        if (charged()) {
            sendData();
            server.playSound(null, worldPosition, SoundEvents.BEACON_POWER_SELECT, SoundSource.BLOCKS, 1f, 0.6f);
            Pylons.note(server, new MonolithList.Entry(worldPosition, true, true));
            NeoForge.EVENT_BUS.post(new PylonChargedEvent(server, worldPosition));
        }
    }

    /**
     * Whether a source in {@code #void_reclaimer:pylon_drivers} (a Quantum Receiver) turns this pylon's rotation network. Another
     * generator on the same shaft turns it but charges nothing: the Shield runs on the Dyson Sphere's power.
     */
    public boolean drivenByReceiver() {
        if (!hasNetwork() || getSpeed() == 0f) {
            return false;
        }
        for (KineticBlockEntity source : getOrCreateNetwork().sources.keySet()) {
            if (source.getBlockState().is(com.voidreclaimer.registry.ModBlocks.PYLON_DRIVERS)) {
                return true;
            }
        }
        return false;
    }

    /** The sector it stands in. */
    public int sector() {
        return Sectors.at(worldPosition.getX(), worldPosition.getZ());
    }

    /** The axis its shaft runs along: which two of its tunnels take one depends on which way it was placed. */
    public Direction.Axis shaftAxis() {
        return getBlockState().getValue(net.minecraft.world.level.block.HorizontalDirectionalBlock.FACING).getAxis();
    }

    /** What a right-click says. */
    public Component readout() {
        if (!raised) {
            return Component.translatable("message.void_reclaimer.pylon.unraised", level == null ? 0 : Monoliths.left(level, worldPosition, Pylons.SHAPE).size(),
                    level == null ? 0 : Monoliths.shape(level, Pylons.SHAPE).cells().size()).withStyle(ChatFormatting.GRAY);
        }
        if (getSpeed() == 0f) {
            return Component.translatable("message.void_reclaimer.pylon.no_shaft", cells, cellsNeeded(), slurry().getFluidAmount(), slurry().getCapacity(), Math.round(charge() * 100f),
                    Component.translatable("message.void_reclaimer.pylon.axis." + shaftAxis().getName())).withStyle(ChatFormatting.GRAY);
        }
        if (!drivenByReceiver()) {
            return Component.translatable("message.void_reclaimer.pylon.no_receiver", cells, cellsNeeded(), slurry().getFluidAmount(), slurry().getCapacity(), Math.round(charge() * 100f),
                    Math.round(Math.abs(getSpeed()))).withStyle(ChatFormatting.GOLD);
        }
        return Component.translatable("message.void_reclaimer.pylon.state", cells, cellsNeeded(), slurry().getFluidAmount(), slurry().getCapacity(), Math.round(charge() * 100f), Math.round(Math.abs(getSpeed()))).withStyle(ChatFormatting.AQUA);
    }

    @Override
    public void tick() {
        super.tick();
        if (level instanceof ServerLevel server) {
            chargeAt(server, drivenByReceiver() ? getSpeed() : 0f);
        }
        if (level instanceof ServerLevel server && server.getGameTime() % LOOK_TICKS == 0) {
            if (!raised && Monoliths.left(server, worldPosition, Pylons.SHAPE).isEmpty()) {
                raised = true;
                setChanged();
                sendData();
                server.playSound(null, worldPosition, SoundEvents.BEACON_ACTIVATE, SoundSource.BLOCKS, 1f, 0.5f);
            }
            Pylons.note(server, new MonolithList.Entry(worldPosition, charged(), raised));
        }
    }

    @Override
    protected void write(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.write(tag, registries, clientPacket);
        tag.putBoolean(RAISED, raised);
        tag.putInt(CELLS, cells);
        tag.putFloat(CHARGE, charge);
        tag.put(SLURRY, slurry.writeToNBT(registries, new CompoundTag()));
    }

    @Override
    protected void read(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.read(tag, registries, clientPacket);
        raised = tag.getBoolean(RAISED);
        cells = tag.getInt(CELLS);
        charge = tag.getFloat(CHARGE);
        slurry.readFromNBT(registries, tag.getCompound(SLURRY));
    }

    /** A cell going in is spent at once: there is nothing to take back out. */
    private final class CellInput implements IItemHandler {
        @Override
        public int getSlots() {
            return 1;
        }

        @Override
        public ItemStack getStackInSlot(int slot) {
            return ItemStack.EMPTY;
        }

        @Override
        public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) {
            int room = raised && stack.is(ModTags.SHIELD_CELLS) ? cellsNeeded() - cells : 0;
            int taken = Math.max(0, Math.min(room, stack.getCount()));
            if (taken > 0 && !simulate) {
                cells += taken;
                setChanged();
                sendData();
            }
            return stack.copyWithCount(stack.getCount() - taken);
        }

        @Override
        public ItemStack extractItem(int slot, int amount, boolean simulate) {
            return ItemStack.EMPTY;
        }

        @Override
        public int getSlotLimit(int slot) {
            return 1;
        }

        @Override
        public boolean isItemValid(int slot, ItemStack stack) {
            return stack.is(ModTags.SHIELD_CELLS);
        }
    }
}
