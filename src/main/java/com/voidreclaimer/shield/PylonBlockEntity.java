package com.voidreclaimer.shield;

import com.simibubi.create.content.kinetics.base.KineticBlockEntity;
import com.voidreclaimer.Config;
import com.voidreclaimer.api.event.PylonChargedEvent;
import com.voidreclaimer.api.monolith.MonolithShape;
import com.voidreclaimer.earth.Sectors;
import com.voidreclaimer.machine.MachineGoggles;
import com.voidreclaimer.machine.MachineMath;
import com.voidreclaimer.monolith.MonolithList;
import com.voidreclaimer.monolith.Monoliths;
import com.voidreclaimer.monolith.Raised;
import com.voidreclaimer.registry.ModBlockEntities;
import com.voidreclaimer.registry.ModTags;
import java.util.List;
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
import net.neoforged.neoforge.energy.IEnergyStorage;
import net.neoforged.neoforge.items.IItemHandler;

/**
 * A pylon of the Climate Shield: a ghost until its shape is filled, then it takes its Shield Cells and Bio-Nutrient Slurry, then a shaft charges it.
 * A Quantum Receiver is the way to turn it, for what it asks in stress. The charge waits if the shaft stops. Once all four are full, a right-click
 * on a pylon or the button on a Monolith's screen raises the Shield.
 */
public class PylonBlockEntity extends KineticBlockEntity implements Raised, MachineGoggles.Readout {
    private static final String RAISED = "raised";
    private static final String CELLS = "cells";
    private static final String CHARGE = "charge";
    private static final String SLURRY = "slurry";
    private static final String LEFT = "left";
    private static final String BLOCKS = "blocks";
    private static final String DRIVEN = "driven";
    private static final String SWARM = "swarm_carried";
    private static final String SWARM_FE = "swarm_fe";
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
    /** Blocks of its shape still to fill, and in all, as the last look found: until then the goggles say nothing of them. */
    private int left = -1;
    private int blocks;
    /** On a client, whether a Receiver drives it, as the server said: a client knows no network's sources. */
    private boolean drivenSeen;
    /** What the goggles said when the client last heard, see {@link MachineGoggles#shown}. */
    private int shown;
    /** Forge Energy taken since the last look, from a Swarm Dish or any cable (swarm-shield-power). */
    private int fed;
    /** Forge Energy it took a tick over the last look, on average. */
    private int fedPerTick;
    /** The share of its stress the swarm carries, from the last look ({@link PylonSwarm#carried}); saved, so a load asks the same stress. */
    private float swarmCarried;
    private final IEnergyStorage swarmInput = new SwarmInput();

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

    /** Forge Energy in: it carries part of the pylon's stress (swarm-shield-power); nothing comes out, and none is kept past a second. */
    public IEnergyStorage swarmInput() {
        return swarmInput;
    }

    /** The share of its stress the swarm carries now, from 0 to {@code earth.pylonSwarmShare}. */
    public float swarmCarried() {
        return swarmCarried;
    }

    /** Forge Energy it took a tick over the last second, on average. */
    public int swarmEnergy() {
        return fedPerTick;
    }

    /** Its stress, in SU per RPM: {@code earth.pylonStress}, less the share the swarm carries. */
    @Override
    public float calculateStressApplied() {
        float impact = (float) PylonSwarm.stress(super.calculateStressApplied(), swarmCarried);
        this.lastStressApplied = impact;
        return impact;
    }

