package com.voidreclaimer.ship;

/**
 * One kind of thruster's plume, in sixteenths of a block over the thruster's block as it stands facing up: the {@code nozzles} (x and z of
 * each), the height they open at, their half width, how long the plume is at full force, how much it flickers, and its colours: the wide
 * shell, the bright core, the hot nozzle. Numbers alone; {@code client/render/ThrusterPlumeRenderer} draws them.
 */
public record EnginePlume(float[][] nozzles, float mouth, float half, float length, float flicker, int shell, int core, int hot) {
    private static final float[][] MIDDLE = {{8, 8}};
    public static final EnginePlume CHEMICAL = new EnginePlume(MIDDLE, 13.5f, 5.2f, 46, 0.16f, 0xFF6A1E, 0xFFE2A0, 0xFF5A14);
    public static final EnginePlume ION = new EnginePlume(MIDDLE, 11.8f, 4.6f, 38, 0.05f, 0x2F8CFF, 0xBFF4FF, 0x49B8FF);
    public static final EnginePlume RCS = new EnginePlume(new float[][] {{11.2f, 8}, {4.8f, 8}, {8, 11.2f}, {8, 4.8f}}, 9.5f, 1.5f, 15, 0.2f,
            0x9FC4E8, 0xFFFFFF, 0x9FC4E8);
    public static final EnginePlume BIO = new EnginePlume(MIDDLE, 16, 4.2f, 28, 0.22f, 0x1FB84A, 0xC8FFB0, 0x5FD03A);
}
