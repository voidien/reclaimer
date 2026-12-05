package com.voidreclaimer.station;

import com.voidreclaimer.registry.ModMenus;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;

/**
 * A Gravity Generator's screen (the owner's answer of 2026-11-10: one screen on a right-click): no slots, only buttons. The settings
 * travel in the menu's numbers ({@link GravityGeneratorSettings}), so a screen opened from afar ({@link com.voidreclaimer.link.FarMenus}), whose client
 * has no copy of the block, shows them too; a button press comes back as a menu button ({@link #clickMenuButton}), so the server checks
 * the player still may use the block.
 */
public class GravityGeneratorMenu extends AbstractContainerMenu implements GravityGeneratorSettings, com.voidreclaimer.api.link.FarScreenMenu {
    /** The numbers the client gets, each in 16 bits: the strength in thousandths (negative pushes away), the use in two halves. */
    private static final int D_MODE = 0;
    private static final int D_BOX = 1;
    private static final int D_RADIUS = 2;
    private static final int D_WIDTH = 3;
    private static final int D_HEIGHT = 4;
    private static final int D_DEPTH = 5;
    private static final int D_STRENGTH = 6;
    private static final int D_LIT = 7;
    private static final int D_POWERED = 8;
    private static final int D_USE_LOW = 9;
    private static final int D_USE_HIGH = 10;
    /** What it holds and can hold, two halves each, for the screen's power bar (the UI redo's status strip). */
    private static final int D_STORED_LOW = 11;
    private static final int D_STORED_HIGH = 12;
    private static final int D_CAPACITY_LOW = 13;
    private static final int D_CAPACITY_HIGH = 14;
    /** Its own switch ({@link GravityGeneratorBlockEntity#isOn}), so the strip tells switched off from dark for want of power. */
    private static final int D_ON = 15;
    public static final int DATA = 16;
    /** The largest strength a 16-bit number holds in thousandths, either way; a field's own is -1 up to 1. */
    private static final double STRENGTH_ROOM = Short.MAX_VALUE / 1000.0;
    /** Swaps the shape, sphere or box. */
    public static final int SHAPE = 0;
    /** Swaps the mode, point or plane. */
    public static final int MODE = 1;
    /** The settings a stepper changes, in {@link #button}'s order. */
    public static final int RADIUS = 0;
    public static final int WIDTH = 1;
    public static final int HEIGHT = 2;
    public static final int DEPTH = 3;
    public static final int STRENGTH = 4;
    /** A shift-click's step: blocks for a size, tenths for the strength. A plain click steps by one. */
    public static final int BIG_SIZE = 8;
    public static final int BIG_STRENGTH = 5;
    private static final int FIRST_STEP = 2;
    private static final int STEPS = 4;
    /** Flips its own switch, on or off; the button after the last stepper's. A redstone signal still keeps it dark switched on. */
    public static final int SWITCH = FIRST_STEP + (STRENGTH + 1) * STEPS;
    /** How far past their own reach a player may stand. Sable's check, so it works on a ship too. */
    private static final double REACH = 4.0;

    private final BlockPos pos;
    /** On the server, the generator it was opened on. */
    @javax.annotation.Nullable
    private final GravityGeneratorBlockEntity generator;
    /** How it was opened from afar, or null when by hand. */
    @javax.annotation.Nullable
    private final com.voidreclaimer.link.FarMenus.Check far;
    private final net.minecraft.world.inventory.ContainerData data;

    /** On the client. */
    public GravityGeneratorMenu(int id, Inventory inventory, FriendlyByteBuf buffer) {
        this(id, buffer.readBlockPos(), null, com.voidreclaimer.link.FarMenus.read(buffer));
    }

    /** On the server, for {@code generator}. */
    public GravityGeneratorMenu(int id, Inventory inventory, GravityGeneratorBlockEntity generator) {
        this(id, generator.getBlockPos(), generator, com.voidreclaimer.link.FarMenus.opening(inventory.player));
    }

