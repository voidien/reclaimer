package com.voidreclaimer.fabricator;

import com.voidreclaimer.registry.ModMenus;
import net.minecraft.core.BlockPos;
import java.util.List;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.PacketDistributor;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemStackHandler;
import net.neoforged.neoforge.items.SlotItemHandler;

/**
 * A Fabricator's screen: its nine output slots, which only give, and the body's inventory. The queue reaches the client with the block
 * (its update tag); the job in front's progress comes here, every tick, so the bar moves smoothly. What the storage touching the block
 * holds ({@link StorageLinks}) is sent to the player while this is open, when it changes, so the screen and JEI count a job's items as the
 * server will. Jobs are queued and cancelled by {@link com.voidreclaimer.network.FabricatorActionPayload}, which acts only for a player
 * with this menu open on that block.
 *
 * <p>Opened from afar ({@link com.voidreclaimer.link.FarMenus}) it is the Fabricator's controls only: its output slots show what waits
 * there but take no click, the body's inventory is not offered, and a job queued from afar is paid from the storage, as a computer's is
 * ({@link StorageCrafting}), so no item goes to or from the body.
 */
public class FabricatorMenu extends AbstractContainerMenu implements com.voidreclaimer.api.link.FarScreenMenu {
    public static final int PROGRESS = 0;
    public static final int TOTAL = 1;
    /** 1 when the job in front is done and waits for room in the output. */
    public static final int WAITING = 2;
    /** 1 while the job in front works on Forge Energy. */
    public static final int POWERED = 3;
    public static final int DATA = 4;
    public static final int STEP = 18;
    public static final int OUTPUT_X = 184;
    public static final int INVENTORY_X = 8;
    public static final int INVENTORY_Y = 156;
    public static final int HOTBAR_Y = 214;
    private static final int COLUMNS = 9;
    private static final int OUTPUT_COLUMNS = 3;
    private static final int INVENTORY_START = FabricatorBlockEntity.OUTPUT_SLOTS;
    private static final int INVENTORY_END = INVENTORY_START + 27 + COLUMNS;
    /** How far past their own reach a player may stand: Sable's check, so it works on a ship too, whose blocks sit far off in a plot. */
    private static final double REACH = 4.0;
    /** How often the storage is looked at for a player with the screen open: once a second. */
    public static final int STORAGE_TICKS = 20;

