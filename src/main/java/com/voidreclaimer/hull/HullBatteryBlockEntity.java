package com.voidreclaimer.hull;

import com.voidreclaimer.Config;
import com.voidreclaimer.energy.NeighbourEnergy;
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
import net.neoforged.neoforge.energy.IEnergyStorage;

/**
 * A Hull Battery's store (i099, the owner's answer of 2026-11-14: a battery block that feeds everything it touches). It takes Forge Energy
 * from any side, from a cable, a Solar Panel or anything else that pushes power, and each tick hands what it holds to every touching block
 * that takes power: a Hull Lamp, a thruster, a Relay, a machine. With wired plates and other batteries it evens out by how full each is
 * ({@link SharedCharge}), so a battery on a run of plates is charged from the run while the run is fuller and feeds it once it is emptier,
 * and never trades the same power back. Cables can pull from it too. It drops empty.
 */
public class HullBatteryBlockEntity extends BlockEntity implements com.simibubi.create.api.equipment.goggles.IHaveGoggleInformation, MachineGoggles.Readout, SharedCharge, com.voidreclaimer.energy.NeighbourEnergy.Owner {
    private static final String ENERGY = "energy";
    /** Ticks between checks of what the client's goggles show. */
    private static final int REFRESH_TICKS = 20;

    private final IEnergyStorage energy = new Energy();
    /** Each neighbour's energy handle, kept between ticks on the server (rows {@code n1201d-hull-battery-capcache}, {@code n1201g-capcache-refresh}). */
    private final NeighbourEnergy neighbours = new NeighbourEnergy(this);
    private int stored;
    /** What the client was last sent for the goggles, so an unchanged battery sends nothing. */
    private int sent = -1;

    public HullBatteryBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.HULL_BATTERY.get(), pos, state);
    }

    /** Forge Energy in and out, from any side, at most {@link #transferRate()} a call. */
    public IEnergyStorage energy() {
        return energy;
    }

    /** Its neighbours' energy handles, kept between ticks; tests read when they are built afresh. */
    @Override
    public NeighbourEnergy neighbourEnergy() {
        return neighbours;
    }

    @Override
    public int storedEnergy() {
        return stored;
    }

    @Override
    public int energyCapacity() {
        return Config.HULL_BATTERY_FE_CAPACITY.get();
    }

    @Override
    public void changeStored(int amount) {
        stored = Math.max(0, stored + amount);
        setChanged();
    }

    /** The most it takes in a tick from one source, or hands to each touching block. */
    public int transferRate() {
        return Config.HULL_BATTERY_FE_PER_TICK.get();
    }

    static void serverTick(Level level, BlockPos pos, BlockState state, HullBatteryBlockEntity battery) {
        battery.handOn(level, pos);
        if (level.getGameTime() % REFRESH_TICKS == 0) {
            int shown = battery.stored / 100;
            if (shown != battery.sent) {
                battery.sent = shown;
                level.sendBlockUpdated(pos, state, state, Block.UPDATE_CLIENTS);
            }
        }
    }

    /**
     * Evens out with each touching wired plate and battery by how full each is, and gives each other touching block that takes power what it
     * will take, at most the rate each. A side's energy handle comes from {@link #neighbours}, kept between ticks and built afresh every few
     * seconds ({@link NeighbourEnergy}), as a Solar Panel's and a Wired Plate's do; a side with no block entity is looked up straight.
     */
    private void handOn(Level level, BlockPos pos) {
        int rate = transferRate();
        for (Direction side : Direction.values()) {
            if (stored <= 0) {
                return;
            }
            BlockPos next = pos.relative(side);
            if (!level.isLoaded(next)) {
                continue;
            }
            BlockEntity there = level.getBlockEntity(next);
            if (there instanceof SharedCharge other) {
                SharedCharge.even(this, other, rate);
                continue;
            }
            IEnergyStorage target = neighbours.get(side, there == null);
            if (target != null && target.canReceive()) {
                int taken = target.receiveEnergy(WirePower.offer(stored, rate), false);
                if (taken > 0) {
                    changeStored(-Math.min(stored, taken));
                }
            }
        }
    }

    @Override
    public void setRemoved() {
        super.setRemoved();
        neighbours.drop();
    }

    @Override
    public void clearRemoved() {
        super.clearRemoved();
        neighbours.drop();
    }

    /** What a right-click says. */
    public Component readout() {
        return Component.translatable("message.void_reclaimer.hull_battery.energy", stored, energyCapacity(), transferRate());
    }

    @Override
    public boolean addToGoggleTooltip(List<Component> tooltip, boolean isPlayerSneaking) {
        com.voidreclaimer.compat.create.GoggleNames.add(tooltip, this);
        return MachineGoggles.goggles(tooltip, false, getBlockState().getBlock().getName(), this);
    }

    @Override
    public void addMachineLines(List<Component> lines) {
        lines.add(com.voidreclaimer.energy.EnergyLine.goggles(stored, energyCapacity()));
        lines.add(Component.translatable("goggles.void_reclaimer.hull_battery.rate", transferRate()).withStyle(ChatFormatting.GRAY));
    }

    /** The client gets what the goggles show: what it holds. */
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

    /** Takes and gives up to the rate a call, from any side; it never holds more than its capacity. */
    private final class Energy implements IEnergyStorage {
        @Override
        public int receiveEnergy(int maxReceive, boolean simulate) {
            int accepted = Math.max(0, Math.min(Math.min(maxReceive, transferRate()), energyCapacity() - stored));
            if (!simulate && accepted > 0) {
                changeStored(accepted);
            }
            return accepted;
        }

        @Override
        public int extractEnergy(int maxExtract, boolean simulate) {
            int given = Math.max(0, Math.min(Math.min(maxExtract, transferRate()), stored));
            if (!simulate && given > 0) {
                changeStored(-given);
            }
            return given;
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
            return true;
        }

        @Override
        public boolean canReceive() {
            return true;
        }
    }
}
