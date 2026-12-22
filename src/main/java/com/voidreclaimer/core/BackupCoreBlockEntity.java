package com.voidreclaimer.core;

import com.voidreclaimer.Config;
import com.voidreclaimer.registry.ModBlockEntities;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.StringUtil;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/** A placed Backup Core: its owner, name and stored respawn charges. Sunlight slowly adds charges. */
public final class BackupCoreBlockEntity extends BlockEntity implements com.voidreclaimer.api.control.NamedBlock, com.simibubi.create.api.equipment.goggles.IHaveGoggleInformation, com.voidreclaimer.machine.MachineGoggles.Readout {
    public static final int MAX_NAME_LENGTH = 24;
    private static final int SUN_UPDATE_TICKS = 20;

    @Nullable
    private UUID owner;
    /** The core's own id, kept wherever it goes: built into a station, set down again or carried through the portal. */
    private UUID id = UUID.randomUUID();
    private String name = "";
    /**
     * Whether its name was given (an anvil's, a broken core's given name, a rename) rather than its default "Core N"
     * ({@code n1205c-names-core-item-default}): only a given name rides on its item when it is broken, so a default name is
     * numbered afresh when the core is set down again.
     */
    private boolean nameGiven;
    private int charges;
    private int sunProgress;
    /** Whether this block entity, in its place, has made sure its owner's list has it; a core that moved is a new one, so this starts false. */
    private boolean listed;
    private int relistIn;
    /** Its place in the line for a slot of its owner's list, counting from 1, or 0 when it is not waiting. Kept current on the server once a second, and sent. */
    private int place;

