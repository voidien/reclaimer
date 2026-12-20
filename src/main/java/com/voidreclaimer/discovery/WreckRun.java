package com.voidreclaimer.discovery;

/**
 * A discovery type whose run builds a relic wreck as a Sable body (rogue wrecks, surfacing wrecks): its state keeps the design it chose and
 * the body's id, and the Relic Scanner hears it ({@link RogueWreckDiscovery#heard}).
 */
interface WreckRun {
    /** The name its wreck's body is given. */
    String bodyName();
}
