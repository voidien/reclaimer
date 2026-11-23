package com.voidreclaimer.machine;

import com.simibubi.create.content.processing.burner.BlazeBurnerBlock;
import com.simibubi.create.content.processing.burner.BlazeBurnerBlock.HeatLevel;
import com.voidreclaimer.Config;
import com.voidreclaimer.registry.ModBlockEntities;
import com.voidreclaimer.registry.ModTags;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.energy.IEnergyStorage;
import net.neoforged.neoforge.items.ItemStackHandler;

/**
 * A Heater: one slot of fuel ({@code #void_reclaimer:heater_fuel}, Carbon Flakes) and a Forge Energy buffer, run by {@link HeaterRules}
 * each tick. The heat lives in the block state, where a Basin reads it, so it is right for every machine above it at once.
 */
public class HeaterBlockEntity extends BlockEntity implements com.simibubi.create.api.equipment.goggles.IHaveGoggleInformation, com.voidreclaimer.machine.MachineGoggles.Readout {
    private static final String FUEL = "fuel";
    private static final String ENERGY = "energy";
    private static final String BURNING = "burning";
    /** Only in the tag the client is sent: what the Heater is given a tick, for the goggles. Not saved. */
    private static final String INCOME = "income";

    private final ItemStackHandler fuel = new ItemStackHandler(1) {
        @Override
        public boolean isItemValid(int slot, ItemStack stack) {
            return isFuel(stack);
        }

        @Override
        protected void onContentsChanged(int slot) {
            setChanged();
        }
    };
    private final IEnergyStorage energy = new Energy();
    private int stored;
    private int burning;
    /** Forge Energy taken in since the last tick, and in each of the last {@link HeaterRules#INCOME_TICKS} ticks. */
    private int takenThisTick;
    private final int[] taken = new int[HeaterRules.INCOME_TICKS];
    /** What it is given a tick, over the last second: on the server counted, on a client as the server said. */
    private int income;
    /** What the client was last sent for the goggles, so an unchanged Heater sends nothing. */
    private int sent = -1;
    /** Ticks between checks of what the goggles show, which go to the client only when they change. */
    private static final int SYNC_TICKS = 20;

