package com.voidreclaimer.client.input;

/**
 * When the Nanite Swarm's white box, the spot it would build at, is drawn (the owner's answer of 2026-11-24, Running page row
 * n1124c-swarm-box-in-flight). A flight is flown with an empty hand, so with a block in the pack the box rode in the middle of the view
 * for a whole flight, a third of the screen's height, across the echo's words. A block set 4.5 blocks ahead at ten blocks a second is
 * behind the body in half a second, so at speed the box says nothing: it shows only under {@link #MAX_SPEED}. The click still builds at
 * any speed. Pure, so a unit test reads it.
 */
public final class SwarmBox {
    /** Blocks a second: at this speed or faster the box in open space is not drawn. */
    public static final double MAX_SPEED = 3.0;

    private SwarmBox() {}

    /**
     * Whether the box is drawn for a body moving at {@code blocksPerSecond}. A box on a block's face (Sneak held on a block) and one
     * aboard a ship are always drawn: there the body is working against something, and a ship's own speed is in the body's.
     */
    public static boolean shown(double blocksPerSecond, boolean onFace, boolean aboard) {
        return onFace || aboard || blocksPerSecond < MAX_SPEED;
    }
}
