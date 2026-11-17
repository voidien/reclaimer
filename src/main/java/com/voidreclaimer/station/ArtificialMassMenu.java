package com.voidreclaimer.station;

import com.voidreclaimer.registry.ModMenus;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;

/**
 * An Artificial Mass block's screen (the owner's answer of 2026-11-10: its mass is set by a screen and by a computer): no slots, one
 * pair of steppers. As the Gravity Generator's ({@link GravityGeneratorMenu}): what the screen shows travels in the menu's numbers
 * ({@link Readings}), so a screen opened from afar ({@link com.voidreclaimer.link.FarMenus}) shows it too, and a press comes back as a menu
 * button, so the server checks the player still may use the block.
 */
public class ArtificialMassMenu extends AbstractContainerMenu implements ArtificialMassMenu.Readings, com.voidreclaimer.link.FarMenus.Menu {
    /** What the screen shows: the block entity's own on the server, the menu's numbers on the client. */
    public interface Readings {
        double mass();

        boolean isLit();

        boolean isPowered();

        int gravityPercent();

        @javax.annotation.Nullable
        net.minecraft.core.Direction pullFace();

        int storedEnergy();

        int energyCapacity();

        int energyPerTick();
    }

    /** The numbers the client gets, each in 16 bits: the mass in ten-thousandths, no face as -1, the big ones in two halves. */
    private static final int D_MASS = 0;
    private static final int D_LIT = 1;
    private static final int D_POWERED = 2;
    private static final int D_FACE = 3;
    private static final int D_GRAVITY_LOW = 4;
    private static final int D_GRAVITY_HIGH = 5;
    private static final int D_STORED_LOW = 6;
    private static final int D_STORED_HIGH = 7;
    private static final int D_CAPACITY_LOW = 8;
    private static final int D_CAPACITY_HIGH = 9;
    private static final int D_USE_LOW = 10;
    private static final int D_USE_HIGH = 11;
    public static final int DATA = 12;
    /** A plain click steps the mass by one twentieth, 5%; a shift-click by five, 25%. */
    public static final int BIG = 5;
    private static final int BUTTONS = 4;
    /** How far past their own reach a player may stand. Sable's check, so it works on a vessel too. */
    private static final double REACH = 4.0;

    private final BlockPos pos;
    /** On the server, the block it was opened on. */
    @javax.annotation.Nullable
    private final ArtificialMassBlockEntity mass;
    /** How it was opened from afar, or null when by hand. */
    @javax.annotation.Nullable
    private final com.voidreclaimer.link.FarMenus.Check far;
    private final net.minecraft.world.inventory.ContainerData data;

    /** On the client. */
    public ArtificialMassMenu(int id, Inventory inventory, FriendlyByteBuf buffer) {
        this(id, buffer.readBlockPos(), null, com.voidreclaimer.link.FarMenus.read(buffer));
    }

    /** On the server, for {@code mass}. */
    public ArtificialMassMenu(int id, Inventory inventory, ArtificialMassBlockEntity mass) {
        this(id, mass.getBlockPos(), mass, com.voidreclaimer.link.FarMenus.opening(inventory.player));
    }

    private ArtificialMassMenu(int id, BlockPos pos, @javax.annotation.Nullable ArtificialMassBlockEntity mass,
            @javax.annotation.Nullable com.voidreclaimer.link.FarMenus.Check far) {
        super(ModMenus.ARTIFICIAL_MASS.get(), id);
        this.pos = pos;
        this.mass = mass;
        this.far = far;
        this.data = mass == null ? new net.minecraft.world.inventory.SimpleContainerData(DATA) : new net.minecraft.world.inventory.ContainerData() {
            @Override
            public int get(int index) {
                return switch (index) {
                    case D_MASS -> (int) Math.round(mass.mass() * 10_000.0);
                    case D_LIT -> mass.isLit() ? 1 : 0;
                    case D_POWERED -> mass.isPowered() ? 1 : 0;
                    case D_FACE -> {
                        net.minecraft.core.Direction face = mass.pullFace();
                        yield face == null ? -1 : face.get3DDataValue();
                    }
                    case D_GRAVITY_LOW -> StationAnchorMenu.low(mass.gravityPercent());
                    case D_GRAVITY_HIGH -> StationAnchorMenu.high(mass.gravityPercent());
                    case D_STORED_LOW -> StationAnchorMenu.low(mass.storedEnergy());
                    case D_STORED_HIGH -> StationAnchorMenu.high(mass.storedEnergy());
                    case D_CAPACITY_LOW -> StationAnchorMenu.low(mass.energyCapacity());
                    case D_CAPACITY_HIGH -> StationAnchorMenu.high(mass.energyCapacity());
                    case D_USE_LOW -> StationAnchorMenu.low(mass.energyPerTick());
                    case D_USE_HIGH -> StationAnchorMenu.high(mass.energyPerTick());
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
    public double mass() {
        return data.get(D_MASS) / 10_000.0;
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
    public int gravityPercent() {
        return StationAnchorMenu.join(data.get(D_GRAVITY_LOW), data.get(D_GRAVITY_HIGH));
    }

    @javax.annotation.Nullable
    @Override
    public net.minecraft.core.Direction pullFace() {
        int face = data.get(D_FACE);
        return face >= 0 && face < 6 ? net.minecraft.core.Direction.from3DDataValue(face) : null;
    }

    @Override
    public int storedEnergy() {
        return StationAnchorMenu.join(data.get(D_STORED_LOW), data.get(D_STORED_HIGH));
    }

    @Override
    public int energyCapacity() {
        return StationAnchorMenu.join(data.get(D_CAPACITY_LOW), data.get(D_CAPACITY_HIGH));
    }

    @Override
    public int energyPerTick() {
        return StationAnchorMenu.join(data.get(D_USE_LOW), data.get(D_USE_HIGH));
    }

    /** The button that steps the mass up or down, by one twentieth or by a shift-click's five. */
    public static int button(boolean up, boolean big) {
        return (up ? 1 : 0) + (big ? 2 : 0);
    }

    /** How many twentieths a button moves the mass, or 0 for a button the screen does not have. */
    public static int step(int button) {
        if (button < 0 || button >= BUTTONS) {
            return 0;
        }
        int size = (button & 2) == 0 ? 1 : BIG;
        return (button & 1) != 0 ? size : -size;
    }

    /** A mass a step of {@code twentieths} on from {@code mass}, on the twentieths and kept to 0 up to 1, so twenty steps down from 1 is 0 exactly. */
    public static double massAfter(double mass, int twentieths) {
        return MassRules.mass((Math.round(MassRules.mass(mass) * 20.0) + twentieths) / 20.0);
    }

    @Override
    public boolean clickMenuButton(Player player, int id) {
        int step = step(id);
        if (mass == null || mass.isRemoved() || step == 0) {
            return false;
        }
        mass.setMass(massAfter(mass.mass(), step));
        return true;
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        return ItemStack.EMPTY;
    }

    @Override
    public boolean stillValid(Player player) {
        if (far != null) {
            return far.stillValid(player, found -> mass != null && found == mass && !mass.isRemoved());
        }
        boolean there = mass == null ? player.level().getBlockEntity(pos) instanceof ArtificialMassBlockEntity
                : player.level().getBlockEntity(pos) == mass && !mass.isRemoved();
        return there && player.canInteractWithBlock(pos, REACH);
    }
}
