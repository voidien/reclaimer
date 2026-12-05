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

    /** Whether its own switch is on; a redstone signal or no power still keeps a switched-on generator dark. */
    boolean isOn();

    int energyPerTick();

    /** Forge Energy it holds now, for the screen's power bar (the UI redo's status strip). */
    int storedEnergy();

    /** The most Forge Energy it can hold. */
    int energyCapacity();
}
