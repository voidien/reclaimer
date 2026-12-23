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
import net.neoforged.neoforge.energy.IEnergyStorage;

/**
 * A wired hull plate's power: Forge Energy from any side into a small buffer, evened out with the wired plates it touches and handed in
 * equal shares to whatever else it touches that takes power, in steps of {@link WirePower#STEP} ticks. Nothing can be taken out of it but by another
 * plate, so it carries power and never drains a machine: feed it from a cable or from a block that pushes power out, or put it beside a
 * generator, which it pulls from (below). A Hull Battery evens out with it by how full each is ({@link SharedCharge}), so a battery on a run
 * both feeds it and is charged from it, and never trades the same power back. Another mod's battery, which both gives and takes, is handed
 * power as any other neighbour, so one beside a plate that is fed by it trades the same power back and forth.
 *
 * <p>It also pulls (the owner's answer of 2026-11-16): from a neighbour that gives power and takes none, a generator, at the rate it hands
 * on, so a conduit touching one is a wire with no cable. A neighbour that both gives and takes is never pulled from, only handed power as
 * above, or the same power would be traded back and forth.
 */
public class WiredPlateBlockEntity extends BlockEntity implements com.simibubi.create.api.equipment.goggles.IHaveGoggleInformation, MachineGoggles.Readout, SharedCharge, com.voidreclaimer.energy.NeighbourEnergy.Owner {
    private static final String ENERGY = "energy";
    /** How often a plate may tell the clients near it its charge, for the goggles, in ticks. */
    private static final int REFRESH_TICKS = 20;
    /** The change in charge, in FE, worth telling them. */
    private static final int SHOWN_STEP = 100;

    private final IEnergyStorage energy = new Energy();
    /** Each neighbour's energy handle, kept between steps on the server (row {@code n1201d-perf-energy-capcache}). */
    private final com.voidreclaimer.energy.NeighbourEnergy neighbours = new com.voidreclaimer.energy.NeighbourEnergy(this);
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

    /** Its neighbours' energy handles, kept between ticks; tests read when they are built afresh. */
    @Override
    public com.voidreclaimer.energy.NeighbourEnergy neighbourEnergy() {
        return neighbours;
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
     * Hands power on: evens out with each touching plate, gives the neighbours that take power an equal share each of what it has
     * ({@link WirePower#shares}), and then evens out with each touching Hull Battery by how full each is. The batteries come last, whatever side they are on, so an empty one on a run takes
     * only what the run's plates and lamps leave and never starves the plates past it. A side's energy handle comes from {@link #neighbours},
     * kept between steps and built afresh every few seconds ({@link com.voidreclaimer.energy.NeighbourEnergy}), but for a side with no
     * block entity, which is looked up straight: cheap, and the cache cost more than it saved there (2026-12-01, {@code energy-capcache}).
     */
    private void share(Level level, BlockPos pos) {
        int rate = energyPerStep();
        pull(level, pos, rate);
        SharedCharge[] batteries = null;
        IEnergyStorage[] takers = null;
        int taking = 0;
        for (Direction direction : Direction.values()) {
            if (stored <= 0) {
                return;
            }
            BlockPos next = pos.relative(direction);
            if (!level.isLoaded(next)) {
                continue;
            }
            // One look at the side's block entity: it was looked up again for a side that held no plate (2026-12-01).
            BlockEntity there = level.getBlockEntity(next);
            if (there instanceof WiredPlateBlockEntity other) {
                int moved = WirePower.share(stored, other.stored, other.energyCapacity() - other.stored, rate);
                if (moved > 0) {
                    stored -= moved;
                    other.stored += moved;
                    setChanged();
                    other.setChanged();
                }
                continue;
            }
            if (there instanceof SharedCharge other) {
                if (batteries == null) {
                    batteries = new SharedCharge[Direction.values().length];
                }
                batteries[direction.ordinal()] = other;
                continue;
            }
            IEnergyStorage target = neighbours.get(direction, there == null);
            if (target != null && target.canReceive()) {
                if (takers == null) {
                    takers = new IEnergyStorage[Direction.values().length];
                }
                takers[taking++] = target;
            }
        }
        if (taking == 1) {
            hand(takers[0], WirePower.offer(stored, rate));
        } else if (taking > 1) {
            int[] wants = new int[taking];
            for (int i = 0; i < taking; i++) {
                wants[i] = takers[i].receiveEnergy(rate, true);
            }
            int[] shares = WirePower.shares(stored, rate, wants, (int) (level.getGameTime() / WirePower.STEP % taking));
            for (int i = 0; i < taking; i++) {
                hand(takers[i], shares[i]);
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

    private void hand(IEnergyStorage taker, int offer) {
        int taken = offer <= 0 ? 0 : taker.receiveEnergy(offer, false);
        if (taken > 0) {
            stored = Math.max(0, stored - taken);
            setChanged();
        }
    }

    /**
     * Pulls from each neighbour that gives power and takes none (a generator), up to {@link WirePower#pull} each, until the buffer is full.
     * Wired plates and Hull Batteries are left to even out as they do, and a neighbour that also takes power is only ever handed some.
     */
    private void pull(Level level, BlockPos pos, int rate) {
        for (Direction direction : Direction.values()) {
            int room = energyCapacity() - stored;
            if (room <= 0) {
                return;
            }
            BlockPos next = pos.relative(direction);
            if (!level.isLoaded(next)) {
                continue;
            }
            BlockEntity there = level.getBlockEntity(next);
            if (there instanceof WiredPlateBlockEntity || there instanceof SharedCharge) {
                continue;
            }
            IEnergyStorage source = neighbours.get(direction, there == null);
            if (source == null || !source.canExtract() || source.canReceive()) {
                continue;
            }
            int got = source.extractEnergy(WirePower.pull(room, rate), false);
            if (got > 0) {
                stored += Math.min(got, room);
                setChanged();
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
        return Component.translatable("message.void_reclaimer.wired_plate.energy", getBlockState().getBlock().getName(), stored, energyCapacity(), energyPerStep());
    }

    @Override
    public boolean addToGoggleTooltip(List<Component> tooltip, boolean isPlayerSneaking) {
        com.voidreclaimer.compat.create.GoggleNames.add(tooltip, this);
        return MachineGoggles.goggles(tooltip, false, getBlockState().getBlock().getName(), this);
    }

    @Override
    public void addMachineLines(List<Component> lines) {
        lines.add(com.voidreclaimer.energy.EnergyLine.goggles(stored, energyCapacity()));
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