    public HeaterBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.HEATER.get(), pos, state);
    }

    /** What it burns: an item tag, so a pack can add fuels. */
    public static boolean isFuel(ItemStack stack) {
        return stack.is(ModTags.HEATER_FUEL);
    }

    /** Its fuel slot: fuel only, for hands, funnels and hoppers. */
    public ItemStackHandler fuel() {
        return fuel;
    }

    /** Forge Energy input; nothing can be taken out. */
    public IEnergyStorage energy() {
        return energy;
    }

    public HeatLevel heat() {
        return getBlockState().getValue(BlazeBurnerBlock.HEAT_LEVEL);
    }

    public int storedEnergy() {
        return stored;
    }

    public int energyCapacity() {
        return Config.HEATER_FE_BUFFER.get();
    }

    /** The Forge Energy it was given a tick, over the last second. */
    public int incomePerTick() {
        return income;
    }

    /** Ticks left on the piece of fuel burning now. */
    public int burningTicks() {
        return burning;
    }

    /** What a right-click says. */
    public Component readout() {
        String heat = switch (heat()) {
            case SEETHING -> "superheated";
            case FADING, KINDLED -> "heated";
            case NONE, SMOULDERING -> "cold";
        };
        return Component.translatable("message.void_reclaimer.heater.state", Component.translatable("message.void_reclaimer.heater." + heat),
                fuel.getStackInSlot(0).getCount(), burning / 20, stored, energyCapacity()).withStyle(heat().isAtLeast(HeatLevel.KINDLED) ? ChatFormatting.GOLD : ChatFormatting.GRAY);
    }

    static void serverTick(Level level, BlockPos pos, BlockState state, HeaterBlockEntity heater) {
        heater.taken[(int) (level.getGameTime() % heater.taken.length)] = heater.takenThisTick;
        heater.takenThisTick = 0;
        heater.income = (int) (java.util.Arrays.stream(heater.taken).asLongStream().sum() / heater.taken.length);
        HeaterRules.Tick tick = HeaterRules.step(heater.burning, heater.stored, !heater.fuel.getStackInSlot(0).isEmpty(),
                Config.HEATER_FE_PER_TICK.get(), Config.HEATER_FUEL_TICKS.get());
        if (tick.tookFuel()) {
            heater.fuel.extractItem(0, 1, false);
        }
        if (tick.fuelTicks() != heater.burning || tick.energy() != heater.stored) {
            heater.burning = tick.fuelTicks();
            heater.stored = tick.energy();
            heater.setChanged();
        }
        if (state.getValue(BlazeBurnerBlock.HEAT_LEVEL) != tick.heat()) {
            level.setBlock(pos, state.setValue(BlazeBurnerBlock.HEAT_LEVEL, tick.heat()), Block.UPDATE_ALL);
        }
        if (level.getGameTime() % SYNC_TICKS == 0) {
            int shown = java.util.Objects.hash(heater.fuel.getStackInSlot(0).getCount(), heater.burning / 20, heater.stored / 100, heater.income);
            if (shown != heater.sent) {
                heater.sent = shown;
                level.sendBlockUpdated(pos, state, state, Block.UPDATE_CLIENTS);
            }
        }
    }

    /** Create's goggles: heat, fuel and power, in the lines {@link #goggleLines} gives. */
    @Override
    public boolean addToGoggleTooltip(java.util.List<Component> tooltip, boolean isPlayerSneaking) {
        for (Component line : goggleLines()) {
            tooltip.add(Component.literal("    ").append(line));
        }
        return true;
    }

    /** The goggle lines without their title, for Jade, which has the block's name already. */
    @Override
    public void addMachineLines(java.util.List<Component> lines) {
        java.util.List<Component> all = goggleLines();
        lines.addAll(all.subList(1, all.size()));
    }

    /** The goggle lines: a title, then heat, fuel and power, and what it needs when it is given too little power to superheat. */
    public java.util.List<Component> goggleLines() {
        String heat = switch (heat()) {
            case SEETHING -> "superheated";
            case FADING, KINDLED -> "heated";
            case NONE, SMOULDERING -> "cold";
        };
        java.util.List<Component> lines = new java.util.ArrayList<>(java.util.List.of(
                Component.translatable("block.void_reclaimer.heater"),
                Component.translatable("goggles.void_reclaimer.heater.heat", Component.translatable("message.void_reclaimer.heater." + heat))
                        .withStyle(heat().isAtLeast(HeatLevel.KINDLED) ? ChatFormatting.GOLD : ChatFormatting.GRAY),
                Component.translatable("goggles.void_reclaimer.heater.fuel", fuel.getStackInSlot(0).getCount(), burning / 20).withStyle(ChatFormatting.GRAY),
                com.voidreclaimer.energy.EnergyLine.goggles(stored, energyCapacity())));
        if (HeaterRules.shortOfPower(income, Config.HEATER_FE_PER_TICK.get())) {
            lines.add(Component.translatable("goggles.void_reclaimer.heater.needs", Config.HEATER_FE_PER_TICK.get(), income).withStyle(ChatFormatting.RED));
        }
        return lines;
    }

    /** The client gets what the goggles show: the fuel, the burn and the power. */
    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        CompoundTag tag = saveCustomOnly(registries);
        tag.putInt(INCOME, income);
        return tag;
    }

    @Override
    public net.minecraft.network.protocol.Packet<net.minecraft.network.protocol.game.ClientGamePacketListener> getUpdatePacket() {
        return net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket.create(this);
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.put(FUEL, fuel.serializeNBT(registries));
        tag.putInt(ENERGY, stored);
        tag.putInt(BURNING, burning);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        fuel.deserializeNBT(registries, tag.getCompound(FUEL));
        stored = Math.max(0, tag.getInt(ENERGY));
        burning = Math.max(0, tag.getInt(BURNING));
        if (tag.contains(INCOME)) {
            income = Math.max(0, tag.getInt(INCOME));
        }
    }

    private final class Energy implements IEnergyStorage {
        @Override
        public int receiveEnergy(int maxReceive, boolean simulate) {
            int accepted = Math.max(0, Math.min(maxReceive, energyCapacity() - stored));
            if (!simulate && accepted > 0) {
                stored += accepted;
                takenThisTick += accepted;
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
