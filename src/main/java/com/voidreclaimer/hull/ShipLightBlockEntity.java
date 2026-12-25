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
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.energy.IEnergyStorage;

/**
 * A ship light's power: Forge Energy from any side into a small buffer, spent in steps of {@link LightPower#STEP} ticks while it shines,
 * and shared with the lights it touches, so one cable lights a row. It can be switched off (CC) and held off by redstone.
 */
public class ShipLightBlockEntity extends BlockEntity implements com.simibubi.create.api.equipment.goggles.IHaveGoggleInformation, MachineGoggles.Readout {
    private static final String ENERGY = "energy";
    private static final String ON = "on";

    private final IEnergyStorage energy = new Energy();
    private int stored;
    private boolean on = true;
    /** What the client was last sent for the goggles: only a change of state or a quarter of the buffer is worth a packet. */
    private int sent = -1;

    public ShipLightBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.SHIP_LIGHT.get(), pos, state);
    }

    /** Forge Energy input; nothing can be taken out but by another light. */
    public IEnergyStorage energy() {
        return energy;
    }

    public int storedEnergy() {
        return stored;
    }

    public int energyCapacity() {
        return Config.SHIP_LIGHT_FE_BUFFER.get();
    }

    public int energyPerTick() {
        return Config.SHIP_LIGHT_FE_PER_TICK.get();
    }

    public boolean isLit() {
        return getBlockState().getValue(ShipLightBlock.LIT);
    }

    /** Whether a redstone signal holds it off. */
    public boolean heldByRedstone() {
        return !isAlarm() && getBlockState().getValue(ShipLightBlock.POWERED);
    }

    /** The dye its face is tinted with: white until it is dyed. */
    public DyeColor color() {
        return getBlockState().getValue(ShipLightBlock.COLOR);
    }

    /** Dyes it, as a dye does: the block's state changes, so every client sees it. */
    public void setColor(DyeColor color) {
        if (level != null && !level.isClientSide() && color != color()) {
            level.setBlock(worldPosition, getBlockState().setValue(ShipLightBlock.COLOR, color), Block.UPDATE_ALL);
        }
    }

    /** Whether it shines only for an alarm or a signal ({@link AlarmLightBlock}). */
    public boolean isAlarm() {
        return getBlockState().getBlock() instanceof AlarmLightBlock;
    }

    /** Whether it can flash: a Nav Light. */
    public boolean canFlash() {
        return getBlockState().hasProperty(NavLightBlock.FLASHING);
    }

    /** Whether it flashes while it shines. */
    public boolean isFlashing() {
        return canFlash() && getBlockState().getValue(NavLightBlock.FLASHING);
    }

    /** Makes a Nav Light flash or shine steadily, as a wrench does; any other light takes no notice. */
    public void setFlashing(boolean flashing) {
        if (level != null && !level.isClientSide() && canFlash() && flashing != isFlashing()) {
            level.setBlock(worldPosition, getBlockState().setValue(NavLightBlock.FLASHING, flashing), Block.UPDATE_ALL);
        }
    }

    /** Whether it is switched on; a switched-on light still needs power and no redstone signal to shine. */
    public boolean isOn() {
        return on;
    }

    /** Switches it on or off. Off goes dark at once; on shines from its next step, which pays for it. */
    public void setOn(boolean on) {
        if (this.on == on) {
            return;
        }
        this.on = on;
        setChanged();
        if (level != null && !level.isClientSide()) {
            BlockState state = getBlockState();
            BlockState now = on ? state : state.setValue(ShipLightBlock.LIT, false);
            if (now != state) {
                level.setBlock(worldPosition, now, Block.UPDATE_ALL);
            }
            level.sendBlockUpdated(worldPosition, now, now, Block.UPDATE_CLIENTS);
        }
    }

    static void serverTick(Level level, BlockPos pos, BlockState state, ShipLightBlockEntity light) {
        // Lights step at different ticks, by where they are, so a ship's worth never works on the same tick.
        if (Math.floorMod(level.getGameTime() + pos.asLong(), LightPower.STEP) != 0) {
            return;
        }
        light.update(level, pos, state);
        light.share(level, pos);
    }

    /** One step: shine or not, and pay for it. */
    private void update(Level level, BlockPos pos, BlockState state) {
        int perTick = energyPerTick();
        boolean wanted = level instanceof net.minecraft.server.level.ServerLevel server && state.getBlock() instanceof ShipLightBlock light && light.wanted(server, pos, state);
        boolean shines = LightPower.shines(on, !wanted, stored, perTick);
        if (shines && perTick > 0) {
            stored -= LightPower.stepCost(perTick);
            setChanged();
        }
        if (shines != state.getValue(ShipLightBlock.LIT)) {
            level.setBlock(pos, state.setValue(ShipLightBlock.LIT, shines), Block.UPDATE_ALL);
        }
        int shown = java.util.Objects.hash(shines, on, stored * 4 / Math.max(1, energyCapacity()));
        if (shown != sent) {
            sent = shown;
            BlockState now = level.getBlockState(pos);
            level.sendBlockUpdated(pos, now, now, Block.UPDATE_CLIENTS);
        }
    }

    /** Hands power on to each touching light with less. */
    private void share(Level level, BlockPos pos) {
        for (Direction direction : Direction.values()) {
            if (stored <= 1) {
                return;
            }
            BlockPos next = pos.relative(direction);
            if (level.isLoaded(next) && level.getBlockEntity(next) instanceof ShipLightBlockEntity other) {
                int moved = LightPower.share(stored, other.stored, other.energyCapacity() - other.stored);
                if (moved > 0) {
                    stored -= moved;
                    other.stored += moved;
                    setChanged();
                    other.setChanged();
                }
            }
        }
    }

    /** What a right-click says. */
    public Component readout() {
        return state().copy().append(Component.translatable("message.void_reclaimer.ship_light.energy", stored, energyCapacity(), energyPerTick()));
    }

    /** Lit, or why not. */
    private Component state() {
        if (isLit()) {
            return Component.translatable("goggles.void_reclaimer.ship_light.lit").withStyle(ChatFormatting.AQUA);
        }
        if (on && isAlarm() && stored >= LightPower.stepCost(energyPerTick())) {
            return Component.translatable("goggles.void_reclaimer.ship_light.quiet").withStyle(ChatFormatting.GRAY);
        }
        String why = !on ? "off" : heldByRedstone() ? "redstone" : "dark";
        return Component.translatable("goggles.void_reclaimer.ship_light." + why).withStyle(ChatFormatting.RED);
    }

    @Override
    public boolean addToGoggleTooltip(List<Component> tooltip, boolean isPlayerSneaking) {
        com.voidreclaimer.compat.create.GoggleNames.add(tooltip, this);
        return MachineGoggles.goggles(tooltip, false, getBlockState().getBlock().getName(), this);
    }

    @Override
    public void addMachineLines(List<Component> lines) {
        lines.add(state());
        lines.add(com.voidreclaimer.energy.EnergyLine.goggles(stored, energyCapacity()));
        lines.add(Component.translatable("goggles.void_reclaimer.ship_light.use", energyPerTick()).withStyle(ChatFormatting.GRAY));
        if (isFlashing()) {
            lines.add(Component.translatable("goggles.void_reclaimer.ship_light.flashing").withStyle(ChatFormatting.GRAY));
        }
        if (color() != DyeColor.WHITE) {
            lines.add(Component.translatable("goggles.void_reclaimer.ship_light.colour", Component.translatable("color.minecraft." + color().getName())).withStyle(ChatFormatting.GRAY));
        }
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
        tag.putBoolean(ON, on);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        stored = Math.max(0, tag.getInt(ENERGY));
        on = !tag.contains(ON) || tag.getBoolean(ON);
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
