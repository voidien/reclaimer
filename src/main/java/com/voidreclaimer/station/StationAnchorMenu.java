package com.voidreclaimer.station;

import com.voidreclaimer.Config;
import com.voidreclaimer.registry.ModMenus;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.entity.BlockEntity;

/**
 * A Station Anchor's screen: its chest, a page at a time ({@link PagedChestMenu}), under its reserve, what it is doing and its hold
 * switch.
 */
public class StationAnchorMenu extends PagedChestMenu {
    /** The reserve and its capacity in Forge Energy, each in two halves: a menu's numbers travel as 16 bits ({@link #join}). */
    public static final int RESERVE_LOW = 3;
    public static final int RESERVE_HIGH = 4;
    public static final int CAPACITY_LOW = 5;
    public static final int CAPACITY_HIGH = 6;
    /** Forge Energy a tick it uses while it holds, cut to what 15 bits carry. */
    public static final int UPKEEP = 7;
    /** What it is doing: {@link AnchorRules#state}. */
    public static final int STATE = 8;
    /** The station's most blocks, in two halves. */
    public static final int MAX_LOW = 9;
    public static final int MAX_HIGH = 10;
    /** The hold switch: 1 for hold. */
    public static final int SWITCH = 11;
    /** The share of the reserve under which a holding Anchor warns its owner (config {@code station.anchorLowReserve}), in thousandths. */
    public static final int LOW_SHARE = 12;
    /**
     * Forge Energy a tick holding its station has cost beyond the upkeep over the last second (the stops: a black hole's pull, a steady
     * push), rounded up and cut to what 15 bits carry: with {@link #UPKEEP}, what its time left is counted from.
     */
    public static final int HOLD_COST = 13;
    public static final int DATA = 14;
    /** Flips the hold switch. */
    public static final int HOLD = 2;
    /** The chest's first row, under its pane's header; the body's inventory 6 px under that pane, as on every machine on the standard. */
    public static final int CHEST_Y = 76;
    public static final int INVENTORY_Y = 137;
    public static final int HOTBAR_Y = 195;

    /** On the server, the Anchor it was opened on. */
    @javax.annotation.Nullable
    private final StationAnchorBlockEntity anchor;

    /** On the client: the slots and numbers arrive from the server. */
    public StationAnchorMenu(int id, Inventory inventory, FriendlyByteBuf buffer) {
        this(id, inventory, buffer.readBlockPos(), null, com.voidreclaimer.link.FarMenus.read(buffer));
    }

    /** On the server, for {@code anchor}. */
    public StationAnchorMenu(int id, Inventory inventory, StationAnchorBlockEntity anchor) {
        this(id, inventory, anchor.getBlockPos(), anchor, com.voidreclaimer.link.FarMenus.opening(inventory.player));
    }

    private StationAnchorMenu(int id, Inventory inventory, BlockPos pos, @javax.annotation.Nullable StationAnchorBlockEntity anchor,
            @javax.annotation.Nullable com.voidreclaimer.link.FarMenus.Check far) {
        super(ModMenus.STATION_ANCHOR.get(), id, inventory, pos, anchor, far, DATA, CHEST_Y, INVENTORY_Y, HOTBAR_Y);
        this.anchor = anchor;
    }

    @Override
    protected int extra(int index) {
        if (anchor == null) {
            return 0;
        }
        return switch (index) {
            case RESERVE_LOW -> low(anchor.storedEnergy());
            case RESERVE_HIGH -> high(anchor.storedEnergy());
            case CAPACITY_LOW -> low(anchor.energyCapacity());
            case CAPACITY_HIGH -> high(anchor.energyCapacity());
            case UPKEEP -> Math.max(0, Math.min(Short.MAX_VALUE, anchor.energyPerTick()));
            case STATE -> anchor.state();
            case MAX_LOW -> low(anchor.maxBlocks());
            case MAX_HIGH -> high(anchor.maxBlocks());
            case SWITCH -> anchor.holdSwitch() ? 1 : 0;
            case LOW_SHARE -> thousandths(Config.ANCHOR_LOW_RESERVE.get());
            case HOLD_COST -> anchor.holdCostShown();
            default -> 0;
        };
    }

    @Override
    protected boolean opensOn(@javax.annotation.Nullable BlockEntity found) {
        return found instanceof StationAnchorBlockEntity;
    }

    /** The low 16 bits of {@code value}, as a menu's number carries them. */
    public static int low(int value) {
        return (short) value;
    }

    /** The high 16 bits of {@code value}. */
    public static int high(int value) {
        return (short) (value >>> 16);
    }

    /** A value from its two halves, whatever sign the wire gave them. */
    public static int join(int low, int high) {
        return (high & 0xFFFF) << 16 | (low & 0xFFFF);
    }

    public int reserve() {
        return join(number(RESERVE_LOW), number(RESERVE_HIGH));
    }

    public int capacity() {
        return join(number(CAPACITY_LOW), number(CAPACITY_HIGH));
    }

    /** Forge Energy a tick while it holds. */
    public int upkeep() {
        return number(UPKEEP);
    }

    /** Forge Energy a tick holding has cost beyond the upkeep of late ({@link #HOLD_COST}). */
    public int holdCost() {
        return number(HOLD_COST);
    }

    /** What the Anchor is doing: {@link AnchorRules#state}. */
    public int state() {
        return number(STATE);
    }

    public boolean holdSwitch() {
        return number(SWITCH) != 0;
    }

    public int maxBlocks() {
        return join(number(MAX_LOW), number(MAX_HIGH));
    }

    /** The share of the reserve under which a holding Anchor warns its owner, as the server's config has it; 0 never warns. */
    public double lowShare() {
        return number(LOW_SHARE) / 1000.0;
    }

    /** {@code share}, held to 0 to 1, in whole thousandths: a menu's number carries no fraction. */
    public static int thousandths(double share) {
        return (int) Math.round(Math.max(0.0, Math.min(1.0, share)) * 1000.0);
    }

    @Override
    public boolean clickMenuButton(Player player, int id) {
        if (id == HOLD) {
            if (anchor == null || anchor.isRemoved()) {
                return false;
            }
            anchor.setHoldSwitch(!anchor.holdSwitch());
            return true;
        }
        return super.clickMenuButton(player, id);
    }
}
