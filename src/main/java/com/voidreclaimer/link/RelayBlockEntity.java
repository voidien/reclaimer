package com.voidreclaimer.link;

import com.voidreclaimer.Config;
import com.voidreclaimer.registry.ModBlockEntities;
import com.voidreclaimer.ship.ShipTickets;
import com.voidreclaimer.ship.Ships;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.energy.IEnergyStorage;

/**
 * A Relay. It runs on Forge Energy from any energy mod, through the standard capability, and goes dark without it. Its id lasts as long
 * as the block does, wherever a ship takes it, because a position on a ship means nothing. It writes its own row in the {@link RelayList}.
 * While it has power it holds its ship loaded, so the ship can go on drifting and the relay on spending energy with nobody near.
 */
public class RelayBlockEntity extends BlockEntity implements IonShieldable, com.voidreclaimer.registry.KeepsUnread, net.minecraft.world.Clearable, com.simibubi.create.api.equipment.goggles.IHaveGoggleInformation, com.voidreclaimer.machine.MachineGoggles.Readout {
    private static final String ID = "relay_id";
    private static final String ENERGY = "energy";
    private static final String ION_SHIELD = "ion_shield";
    private static final String KEPT_ION_SHIELDS = "kept_ion_shields";
    private static final int NOTE_TICKS = 20;

    private final IEnergyStorage energy = new Energy();
    private UUID id = UUID.randomUUID();
    private int stored;
    /** What the client was last sent for the goggles, so an unchanged relay sends nothing. */
    private int sent = -1;
    /** The reach, as the server last sent it: a client has no server to work it out from. */
    private double sentRange;
    /** On a client, the relays in this dimension as the server said: the list is the server's. */
    private int sentRelays;
    /** On a client, how many shields it keeps that can't be read, as the server said: the kept shields themselves stay there. */
    private int sentUnread;
    private ItemStack ionShield = ItemStack.EMPTY;
    /** Saved ion shields that can't be read whole (a mod gone), or had no room, as saved: written back, never dropped (extensibility rule 9). */
    private java.util.List<CompoundTag> keptShields = java.util.List.of();

