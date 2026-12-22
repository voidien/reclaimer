package com.voidreclaimer.station;

import com.voidreclaimer.helper.RepairWork;
import com.voidreclaimer.registry.ModMenus;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/**
 * A Repair Bay's screen (crash plan PR 11, bay-look): no slots, one button, {@link #LET_GO}. What it shows travels in the menu's numbers, each in 16
 * bits, the gap's x and z and every count or Forge Energy amount in two halves ({@link StationAnchorMenu#join}); the held vessel's name
 * and what its work lacks are not numbers and come from the client's copy of the block (its update tag), which a screen opened by hand
 * always has. Not opened from afar (n1218k-da-bay-look-far).
 */
public class RepairBayMenu extends AbstractContainerMenu {
    public static final int STATUS = 0;
    public static final int SIZE_X = 1;
    public static final int SIZE_Y = 2;
    public static final int SIZE_Z = 3;
    /** 1 when the gap's place (or the cell not loaded) is known. */
    public static final int HAS_AT = 4;
    public static final int AT_X_LOW = 5;
    public static final int AT_X_HIGH = 6;
    public static final int AT_Y = 7;
    public static final int AT_Z_LOW = 8;
    public static final int AT_Z_HIGH = 9;
    /** How many vessels are wholly inside. */
    public static final int INSIDE = 10;
    /** The config's largest side, for the too-big line. */
    public static final int MAX_SIDE = 11;
    /** The work (bay-work): ghosts put back and blocks mended on the vessel worked last. */
    public static final int FILLED_LOW = 12;
    public static final int FILLED_HIGH = 13;
    public static final int MENDED_LOW = 14;
    public static final int MENDED_HIGH = 15;
    /** The bay's Forge Energy: stored, its buffer's size, a block's cost, and what a block needs while it waits for power. */
    public static final int FE_LOW = 16;
    public static final int FE_HIGH = 17;
    public static final int FE_MAX_LOW = 18;
    public static final int FE_MAX_HIGH = 19;
    public static final int FE_COST_LOW = 20;
    public static final int FE_COST_HIGH = 21;
    public static final int FE_SHORT_LOW = 22;
    public static final int FE_SHORT_HIGH = 23;
    /** The held vessel's copy (bay-copy): its blocks, -1 for none. */
    public static final int COPY_LOW = 24;
    public static final int COPY_HIGH = 25;
    /** 1 when the held vessel has none of our Helms, so it cannot thrust out. */
    public static final int HELMLESS = 26;
    public static final int DATA = 27;
    /** The button that lets the held vessel go, as a computer's {@code stop()} does (bay-let-go). */
    public static final int LET_GO = 0;
    /** How far past their own reach a player may stand. Sable's check, so it works on a vessel too. */
    private static final double REACH = 4.0;

    private final BlockPos pos;
    /** On the server, the bay it was opened on. */
    @Nullable
    private final RepairBayBlockEntity bay;
    private final ContainerData data;

    /** On the client. */
    public RepairBayMenu(int id, Inventory inventory, FriendlyByteBuf buffer) {
        this(id, buffer.readBlockPos(), null);
    }

    /** On the server, for {@code bay}. */
    public RepairBayMenu(int id, Inventory inventory, RepairBayBlockEntity bay) {
        this(id, bay.getBlockPos(), bay);
    }

    private RepairBayMenu(int id, BlockPos pos, @Nullable RepairBayBlockEntity bay) {
        super(ModMenus.REPAIR_BAY.get(), id);
        this.pos = pos;
        this.bay = bay;
        this.data = bay == null ? new SimpleContainerData(DATA) : new ContainerData() {
            /** Worked out once a tick, not once a number. */
            private int[] numbers;
            private long at = Long.MIN_VALUE;

            @Override
            public int get(int index) {
                long now = bay.getLevel() == null ? 0 : bay.getLevel().getGameTime();
                if (numbers == null || now != at) {
                    numbers = numbers(bay);
                    at = now;
                }
                return numbers[index];
            }

            @Override
            public void set(int index, int value) {}

            @Override
            public int getCount() {
                return DATA;
            }
        };
        addDataSlots(data);
    }

    /** What a screen opened on {@code bay} reads now, through the wire's 16 bits, its name and lack as the bay's update tag carries them. */
    public static RepairBayView sent(RepairBayBlockEntity bay) {
        int[] numbers = numbers(bay);
        return view(index -> (short) numbers[index], bay.heldName(), bay.shownLack().orElse(null));
    }

    /** Every number the server sends for {@code bay}. */
    static int[] numbers(RepairBayBlockEntity bay) {
        int copy = -1;
        if (bay.held() != null && bay.getLevel() instanceof net.minecraft.server.level.ServerLevel server) {
            copy = BayCopies.of(server, bay.held()).map(BayCopy::size).orElse(-1);
        }
        RepairBayView.Work work = new RepairBayView.Work(bay.filled(), bay.mended(), bay.energy().getEnergyStored(),
                bay.energy().getMaxEnergyStored(), bay.fePerBlock(), bay.energyShort(), copy, null);
        int[] out = numbers(bay.status(), bay.box(), bay.at(), bay.inside().size(), RepairBays.maxSide(), work);
        out[HELMLESS] = bay.held() != null && bay.getLevel() != null && BayHolds.helmless(bay.getLevel(), bay.held()) ? 1 : 0;
        return out;
    }

