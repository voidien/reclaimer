package com.voidreclaimer.blackhole;

import com.voidreclaimer.api.blackhole.OrbitalComputerUpgrade;
import com.voidreclaimer.body.Bodies;
import net.minecraft.world.entity.player.Player;

/**
 * The Orbital Computer, the Gravimeter's upgrade (the owner's answers on the Orbit Instrument Calls page, rows {@code n1211b-orb*}): what
 * the game asks of a body. The upgrade itself is a data component ({@link OrbitalComputerUpgrade}), never the Gravimeter item.
 */
public final class OrbitalComputer {
    private OrbitalComputer() {}

    /** Whether {@code player}'s body has a module carrying the Orbital Computer working (both sides). */
    public static boolean fitted(Player player) {
        return OrbitalComputerUpgrade.fitted(Bodies.data(player));
    }
}
