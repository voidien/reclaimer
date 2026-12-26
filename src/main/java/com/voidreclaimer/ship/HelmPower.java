package com.voidreclaimer.ship;

import com.voidreclaimer.Config;
import com.voidreclaimer.energy.BodyCharge;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.energy.IEnergyStorage;

/**
 * A Helm's Forge Energy, or a Bunk's ({@link BunkBlockEntity}), which charges the body of whoever is in it ({@link BodyCharge}): a small buffer filled from any side as every
 * ship block's is, by a cable, a Hull Battery or a Wired Hull Plate touching it; nothing can be taken out. Flying takes none of it, so a
 * Helm with no power flies as it always has.
 */
public final class HelmPower implements IEnergyStorage {
    private final Runnable changed;
    private int stored;
    private float charge;

    HelmPower(Runnable changed) {
        this.changed = changed;
    }

    /** The energy a second it gave its pilot at its last look, 0 for none. */
    public float charge() {
        return charge;
    }

    void load(int fe) {
        stored = Math.max(0, fe);
    }

    /** Whether it can't charge a pilot for want of power: what its goggles then say. */
    boolean outOfPower() {
        return outOfPower(stored, Config.HELM_CHARGE.get(), Config.HELM_CHARGE_FE.get());
    }

    /** As {@link #outOfPower()}: never of a Helm that charges for free ({@code fePerEnergy} 0) or charges no one ({@code perSecond} 0). */
    static boolean outOfPower(int stored, double perSecond, double fePerEnergy) {
        return stored <= 0 && perSecond > 0.0 && fePerEnergy > 0.0;
    }

    /** One look, once a second: charges {@code pilot}, the body in the chair, if there is one. */
    void look(BlockPos helm, @Nullable Player pilot) {
        BodyCharge.Given given = pilot instanceof ServerPlayer body
                ? BodyCharge.give(body, helm, Config.HELM_CHARGE.get(), Config.HELM_CHARGE_FE.get(), stored) : BodyCharge.Given.NONE;
        charge = given.energy();
        if (given.fe() > 0) {
            stored -= given.fe();
            changed.run();
        }
    }

    @Override
    public int receiveEnergy(int maxReceive, boolean simulate) {
        int accepted = Math.max(0, Math.min(maxReceive, getMaxEnergyStored() - stored));
        if (!simulate && accepted > 0) {
            stored += accepted;
            changed.run();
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
        return Config.HELM_FE_BUFFER.get();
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