    /** As {@link #numbers(RepairBayBlockEntity.Status, BayShape.Box, BlockPos, int, int, RepairBayView.Work)}, with no work. */
    public static int[] numbers(RepairBayBlockEntity.Status status, @Nullable BayShape.Box box, @Nullable BlockPos at, int inside, int maxSide) {
        return numbers(status, box, at, inside, maxSide, RepairBayView.Work.NONE);
    }

    /** Every number the menu sends, by index: what {@link #view} reads back, even after the wire has cut each to 16 bits. */
    public static int[] numbers(RepairBayBlockEntity.Status status, @Nullable BayShape.Box box, @Nullable BlockPos at, int inside, int maxSide,
            RepairBayView.Work work) {
        int[] out = new int[DATA];
        out[STATUS] = status.ordinal();
        if (box != null) {
            out[SIZE_X] = box.sizeX();
            out[SIZE_Y] = box.sizeY();
            out[SIZE_Z] = box.sizeZ();
        }
        if (at != null) {
            out[HAS_AT] = 1;
            out[AT_X_LOW] = StationAnchorMenu.low(at.getX());
            out[AT_X_HIGH] = StationAnchorMenu.high(at.getX());
            out[AT_Y] = at.getY();
            out[AT_Z_LOW] = StationAnchorMenu.low(at.getZ());
            out[AT_Z_HIGH] = StationAnchorMenu.high(at.getZ());
        }
        out[INSIDE] = Math.min(Short.MAX_VALUE, inside);
        out[MAX_SIDE] = maxSide;
        halves(out, FILLED_LOW, work.filled());
        halves(out, MENDED_LOW, work.mended());
        halves(out, FE_LOW, work.feStored());
        halves(out, FE_MAX_LOW, work.feCapacity());
        halves(out, FE_COST_LOW, work.feCost());
        halves(out, FE_SHORT_LOW, work.feShort());
        halves(out, COPY_LOW, work.copy());
        return out;
    }

    private static void halves(int[] out, int low, int value) {
        out[low] = StationAnchorMenu.low(value);
        out[low + 1] = StationAnchorMenu.high(value);
    }

    private static int join(java.util.function.IntUnaryOperator numbers, int low) {
        return StationAnchorMenu.join(numbers.applyAsInt(low), numbers.applyAsInt(low + 1));
    }

    public BlockPos pos() {
        return pos;
    }

    /** The number at {@code index}, as the client has it. */
    public int number(int index) {
        return data.get(index);
    }

    /** What the screen shows, the vessel's name and what its work lacks read from {@code level}'s copy of the bay (the client's). */
    public RepairBayView view(@Nullable Level level) {
        RepairBayBlockEntity shown = level != null && level.getBlockEntity(pos) instanceof RepairBayBlockEntity bay ? bay : null;
        return view(this::number, shown == null ? "" : shown.heldName(), shown == null ? null : shown.shownLack().orElse(null));
    }

    /** What the screen shows, from the menu's numbers ({@code numbers}) and the held vessel's name, with no lack. */
    public static RepairBayView view(java.util.function.IntUnaryOperator numbers, String vessel) {
        return view(numbers, vessel, null);
    }

    /** What the screen shows, from the menu's numbers ({@code numbers}), the held vessel's name and what its work lacks. */
    public static RepairBayView view(java.util.function.IntUnaryOperator numbers, String vessel, @Nullable RepairWork.Lack lack) {
        RepairBayBlockEntity.Status[] all = RepairBayBlockEntity.Status.values();
        int status = numbers.applyAsInt(STATUS);
        BlockPos at = numbers.applyAsInt(HAS_AT) == 0 ? null
                : new BlockPos(StationAnchorMenu.join(numbers.applyAsInt(AT_X_LOW), numbers.applyAsInt(AT_X_HIGH)), (short) numbers.applyAsInt(AT_Y),
                        StationAnchorMenu.join(numbers.applyAsInt(AT_Z_LOW), numbers.applyAsInt(AT_Z_HIGH)));
        return new RepairBayView(status >= 0 && status < all.length ? all[status] : RepairBayBlockEntity.Status.OPEN, numbers.applyAsInt(SIZE_X),
                numbers.applyAsInt(SIZE_Y), numbers.applyAsInt(SIZE_Z), at, numbers.applyAsInt(INSIDE), vessel, numbers.applyAsInt(MAX_SIDE),
                new RepairBayView.Work(join(numbers, FILLED_LOW), join(numbers, MENDED_LOW), join(numbers, FE_LOW), join(numbers, FE_MAX_LOW),
                        join(numbers, FE_COST_LOW), join(numbers, FE_SHORT_LOW), join(numbers, COPY_LOW), lack),
                numbers.applyAsInt(HELMLESS) != 0);
    }

    /**
     * Lets the held vessel go ({@link RepairBayBlockEntity#stop}). Only a player this screen is still open for may: within reach of the
     * bay, which stands, and no spectator. False, and nothing happens, for anyone else and while the bay holds nothing.
     */
    @Override
    public boolean clickMenuButton(Player player, int id) {
        return id == LET_GO && bay != null && !player.isSpectator() && stillValid(player) && bay.stop();
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        return ItemStack.EMPTY;
    }

    @Override
    public boolean stillValid(Player player) {
        boolean there = bay == null ? player.level().getBlockEntity(pos) instanceof RepairBayBlockEntity
                : player.level().getBlockEntity(pos) == bay && !bay.isRemoved();
        return there && player.canInteractWithBlock(pos, REACH);
    }
}
