package com.voidreclaimer.station;

/**
 * What a Gravity Generator's screen shows ({@link GravityGeneratorMenu}): the block entity's own on the server, the menu's numbers on
 * the client, so a screen opened from afar, whose client has no copy of the block, shows them too.
 */
public interface GravityGeneratorSettings {
    com.voidreclaimer.space.GravityMode mode();

    boolean isBox();

    int radius();

    int width();

    int height();

    int depth();

    double strength();

    boolean isLit();

    boolean isPowered();

    int energyPerTick();
}