    private final BlockPos pos;
    private final ContainerData data;
    /** On the server, the block it was opened on: a new Fabricator put in the same place is not this one, and its slots are not these. */
    @javax.annotation.Nullable
    private final FabricatorBlockEntity fabricator;
    /** On the server, who the storage is sent to; null on the client. */
    @javax.annotation.Nullable
    private final ServerPlayer viewer;
    /** How it was opened from afar, or null when by hand at the block. */
    @javax.annotation.Nullable
    private final com.voidreclaimer.link.FarMenus.Check far;
    /** On the server: ticks until the storage is looked at again, and what the player was last sent. */
    private int storageIn;
    @javax.annotation.Nullable
    private List<ItemStack> sent;
    /** On the client: what the server last said the storage holds. */
    private List<ItemStack> storage = List.of();
    /** On the server: whether the player has the screen's Storage tab open, so the storage's contents are sent to them and a shift-click puts into it. */
    private boolean viewing;
    /** On the server: ticks until the Storage tab's view is looked at again, and what the player was last sent. */
    private int viewIn;
    @javax.annotation.Nullable
    private StorageView.View sentView;
    /** On the client: what the server last said the storage holds, merged by item and data, for the Storage tab. */
    private StorageView.View view = StorageView.View.EMPTY;
    /** On the server: the revision of the block's saved patterns the player was last sent; -1 before the first, so the first look sends them. */
    private int patternsSent = -1;
    /** On the client: the recipes of the block's saved patterns, in the order saved, as the server last said, for the Patterns tab. */
    private List<ResourceLocation> patterns = List.of();
    /** On the client: how many saved patterns the server keeps that can't be read, as it last said: they count against the most. */
    private int unreadPatterns;
    /** On the server: the revision of the block's standing orders the player was last sent; -1 before the first, so the first look sends them. */
    private int ordersSent = -1;
    /** On the server: ticks until how the orders stand is looked at again, and what the player was last sent of it. */
    private int ordersIn;
    @javax.annotation.Nullable
    private com.voidreclaimer.network.FabricatorOrdersPayload sentOrders;
    /** On the client: the block's standing orders, in the order given, each with how it stands, as the server last said, for the screen's list of orders. */
    private List<StockOrders.Standing> orders = List.of();
    /** On the client: how many standing orders the server keeps that can't be read, as it last said: they count against the most. */
    private int unreadOrders;
    /** On the server: what to tell the player of their last put into the Storage tab, or null; and whether the last they were told was that one was refused. */
    @javax.annotation.Nullable
    private com.voidreclaimer.network.FabricatorPutRefusedPayload putToTell;
    private boolean toldRefused;
    /** On the client: what the last put into the Storage tab left over and why, and for how many more ticks the screen says it. */
    private StorageRefusal.Left refused = StorageRefusal.Left.NOTHING;
    private int refusedTicks;
    /** How long the screen says why a put did not go in: five seconds. */
    public static final int REFUSED_TICKS = 100;
    /**
     * On the client, opened from afar: the block as the server last told it ({@link com.voidreclaimer.network.FabricatorFarBlockPayload}), a
     * stand-in in no level, since the client has no block there of its own (or another one, in its own dimension); null until told.
     */
    @javax.annotation.Nullable
    private FabricatorBlockEntity farBlock;
    /** On the client, opened from afar: what the dust sources a job at the block is paid from hold, as the server last said ({@link DustLinks#around}). */
    private com.voidreclaimer.dust.DustData farDust = com.voidreclaimer.dust.DustData.EMPTY;
    /** On the server, opened from afar: ticks until the block is looked at again, and what the player was last sent of it. */
    private int farIn;
    @javax.annotation.Nullable
    private com.voidreclaimer.network.FabricatorFarBlockPayload farSent;

    /** On the client: the slots and numbers arrive from the server. */
    public FabricatorMenu(int id, Inventory inventory, FriendlyByteBuf buffer) {
        this(id, inventory, new ItemStackHandler(FabricatorBlockEntity.OUTPUT_SLOTS), new SimpleContainerData(DATA), buffer.readBlockPos(), null, buffer);
    }

    /** On the server, for {@code fabricator}. */
    public FabricatorMenu(int id, Inventory inventory, FabricatorBlockEntity fabricator) {
        this(id, inventory, fabricator.output(), fabricator.menuData(), fabricator.getBlockPos(), fabricator, null);
    }

    /** {@code buffer}: on the client, the rest of what the block wrote after its position ({@link com.voidreclaimer.link.FarMenus#read}); null on the server. */
    private FabricatorMenu(int id, Inventory inventory, IItemHandler output, ContainerData data, BlockPos pos, @javax.annotation.Nullable FabricatorBlockEntity fabricator,
            @javax.annotation.Nullable FriendlyByteBuf buffer) {
        super(ModMenus.FABRICATOR.get(), id);
        this.pos = pos;
        this.data = data;
        this.fabricator = fabricator;
        this.viewer = fabricator != null && inventory.player instanceof ServerPlayer server ? server : null;
        this.far = buffer != null ? com.voidreclaimer.link.FarMenus.read(buffer) : com.voidreclaimer.link.FarMenus.opening(inventory.player);
        for (int slot = 0; slot < FabricatorBlockEntity.OUTPUT_SLOTS; slot++) {
            addSlot(new TakeOnly(output, slot, OUTPUT_X + (slot % OUTPUT_COLUMNS) * STEP, INVENTORY_Y + (slot / OUTPUT_COLUMNS) * STEP));
        }
        // From afar the body's own slots are not offered: nothing goes to or from it.
        if (far == null) {
            addBodySlots(inventory);
        }
        addDataSlots(data);
    }

