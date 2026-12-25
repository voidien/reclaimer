package com.voidreclaimer.ship.jump;

import com.voidreclaimer.Config;
import com.voidreclaimer.machine.MachineGoggles;
import com.voidreclaimer.registry.ModBlockEntities;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.energy.IEnergyStorage;

/**
 * A Jump Drive's charge (jump drive PR 3; the Jump Drive page, rows {@code n1119l-jump-*}): Forge Energy taken from any side, at most
 * {@code jump.chargeRate} a tick, up to {@code jump.buffer}, saved with the block and filling only while its chunk is loaded. It gives none
 * back: cables can't drain it. The drives on one vessel pool what they hold for a jump ({@link JumpDrives}); the jump itself comes in PR 4.
 */
public class JumpDriveBlockEntity extends BlockEntity implements com.simibubi.create.api.equipment.goggles.IHaveGoggleInformation, MachineGoggles.Readout,
        com.voidreclaimer.api.control.OwnedBlock {
    private static final String CHARGE = "charge";
    private static final String OWNER = "owner";
    /** Ticks between checks of what the client's goggles show. */
    private static final int REFRESH_TICKS = 20;

    private final IEnergyStorage energy = new Energy();
    private long stored;
    /** Who placed it: whose places a computer at it jumps to (jump drive PR 4b). */
    @javax.annotation.Nullable
    private java.util.UUID owner;
    /** The game tick {@link #takenInTick} counts for, so every source together gives at most the charge rate in one tick. */
    private long tickOf = Long.MIN_VALUE;
    private long takenInTick;
    /** What the client was last sent for the goggles, so an unchanged drive sends nothing. */
    private long sent = -1;

    public JumpDriveBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.JUMP_DRIVE.get(), pos, state);
    }

    /** Forge Energy in, from any side, at most {@link #chargeRate()} a tick from every source together; none out. */
    public IEnergyStorage energy() {
        return energy;
    }

    /** Who placed it, whose marks and known places a computer at it jumps to; empty for one a machine placed. */
    @Override
    public java.util.Optional<java.util.UUID> owner() {
        return java.util.Optional.ofNullable(owner);
    }

    public void setOwner(@javax.annotation.Nullable java.util.UUID id) {
        owner = id;
        setChanged();
    }

    /** What it holds, in FE. */
    public long stored() {
        return stored;
    }

    /** Fills it at once, past the charge rate, for {@code debug charge} alone; returns what it took, in FE. */
    public long fillForDebug() {
        long took = Math.max(0L, capacity() - stored);
        if (took > 0) {
            stored += took;
            setChanged();
        }
        return took;
    }

    /** The most it holds, in FE: config {@code jump.buffer}. */
    public long capacity() {
        return Config.JUMP_BUFFER.get();
    }

    /** The most it takes in a tick, in FE: config {@code jump.chargeRate}. */
    public long chargeRate() {
        return Config.JUMP_CHARGE_RATE.get();
    }

    /** Takes {@code amount} FE out for a jump, at most what it holds; what it took. */
    public long spend(long amount) {
        long taken = Math.max(0L, Math.min(amount, stored));
        if (taken > 0) {
            stored -= taken;
            setChanged();
        }
        return taken;
    }

    static void serverTick(Level level, BlockPos pos, BlockState state, JumpDriveBlockEntity drive) {
        if (level.getGameTime() % REFRESH_TICKS == 0) {
            long shown = drive.stored / 1000;
            if (shown != drive.sent) {
                drive.sent = shown;
                level.sendBlockUpdated(pos, state, state, Block.UPDATE_CLIENTS);
            }
        }
    }

    /** What the drives that jump with this one hold together: every drive aboard its vessel, or just this one off a vessel. */
    public JumpDrives.Pool pool() {
        return level instanceof net.minecraft.server.level.ServerLevel server ? JumpDrives.pool(server, worldPosition) : new JumpDrives.Pool(1, stored, capacity());
    }

    @Override
    public boolean addToGoggleTooltip(List<Component> tooltip, boolean isPlayerSneaking) {
        com.voidreclaimer.compat.create.GoggleNames.add(tooltip, this);
        return MachineGoggles.goggles(tooltip, false, getBlockState().getBlock().getName(), this);
    }

    @Override
    public void addMachineLines(List<Component> lines) {
        lines.add(com.voidreclaimer.energy.EnergyLine.goggles(clamp(stored), clamp(capacity())));
        lines.add(Component.translatable("goggles.void_reclaimer.jump_drive.rate", chargeRate()).withStyle(ChatFormatting.GRAY));
    }

    private static int clamp(long fe) {
        return (int) Math.max(0L, Math.min(Integer.MAX_VALUE, fe));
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
        tag.putLong(CHARGE, stored);
        if (owner != null) {
            tag.putUUID(OWNER, owner);
        }
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        stored = Math.max(0L, tag.getLong(CHARGE));
        owner = tag.hasUUID(OWNER) ? tag.getUUID(OWNER) : null;
    }

    /** Takes up to the charge rate a tick from every source together, from any side, never past the buffer; gives nothing. */
    private final class Energy implements IEnergyStorage {
        @Override
        public int receiveEnergy(int maxReceive, boolean simulate) {
            long now = level == null ? 0L : level.getGameTime();
            long taken = now == tickOf ? takenInTick : 0L;
            long room = Math.max(0L, Math.min(capacity() - stored, chargeRate() - taken));
            int accepted = (int) Math.max(0L, Math.min(maxReceive, room));
            if (!simulate && accepted > 0) {
                tickOf = now;
                takenInTick = taken + accepted;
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
            return clamp(stored);
        }

        @Override
        public int getMaxEnergyStored() {
            return clamp(capacity());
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
