package com.voidreclaimer.hull;

import com.simibubi.create.Create;
import com.simibubi.create.api.equipment.goggles.IHaveGoggleInformation;
import com.simibubi.create.content.redstone.link.IRedstoneLinkable;
import com.simibubi.create.content.redstone.link.LinkBehaviour;
import com.simibubi.create.content.redstone.link.RedstoneLinkNetworkHandler;
import com.simibubi.create.foundation.blockEntity.SmartBlockEntity;
import com.simibubi.create.foundation.blockEntity.behaviour.BlockEntityBehaviour;
import com.simibubi.create.foundation.blockEntity.behaviour.ValueBoxTransform;
import com.simibubi.create.infrastructure.config.AllConfigs;
import com.voidreclaimer.compat.create.GoggleNames;
import com.voidreclaimer.machine.MachineGoggles;
import com.voidreclaimer.registry.ModBlockEntities;
import com.voidreclaimer.registry.SavedStacks;
import com.voidreclaimer.ship.Ships;
import dev.ryanhcode.sable.sublevel.SubLevel;
import java.util.List;
import net.createmod.catnip.data.Couple;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.DyedItemColor;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/**
 * A {@link HullLinkBlock}'s end of Create's link network. Sending, it gives the strongest redstone signal beside it, or what a script set if that is
 * more; receiving, it gives out the strongest one sent on its two items, and looks again every second, since a vessel flies in and out of reach with
 * nothing changing at either end. A frequency item that can't be read whole (a gone mod's) is kept as saved, and the link is silent until it can
 * (extensibility rule 9): on what is left of its frequency it would talk to the wrong links.
 *
 * <p>Kept to its own vessel (the owner's answer of 2026-12-25) it is on a network of its own there: it hears and reaches only the Hull Redstone Links of the
 * same vessel that are kept to it too, so two vessels of one build side by side do not switch each other's doors.
 */
public class HullLinkBlockEntity extends SmartBlockEntity implements IHaveGoggleInformation, MachineGoggles.Readout {
    /** Ticks between two looks of a receiver at who is in reach. */
    public static final int EVERY = 20;
    /** Where Create's link behaviour saves its two items. */
    private static final String[] ITEMS = {"FrequencyFirst", "FrequencyLast"};
    private static final String STRENGTH = "strength";
    private static final String SCRIPT = "script";
    private static final String UNREAD = "frequency_unread";
    private static final String OWN_VESSEL = "own_vessel";

    private Frequency link;
    /** What it sends or gives out now. */
    private int strength;
    /** What a script has it send. */
    private int script;
    /** What Create's network last said it receives. */
    private int received;
    /** Whether the redstone beside it may have changed. */
    private boolean look = true;
    private boolean ownVessel;
    /** On the client: that the server keeps a frequency item it can't read. */
    private boolean unreadSeen;

