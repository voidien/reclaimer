package com.voidreclaimer.station;

import com.voidreclaimer.Config;
import com.voidreclaimer.link.RelayPower;
import com.voidreclaimer.registry.ModBlockEntities;
import com.voidreclaimer.ship.Ships;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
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
 * An Artificial Mass block. It runs on Forge Energy from any energy mod, a base plus more by the mass it is set to
 * ({@link MassRules#fePerTick}), and goes dark without it or under a redstone signal. While it runs it has {@link #pulledMass}: what
 * gravity fields pull on. Its one setting, the mass from 0 to 1, is kept with the block and sent to clients for the goggles.
 */
public class ArtificialMassBlockEntity extends BlockEntity implements com.simibubi.create.api.equipment.goggles.IHaveGoggleInformation,
        com.voidreclaimer.machine.MachineGoggles.Readout, net.minecraft.world.MenuProvider, com.voidreclaimer.api.gravity.PulledMass,
        ArtificialMassReadings, com.voidreclaimer.api.link.FarScreenHost {
    private static final String ENERGY = "energy";
    private static final String MASS = "mass";
    /** In the update tag only: the gravity where it stands, for a client's goggles. Never saved. */
    public static final String GRAVITY = "gravity";
    /** In the update tag only: which of the block's faces the gravity pulls toward, for a client's goggles. Never saved. */
    public static final String PULL_FACE = "pull_face";

    private final IEnergyStorage energy = new Energy();
    private int stored;
    private double mass = 1.0;
    /** What the client was last sent for the goggles, so an unchanged block sends nothing. */
    private int sent = -1;
    /** On a client, the gravity where it stands as last sent, in hundredths of normal gravity. */
    private int gravitySent;
    /** On a client, the face the gravity pulls toward as last sent (a {@link net.minecraft.core.Direction} index), or -1 for none. */
    private int faceSent = -1;

    public ArtificialMassBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.ARTIFICIAL_MASS.get(), pos, state);
    }

    /** Forge Energy input; nothing can be taken out. */
    public IEnergyStorage energy() {
        return energy;
    }

    public boolean isLit() {
        return getBlockState().getValue(ArtificialMassBlock.LIT);
    }

    /** Whether a redstone signal switches it off. */
    public boolean isPowered() {
        return getBlockState().getValue(ArtificialMassBlock.POWERED);
    }

    /** The mass it is set to, 0 to 1. */
    public double mass() {
        return mass;
    }

    /** The mass fields pull on now: what it is set to while it runs, nothing while it is dark or switched off. */
    @Override
    public double pulledMass() {
        return isLit() ? mass : 0.0;
    }

    /**
     * The gravity where it stands now, whether it runs or not, as a share of normal gravity along the world's axes: every field that
     * reaches it added up, (0, -1, 0) for normal gravity straight down. Zero where no field reaches, and on a client.
     */
    public net.minecraft.world.phys.Vec3 gravityHere() {
        if (!(level instanceof ServerLevel server)) {
            return net.minecraft.world.phys.Vec3.ZERO;
        }
        net.minecraft.world.phys.Vec3 at = Ships.worldCentre(server, worldPosition);
        return at == null ? net.minecraft.world.phys.Vec3.ZERO : MassPull.pullAt(server, at).scale(1.0 / com.voidreclaimer.space.GravityField.NORMAL);
    }

    /**
     * How strong the gravity where it stands is, whether it runs or not, in hundredths of normal gravity: on the server exactly what
     * {@link MassPull#push} reads for it, on a client what the server last sent, which is up to a second old.
     */
    public int gravityPercent() {
        if (level instanceof ServerLevel server) {
            return (int) Math.round(MassPull.felt(server, Ships.shipAt(server, worldPosition), this).length() / com.voidreclaimer.space.GravityField.NORMAL * 100.0);
        }
        return gravitySent;
    }

    /**
     * Which of the block's own faces the gravity where it stands pulls toward (the owner's answer of 2026-11-11: the goggles say which
     * way it pulls), or null where it is too weak to show as 1%. Aboard a vessel that is a face in the vessel's own grid, since the
     * reader stands on its deck; in the world it is the compass. On a client, what the server last sent.
     */
    @javax.annotation.Nullable
    public net.minecraft.core.Direction pullFace() {
        if (!(level instanceof ServerLevel server)) {
            return faceSent < 0 ? null : net.minecraft.core.Direction.from3DDataValue(faceSent);
        }
        var ship = Ships.shipAt(server, worldPosition);
        net.minecraft.world.phys.Vec3 pull = MassPull.felt(server, ship, this);
        if (pull.length() / com.voidreclaimer.space.GravityField.NORMAL < 0.005) {
            return null;
        }
        if (ship != null) {
            // Turned into the vessel's grid by its pose: the difference of two places a pull apart.
            net.minecraft.world.phys.Vec3 at = ship.logicalPose().transformPosition(net.minecraft.world.phys.Vec3.atCenterOf(worldPosition));
            pull = ship.logicalPose().transformPositionInverse(at.add(pull)).subtract(ship.logicalPose().transformPositionInverse(at));
        }
        return net.minecraft.core.Direction.getNearest(pull.x, pull.y, pull.z);
    }

    /** Sets the mass, kept to 0 up to 1; returns what it was set to. */
    public double setMass(double asked) {
        double next = MassRules.mass(asked);
        if (next != mass) {
            mass = next;
            setChanged();
            if (level != null && !level.isClientSide() && !Ships.lingering((ServerLevel) level, worldPosition)) {
                level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
            }
        }
        return mass;
    }

    public int storedEnergy() {
        return stored;
    }

    public int energyCapacity() {
        return Config.MASS_FE_BUFFER.get();
    }

    /** Forge Energy it uses each tick it runs, for its mass as set now. */
    public int energyPerTick() {
        return MassRules.fePerTick(mass, Config.MASS_FE_BASE.get(), Config.MASS_FE_PER_MASS.get());
    }

    static void serverTick(Level level, BlockPos pos, BlockState state, ArtificialMassBlockEntity mass) {
        int perTick = mass.energyPerTick();
        boolean lit = state.getValue(ArtificialMassBlock.LIT);
        boolean runs = !state.getValue(ArtificialMassBlock.POWERED) && RelayPower.runs(mass.stored, lit, perTick, mass.energyCapacity());
        if (runs && mass.stored > 0) {
            mass.stored = RelayPower.after(mass.stored, perTick);
            mass.setChanged();
        }
        if (runs != lit) {
            level.setBlock(pos, state.setValue(ArtificialMassBlock.LIT, runs), Block.UPDATE_ALL);
        }
        if (level.getGameTime() % 20 == 0 && !Ships.lingering((ServerLevel) level, pos)) {
            // The stored energy in hundreds, the gravity in hundredths and the face it pulls toward, as one number: any changing sends the block again.
            net.minecraft.core.Direction face = mass.pullFace();
            int shown = (mass.stored / 100 * 1000 + mass.gravityPercent()) * 7 + (face == null ? 6 : face.get3DDataValue());
            if (shown != mass.sent) {
                mass.sent = shown;
                level.sendBlockUpdated(pos, state, state, Block.UPDATE_CLIENTS);
            }
        }
    }

    @Override
    public void onLoad() {
        super.onLoad();
        MassPull.add(this);
    }

    @Override
    public void setRemoved() {
        super.setRemoved();
        MassPull.remove(this);
    }

    @Override
    public void onChunkUnloaded() {
        super.onChunkUnloaded();
        MassPull.remove(this);
    }

    /** Its goggles' state word: {@code on}, {@code switched_off} by a redstone signal, or {@code dark}; the readout reads it too. */
    public String stateName() {
        return isLit() ? "on" : isPowered() ? "switched_off" : "dark";
    }

    @Override
    public Component getDisplayName() {
        return getBlockState().getBlock().getName();
    }

    /** No screen for a spectator. */
    @Override
    @javax.annotation.Nullable
    public net.minecraft.world.inventory.AbstractContainerMenu createMenu(int id, net.minecraft.world.entity.player.Inventory inventory, net.minecraft.world.entity.player.Player player) {
        return player.isSpectator() ? null : new ArtificialMassMenu(id, inventory, this);
    }

    /** Tells the client's menu where the block is, and whether it is opened from afar. */
    @Override
    public void writeClientSideData(net.minecraft.world.inventory.AbstractContainerMenu menu, net.minecraft.network.RegistryFriendlyByteBuf buffer) {
        buffer.writeBlockPos(worldPosition);
        com.voidreclaimer.link.FarMenus.write(menu, buffer);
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

    /** A title, on or dark and why, the mass, the gravity where it stands and which way it pulls, the power and its use. */
    public List<Component> goggleLines() {
        net.minecraft.core.Direction face = pullFace();
        return new ArrayList<>(List.of(
                Component.translatable("block.void_reclaimer.artificial_mass"),
                Component.translatable("goggles.void_reclaimer.gravity_generator." + stateName()).withStyle(isLit() ? ChatFormatting.AQUA : ChatFormatting.RED),
                Component.translatable("goggles.void_reclaimer.artificial_mass.mass", Math.round(mass * 100)).withStyle(ChatFormatting.GRAY),
                (face == null ? Component.translatable("goggles.void_reclaimer.artificial_mass.gravity", gravityPercent())
                        : Component.translatable("goggles.void_reclaimer.artificial_mass.gravity_toward", gravityPercent(),
                                Component.translatable("goggles.void_reclaimer.artificial_mass.toward." + face.getSerializedName()))).withStyle(ChatFormatting.GRAY),
                com.voidreclaimer.energy.EnergyLine.goggles(stored, energyCapacity()),
                Component.translatable("goggles.void_reclaimer.gravity_generator.use", energyPerTick()).withStyle(ChatFormatting.GRAY)));
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        CompoundTag tag = saveCustomOnly(registries);
        tag.putInt(GRAVITY, gravityPercent());
        net.minecraft.core.Direction face = pullFace();
        tag.putInt(PULL_FACE, face == null ? -1 : face.get3DDataValue());
        return tag;
    }

    @Override
    public net.minecraft.network.protocol.Packet<net.minecraft.network.protocol.game.ClientGamePacketListener> getUpdatePacket() {
        return net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket.create(this);
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putInt(ENERGY, stored);
        tag.putDouble(MASS, mass);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        stored = Math.max(0, tag.getInt(ENERGY));
        mass = tag.contains(MASS) ? MassRules.mass(tag.getDouble(MASS)) : 1.0;
        gravitySent = Math.max(0, tag.getInt(GRAVITY));
        faceSent = tag.contains(PULL_FACE) ? Math.max(-1, Math.min(5, tag.getInt(PULL_FACE))) : -1;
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