    public RelayBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.RELAY.get(), pos, state);
    }

    public UUID id() {
        return id;
    }

    public boolean isLit() {
        return getBlockState().getValue(RelayBlock.LIT);
    }

    /** Forge Energy input; nothing can be taken out. */
    public IEnergyStorage energy() {
        return energy;
    }

    @Override
    public ItemStack ionShield() {
        return ionShield.copy();
    }

    /** Its one list: the ion shield it kept as saved because it can't read it. */
    @Override
    public java.util.List<com.voidreclaimer.registry.KeepsUnread.KeptList> keptLists() {
        return java.util.List.of(new com.voidreclaimer.registry.KeepsUnread.KeptList(KEPT_ION_SHIELDS, entry -> entry, () -> keptShields, list -> keptShields = list));
    }

    @Override
    public java.util.List<CompoundTag> keptIonShields() {
        return keptShields;
    }

    @Override
    public void setKeptIonShields(java.util.List<CompoundTag> kept) {
        keptShields = java.util.List.copyOf(kept);
        setChanged();
    }

    /** Emptied of its shields, as a ship empties a block it has copied aboard (the copy keeps them): nothing then drops as it goes. */
    @Override
    public void clearContent() {
        ionShield = ItemStack.EMPTY;
        keptShields = java.util.List.of();
    }

    /** Kept shields that can't be read go with its item, whole (L134); those that can be read drop as it goes ({@link IonShields#dropAsItGoes}). */
    @Override
    protected void collectImplicitComponents(net.minecraft.core.component.DataComponentMap.Builder components) {
        super.collectImplicitComponents(components);
        com.voidreclaimer.registry.SavedStacks.carryUnread(components, this, components(), level == null ? null : level.registryAccess());
    }

    /** Set down from the item of a broken one, it keeps again the shields that one could not read (L134). */
    @Override
    protected void applyImplicitComponents(DataComponentInput input) {
        super.applyImplicitComponents(input);
        com.voidreclaimer.registry.SavedStacks.keepCarried(input.get(com.voidreclaimer.registry.ModDataComponents.KEPT_UNREAD.get()), this);
    }

    @Override
    public void setIonShield(ItemStack stack) {
        ionShield = stack.copy();
        setChanged();
    }

    public int storedEnergy() {
        return stored;
    }

    public int energyCapacity() {
        return Config.LINK_RELAY_FE_BUFFER.get();
    }

    public int energyPerTick() {
        return Config.LINK_RELAY_FE_PER_TICK.get();
    }

    /**
     * Takes {@code cost} Forge Energy for one modem message from this relay's buffer, if {@link RelayPower#canSend} says it may, and says
     * whether it did. Server thread only.
     */
    public boolean spendOnMessage(int cost) {
        if (!RelayPower.canSend(stored, cost, energyPerTick(), energyCapacity())) {
            return false;
        }
        if (cost > 0) {
            stored = RelayPower.after(stored, cost);
            setChanged();
        }
        return true;
    }

    /** How many relays this level knows, this one included once it has ticked. */
    public int relaysInLevel() {
        if (level != null && level.isClientSide()) {
            return sentRelays;
        }
        return level instanceof ServerLevel server ? Relays.of(server).relays().size() : 0;
    }

    /** How far it reaches now, in blocks, while it has power. */
    public double range() {
        if (level != null && level.isClientSide()) {
            return sentRange;
        }
        return level == null || level.getServer() == null ? 0.0 : Signal.relayRange(level.getServer());
    }

    /** How many ion shields it keeps that can't be read (a missing mod's). */
    public int unreadShields() {
        return level != null && level.isClientSide() ? sentUnread : com.voidreclaimer.registry.KeepsUnread.count(this);
    }

    /** What a right-click says. */
    public Component readout() {
        boolean lit = isLit();
        MutableComponent line = Component.translatable(lit ? "message.void_reclaimer.relay.online" : "message.void_reclaimer.relay.dark",
                stored, energyCapacity(), energyPerTick(), relaysInLevel(), (long) range()).withStyle(lit ? ChatFormatting.AQUA : ChatFormatting.RED);
        return shielded() ? line.append(Component.translatable("message.void_reclaimer.relay.shielded")) : line;
    }

    static void serverTick(Level level, BlockPos pos, BlockState state, RelayBlockEntity relay) {
        int perTick = relay.energyPerTick();
        boolean lit = state.getValue(RelayBlock.LIT);
        boolean runs = RelayPower.runs(relay.stored, lit, perTick, relay.energyCapacity());
        if (runs && relay.stored > 0) {
            relay.stored = RelayPower.after(relay.stored, perTick);
            relay.setChanged();
        }
        if (runs != lit) {
            level.setBlock(pos, state.setValue(RelayBlock.LIT, runs), Block.UPDATE_ALL);
        }
        if (runs != lit || level.getGameTime() % NOTE_TICKS == 0) {
            relay.note((ServerLevel) level, runs);
        }
        if (runs != lit) {
            // After the block and the list say so: a listener reads the Relay as it now is.
            net.neoforged.neoforge.common.NeoForge.EVENT_BUS.post(new com.voidreclaimer.api.event.RelayPowerEvent((ServerLevel) level, pos, relay.id, runs));
        }
        if (level.getGameTime() % 20 == 0 && !Ships.lingering((ServerLevel) level, pos)) {
            int shown = java.util.Objects.hash(relay.stored / 100, relay.shielded(), (long) relay.range(), relay.relaysInLevel(), relay.unreadShields());
            if (shown != relay.sent) {
                relay.sent = shown;
                level.sendBlockUpdated(pos, state, state, Block.UPDATE_CLIENTS);
            }
        }
    }

    /** Create's goggles: on or dark, power and reach, in the lines {@link #goggleLines} gives. */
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

    /** The goggle lines: a title, on or dark, power and its use, reach, the relays in this dimension and the shields kept for a missing mod, which the server sends. */
    public java.util.List<Component> goggleLines() {
        java.util.List<Component> lines = new java.util.ArrayList<>(java.util.List.of(
                Component.translatable("block.void_reclaimer.relay"),
                Component.translatable(isLit() ? "goggles.void_reclaimer.relay.online" : "goggles.void_reclaimer.relay.dark").withStyle(isLit() ? ChatFormatting.AQUA : ChatFormatting.RED),
                com.voidreclaimer.energy.EnergyLine.goggles(stored, energyCapacity()),
                Component.translatable("goggles.void_reclaimer.relay.reach", energyPerTick(), (long) range()).withStyle(ChatFormatting.GRAY),
                Component.translatable("goggles.void_reclaimer.relay.count", relaysInLevel()).withStyle(ChatFormatting.GRAY)));
        if (shielded()) {
            lines.add(Component.translatable("goggles.void_reclaimer.relay.shielded").withStyle(ChatFormatting.GRAY));
        }
        int unread = unreadShields();
        if (unread > 0) {
            com.voidreclaimer.machine.MachineGoggles.say(lines, ChatFormatting.YELLOW, "fabricator.unread", unread);
        }
        return lines;
    }

    /** The client gets what the goggles show: the power, the shield, and the reach and relays, which only the server can work out. */
    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        CompoundTag tag = saveCustomOnly(registries);
        // What it keeps unread stays on the server, so the client doesn't log it at every update: it is told only how many.
        tag.remove(KEPT_ION_SHIELDS);
        tag.putInt("unread", unreadShields());
        tag.putDouble("range", range());
        tag.putInt("relays", relaysInLevel());
        return tag;
    }

    @Override
    public net.minecraft.network.protocol.Packet<net.minecraft.network.protocol.game.ClientGamePacketListener> getUpdatePacket() {
        return net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket.create(this);
    }

    /** Writes this relay's row. A removed ship's plot lingers for a while, and a block in it must not put back the row that left with the ship. */
    private void note(ServerLevel level, boolean lit) {
        ServerSubLevel ship = Ships.shipAt(level, worldPosition);
        if (ship == null && Ships.inPlots(level, worldPosition)) {
            return;
        }
        Vec3 middle = Vec3.atCenterOf(worldPosition);
        Vec3 place = ship == null ? middle : ship.logicalPose().transformPosition(middle);
        Relays.note(level, new RelayList.Entry(id, worldPosition, place, lit, Optional.ofNullable(ship).map(ServerSubLevel::getUniqueId), shielded()));
        if (ship != null) {
            if (lit) {
                ShipTickets.hold(level, ship, id);
            } else {
                ShipTickets.release(level, ship, id);
            }
        }
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putUUID(ID, id);
        tag.putInt(ENERGY, stored);
        if (!ionShield.isEmpty()) {
            tag.put(ION_SHIELD, ionShield.save(registries));
        }
        if (!keptShields.isEmpty()) {
            net.minecraft.nbt.ListTag kept = new net.minecraft.nbt.ListTag();
            keptShields.forEach(entry -> kept.add(entry.copy()));
            tag.put(KEPT_ION_SHIELDS, kept);
        }
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        if (tag.hasUUID(ID)) {
            id = tag.getUUID(ID);
        }
        stored = Math.max(0, tag.getInt(ENERGY));
        // Only the client is sent this (getUpdateTag); a save has none.
        sentRange = tag.getDouble("range");
        sentRelays = tag.getInt("relays");
        sentUnread = tag.getInt("unread");
        // Read strictly: a shield that can't be read whole waits as saved, and one put in meanwhile keeps the slot.
        java.util.List<CompoundTag> saved = new java.util.ArrayList<>();
        if (tag.contains(ION_SHIELD, net.minecraft.nbt.Tag.TAG_COMPOUND)) {
            saved.add(tag.getCompound(ION_SHIELD));
        }
        saved.addAll(com.voidreclaimer.registry.SavedStacks.entries(tag.getList(KEPT_ION_SHIELDS, net.minecraft.nbt.Tag.TAG_COMPOUND)));
        net.minecraft.core.NonNullList<ItemStack> slot = net.minecraft.core.NonNullList.withSize(1, ItemStack.EMPTY);
        keptShields = com.voidreclaimer.registry.SavedStacks.fill(saved, slot, entry -> 0, entry -> entry, registries, "A Link Relay's ion shield");
        ionShield = slot.get(0);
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
