package com.voidreclaimer.station;

import com.voidreclaimer.Config;
import com.voidreclaimer.link.RelayPower;
import com.voidreclaimer.registry.ModBlockEntities;
import com.voidreclaimer.ship.Ships;
import com.voidreclaimer.space.GravityField;
import com.voidreclaimer.space.GravityMode;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.energy.IEnergyStorage;

/**
 * A Gravity Generator. It runs on Forge Energy from any energy mod, through the standard capability, using more for a bigger and stronger
 * field ({@link GravityField#fePerTick}), and goes dark without it, under a redstone signal, or switched off by its own switch (a computer's
 * {@code setOn}; redstone overrides the switch, never the other way). Its settings, a {@link GravityMode}, a radius and a strength, and the
 * switch are kept with the block and sent to clients, which need them to move their own player.
 */
public class GravityGeneratorBlockEntity extends BlockEntity implements com.simibubi.create.api.equipment.goggles.IHaveGoggleInformation,
        com.voidreclaimer.machine.MachineGoggles.Readout, net.minecraft.world.MenuProvider, com.voidreclaimer.api.gravity.GravitySource,
        GravityGeneratorSettings, com.voidreclaimer.api.link.FarScreenHost {
    public static final int DEFAULT_RADIUS = 16;
    private static final String ENERGY = "energy";
    private static final String MODE = "mode";
    private static final String RADIUS = "radius";
    private static final String STRENGTH = "strength";
    private static final String BOX = "box";
    private static final String WIDTH = "width";
    private static final String HEIGHT = "height";
    private static final String DEPTH = "depth";
    private static final String ON = "on";

    private final IEnergyStorage energy = new Energy();
    private int stored;
    private GravityMode mode = GravityMode.PLANE;
    private int radius = DEFAULT_RADIUS;
    private double strength = 1.0;
    /** Whether a plane field is a box instead of a sphere (Track G2), and the box's sides in the generator's own frame. */
    private boolean box;
    private int width = 2 * DEFAULT_RADIUS;
    private int height = DEFAULT_RADIUS;
    private int depth = 2 * DEFAULT_RADIUS;
    /** Its own switch: off, it stays dark and uses nothing whatever its power (its buffer still fills). A generator saved before the switch loads as on. */
    private boolean switchedOn = true;
    /** What the client was last sent for the goggles, so an unchanged generator sends nothing. */
    private int sent = -1;

    public GravityGeneratorBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.GRAVITY_GENERATOR.get(), pos, state);
    }

    /** Forge Energy input; nothing can be taken out. */
    public IEnergyStorage energy() {
        return energy;
    }

    public boolean isLit() {
        return getBlockState().getValue(GravityGeneratorBlock.LIT);
    }

    /** Whether a redstone signal switches it off. */
    public boolean isPowered() {
        return getBlockState().getValue(GravityGeneratorBlock.POWERED);
    }

    /** Whether its own switch is on; a switched-on generator still needs power and no redstone signal to run. */
    @Override
    public boolean isOn() {
        return switchedOn;
    }

    /** Switches it on or off. Off goes dark at once and takes its field down; on runs from its next tick if it has power and no signal. */
    public void setOn(boolean on) {
        if (switchedOn == on) {
            return;
        }
        switchedOn = on;
        BlockState state = getBlockState();
        if (!on && level != null && !level.isClientSide() && state.getBlock() instanceof GravityGeneratorBlock && state.getValue(GravityGeneratorBlock.LIT)) {
            level.setBlock(worldPosition, state.setValue(GravityGeneratorBlock.LIT, false), Block.UPDATE_ALL);
        }
        changed();
    }

    /** Away from what it is fixed to, in its own block coordinates: on a ship, the ship's. */
    public Direction facing() {
        return getBlockState().getValue(GravityGeneratorBlock.FACING);
    }

    public GravityMode mode() {
        return mode;
    }

    /** The field's radius, no more than the configured largest even if that was lowered since it was set. */
    public int radius() {
        return GravityField.radius(radius, maxRadius());
    }

    /** The field's strength, as a share of normal gravity: negative pushes away. */
    public double strength() {
        return strength;
    }

    /** Whether the shape is set to a box. Point mode stays a sphere whatever this says ({@link #isBox}). */
    public boolean boxShape() {
        return box;
    }

    /** Whether the field is a box now: the shape is a box and the mode is plane. */
    public boolean isBox() {
        return box && mode == GravityMode.PLANE;
    }

    /** The box's side across the face it stands on ({@code GravityField.boxAxes}, the first axis), 1 to the configured largest radius. */
    public int width() {
        return GravityField.radius(width, maxRadius());
    }

    /** How far the box reaches out of the face it stands on. */
    public int height() {
        return GravityField.radius(height, maxRadius());
    }

    /** The box's other side across the face it stands on. */
    public int depth() {
        return GravityField.radius(depth, maxRadius());
    }

    /** Sets the shape: a box, or a sphere. */
    public void setBoxShape(boolean asked) {
        if (box != asked) {
            box = asked;
            changed();
        }
    }

    /** Sets the box's sides, each kept to 1 up to the configured largest radius. */
    public void setBox(int askedWidth, int askedHeight, int askedDepth) {
        int w = GravityField.radius(askedWidth, maxRadius());
        int h = GravityField.radius(askedHeight, maxRadius());
        int d = GravityField.radius(askedDepth, maxRadius());
        if (w != width || h != height || d != depth) {
            width = w;
            height = h;
            depth = d;
            changed();
        }
    }

    public static int maxRadius() {
        return Config.GRAVITY_MAX_RADIUS.get();
    }

    public void setMode(GravityMode mode) {
        if (this.mode != mode) {
            this.mode = mode;
            changed();
        }
    }

    /** Sets the radius, kept to 1 up to the configured largest; returns what it was set to. */
    public int setRadius(int asked) {
        int next = GravityField.radius(asked, maxRadius());
        if (next != radius) {
            radius = next;
            changed();
        }
        return radius;
    }

    /** Sets the strength, kept to -1 up to 1 (negative pushes away); returns what it was set to. */
    public double setStrength(double asked) {
        double next = GravityField.strength(asked);
        if (next != strength) {
            strength = next;
            changed();
        }
        return strength;
    }

    @Override
    public int storedEnergy() {
        return stored;
    }

    @Override
    public int energyCapacity() {
        return Config.GRAVITY_FE_BUFFER.get();
    }

    /** Forge Energy it uses each tick it runs, for its field as set now. */
    public int energyPerTick() {
        if (isBox()) {
            return GravityField.fePerTickBox(width(), height(), depth(), strength, Config.GRAVITY_FE_BASE.get(), Config.GRAVITY_FE_PER_RADIUS_SQUARED.get());
        }
        return GravityField.fePerTick(radius(), strength, Config.GRAVITY_FE_BASE.get(), Config.GRAVITY_FE_PER_RADIUS_SQUARED.get());
    }

    @Override
    public Made made() {
        BlockState state = getBlockState();
        if (!(state.getBlock() instanceof GravityGeneratorBlock) || !state.getValue(GravityGeneratorBlock.LIT)) {
            return null;
        }
        // A box is a plane field's shape only: a point field is a sphere whatever its box is set to.
        return new Made(mode() == GravityMode.POINT, state.getValue(GravityGeneratorBlock.FACING), radius(), strength(),
                isBox() ? new Sides(width(), height(), depth()) : null);
    }

    @Override
    public void onLoad() {
        super.onLoad();
        com.voidreclaimer.space.GravityFields.add(this);
    }

    @Override
    public void setRemoved() {
        super.setRemoved();
        com.voidreclaimer.space.GravityFields.remove(this);
    }

    @Override
    public void onChunkUnloaded() {
        super.onChunkUnloaded();
        com.voidreclaimer.space.GravityFields.remove(this);
    }

    /** A setting changed: save it, and tell clients now, since their players move by it. */
    private void changed() {
        setChanged();
        com.voidreclaimer.space.GravityFields.changed(level);
        if (level != null && !level.isClientSide() && !Ships.lingering((ServerLevel) level, worldPosition)) {
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
        }
    }

    static void serverTick(Level level, BlockPos pos, BlockState state, GravityGeneratorBlockEntity generator) {
        int perTick = generator.energyPerTick();
        boolean lit = state.getValue(GravityGeneratorBlock.LIT);
        boolean runs = generator.switchedOn && !state.getValue(GravityGeneratorBlock.POWERED) && RelayPower.runs(generator.stored, lit, perTick, generator.energyCapacity());
        if (runs && generator.stored > 0) {
            generator.stored = RelayPower.after(generator.stored, perTick);
            generator.setChanged();
        }
        if (runs != lit) {
            level.setBlock(pos, state.setValue(GravityGeneratorBlock.LIT, runs), Block.UPDATE_ALL);
            com.voidreclaimer.space.GravityFields.changed(level);
        }
        if (level.getGameTime() % 20 == 0 && !Ships.lingering((ServerLevel) level, pos)) {
            int shown = generator.stored / 100;
            if (shown != generator.sent) {
                generator.sent = shown;
                level.sendBlockUpdated(pos, state, state, Block.UPDATE_CLIENTS);
            }
        }
    }

    @Override
    public Component getDisplayName() {
        return getBlockState().getBlock().getName();
    }

    /** Its screen; none for a spectator, who hears vanilla's "can't open". */
    @javax.annotation.Nullable
    @Override
    public net.minecraft.world.inventory.AbstractContainerMenu createMenu(int id, net.minecraft.world.entity.player.Inventory inventory, net.minecraft.world.entity.player.Player player) {
        return player.isSpectator() ? null : new GravityGeneratorMenu(id, inventory, this);
    }

    /** Where it is and whether it is opened from afar, for the client's menu: written here, so every way of opening it sends it. */
    @Override
    public void writeClientSideData(net.minecraft.world.inventory.AbstractContainerMenu menu, net.minecraft.network.RegistryFriendlyByteBuf buffer) {
        buffer.writeBlockPos(worldPosition);
        com.voidreclaimer.link.FarMenus.write(menu, buffer);
    }

    /** What a wrench's swap says: on or dark and why, the field, and the power. */
    public Component readout() {
        String state = stateName();
        return Component.translatable("message.void_reclaimer.gravity_generator." + state, modeName(), sizeName(), Math.round(strength * 100),
                stored, energyCapacity(), energyPerTick()).withStyle(isLit() ? ChatFormatting.AQUA : ChatFormatting.RED);
    }

    /**
     * On, or dark and why: "on", "switched_off" (by redstone, which overrides the switch, so it is named first), "switched_off_by_switch"
     * or "dark" (no power), as the readout's and the goggles' keys are named.
     */
    public String stateName() {
        return isLit() ? "on" : isPowered() ? "switched_off" : !switchedOn ? "switched_off_by_switch" : "dark";
    }

    /** "radius 16", or a box's three sides. */
    private Component sizeName() {
        return isBox() ? Component.translatable("gravity_size.void_reclaimer.box", width(), height(), depth())
                : Component.translatable("gravity_size.void_reclaimer.radius", radius());
    }

    private Component modeName() {
        return Component.translatable("gravity_mode.void_reclaimer." + mode.id());
    }

    /** Create's goggles. */
    @Override
    public boolean addToGoggleTooltip(List<Component> tooltip, boolean isPlayerSneaking) {
        com.voidreclaimer.compat.create.GoggleNames.add(tooltip, this);
        for (Component line : goggleLines()) {
            tooltip.add(Component.literal("    ").append(line));
        }
        return true;
    }

    /** The goggle lines without their title, for Jade, which has the block's name already. */
    @Override
    public void addMachineLines(List<Component> lines) {
        List<Component> all = goggleLines();
        lines.addAll(all.subList(1, all.size()));
    }

    /** A title, on or dark and why, the field, the power and its use. */
    public List<Component> goggleLines() {
        String state = stateName();
        return new ArrayList<>(List.of(
                Component.translatable("block.void_reclaimer.gravity_generator"),
                Component.translatable("goggles.void_reclaimer.gravity_generator." + state).withStyle(isLit() ? ChatFormatting.AQUA : ChatFormatting.RED),
                Component.translatable("goggles.void_reclaimer.gravity_generator.field", modeName(), sizeName(), Math.round(strength * 100)).withStyle(ChatFormatting.GRAY),
                com.voidreclaimer.energy.EnergyLine.goggles(stored, energyCapacity()),
                Component.translatable("goggles.void_reclaimer.gravity_generator.use", energyPerTick()).withStyle(ChatFormatting.GRAY)));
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
        tag.putString(MODE, mode.id());
        tag.putInt(RADIUS, radius);
        tag.putDouble(STRENGTH, strength);
        tag.putBoolean(BOX, box);
        tag.putInt(WIDTH, width);
        tag.putInt(HEIGHT, height);
        tag.putInt(DEPTH, depth);
        tag.putBoolean(ON, switchedOn);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        stored = Math.max(0, tag.getInt(ENERGY));
        mode = tag.contains(MODE) ? GravityMode.of(tag.getString(MODE)) : GravityMode.PLANE;
        radius = tag.contains(RADIUS) ? Math.max(1, tag.getInt(RADIUS)) : DEFAULT_RADIUS;
        strength = tag.contains(STRENGTH) ? GravityField.strength(tag.getDouble(STRENGTH)) : 1.0;
        // A generator saved before the box shape is a sphere, as it was.
        box = tag.getBoolean(BOX);
        width = tag.contains(WIDTH) ? Math.max(1, tag.getInt(WIDTH)) : 2 * DEFAULT_RADIUS;
        height = tag.contains(HEIGHT) ? Math.max(1, tag.getInt(HEIGHT)) : DEFAULT_RADIUS;
        depth = tag.contains(DEPTH) ? Math.max(1, tag.getInt(DEPTH)) : 2 * DEFAULT_RADIUS;
        // A generator saved before its switch is on, as it was.
        switchedOn = !tag.contains(ON) || tag.getBoolean(ON);
        com.voidreclaimer.space.GravityFields.changed(level);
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