    public HullLinkBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.HULL_LINK.get(), pos, state);
        setLazyTickRate(EVERY);
    }

    /** Create's behaviour, which finds the others on its frequency; which way it goes is the block state's, so a switch keeps the behaviour. */
    private final class Frequency extends LinkBehaviour {
        /** The saved item of each slot, where it can't be read. */
        private final CompoundTag[] kept = new CompoundTag[ITEMS.length];

        private Frequency() {
            super(HullLinkBlockEntity.this, ValueBoxTransform.Dual.makeSlots(HullLinkSlot::new));
        }

        /** Which network it is on: 0 for the one all links share, else its vessel's own. */
        private int mark;

        /** Its two items as they were put in. */
        private Couple<RedstoneLinkNetworkHandler.Frequency> items() {
            return super.getNetworkKey();
        }

        @Override
        public Couple<RedstoneLinkNetworkHandler.Frequency> getNetworkKey() {
            return mark == 0 ? items() : items().map(item -> RedstoneLinkNetworkHandler.Frequency.of(marked(item.getStack())));
        }

        /** Create tells items apart by kind and dye. With a mark for a dye, whose top bit no dye has, one equals only those of the same mark. */
        private ItemStack marked(ItemStack item) {
            ItemStack marked = item.isEmpty() ? new ItemStack(Items.STRUCTURE_VOID) : item.copy();
            DyedItemColor dye = marked.get(DataComponents.DYED_COLOR);
            marked.set(DataComponents.DYED_COLOR, new DyedItemColor(mark ^ (dye == null ? 0 : dye.rgb() & 0xFFFFFF), false));
            return marked;
        }

        /** Goes over to the network it belongs on now, if that is another: set so, or its vessel split or joined. */
        private void remark() {
            int now = markNow();
            if (now != mark) {
                Create.REDSTONE_LINK_NETWORK_HANDLER.removeFromNetwork(getWorld(), this);
                mark = now;
                Create.REDSTONE_LINK_NETWORK_HANDLER.addToNetwork(getWorld(), this);
            }
        }

        @Override
        public void initialize() {
            mark = markNow();
            super.initialize();
        }

        private boolean unread() {
            return kept[0] != null || kept[1] != null;
        }

        @Override
        public boolean isListening() {
            return isReceiver();
        }

        @Override
        public int getTransmittedStrength() {
            return isReceiver() || unread() ? 0 : strength;
        }

        @Override
        public void setReceivedStrength(int power) {
            received = power;
        }

        /** Set or cleared, by a hand or a script, a slot is what was asked for: the item kept for it is let go of. */
        @Override
        public void setFrequency(boolean first, ItemStack stack) {
            kept[first ? 0 : 1] = null;
            super.setFrequency(first, stack);
            HullLinkBlockEntity.this.setChanged();
        }

        @Override
        public void write(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
            super.write(tag, registries, clientPacket);
            for (int slot = 0; slot < ITEMS.length && !clientPacket; slot++) {
                if (kept[slot] != null) {
                    tag.put(ITEMS[slot], kept[slot].copy());
                }
            }
        }

        @Override
        public void read(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
            CompoundTag readable = clientPacket ? tag : tag.copy();
            for (int slot = 0; slot < ITEMS.length && !clientPacket; slot++) {
                CompoundTag saved = tag.getCompound(ITEMS[slot]);
                boolean lost = !saved.isEmpty() && SavedStacks.readWhole(registries, saved).isEmpty();
                kept[slot] = lost ? saved.copy() : null;
                if (lost) {
                    readable.put(ITEMS[slot], new CompoundTag());
                }
            }
            super.read(readable, registries, clientPacket);
        }
    }

    @Override
    public void addBehaviours(List<BlockEntityBehaviour> behaviours) {
        link = new Frequency();
        behaviours.add(link);
    }

    private int markNow() {
        if (!ownVessel || !(level instanceof ServerLevel server)) {
            return 0;
        }
        SubLevel vessel = Ships.shipAt(server, worldPosition);
        return Integer.MIN_VALUE | (vessel == null ? 0 : vessel.getUniqueId().hashCode());
    }

    /** Whether it talks only to the links of its own vessel that are set so too; on no vessel, to those on none. */
    public boolean ownVessel() {
        return ownVessel;
    }

    public void setOwnVessel(boolean own) {
        if (level == null || level.isClientSide() || own == ownVessel) {
            return;
        }
        ownVessel = own;
        link.remark();
        look = true;
        setChanged();
        sendData();
    }

    public boolean isReceiver() {
        return getBlockState().getValue(HullLinkBlock.RECEIVER);
    }

    /** What it sends, or gives out if it receives: 0 to 15. */
    public int strength() {
        return strength;
    }

    /** The first item of its frequency, or its second; empty for none. A copy. */
    public ItemStack frequency(boolean first) {
        return link.items().get(first).getStack().copy();
    }

    /** Sets both items of its frequency, as a hand with each does; nothing is used up. */
    public void setFrequency(ItemStack first, ItemStack second) {
        link.setFrequency(true, first);
        link.setFrequency(false, second);
    }

    /** Whether it keeps a frequency item it can't read, and so is silent. */
    public boolean frequencyUnread() {
        return level != null && level.isClientSide() ? unreadSeen : link.unread();
    }

    /** Has it send at least {@code power}, whatever the redstone beside it says; 0 leaves it to the redstone. Of no use to a receiver. */
    public void send(int power) {
        script = Mth.clamp(power, 0, 15);
        look = true;
        setChanged();
    }

    void lookAgain() {
        look = true;
    }

    /** A sneaking hand on it: keeps it to its own vessel or lets it go, and says which. */
    Component keep() {
        setOwnVessel(!ownVessel);
        return Component.translatable("message.void_reclaimer.hull_link." + (ownVessel ? "own_vessel" : "every_link"));
    }

    /** A hand on it: switches it over, and says what it does now. */
    Component press() {
        setReceiver(!isReceiver());
        return Component.translatable("message.void_reclaimer.hull_link." + (isReceiver() ? "receives" : "sends"));
    }

    public void setReceiver(boolean receiver) {
        if (level == null || receiver == isReceiver()) {
            return;
        }
        boolean gave = isReceiver() && strength > 0;
        strength = 0;
        script = 0;
        received = 0;
        look = true;
        level.setBlockAndUpdate(worldPosition, getBlockState().setValue(HullLinkBlock.RECEIVER, receiver).setValue(HullLinkBlock.POWERED, false));
        if (gave) {
            HullLinkBlock.tellNeighbours(level, worldPosition, getBlockState());
        }
        link.notifySignalChange();
        setChanged();
    }

    @Override
    public void tick() {
        super.tick();
        if (level == null || level.isClientSide()) {
            return;
        }
        int now = strength;
        if (isReceiver()) {
            now = link.unread() ? 0 : received;
        } else if (look) {
            now = Math.max(script, level.getBestNeighborSignal(worldPosition));
        }
        look = false;
        if (now != strength) {
            change(now);
        }
    }

    /** A signal that changed is passed on from here and not from Create's network or a neighbour's update, which a loop of links would run in circles. */
    private void change(int now) {
        strength = now;
        setChanged();
        if (getBlockState().getValue(HullLinkBlock.POWERED) != now > 0) {
            level.setBlockAndUpdate(worldPosition, getBlockState().setValue(HullLinkBlock.POWERED, now > 0));
        }
        if (isReceiver()) {
            HullLinkBlock.tellNeighbours(level, worldPosition, getBlockState());
        } else {
            link.notifySignalChange();
        }
        sendData();
    }

    @Override
    public void lazyTick() {
        super.lazyTick();
        if (level == null || level.isClientSide()) {
            return;
        }
        link.remark();
        if (isReceiver()) {
            received = inReach();
        }
    }

    /**
     * The strongest signal sent on its items from within Create's reach. Only read: asked to look again ({@code notifySignalChange}), Create's network would
     * give what this one hears to every other receiver near it, and one that hears a sender this one doesn't would go dark. Create's {@code withinRange}
     * is no use here either: Sable has it measure to a vessel only when the network itself asks.
     */
    private int inReach() {
        Vec3 here = Ships.worldCentre(level, worldPosition);
        double reach = AllConfigs.server().logistics.linkRange.get();
        int most = 0;
        for (IRedstoneLinkable other : Create.REDSTONE_LINK_NETWORK_HANDLER.getNetworkOf(level, link)) {
            int sent = other == link || !other.isAlive() ? 0 : other.getTransmittedStrength();
            if (sent > most && here != null) {
                Vec3 there = Ships.worldCentre(level, other.getLocation());
                most = there != null && there.closerThan(here, reach) ? sent : most;
            }
        }
        return most;
    }

    @Override
    protected void write(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.write(tag, registries, clientPacket);
        tag.putInt(STRENGTH, strength);
        tag.putBoolean(OWN_VESSEL, ownVessel);
        if (clientPacket) {
            tag.putBoolean(UNREAD, link.unread());
        } else if (script > 0) {
            tag.putInt(SCRIPT, script);
        }
    }

    /** A print and a Repair Bay's copy keep its two items by Create's own link; that it is kept to its vessel goes with them. */
    @Override
    public void writeSafe(CompoundTag tag, HolderLookup.Provider registries) {
        super.writeSafe(tag, registries);
        tag.putBoolean(OWN_VESSEL, ownVessel);
    }

    @Override
    protected void read(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.read(tag, registries, clientPacket);
        strength = Mth.clamp(tag.getInt(STRENGTH), 0, 15);
        ownVessel = tag.getBoolean(OWN_VESSEL);
        if (clientPacket) {
            unreadSeen = tag.getBoolean(UNREAD);
        } else {
            script = Mth.clamp(tag.getInt(SCRIPT), 0, 15);
            received = strength;
        }
    }

    @Override
    public boolean addToGoggleTooltip(List<Component> tooltip, boolean isPlayerSneaking) {
        GoggleNames.add(tooltip, this);
        return MachineGoggles.goggles(tooltip, false, getBlockState().getBlock().getName(), this);
    }

    /** What it does and how strong, or why it is silent. */
    @Override
    public void addMachineLines(List<Component> lines) {
        if (frequencyUnread()) {
            MachineGoggles.say(lines, ChatFormatting.RED, "hull_link.unread");
        } else {
            MachineGoggles.say(lines, ChatFormatting.GRAY, isReceiver() ? "hull_link.receives" : "hull_link.sends", strength);
        }
        if (ownVessel) {
            MachineGoggles.say(lines, ChatFormatting.GRAY, "hull_link.own_vessel");
        }
    }
}