    private void addBodySlots(Inventory inventory) {
        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < COLUMNS; col++) {
                addSlot(new Slot(inventory, COLUMNS + row * COLUMNS + col, INVENTORY_X + col * STEP, INVENTORY_Y + row * STEP));
            }
        }
        for (int col = 0; col < COLUMNS; col++) {
            addSlot(new Slot(inventory, col, INVENTORY_X + col * STEP, HOTBAR_Y));
        }
    }

    @javax.annotation.Nullable
    @Override
    public com.voidreclaimer.link.FarMenus.Check far() {
        return far;
    }

    /** On the server, the block it was opened on; null on the client. Payloads act on this one, never on {@code player.level()}'s. */
    @javax.annotation.Nullable
    public FabricatorBlockEntity block() {
        return fabricator;
    }

    /**
     * An output slot: a player takes from it and puts nothing in. A shift-click changes its stack in place, and this writes it back through
     * the handler, so the block saves it and a job waiting for room sees the room.
     */
    private static final class TakeOnly extends SlotItemHandler {
        TakeOnly(IItemHandler handler, int index, int x, int y) {
            super(handler, index, x, y);
        }

        @Override
        public boolean mayPlace(ItemStack stack) {
            return false;
        }

        @Override
        public void setChanged() {
            if (getItemHandler() instanceof net.neoforged.neoforge.items.IItemHandlerModifiable handler) {
                handler.setStackInSlot(getSlotIndex(), getItem());
            }
            super.setChanged();
        }
    }

    public BlockPos pos() {
        return pos;
    }

    /** On the client: what the containers touching the block hold, as the server last said, a screen's and JEI's help to count a job's items. */
    public List<ItemStack> storage() {
        return storage;
    }

    /** Takes what the server said the storage holds. */
    public void setStorage(List<ItemStack> stacks) {
        this.storage = List.copyOf(stacks);
    }

    /** On the client, opened from afar: the block as the server last told it, or null until told. At the block it is the level's own. */
    @javax.annotation.Nullable
    public FabricatorBlockEntity farBlock() {
        return farBlock;
    }

    /** On the client, opened from afar: what the dust sources a job at the block is paid from hold, as the server last said. */
    public com.voidreclaimer.dust.DustData farDust() {
        return farDust;
    }

    /** Takes the block's update tag and the dust around it, as the server sent them to a far screen, into the stand-in block. */
    public void setFarBlock(net.minecraft.nbt.CompoundTag tag, com.voidreclaimer.dust.DustData dust, net.minecraft.core.HolderLookup.Provider registries) {
        if (farBlock == null) {
            farBlock = new FabricatorBlockEntity(pos, com.voidreclaimer.registry.ModBlocks.FABRICATOR.get().defaultBlockState());
        }
        // The same load the client's own block takes an update with, so the stand-in reads every field as that one would.
        farBlock.handleUpdateTag(tag, registries);
        farDust = dust;
    }

    /** On the server: look at the block again at the next chance, as a player's click has just changed it. Nothing at the block. */
    public void refreshFar() {
        farIn = 0;
    }

    /**
     * On the server, opened from afar: the block and the dust around it to tell the player of now, or null when it is not time (every
     * {@link #STORAGE_TICKS} ticks, the first time at once, or straight after a click) or neither has changed since they were last told.
     * At the block, always null: the client has the block itself.
     */
    @javax.annotation.Nullable
    public com.voidreclaimer.network.FabricatorFarBlockPayload farUpdate() {
        if (far == null || fabricator == null || !(fabricator.getLevel() instanceof net.minecraft.server.level.ServerLevel level) || farIn-- > 0) {
            return null;
        }
        farIn = STORAGE_TICKS - 1;
        var now = new com.voidreclaimer.network.FabricatorFarBlockPayload(pos, fabricator.getUpdateTag(level.registryAccess()), dustAround(level, pos));
        if (now.equals(farSent)) {
            return null;
        }
        farSent = now;
        return now;
    }

    /**
     * What the dust blocks a far job at {@code pos} is paid from hold together, kind by kind ({@link DustLinks#blocksAround}): what
     * {@link StorageCrafting#craft} pays a far job's dust from, never a body's.
     */
    static com.voidreclaimer.dust.DustData dustAround(net.minecraft.server.level.ServerLevel level, BlockPos pos) {
        List<com.voidreclaimer.api.dust.DustSource> sources = DustLinks.blocksAround(level, pos);
        java.util.Map<ResourceLocation, Float> held = new java.util.HashMap<>();
        for (ResourceLocation kind : level.registryAccess().registryOrThrow(com.voidreclaimer.api.VoidReclaimerRegistries.DUST_KIND).keySet()) {
            float total = 0f;
            for (com.voidreclaimer.api.dust.DustSource source : sources) {
                total += source.held().get(kind);
            }
            if (total > 0f) {
                held.put(kind, total);
            }
        }
        return new com.voidreclaimer.dust.DustData(held);
    }

    /** On the client: every item the storage holds with its count, for the Storage tab. */
    public StorageView.View view() {
        return view;
    }

    /** Takes what the server said the storage holds, for the Storage tab. */
    public void setView(StorageView.View view) {
        this.view = view;
    }

    /** On the client: the recipes of the saved patterns, in the order saved, for the Patterns tab. */
    public List<ResourceLocation> patterns() {
        return patterns;
    }

    /** On the client: how many saved patterns the server keeps that can't be read; they count against the most there may be. */
    public int unreadPatterns() {
        return unreadPatterns;
    }

    /** Takes what the server said the block's saved patterns are, for the Patterns tab. */
    public void setPatterns(List<ResourceLocation> recipes, int unread) {
        this.patterns = List.copyOf(recipes);
        this.unreadPatterns = Math.max(0, unread);
    }

    /**
     * On the server: the saved patterns to tell the player of now, or null when they have not changed since they were last told (the first
     * look, as the screen opens, tells them). The block's patterns are not in its updates, so this is how a screen has them.
     */
    @javax.annotation.Nullable
    public com.voidreclaimer.network.FabricatorPatternsPayload patternsUpdate() {
        if (fabricator == null) {
            return null;
        }
        int revision = fabricator.patternsRevision();
        if (revision == patternsSent) {
            return null;
        }
        patternsSent = revision;
        return new com.voidreclaimer.network.FabricatorPatternsPayload(pos,
                fabricator.savedPatterns().stream().map(SavedPattern::recipe).toList(), fabricator.unreadSavedPatternCount());
    }

    /** On the client: the standing orders, in the order given, each with how it stands, for the screen's list of orders. */
    public List<StockOrders.Standing> orders() {
        return orders;
    }

    /** On the client: how many standing orders the server keeps that can't be read; they count against the most there may be. */
    public int unreadOrders() {
        return unreadOrders;
    }

    /** Takes what the server said the block's standing orders are, for the screen's list of orders. */
    public void setOrders(List<StockOrders.Standing> orders, int unread) {
        this.orders = List.copyOf(orders);
        this.unreadOrders = Math.max(0, unread);
    }

    /**
     * On the server: the standing orders to tell the player of now, or null when nothing has changed since they were last told (the first
     * look, as the screen opens, tells them). Like the patterns, they are not in the block's updates, so this is how a screen has them. An
     * order given or taken away is sent at once; how they stand (what is held, and what is in the way) moves with the storage, so that is
     * looked at every {@link #STORAGE_TICKS} ticks and sent when it differs.
     */
    @javax.annotation.Nullable
    public com.voidreclaimer.network.FabricatorOrdersPayload ordersUpdate() {
        if (fabricator == null || !(fabricator.getLevel() instanceof net.minecraft.server.level.ServerLevel level)) {
            return null;
        }
        int revision = fabricator.ordersRevision();
        if (revision == ordersSent && ordersIn-- > 0) {
            return null;
        }
        ordersIn = STORAGE_TICKS - 1;
        var now = new com.voidreclaimer.network.FabricatorOrdersPayload(pos, StockOrders.standings(level, fabricator), fabricator.unreadOrderCount());
        if (revision == ordersSent && now.equals(sentOrders)) {
            return null;
        }
        ordersSent = revision;
        sentOrders = now;
        return now;
    }

    /** On the server: {@code stack} was put into the storage, all of it or not ({@code why}): the player is told at the next chance why some was left. */
    public void tellPut(ItemStack stack, StorageRefusal why) {
        if (why != StorageRefusal.NONE || toldRefused) {
            putToTell = new com.voidreclaimer.network.FabricatorPutRefusedPayload(pos, why, why == StorageRefusal.NONE ? ItemStack.EMPTY : stack.copyWithCount(1));
        }
        toldRefused = why != StorageRefusal.NONE;
    }

    /** On the server: what to tell the player now of their last put, or null when there is nothing new to say. */
    @javax.annotation.Nullable
    public com.voidreclaimer.network.FabricatorPutRefusedPayload putUpdate() {
        var now = putToTell;
        putToTell = null;
        return now;
    }

    /** On the client: takes what the server said of the last put. */
    public void setRefused(StorageRefusal.Left left) {
        refused = left;
        refusedTicks = left.says() ? REFUSED_TICKS : 0;
    }

    /** On the client: what the last put into the Storage tab left over and why, while the screen should say it; else {@link StorageRefusal.Left#NOTHING}. */
    public StorageRefusal.Left refused() {
        return refusedTicks > 0 ? refused : StorageRefusal.Left.NOTHING;
    }

    /** On the client: a tick of the open screen. */
    public void tickRefused() {
        refusedTicks = Math.max(0, refusedTicks - 1);
    }

    /** On the server: whether the player has the Storage tab open. */
    public boolean viewing() {
        return viewing;
    }

    /** On the server: the player opened or closed the Storage tab. Opening has the view sent at once. */
    public void setViewing(boolean on) {
        viewing = on;
        refreshView();
        if (!on) {
            sentView = null;
        }
    }

    /** On the server: send the view again at the next chance, as something has just been taken from the storage or put into it. */
    public void refreshView() {
        viewIn = 0;
    }

    /**
     * On the server: the view of the storage to tell the player of now, or null when the tab is closed, it is not time (every
     * {@link #STORAGE_TICKS} ticks, the first time at once) or it has not changed since they were last told.
     */
    @javax.annotation.Nullable
    public StorageView.View viewUpdate() {
        if (fabricator == null || fabricator.getLevel() == null || !viewing || viewIn-- > 0) {
            return null;
        }
        viewIn = STORAGE_TICKS - 1;
        StorageView.View now = StorageLinks.view(fabricator.getLevel(), pos);
        if (sentView != null && sentView.sameAs(now)) {
            return null;
        }
        sentView = now;
        return now;
    }

    /**
     * On the server: the storage to tell the player of now, or null when it is not time (it is looked at every {@link #STORAGE_TICKS}
     * ticks, the first time at once) or it has not changed since they were last told.
     */
    @javax.annotation.Nullable
    public List<ItemStack> storageUpdate() {
        if (fabricator == null || fabricator.getLevel() == null || storageIn-- > 0) {
            return null;
        }
        storageIn = STORAGE_TICKS - 1;
        List<ItemStack> now = StorageLinks.forScreen(fabricator.getLevel(), pos);
        if (sent != null && ItemStack.listMatches(sent, now)) {
            return null;
        }
        sent = now;
        return now;
    }

    @Override
    public void broadcastChanges() {
        super.broadcastChanges();
        if (viewer != null) {
            List<ItemStack> update = storageUpdate();
            if (update != null) {
                PacketDistributor.sendToPlayer(viewer, new com.voidreclaimer.network.FabricatorStoragePayload(pos, update));
            }
            StorageView.View shown = viewUpdate();
            if (shown != null) {
                PacketDistributor.sendToPlayer(viewer, new com.voidreclaimer.network.FabricatorStorageViewPayload(pos, shown));
            }
            com.voidreclaimer.network.FabricatorPutRefusedPayload putNow = putUpdate();
            if (putNow != null) {
                PacketDistributor.sendToPlayer(viewer, putNow);
            }
            com.voidreclaimer.network.FabricatorPatternsPayload patternsNow = patternsUpdate();
            if (patternsNow != null) {
                PacketDistributor.sendToPlayer(viewer, patternsNow);
            }
            com.voidreclaimer.network.FabricatorOrdersPayload ordersNow = ordersUpdate();
            if (ordersNow != null) {
                PacketDistributor.sendToPlayer(viewer, ordersNow);
            }
            com.voidreclaimer.network.FabricatorFarBlockPayload farNow = farUpdate();
            if (farNow != null) {
                PacketDistributor.sendToPlayer(viewer, farNow);
            }
        }
    }

    public int value(int index) {
        return data.get(index);
    }

    /**
     * A click with shift sends what was made to the inventory; and from the inventory, while the Storage tab is open, a stack goes into
     * the storage touching the Fabricator, as far as it has room (the owner's answer of 2026-11-14: put in by shift-click). Otherwise
     * nothing goes the other way.
     */
    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        if (far != null) {
            return ItemStack.EMPTY;
        }
        Slot slot = slots.get(index);
        if (!slot.hasItem()) {
            return ItemStack.EMPTY;
        }
        if (index >= INVENTORY_START) {
            return viewing && fabricator != null && fabricator.getLevel() != null ? putIntoStorage(slot) : ItemStack.EMPTY;
        }
        ItemStack stack = slot.getItem();
        ItemStack original = stack.copy();
        if (!moveItemStackTo(stack, INVENTORY_START, INVENTORY_END, true)) {
            return ItemStack.EMPTY;
        }
        if (stack.isEmpty()) {
            slot.setByPlayer(ItemStack.EMPTY);
        } else {
            slot.setChanged();
        }
        slot.onTake(player, stack);
        return original;
    }

    /** The slot's stack into the storage, as far as it has a place for it: what it was when it moved, or nothing when none did. */
    private ItemStack putIntoStorage(Slot slot) {
        ItemStack original = slot.getItem().copy();
        StorageRefusal why = StorageLinks.put(fabricator.getLevel(), pos, slot.getItem(), left -> {
            if (left.getCount() != original.getCount()) {
                slot.setByPlayer(left.isEmpty() ? ItemStack.EMPTY : left);
                slot.setChanged();
            }
        });
        tellPut(original, why);
        if (slot.getItem().getCount() == original.getCount()) {
            return ItemStack.EMPTY;
        }
        refreshView();
        return original;
    }

    /** From afar a slot takes no click of any kind: what was made waits in the output, by hand, by key or by drag. */
    @Override
    public void clicked(int slot, int button, net.minecraft.world.inventory.ClickType type, Player player) {
        if (far == null) {
            super.clicked(slot, button, type, player);
        }
    }

    /** Open while the very block it was opened on is still there, and in reach: from afar, while the network reaches it. */
    @Override
    public boolean stillValid(Player player) {
        if (far != null) {
            return far.stillValid(player, found -> fabricator != null && found == fabricator && !fabricator.isRemoved());
        }
        boolean there = fabricator == null ? player.level().getBlockEntity(pos) instanceof FabricatorBlockEntity
                : player.level().getBlockEntity(pos) == fabricator && !fabricator.isRemoved();
        return there && player.canInteractWithBlock(pos, REACH);
    }
}
