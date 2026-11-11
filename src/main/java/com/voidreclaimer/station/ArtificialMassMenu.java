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
 * pair of steppers. As the Gravity Generator's ({@link GravityGeneratorMenu}): the client reads the block entity's own copy, and a press
 * comes back as a menu button, so the server checks the player still stands by the block.
 */
public class ArtificialMassMenu extends AbstractContainerMenu {
    /** A plain click steps the mass by one twentieth, 5%; a shift-click by five, 25%. */
    public static final int BIG = 5;
    private static final int BUTTONS = 4;
    /** How far past their own reach a player may stand. Sable's check, so it works on a vessel too. */
    private static final double REACH = 4.0;

    private final BlockPos pos;
    /** On the server, the block it was opened on. */
    @javax.annotation.Nullable
    private final ArtificialMassBlockEntity mass;

    /** On the client. */
    public ArtificialMassMenu(int id, Inventory inventory, FriendlyByteBuf buffer) {
        this(id, buffer.readBlockPos(), null);
    }

    /** On the server, for {@code mass}. */
    public ArtificialMassMenu(int id, ArtificialMassBlockEntity mass) {
        this(id, mass.getBlockPos(), mass);
    }

    private ArtificialMassMenu(int id, BlockPos pos, @javax.annotation.Nullable ArtificialMassBlockEntity mass) {
        super(ModMenus.ARTIFICIAL_MASS.get(), id);
        this.pos = pos;
        this.mass = mass;
    }

    public BlockPos pos() {
        return pos;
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
        boolean there = mass == null ? player.level().getBlockEntity(pos) instanceof ArtificialMassBlockEntity
                : player.level().getBlockEntity(pos) == mass && !mass.isRemoved();
        return there && player.canInteractWithBlock(pos, REACH);
    }
}
