package com.voidreclaimer.machine;

import com.voidreclaimer.Config;
import com.voidreclaimer.registry.ModBlockEntities;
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
 * A Solar Panel: it reads the effective sky light above it once a second, as a Backup Core and the Solar Trackers do, and makes
 * {@code solarPanelFePerTick} in deep space's sun, less in dimmer light ({@link SolarPanelRules}), into a {@code solarPanelBuffer}
 * buffer. Touching panels share what they hold, so a layer of them is one source. Each tick it pushes what it holds into every
 * touching block that takes Forge Energy, and cables can also pull from it. Nothing from outside can be put in.
 */
public class SolarPanelBlockEntity extends BlockEntity implements com.simibubi.create.api.equipment.goggles.IHaveGoggleInformation, MachineGoggles.Readout, com.voidreclaimer.energy.NeighbourEnergy.Owner {
    private static final String ENERGY = "energy";
    private final IEnergyStorage energy = new Energy();
    /** Where {@link #share}'s bits for the sides with no block entity start, above its six for the sides with a panel. */
    private static final int BARE = 8;
    /** Each neighbour's energy handle, kept between ticks on the server (row {@code n1201d-perf-energy-capcache}). */
    private final com.voidreclaimer.energy.NeighbourEnergy neighbours = new com.voidreclaimer.energy.NeighbourEnergy(this);
    private int stored;
    /** The effective sky light it last made energy by; -1 until it first looks. */
    private int light = -1;
    /** How much its top faces the sky, 0 to 1: always 1 in the world, and by the ship's turn aboard a ship. */
    private float facing = 1f;
    /** What the client was last sent for the goggles, so an unchanged panel sends nothing. */
    private int sent = -1;

    public SolarPanelBlockEntity(BlockPos pos, BlockState state) {
        this(ModBlockEntities.SOLAR_PANEL.get(), pos, state);
    }

