package com.voidreclaimer.station;

/**
 * What an Artificial Mass block's screen shows ({@link ArtificialMassMenu}): the block entity's own on the server, the menu's numbers on
 * the client, so a screen opened from afar, whose client has no copy of the block, shows them too.
 */
public interface ArtificialMassReadings {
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