    private GravityGeneratorMenu(int id, BlockPos pos, @javax.annotation.Nullable GravityGeneratorBlockEntity generator,
            @javax.annotation.Nullable com.voidreclaimer.link.FarMenus.Check far) {
        super(ModMenus.GRAVITY_GENERATOR.get(), id);
        this.pos = pos;
        this.generator = generator;
        this.far = far;
        this.data = generator == null ? new net.minecraft.world.inventory.SimpleContainerData(DATA) : new net.minecraft.world.inventory.ContainerData() {
            @Override
            public int get(int index) {
                return switch (index) {
                    case D_MODE -> generator.mode().ordinal();
                    case D_BOX -> generator.isBox() ? 1 : 0;
                    case D_RADIUS -> generator.radius();
                    case D_WIDTH -> generator.width();
                    case D_HEIGHT -> generator.height();
                    case D_DEPTH -> generator.depth();
                    case D_STRENGTH -> (int) Math.round(Math.max(-STRENGTH_ROOM, Math.min(STRENGTH_ROOM, generator.strength())) * 1000.0);
                    case D_LIT -> generator.isLit() ? 1 : 0;
                    case D_POWERED -> generator.isPowered() ? 1 : 0;
                    case D_USE_LOW -> StationAnchorMenu.low(generator.energyPerTick());
                    case D_USE_HIGH -> StationAnchorMenu.high(generator.energyPerTick());
                    case D_STORED_LOW -> StationAnchorMenu.low(generator.storedEnergy());
                    case D_STORED_HIGH -> StationAnchorMenu.high(generator.storedEnergy());
                    case D_CAPACITY_LOW -> StationAnchorMenu.low(generator.energyCapacity());
                    case D_CAPACITY_HIGH -> StationAnchorMenu.high(generator.energyCapacity());
                    case D_ON -> generator.isOn() ? 1 : 0;
                    default -> 0;
                };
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

    public BlockPos pos() {
        return pos;
    }

    @javax.annotation.Nullable
    @Override
    public com.voidreclaimer.link.FarMenus.Check far() {
        return far;
    }

    @Override
    public com.voidreclaimer.space.GravityMode mode() {
        com.voidreclaimer.space.GravityMode[] modes = com.voidreclaimer.space.GravityMode.values();
        int at = data.get(D_MODE);
        return at >= 0 && at < modes.length ? modes[at] : com.voidreclaimer.space.GravityMode.PLANE;
    }

    @Override
    public boolean isBox() {
        return data.get(D_BOX) != 0;
    }

    @Override
    public int radius() {
        return data.get(D_RADIUS);
    }

    @Override
    public int width() {
        return data.get(D_WIDTH);
    }

    @Override
    public int height() {
        return data.get(D_HEIGHT);
    }

    @Override
    public int depth() {
        return data.get(D_DEPTH);
    }

    @Override
    public double strength() {
        return data.get(D_STRENGTH) / 1000.0;
    }

    @Override
    public boolean isLit() {
        return data.get(D_LIT) != 0;
    }

    @Override
    public boolean isPowered() {
        return data.get(D_POWERED) != 0;
    }

    @Override
    public boolean isOn() {
        return data.get(D_ON) != 0;
    }

    @Override
    public int energyPerTick() {
        return StationAnchorMenu.join(data.get(D_USE_LOW), data.get(D_USE_HIGH));
    }

    @Override
    public int storedEnergy() {
        return StationAnchorMenu.join(data.get(D_STORED_LOW), data.get(D_STORED_HIGH));
    }

    @Override
    public int energyCapacity() {
        return StationAnchorMenu.join(data.get(D_CAPACITY_LOW), data.get(D_CAPACITY_HIGH));
    }

    /** The button that steps {@code setting} up or down, by one or by a shift-click's big step. */
    public static int button(int setting, boolean up, boolean big) {
        return FIRST_STEP + setting * STEPS + (up ? 1 : 0) + (big ? 2 : 0);
    }

    /** The setting a stepper button changes, or -1 for a button that is no stepper. */
    public static int setting(int button) {
        int setting = Math.floorDiv(button - FIRST_STEP, STEPS);
        return button >= FIRST_STEP && setting <= STRENGTH ? setting : -1;
    }

    /** How far a stepper button moves its setting: blocks for a size, tenths for the strength. */
    public static int step(int button) {
        int bits = Math.floorMod(button - FIRST_STEP, STEPS);
        int size = (bits & 2) == 0 ? 1 : setting(button) == STRENGTH ? BIG_STRENGTH : BIG_SIZE;
        return (bits & 1) != 0 ? size : -size;
    }

    /** A strength a step of {@code tenths} on from {@code strength}, on the tenths, so ten steps down from 1 is 0 exactly. */
    public static double strengthAfter(double strength, int tenths) {
        return (Math.round(strength * 10.0) + tenths) / 10.0;
    }

    @Override
    public boolean clickMenuButton(Player player, int id) {
        if (generator == null || generator.isRemoved()) {
            return false;
        }
        if (id == SHAPE) {
            generator.setBoxShape(!generator.boxShape());
            return true;
        }
        if (id == MODE) {
            generator.setMode(generator.mode().other());
            return true;
        }
        if (id == SWITCH) {
            generator.setOn(!generator.isOn());
            return true;
        }
        int step = step(id);
        switch (setting(id)) {
            case RADIUS -> generator.setRadius(generator.radius() + step);
            case WIDTH -> generator.setBox(generator.width() + step, generator.height(), generator.depth());
            case HEIGHT -> generator.setBox(generator.width(), generator.height() + step, generator.depth());
            case DEPTH -> generator.setBox(generator.width(), generator.height(), generator.depth() + step);
            case STRENGTH -> generator.setStrength(strengthAfter(generator.strength(), step));
            default -> {
                return false;
            }
        }
        return true;
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        return ItemStack.EMPTY;
    }

    @Override
    public boolean stillValid(Player player) {
        if (far != null) {
            return far.stillValid(player, found -> generator != null && found == generator && !generator.isRemoved());
        }
        boolean there = generator == null ? player.level().getBlockEntity(pos) instanceof GravityGeneratorBlockEntity
                : player.level().getBlockEntity(pos) == generator && !generator.isRemoved();
        return there && player.canInteractWithBlock(pos, REACH);
    }
}
