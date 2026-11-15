package com.voidreclaimer.hull;

import com.voidreclaimer.Config;
import com.voidreclaimer.machine.MachineGoggles;
import com.voidreclaimer.registry.ModBlockEntities;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.energy.IEnergyStorage;

/**
 * A wired hull plate's power: Forge Energy from any side into a small buffer, evened out with the wired plates it touches and handed to
 * anything else it touches that takes power, in steps of {@link WirePower#STEP} ticks. Nothing can be taken out of it but by another
 * plate, so it carries power and never drains a machine: feed it from a cable or from a block that pushes power out. A Hull Battery evens
 * out with it by how full each is ({@link SharedCharge}), so a battery on a run both feeds it and is charged from it, and never trades the
 * same power back. Another mod's battery, which both gives and takes, is handed power as any other neighbour, so one beside a plate that
 * is fed by it trades the same power back and forth.
 */
public class WiredPlateBlockEntity extends BlockEntity implements com.simibubi.create.api.equipment.goggles.IHaveGoggleInformation, MachineGoggles.Readout, SharedCharge {
    private static final String ENERGY = "energy";
    /** How often a plate may tell the clients near it its charge, for the goggles, in ticks. */
    private static final int REFRESH_TICKS = 20;
    /** The change in charge, in FE, worth telling them. */
    private static final int SHOWN_STEP = 100;

    private final IEnergyStorage energy = new Energy();
    private int stored;
    /** What the clients were last told, in {@link #SHOWN_STEP}s, so an unchanged plate tells them nothing. */
    private int sent = -1;

    public WiredPlateBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.WIRED_PLATE.get(), pos, state);
    }

    /** Forge Energy input; nothing can be taken out but by another plate. */
    public IEnergyStorage energy() {
        return energy;
    }

    @Override
    public int storedEnergy() {
        return stored;
    }

    @Override
    public int energyCapacity() {
        return Config.WIRED_PLATE_FE_BUFFER.get();
    }

    @Override
    public void changeStored(int amount) {
        stored = Math.max(0, stored + amount);
        setChanged();
    }

    /** The most it hands on in one step, to each touching block. */
    public int energyPerStep() {
        return Config.WIRED_PLATE_FE_PER_STEP.get();
    }

    static void serverTick(Level level, BlockPos pos, BlockState state, WiredPlateBlockEntity plate) {
        // Plates step at different ticks, by where they are, so a hull's worth never works on the same tick.
        if (WirePower.stepsNow(level.getGameTime(), pos)) {
            plate.share(level, pos);
        }
        // Create's goggles read the client's copy. Once a second at most, at a tick of its own by where it is, like the steps.
        if (Math.floorMod(level.getGameTime() + pos.getX() + pos.getY() + pos.getZ(), REFRESH_TICKS) == 0) {
            int shown = plate.stored / SHOWN_STEP;
            if (shown != plate.sent) {
                plate.sent = shown;
                level.sendBlockUpdated(pos, state, state, Block.UPDATE_CLIENTS);
            }
        }
    }

    /**
     * Hands power on: evens out with each touching plate, gives each neighbour that takes power what it will take, and then evens out with
     * each touching Hull Battery by how full each is. The batteries come last, whatever side they are on, so an empty one on a run takes
     * only what the run's plates and lamps leave and never starves the plates past it.
     */
    private void share(Level level, BlockPos pos) {
        int rate = energyPerStep();
        SharedCharge[] batteries = null;
        for (Direction direction : Direction.values()) {
            if (stored <= 0) {
                return;
            }
            BlockPos next = pos.relative(direction);
            if (!level.isLoaded(next)) {
                continue;
            }
            if (level.getBlockEntity(next) instanceof WiredPlateBlockEntity other) {
                int moved = WirePower.share(stored, other.stored, other.energyCapacity() - other.stored, rate);
                if (moved > 0) {
                    stored -= moved;
                    other.stored += moved;
                    setChanged();
                    other.setChanged();
                }
                continue;
            }
            if (level.getBlockEntity(next) instanceof SharedCharge other) {
                if (batteries == null) {
                    batteries = new SharedCharge[Direction.values().length];
                }
                batteries[direction.ordinal()] = other;
                continue;
            }
            IEnergyStorage target = level.getCapability(Capabilities.EnergyStorage.BLOCK, next, direction.getOpposite());
            if (target != null && target.canReceive()) {
                int taken = target.receiveEnergy(WirePower.offer(stored, rate), false);
                if (taken > 0) {
                    stored -= taken;
                    setChanged();
                }
            }
        }
        if (batteries != null) {
            for (SharedCharge battery : batteries) {
                if (battery != null && stored > 0) {
                    SharedCharge.even(this, battery, rate);
                }
            }
        }
    }

    /** What a right-click says. */
    public Component readout() {
        return Component.translatable("message.void_reclaimer.wired_plate.energy", getBlockState().getBlock().getName(), stored, energyCapacity(), energyPerStep());
    }

    @Override
    public boolean addToGoggleTooltip(List<Component> tooltip, boolean isPlayerSneaking) {
        return MachineGoggles.goggles(tooltip, false, getBlockState().getBlock().getName(), this);
    }

    @Override
    public void addMachineLines(List<Component> lines) {
        lines.add(Component.translatable("goggles.void_reclaimer.energy", stored, energyCapacity()).withStyle(ChatFormatting.GRAY));
        lines.add(Component.translatable("goggles.void_reclaimer.wired_plate.rate", energyPerStep()).withStyle(ChatFormatting.GRAY));
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        return saveCustomOnly(registries);
    }

    @Override
    public net.minecraft.network.protocol.Packet<net.minecraft.network.protocol.game.ClientGamePacketListener> getUpdatePacket() {
        return net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket.create(this);
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putInt(ENERGY, stored);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        stored = Math.max(0, tag.getInt(ENERGY));
    }

    /** Takes energy up to the configured buffer; gives none back. */
    private final class Energy implements IEnergyStorage {
        @Override
        public int receiveEnergy(int maxReceive, boolean simulate) {
            int accepted = Math.max(0, Math.min(maxReceive, energyCapacity() - stored));
            if (!simulate && accepted > 0) {
                stored += accepted;
                setChanged();
            }
            return accepted;
        }

        @Override
        public int extractEnergy(int maxExtract, boolean simulate) {
            return 0;
        }

        @Override
        public int getEnergyStored() {
            return stored;
        }

        @Override
        public int getMaxEnergyStored() {
            return energyCapacity();
        }

        @Override
        public boolean canExtract() {
            return false;
        }

        @Override
        public boolean canReceive() {
            return true;
        }
    }
}