    /**
     * Once a second: the Forge Energy taken over it sets the share the swarm carries, and a changed share changes what the pylon asks of
     * its rotation network at once.
     */
    private void lookAtSwarm() {
        fedPerTick = fed / LOOK_TICKS;
        fed = 0;
        float now = (float) PylonSwarm.carried(fedPerTick, Config.PYLON_SWARM_FE.get(), Config.PYLON_SWARM_SHARE.get());
        if (Math.abs(now - swarmCarried) > 1e-4f) {
            swarmCarried = now;
            setChanged();
            if (hasNetwork()) {
                getOrCreateNetwork().updateStressFor(this, calculateStressApplied());
            }
            sendData();
        }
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

    /** Whether it is raised and short of Shield Cells. */
    public boolean wantsCells() {
        return raised && cells < cellsNeeded();
    }

    /** Puts one Shield Cell in, by hand. Whether it took it. */
    public boolean takeCell(ItemStack stack) {
        if (!wantsCells() || !stack.is(ModTags.SHIELD_CELLS)) {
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

    /** Whether its shaft turns too slowly to charge it, by the rule {@link #chargeAt} goes by: a Receiver geared down for its stress. */
    private boolean tooSlow() {
        return !charged() && !MachineMath.runs(getSpeed(), Config.PYLON_MIN_RPM.get());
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
        if (tooSlow()) {
            return Component.translatable("message.void_reclaimer.pylon.slow", cells, cellsNeeded(), slurry().getFluidAmount(), slurry().getCapacity(), Math.round(charge() * 100f),
                    Math.round(Math.abs(getSpeed())), Config.PYLON_MIN_RPM.get()).withStyle(ChatFormatting.GOLD);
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
            lookAtSwarm();
            if (!raised) {
                left = Monoliths.left(server, worldPosition, Pylons.SHAPE).size();
                blocks = Monoliths.shape(server, Pylons.SHAPE).cells().size();
            }
            if (!raised && left == 0) {
                raised = true;
                setChanged();
                sendData();
                server.playSound(null, worldPosition, SoundEvents.BEACON_ACTIVATE, SoundSource.BLOCKS, 1f, 0.5f);
            }
            Pylons.note(server, new MonolithList.Entry(worldPosition, charged(), raised));
        }
    }

    /** What a client knows of it is what the goggles show, so it hears when that changes, about twice a second at most. */
    @Override
    public void lazyTick() {
        super.lazyTick();
        if (level instanceof ServerLevel) {
            int now = MachineGoggles.shown(this::addMachineLines);
            if (now != shown) {
                shown = now;
                sendData();
            }
        }
    }

    @Override
    public boolean addToGoggleTooltip(List<Component> tooltip, boolean sneaking) {
        com.voidreclaimer.compat.create.GoggleNames.add(tooltip, this);
        return MachineGoggles.goggles(tooltip, super.addToGoggleTooltip(tooltip, sneaking), getBlockState().getBlock().getName(), this);
    }

    /** What the goggles add under Create's speed and stress: the blocks left to fill, or its cells, slurry and charge, and what turns it. */
    @Override
    public void addMachineLines(List<Component> tooltip) {
        if (!raised) {
            if (blocks > 0) {
                MachineGoggles.say(tooltip, ChatFormatting.GRAY, "pylon.unraised", left, blocks);
            }
            return;
        }
        MachineGoggles.say(tooltip, ChatFormatting.GRAY, "pylon.cells", cells, cellsNeeded());
        MachineGoggles.say(tooltip, ChatFormatting.GRAY, "pylon.slurry", slurry().getFluidAmount(), slurry().getCapacity());
        if (swarmCarried > 0f) {
            MachineGoggles.say(tooltip, ChatFormatting.AQUA, "pylon.swarm", Math.round(swarmCarried * 100f), fedPerTick);
        }
        if (charged()) {
            MachineGoggles.say(tooltip, ChatFormatting.AQUA, "pylon.charged");
            return;
        }
        MachineGoggles.say(tooltip, ChatFormatting.GRAY, "pylon.charge", Math.round(charge() * 100f));
        if (getSpeed() == 0f) {
            MachineGoggles.say(tooltip, ChatFormatting.GRAY, "pylon.no_shaft", Component.translatable("message.void_reclaimer.pylon.axis." + shaftAxis().getName()));
        } else if (!(level != null && level.isClientSide ? drivenSeen : drivenByReceiver())) {
            MachineGoggles.say(tooltip, ChatFormatting.GOLD, "pylon.no_receiver");
        } else if (tooSlow()) {
            MachineGoggles.say(tooltip, ChatFormatting.GOLD, "pylon.slow", Config.PYLON_MIN_RPM.get());
        }
    }

    @Override
    protected void write(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.write(tag, registries, clientPacket);
        tag.putBoolean(RAISED, raised);
        tag.putInt(CELLS, cells);
        tag.putFloat(CHARGE, charge);
        tag.put(SLURRY, slurry.writeToNBT(registries, new CompoundTag()));
        tag.putFloat(SWARM, swarmCarried);
        if (clientPacket) {
            tag.putInt(SWARM_FE, fedPerTick);
            tag.putInt(LEFT, left);
            tag.putInt(BLOCKS, blocks);
            tag.putBoolean(DRIVEN, drivenByReceiver());
        }
    }

    @Override
    protected void read(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.read(tag, registries, clientPacket);
        raised = tag.getBoolean(RAISED);
        cells = tag.getInt(CELLS);
        charge = tag.getFloat(CHARGE);
        slurry.readFromNBT(registries, tag.getCompound(SLURRY));
        swarmCarried = tag.getFloat(SWARM);
        if (clientPacket) {
            fedPerTick = tag.getInt(SWARM_FE);
            left = tag.getInt(LEFT);
            blocks = tag.getInt(BLOCKS);
            drivenSeen = tag.getBoolean(DRIVEN);
        }
    }

    /**
     * Forge Energy in, up to a second's worth of the full share ({@code earth.pylonSwarmFe} a tick) between looks; spent as it comes, so
     * none is stored or comes back out. Takes none while the swarm may carry nothing.
     */
    private final class SwarmInput implements IEnergyStorage {
        private int room() {
            int fullFe = Config.PYLON_SWARM_FE.get();
            return Config.PYLON_SWARM_SHARE.get() > 0 && fullFe > 0 ? Math.max(0, fullFe * LOOK_TICKS - fed) : 0;
        }

        @Override
        public int receiveEnergy(int maxReceive, boolean simulate) {
            int taken = Math.max(0, Math.min(maxReceive, room()));
            if (taken > 0 && !simulate) {
                fed += taken;
            }
            return taken;
        }

        @Override
        public int extractEnergy(int maxExtract, boolean simulate) {
            return 0;
        }

        @Override
        public int getEnergyStored() {
            return 0;
        }

        @Override
        public int getMaxEnergyStored() {
            return Math.max(0, Config.PYLON_SWARM_FE.get()) * LOOK_TICKS;
        }

        @Override
        public boolean canExtract() {
            return false;
        }

        @Override
        public boolean canReceive() {
            return room() > 0;
        }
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