    /** For a block that makes power as a panel does over more sheet than its own top ({@link SolarWingBlockEntity}). */
    protected SolarPanelBlockEntity(net.minecraft.world.level.block.entity.BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    /** The light it is shown to work by, when that is not the light on its own top. */
    protected final void lit(int light) {
        this.light = light;
    }

    /** Forge Energy out: cables can pull it; nothing goes in. */
    public IEnergyStorage energy() {
        return energy;
    }

    /** Its neighbours' energy handles, kept between ticks; tests read when they are built afresh. */
    @Override
    public com.voidreclaimer.energy.NeighbourEnergy neighbourEnergy() {
        return neighbours;
    }

    public int storedEnergy() {
        return stored;
    }

    public int energyCapacity() {
        return Config.SOLAR_PANEL_BUFFER.get();
    }

    /** The effective sky light it makes energy by, 0 to 15. */
    public int light() {
        return Math.max(0, light);
    }

    /** How much its top faces the sky, 0 to 1: 1 in the world, and by how its ship is turned aboard one. */
    public float facing() {
        return facing;
    }

    /** Forge Energy it makes each tick in the light it has now. */
    public int generation() {
        return Config.isEnabled("solarPanel") ? SolarPanelRules.gain(light(), Config.SOLAR_PANEL_FE_PER_TICK.get(), facing) : 0;
    }

    /**
     * Reads the light and its facing again. The server's tick calls it once a second. Aboard a ship the light is read in the ship's
     * plot, which knows nothing of how the ship is turned, so the facing comes from the ship's own rotation: its top, the plot's up,
     * turned into the world (the owner's answer of 2026-11-08).
     */
    public void refresh() {
        if (level instanceof net.minecraft.server.level.ServerLevel server) {
            light = Sunlight.at(level, worldPosition);
            var ship = com.voidreclaimer.ship.Ships.shipAt(server, worldPosition);
            facing = ship == null ? 1f
                    : SolarPanelRules.facing(com.voidreclaimer.ship.Ships.orientation(ship).transform(new org.joml.Vector3d(0, 1, 0)).y);
        }
    }

    static void serverTick(Level level, BlockPos pos, BlockState state, SolarPanelBlockEntity panel) {
        // Once a second, at a tick of its own by where it stands: the light, and what the goggles show.
        boolean look = Sunlight.looksNow(level.getGameTime(), pos);
        if (panel.light < 0 || look) {
            panel.refresh();
        }
        int before = panel.stored;
        panel.stored = SolarPanelRules.charge(panel.stored, panel.generation(), panel.energyCapacity());
        int sides = panel.share(level, pos);
        panel.push(level, pos, sides);
        if (panel.stored != before) {
            panel.setChanged();
        }
        if (look) {
            int shown = java.util.Objects.hash(panel.light(), Math.round(panel.facing * 100f), panel.stored / 100, panel.generation());
            if (shown != panel.sent) {
                panel.sent = shown;
                level.sendBlockUpdated(pos, state, state, Block.UPDATE_CLIENTS);
            }
        }
    }

    /**
     * Hands power on to each touching panel with less, half the difference as touching ship lights do ({@code LightPower.share}),
     * so a layer of panels evens out and is one source: a machine or a cable on any panel of it draws on all of them (the owner's
     * idea of 2026-11-08). Power only runs downhill, never back and forth. Returns what it found for {@link #push}, one bit a side by its
     * ordinal: the sides it found a Solar Panel on, to pass over, and above them ({@link #BARE}) the sides it found no block entity on,
     * to look up straight rather than through the cache. It looks at every side while it holds anything for {@link #push} to hand on, so a
     * panel down to its last 1 FE, which shares with no panel, still marks its bare sides and never puts air or a plain block through the
     * cache (the review of 2026-12-01).
     */
    private int share(Level level, BlockPos pos) {
        int sides = 0;
        for (Direction side : Direction.values()) {
            if (stored <= 0) {
                return sides;
            }
            BlockPos next = pos.relative(side);
            if (!level.isLoaded(next)) {
                continue;
            }
            BlockEntity there = level.getBlockEntity(next);
            if (there == null) {
                sides |= 1 << side.ordinal() + BARE;
            }
            if (there instanceof SolarPanelBlockEntity other) {
                if (other.getType() == ModBlockEntities.SOLAR_PANEL.get()) {
                    sides |= 1 << side.ordinal();
                }
                if (stored <= 1) {
                    continue;
                }
                int moved = com.voidreclaimer.hull.LightPower.share(stored, other.stored, other.energyCapacity() - other.stored);
                if (moved > 0) {
                    stored -= moved;
                    other.stored += moved;
                    other.setChanged();
                }
            }
        }
        return sides;
    }

    /**
     * Hands what it holds to every touching block that takes Forge Energy. A panel takes none this way (its energy never receives):
     * panels share by {@link #share}, so the sides in {@code panels} that {@link #share} found a Solar Panel on are not asked (2026-12-01,
     * {@code energy-neighbour-scans-every-tick}). A side's handle comes from {@link #neighbours}, kept between ticks and built afresh
     * every few seconds ({@link com.voidreclaimer.energy.NeighbourEnergy}), except a side {@link #share} found no block entity on, which
     * is looked up straight: that lookup is cheap, and the cache cost more than it saved on a bare side (2026-12-01, {@code energy-capcache}).
     */
    void push(Level level, BlockPos pos, int sides) {
        for (Direction side : Direction.values()) {
            if (stored <= 0) {
                return;
            }
            if ((sides & 1 << side.ordinal()) != 0) {
                continue;
            }
            IEnergyStorage target = neighbours.get(side, (sides & 1 << side.ordinal() + BARE) != 0);
            if (target != null && target.canReceive()) {
                stored -= Math.max(0, Math.min(stored, target.receiveEnergy(stored, false)));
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
        return Component.translatable("message.void_reclaimer.solar_panel.state", generation(), stored, energyCapacity())
                .withStyle(generation() > 0 ? ChatFormatting.GOLD : ChatFormatting.GRAY);
    }

    @Override
    public boolean addToGoggleTooltip(java.util.List<Component> tooltip, boolean isPlayerSneaking) {
        com.voidreclaimer.compat.create.GoggleNames.add(tooltip, this);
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

    /** The goggle lines: a title, then the light and what it makes, and the buffer. */
    public java.util.List<Component> goggleLines() {
        Component sun = light() > 0
                ? Component.translatable("goggles.void_reclaimer.solar_panel.sunlight", Math.round(SolarOutput.share(light()) * 100f), generation())
                        .withStyle(ChatFormatting.GRAY)
                : Component.translatable("goggles.void_reclaimer.solar_panel.dark").withStyle(ChatFormatting.GOLD);
        java.util.List<Component> lines = new java.util.ArrayList<>();
        lines.add(Component.translatable("block.void_reclaimer.solar_panel"));
        lines.add(sun);
        if (light() > 0) {
            Sunlight.sayShaded(lines, level, worldPosition);
        }
        if (facing < 0.995f) {
            lines.add(Component.translatable("goggles.void_reclaimer.solar_panel.facing", Math.round(facing * 100f))
                    .withStyle(facing > 0f ? ChatFormatting.GRAY : ChatFormatting.GOLD));
        }
        lines.add(com.voidreclaimer.energy.EnergyLine.goggles(stored, energyCapacity()));
        return lines;
    }

    /** The client gets what the goggles show: the light and the buffer. */
    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        CompoundTag tag = saveCustomOnly(registries);
        tag.putInt("sky_light", light());
        tag.putFloat("facing", facing);
        return tag;
    }

    @Override
    public net.minecraft.network.protocol.Packet<net.minecraft.network.protocol.game.ClientGamePacketListener> getUpdatePacket() {
        return net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket.create(this);
    }

    @Override
    public void handleUpdateTag(CompoundTag tag, HolderLookup.Provider registries) {
        super.handleUpdateTag(tag, registries);
        light = tag.getInt("sky_light");
        facing = tag.contains("facing") ? tag.getFloat("facing") : 1f;
    }

    /** Every update after the first reaches a client here, not through {@link #handleUpdateTag}: it reads what that reads. */
    @Override
    public void onDataPacket(net.minecraft.network.Connection connection, net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket packet,
                             HolderLookup.Provider registries) {
        handleUpdateTag(packet.getTag(), registries);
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

    private final class Energy implements IEnergyStorage {
        @Override
        public int receiveEnergy(int maxReceive, boolean simulate) {
            return 0;
        }

        @Override
        public int extractEnergy(int maxExtract, boolean simulate) {
            int taken = Math.max(0, Math.min(maxExtract, stored));
            if (!simulate && taken > 0) {
                stored -= taken;
                setChanged();
            }
            return taken;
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
            return false;
        }
    }
}
