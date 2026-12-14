package com.voidreclaimer.compat.cc;

import com.voidreclaimer.ship.HelmBlockEntity;
import dan200.computercraft.api.peripheral.IComputerAccess;
import dan200.computercraft.api.peripheral.NotAttachedException;

/**
 * A computer as a ship block knows it (a Helm's script, a thruster's {@code setPower}): two calls from one attached computer in one boot are
 * the same computer, and it is gone once CC says the peripheral is no longer attached to it (turned off, broken, unloaded or cut off) or once
 * it has started again: a reboot keeps CC's peripheral wrapper attached, so the boot count it had when it called ({@link ComputerBoots})
 * is what tells (the review of cc-thruster-power, 2026-12-14). Its id is kept from the call too: CC's peripheral wrapper throws
 * {@code NotAttachedException} from {@code getID()} once detached, as from {@code getAttachmentName()}.
 */
record AttachedComputer(IComputerAccess access, int id, long boot) implements HelmBlockEntity.Computer {
    /** The computer as it is now, during its call: attached, in its current boot. */
    AttachedComputer(IComputerAccess access) {
        this(access, access.getID(), ComputerBoots.of(access.getID()));
    }

    @Override
    public boolean attached() {
        try {
            access.getAttachmentName();
            return ComputerBoots.sameBoot(id, boot);
        } catch (NotAttachedException e) {
            return false;
        }
    }

    @Override
    public String describe() {
        try {
            return "computer " + id + " (its " + access.getAttachmentName() + ")";
        } catch (NotAttachedException e) {
            return "computer " + id + " (no longer attached)";
        }
    }
}
