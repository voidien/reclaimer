package com.voidreclaimer.monolith;

import com.voidreclaimer.Config;
import com.voidreclaimer.api.event.MonolithRaisedEvent;
import com.voidreclaimer.api.monolith.MonolithShape;
import com.voidreclaimer.earth.SectorMap;
import com.voidreclaimer.earth.Sectors;
import com.voidreclaimer.link.RelayPower;
import com.voidreclaimer.registry.ModBlockEntities;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.energy.IEnergyStorage;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemStackHandler;

/** A Data Monolith. It runs on Forge Energy from any energy mod and goes dark without it, and its slots hold tributes for a funnel to empty. */
public class MonolithBlockEntity extends BlockEntity implements MenuProvider, Raised, net.minecraft.world.Clearable, com.voidreclaimer.api.link.FarScreenHost,
        com.voidreclaimer.registry.KeepsUnread {
    public static final int SLOTS = 9;
    private static final String ENERGY = "energy";
    private static final String TRIBUTES = "tributes";
    private static final String RAISED = "raised";
    private static final String RAISED_AT = "raised_at";
    private static final String VILLAGE = "village";
    private static final String ARCHIVE = "archive";
    private static final String DECODED_AT = "decoded_at";
    private static final long DAY_TICKS = 24_000L;
    private static final int NOTE_TICKS = 20;

    private final IEnergyStorage energy = new Energy();
    private final ItemStackHandler tributes = new ItemStackHandler(SLOTS) {
        @Override
        protected void onContentsChanged(int slot) {
            setChanged();
        }
    };
    private final IItemHandler output = new TakeOnly();
    private final ItemStackHandler archive = new ItemStackHandler(1) {
        @Override
        public boolean isItemValid(int slot, ItemStack stack) {
            return stack.is(com.voidreclaimer.registry.ModTags.ARCHIVE_ITEMS);
        }

        @Override
        protected void onContentsChanged(int slot) {
            setChanged();
        }
    };
    /**
     * The saved stacks of its tribute slots and its archive slot that it can't read whole (a gone mod's item or component), kept as saved,
     * each with its slot, and written back after the slots' own, never dropped (extensibility rule 9, n1201a-x-machine-unread).
     */
    private java.util.List<CompoundTag> keptTributes = java.util.List.of();
    private java.util.List<CompoundTag> keptArchive = java.util.List.of();
    private long decodedAt;
    private int stored;
    private boolean raised;
    private long raisedAt;
    private Village village = Village.NONE;
    private int villagers;
    private final ContainerData menuData = new ContainerData() {
        @Override
        public int get(int index) {
            return switch (index) {
                case MonolithMenu.POWER -> com.voidreclaimer.machine.MachineMath.percent(stored, energyCapacity());
                case MonolithMenu.TRUST -> trust();
                case MonolithMenu.HOUSES -> village.finished();
                case MonolithMenu.VILLAGERS -> villagers;
                case MonolithMenu.SHIELD_READY -> level instanceof ServerLevel server && com.voidreclaimer.shield.Pylons.allCharged(server) && !com.voidreclaimer.earth.ClimateShield.isUp(server) ? 1 : 0;
                case MonolithMenu.HOUSES_ALLOWED -> housesAllowed();
                case MonolithMenu.ARCHIVE_PERCENT -> level == null ? 0 : com.voidreclaimer.relic.Archives.percent(MonolithBlockEntity.this, level.getGameTime());
                case MonolithMenu.ARCHIVE_STATE -> level instanceof ServerLevel server ? com.voidreclaimer.relic.Archives.state(server, MonolithBlockEntity.this).ordinal() : 0;
                case MonolithMenu.LOGS_READ -> level instanceof ServerLevel server ? com.voidreclaimer.relic.Archives.logs(level.registryAccess()).stream()
                        .filter(log -> com.voidreclaimer.relic.Archives.of(server.getServer()).count(log.kind()) >= log.order()).mapToInt(log -> 1).sum() : 0;
                case MonolithMenu.LOGS_ALL -> level == null ? 0 : com.voidreclaimer.relic.Archives.logs(level.registryAccess()).size();
                case MonolithMenu.SHARDS -> archive.getStackInSlot(0).getCount();
                case MonolithMenu.LIT -> isLit() ? 1 : 0;
                default -> 0;
            };
        }

        @Override
        public void set(int index, int value) {}

        @Override
        public int getCount() {
            return MonolithMenu.DATA;
        }
    };

    public MonolithBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.DATA_MONOLITH.get(), pos, state);
    }

    /** Whether its whole shape has been filled. Until then it is a ghost of itself, and runs nothing. */
    @Override
    public boolean raised() {
        return raised;
    }

    @Override
    public ResourceKey<MonolithShape> shapeKey() {
        return Monoliths.SHAPE;
    }

    public boolean isLit() {
        return getBlockState().getValue(MonolithBlock.LIT);
    }

    /** Forge Energy input; nothing can be taken out. */
    public IEnergyStorage energy() {
        return energy;
    }

    /** The slots themselves, for what a Monolith puts in them. */
    public ItemStackHandler tributes() {
        return tributes;
    }

    /** What pipes and funnels see: they can empty the slots, and nothing can be put in. */
    public IItemHandler output() {
        return output;
    }

    public int storedEnergy() {
        return stored;
    }

    public int energyCapacity() {
        return Config.MONOLITH_FE_BUFFER.get();
    }

    public int energyPerTick() {
        return Config.MONOLITH_FE_PER_TICK.get();
    }

    /** How far the villagers here trust you: more with each sector healed, and with each day this Monolith has stood. */
    public int trust() {
        if (level == null || !raised) {
            return 0;
        }
        return Trust.of(Integer.bitCount(SectorMap.of(level).restored()), (level.getGameTime() - raisedAt) / DAY_TICKS,
                Config.MONOLITH_TRUST_PER_SECTOR.get(), Config.MONOLITH_TRUST_PER_DAY.get());
    }

    /**
     * Debug only (`debug village trust`): this Monolith has stood as many days as reach {@code trust} with the sectors healed now. It can
     * only add days, so trust the sectors already give stays. False when it isn't raised or days can't reach it.
     */
    public boolean debugStandFor(int trust) {
        if (level == null || !raised) {
            return false;
        }
        long days = Trust.daysFor(trust, Integer.bitCount(SectorMap.of(level).restored()), Config.MONOLITH_TRUST_PER_SECTOR.get(), Config.MONOLITH_TRUST_PER_DAY.get());
        if (days < 0L) {
            return false;
        }
        raisedAt = level.getGameTime() - days * DAY_TICKS;
        setChanged();
        return true;
    }

    /** Houses the village here may hold at this trust. */
    public int housesAllowed() {
        return Trust.scale(trust(), Config.MONOLITH_HOUSES_FEWEST.get(), Config.MONOLITH_HOUSES_MOST.get());
    }

    public Village village() {
        return village;
    }

    public void setVillage(Village village) {
        this.village = village;
        setChanged();
    }

    /** How many villagers were here at the last look. */
    public int villagers() {
        return villagers;
    }

    void setVillagers(int villagers) {
        this.villagers = villagers;
    }

    /** The sector this one calls villagers to. */
    public int sector() {
        return Sectors.at(worldPosition.getX(), worldPosition.getZ());
    }

    /** A right-click on it, or on a stone of its shape: its screen, or how much is left to fill. */
    public void use(Player player) {
        if (raised) {
            player.openMenu(this);
        } else {
            player.displayClientMessage(readout(), true);
        }
    }

    /** What a right-click says. */
    public Component readout() {
        if (!raised) {
            return Component.translatable("message.void_reclaimer.monolith.unraised", level == null ? 0 : Monoliths.left(level, worldPosition).size(),
                    level == null ? 0 : Monoliths.shape(level).cells().size()).withStyle(ChatFormatting.GRAY);
        }
        boolean lit = isLit();
        return Component.translatable(lit ? "message.void_reclaimer.monolith.online" : "message.void_reclaimer.monolith.dark", stored, energyCapacity(), energyPerTick())
                .withStyle(lit ? ChatFormatting.AQUA : ChatFormatting.RED);
    }

    static void serverTick(Level level, BlockPos pos, BlockState state, MonolithBlockEntity monolith) {
        if (!monolith.raised) {
            if (level.getGameTime() % NOTE_TICKS == 0 && Monoliths.left(level, pos).isEmpty()) {
                monolith.raise((ServerLevel) level);
            }
            return;
        }
        int perTick = monolith.energyPerTick();
        boolean lit = state.getValue(MonolithBlock.LIT);
        boolean runs = RelayPower.runs(monolith.stored, lit, perTick, monolith.energyCapacity());
        if (runs && monolith.stored > 0) {
            monolith.stored = RelayPower.after(monolith.stored, perTick);
            monolith.setChanged();
        }
        if (runs != lit) {
            level.setBlock(pos, state.setValue(MonolithBlock.LIT, runs), Block.UPDATE_ALL);
        }
        if (runs != lit || level.getGameTime() % NOTE_TICKS == 0) {
            Monoliths.note((ServerLevel) level, new MonolithList.Entry(pos, runs, true));
        }
        if (level.getGameTime() % NOTE_TICKS == 0) {
            Villagers.tick((ServerLevel) level, monolith, level.getGameTime(), runs);
            VillageRocks.second((ServerLevel) level, monolith);
            com.voidreclaimer.relic.Archives.tick((ServerLevel) level, monolith, level.getGameTime(), runs);
            if (runs) {
                Tributes.tick((ServerLevel) level, monolith, level.getGameTime());
            }
        }
        // Dark, the village carries on as it is, and nothing new goes up.
        if (runs && level.getGameTime() % Config.MONOLITH_BUILD_TICKS.get() == 0) {
            VillageBuilder.tick((ServerLevel) level, monolith, level.getGameTime());
        }
    }

    @Override
    public Component getDisplayName() {
        return getBlockState().getBlock().getName();
    }

    /** None for a spectator, who hears vanilla's "can't open". */
    @javax.annotation.Nullable
    @Override
    public AbstractContainerMenu createMenu(int id, Inventory inventory, Player player) {
        return player.isSpectator() ? null : new MonolithMenu(id, inventory, this);
    }

    /**
     * Where it is, and whether it was opened from afar, for the client's menu: written here, so every way of opening it sends it (a
     * spectator's right-click skips the block's own).
     */
    @Override
    public void writeClientSideData(AbstractContainerMenu menu, net.minecraft.network.RegistryFriendlyByteBuf buffer) {
        buffer.writeBlockPos(worldPosition);
        com.voidreclaimer.link.FarMenus.write(menu, buffer);
    }

    /** From afar, as by hand: a Monolith not raised yet has no screen, only how much is left to fill. */
    @javax.annotation.Nullable
    @Override
    public Component farRefusal() {
        return raised ? null : readout();
    }

    /** What its screen shows, by {@link MonolithMenu}'s indices; its readout reads it too. */
    public ContainerData menuData() {
        return menuData;
    }

    private void raise(ServerLevel level) {
        raised = true;
        raisedAt = level.getGameTime();
        village = village.nextAt(raisedAt).tributeAt(raisedAt + Config.MONOLITH_TRIBUTE_TICKS.get());
        setChanged();
        level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_ALL);
        Monoliths.note(level, new MonolithList.Entry(worldPosition, isLit(), true));
        level.playSound(null, worldPosition, SoundEvents.BEACON_ACTIVATE, SoundSource.BLOCKS, 1f, 0.7f);
        NeoForge.EVENT_BUS.post(new MonolithRaisedEvent(level, worldPosition));
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        CompoundTag tag = super.getUpdateTag(registries);
        tag.putBoolean(RAISED, raised);
        return tag;
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putInt(ENERGY, stored);
        tag.putBoolean(RAISED, raised);
        tag.putLong(RAISED_AT, raisedAt);
        Village.CODEC.encodeStart(NbtOps.INSTANCE, village).ifSuccess(saved -> tag.put(VILLAGE, saved));
        tag.put(TRIBUTES, com.voidreclaimer.registry.SavedStacks.saveHandler(tributes, keptTributes, registries));
        tag.put(ARCHIVE, com.voidreclaimer.registry.SavedStacks.saveHandler(archive, keptArchive, registries));
        tag.putLong(DECODED_AT, decodedAt);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        stored = Math.max(0, tag.getInt(ENERGY));
        raised = tag.getBoolean(RAISED);
        raisedAt = tag.getLong(RAISED_AT);
        village = Village.CODEC.parse(NbtOps.INSTANCE, tag.getCompound(VILLAGE)).result().orElse(Village.NONE);
        // Read strictly: a stack that can't be read whole is kept as saved and written back, never dropped (extensibility rule 9). Each list
        // is reset only with its slots, so a partial load (loadCustomOnly) without them leaves both as they were.
        if (tag.contains(TRIBUTES)) {
            keptTributes = com.voidreclaimer.registry.SavedStacks.loadHandler(tag.getCompound(TRIBUTES), tributes, registries, "A Data Monolith's tributes");
        }
        if (tag.contains(ARCHIVE)) {
            keptArchive = com.voidreclaimer.registry.SavedStacks.loadHandler(tag.getCompound(ARCHIVE), archive, registries, "A Data Monolith's archive");
        }
        decodedAt = tag.getLong(DECODED_AT);
    }

    /** What is waiting to be decoded. */
    public ItemStackHandler archive() {
        return archive;
    }

    /**
     * Empties it without dropping anything. Sable calls this on the old block once it has copied it into a ship, or out of one, and then
     * removes the block: without it, the drops of a break would come as well as the copy (the Fabricator's review, 2026-11-04).
     */
    @Override
    public void clearContent() {
        for (int slot = 0; slot < tributes.getSlots(); slot++) {
            tributes.setStackInSlot(slot, net.minecraft.world.item.ItemStack.EMPTY);
        }
        for (int slot = 0; slot < archive.getSlots(); slot++) {
            archive.setStackInSlot(slot, net.minecraft.world.item.ItemStack.EMPTY);
        }
        // The copy has what it kept as saved too.
        keptTributes = java.util.List.of();
        keptArchive = java.util.List.of();
    }

    /** Its two lists, each under the key its slots are saved by: the entries it can't read, each with its slot, as the slots save them. */
    @Override
    public java.util.List<com.voidreclaimer.registry.KeepsUnread.KeptList> keptLists() {
        return java.util.List.of(
                new com.voidreclaimer.registry.KeepsUnread.KeptList(TRIBUTES, entry -> entry, () -> keptTributes, list -> keptTributes = list),
                new com.voidreclaimer.registry.KeepsUnread.KeptList(ARCHIVE, entry -> entry, () -> keptArchive, list -> keptArchive = list));
    }

    /** As it breaks: drops what it kept as saved that can be read now, as its slots drop; the rest stays for its item (L134). */
    void dropKept(Level level) {
        keptTributes = com.voidreclaimer.registry.SavedStacks.dropKept(level, worldPosition, keptTributes, entry -> entry, "A Data Monolith");
        keptArchive = com.voidreclaimer.registry.SavedStacks.dropKept(level, worldPosition, keptArchive, entry -> entry, "A Data Monolith");
    }

    /** What it kept and can't read goes with its item, whole (L134): its loot table copies {@code kept_unread}. */
    @Override
    protected void collectImplicitComponents(net.minecraft.core.component.DataComponentMap.Builder components) {
        super.collectImplicitComponents(components);
        com.voidreclaimer.registry.SavedStacks.carryUnread(components, this, components(), level == null ? null : level.registryAccess());
    }

    /** Set down from the item of a broken Monolith, it keeps again what that one could not read (L134). */
    @Override
    protected void applyImplicitComponents(DataComponentInput input) {
        super.applyImplicitComponents(input);
        com.voidreclaimer.registry.SavedStacks.keepCarried(input.get(com.voidreclaimer.registry.ModDataComponents.KEPT_UNREAD.get()), this);
    }

    /** The game time the decode under way finishes, or 0 with none. */
    public long decodedAt() {
        return decodedAt;
    }

    public void setDecodedAt(long time) {
        if (decodedAt != time) {
            decodedAt = time;
            setChanged();
        }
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

    private final class TakeOnly implements IItemHandler {
        @Override
        public int getSlots() {
            return tributes.getSlots();
        }

        @Override
        public ItemStack getStackInSlot(int slot) {
            return tributes.getStackInSlot(slot);
        }

        @Override
        public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) {
            return stack;
        }

        @Override
        public ItemStack extractItem(int slot, int amount, boolean simulate) {
            return tributes.extractItem(slot, amount, simulate);
        }

        @Override
        public int getSlotLimit(int slot) {
            return tributes.getSlotLimit(slot);
        }

        @Override
        public boolean isItemValid(int slot, ItemStack stack) {
            return false;
        }
    }
}