    public BackupCoreBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.BACKUP_CORE.get(), pos, state);
    }

    @Nullable
    public UUID owner() {
        return owner;
    }

    public UUID id() {
        return id;
    }

    public boolean isOwnedBy(UUID player) {
        return player.equals(owner);
    }

    @Override
    public String name() {
        return name;
    }

    public int charges() {
        return charges;
    }

    /** Its place in the line for a slot, counting from 1, as of the last second: 0 when it is not waiting. */
    public int waitingPlace() {
        return place;
    }

    /** Fraction 0..1 toward the next sunlight charge. */
    /** Create's goggles: its given name ({@code GoggleNames}), then its lines, which the client already has for its screen. */
    @Override
    public boolean addToGoggleTooltip(java.util.List<net.minecraft.network.chat.Component> tooltip, boolean isPlayerSneaking) {
        com.voidreclaimer.compat.create.GoggleNames.add(tooltip, this);
        for (net.minecraft.network.chat.Component line : goggleLines()) {
            tooltip.add(net.minecraft.network.chat.Component.literal("    ").append(line));
        }
        return true;
    }

    /** The goggle lines without the block's name, for Jade, which says that and the given name itself ({@code BlockNameLine}). */
    @Override
    public void addMachineLines(java.util.List<net.minecraft.network.chat.Component> lines) {
        java.util.List<net.minecraft.network.chat.Component> all = goggleLines();
        lines.addAll(all.subList(1, all.size()));
    }

    /** The goggle lines: the block's name (never its given one, which each reader adds, so it shows once), why it is not on the list when it waits for a slot, charges and the sunlight gathered towards the next one, or that it is full. */
    public java.util.List<net.minecraft.network.chat.Component> goggleLines() {
        java.util.List<net.minecraft.network.chat.Component> lines = new java.util.ArrayList<>();
        lines.add(net.minecraft.network.chat.Component.translatable("block.void_reclaimer.backup_core"));
        if (place > 0) {
            lines.add(net.minecraft.network.chat.Component.translatable("goggles.void_reclaimer.backup_core.waiting", place)
                    .withStyle(net.minecraft.ChatFormatting.GOLD));
        }
        lines.add(net.minecraft.network.chat.Component.translatable("goggles.void_reclaimer.backup_core.charges", charges(), com.voidreclaimer.core.CoreCharging.MAX_CHARGES)
                .withStyle(net.minecraft.ChatFormatting.AQUA));
        if (charges >= CoreCharging.MAX_CHARGES) {
            lines.add(net.minecraft.network.chat.Component.translatable("goggles.void_reclaimer.backup_core.full").withStyle(net.minecraft.ChatFormatting.GRAY));
            return lines;
        }
        lines.add(net.minecraft.network.chat.Component.translatable("goggles.void_reclaimer.backup_core.sun", Math.round(sunFraction() * 100))
                .withStyle(net.minecraft.ChatFormatting.GRAY));
        com.voidreclaimer.machine.Sunlight.sayShaded(lines, level, worldPosition);
        return lines;
    }

    public float sunFraction() {
        return charges >= CoreCharging.MAX_CHARGES ? 0f : CoreCharging.fraction(sunProgress, Config.CORE_SUN_TICKS.get());
    }

    /** Its owner places it: {@code given} says whether {@code name} came from its item, or is the default "Core N". */
    void setOwner(UUID owner, String name, boolean given) {
        this.owner = owner;
        this.name = name;
        this.nameGiven = given;
        changed();
    }

    /** Renames it, cleaned and cut at {@link #MAX_NAME_LENGTH}; an empty name gives it back its default "Core N", by its slot on its owner's list. */
    @Override
    public void setName(String name) {
        String clean = cleanName(name);
        this.nameGiven = !clean.isEmpty();
        this.name = clean.isEmpty() && level instanceof net.minecraft.server.level.ServerLevel server ? BackupCores.defaultName(server, this) : clean;
        changed();
    }

    public void setCharges(int charges) {
        this.charges = Math.max(0, Math.min(CoreCharging.MAX_CHARGES, charges));
        changed();
    }

    /** Whether its name was given rather than its default "Core N"; only a given name stays on its item when it is broken. */
    public boolean nameGiven() {
        return nameGiven && !name.isEmpty();
    }

    /**
     * Whether {@code name} has the shape of a default name ("Core N" in the server's language): how a core saved before
     * {@code name_given} existed tells a default name from a given one.
     */
    static boolean looksDefault(String name) {
        String marker = "\u0001";
        String shape = net.minecraft.network.chat.Component.translatable("block.void_reclaimer.backup_core.default_name", marker).getString();
        int at = shape.indexOf(marker);
        if (at < 0) {
            return false;
        }
        String regex = java.util.regex.Pattern.quote(shape.substring(0, at)) + "\\d+" + java.util.regex.Pattern.quote(shape.substring(at + marker.length()));
        return name.matches(regex);
    }

    public static String cleanName(String name) {
        String clean = StringUtil.filterText(name).strip();
        return clean.length() > MAX_NAME_LENGTH ? clean.substring(0, MAX_NAME_LENGTH) : clean;
    }

    /** The sky light a core at {@code pos} charges by: the server's charging and the core screen's "why" both read it. */
    public static int skyLight(Level level, BlockPos pos) {
        return Math.max(0, level.getBrightness(LightLayer.SKY, pos.above()) - com.voidreclaimer.machine.Sunlight.skyDarken(level));
    }

    static void serverTick(Level level, BlockPos pos, BlockState state, BackupCoreBlockEntity core) {
        // Nothing lists a core again when it moves (its block is new, wherever it went), so the core does it: once its owner is online.
        if (!core.listed && core.owner != null && --core.relistIn <= 0 && level instanceof ServerLevel serverLevel) {
            core.relistIn = SUN_UPDATE_TICKS;
            core.listed = BackupCores.relist(serverLevel, core);
        }
        if (level.getGameTime() % SUN_UPDATE_TICKS == 0 && level instanceof ServerLevel serverLevel && core.owner != null) {
            // Once a second: where it stands in the line for a slot, for its goggles. Nothing is said while the owner is offline.
            int now = BackupCores.placeOf(serverLevel, core);
            if (now >= 0 && now != core.place) {
                core.place = now;
                core.setChanged();
                level.sendBlockUpdated(pos, state, state, Block.UPDATE_CLIENTS);
            }
        }
        if (level.getGameTime() % SUN_UPDATE_TICKS != 0 || core.charges >= CoreCharging.MAX_CHARGES) {
            return;
        }
        // The world's light under a ship's hull stays open, as the ship's blocks are in its plot, so the hull is looked for too.
        int sky = com.voidreclaimer.machine.Sunlight.at(level, pos);
        CoreCharging.State next = CoreCharging.sunTick(core.charges, core.sunProgress, SUN_UPDATE_TICKS, sky, Config.CORE_SUN_TICKS.get());
        core.sunProgress = next.progress();
        if (next.charges() != core.charges) {
            core.charges = next.charges();
            core.changed();
        } else {
            // Keep an open core screen's sunlight bar current; owners' core lists only track charges.
            core.setChanged();
            level.sendBlockUpdated(pos, state, state, Block.UPDATE_CLIENTS);
        }
    }

    private void changed() {
        setChanged();
        if (level instanceof ServerLevel serverLevel) {
            serverLevel.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
            BackupCores.onCoreChanged(serverLevel, this);
        }
    }

    /**
     * A Backup Core item renamed in an anvil, or the item of a broken core, names the core it becomes ({@code cp-names-kept}): the name is
     * cleaned and cut as a rename's is. With no name it is "Core N" once its owner places it ({@link BackupCores#register}).
     */
    @Override
    protected void applyImplicitComponents(DataComponentInput input) {
        super.applyImplicitComponents(input);
        net.minecraft.network.chat.Component custom = input.get(net.minecraft.core.component.DataComponents.CUSTOM_NAME);
        if (custom != null) {
            name = cleanName(custom.getString());
            nameGiven = !name.isEmpty();
        }
    }

    /**
     * Breaking the core keeps a given name on the item (its loot table copies {@code minecraft:custom_name}); a default "Core N" is
     * left off, so the item stacks with fresh cores and the core is numbered afresh when set down ({@code n1205c-names-core-item-default}).
     */
    @Override
    protected void collectImplicitComponents(net.minecraft.core.component.DataComponentMap.Builder components) {
        super.collectImplicitComponents(components);
        components.set(net.minecraft.core.component.DataComponents.CUSTOM_NAME, nameGiven() ? net.minecraft.network.chat.Component.literal(name) : null);
    }

    /** Its name is saved as {@code name}, as before, never twice. */
    @Override
    public void removeComponentsFromTag(CompoundTag tag) {
        super.removeComponentsFromTag(tag);
        tag.remove("name");
        tag.remove("name_given");
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        if (owner != null) {
            tag.putUUID("owner", owner);
        }
        tag.putUUID("core_id", id);
        tag.putString("name", name);
        tag.putBoolean("name_given", nameGiven);
        tag.putInt("charges", charges);
        tag.putInt("sun_progress", sunProgress);
        tag.putInt("place", place);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        owner = tag.hasUUID("owner") ? tag.getUUID("owner") : null;
        if (tag.hasUUID("core_id")) {
            id = tag.getUUID("core_id");
        }
        name = tag.getString("name");
        // A core saved before name_given: a name with the default's shape is taken as the default, any other as given.
        nameGiven = tag.contains("name_given") ? tag.getBoolean("name_given") : !name.isEmpty() && !looksDefault(name);
        charges = Math.max(0, Math.min(CoreCharging.MAX_CHARGES, tag.getInt("charges")));
        sunProgress = Math.max(0, tag.getInt("sun_progress"));
        place = Math.max(0, tag.getInt("place"));
    }

    /** The client screen shows name, charges and sunlight progress. */
    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        return saveCustomOnly(registries);
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }
}
