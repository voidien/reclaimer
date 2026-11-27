package com.voidreclaimer.space;

import net.minecraft.world.level.Level;

/**
 * No storm wind in deep space. The required addon Create: Advanced Electricity has a weather of its own, "stormy", that comes every few
 * days of game time and lasts minutes; while it lasts its client pushes the player along the wind every tick, blows gust particles and
 * plays a wind sound, wherever the dimension has skylight and no ceiling and the player's eyes see the sky. Deep space is such a
 * dimension, so a storm pushed a flying body 0.015 of a block a tick, each tick: with the dampener on thrust against the wind crawled and
 * thrust with it doubled, with it off the body ran away past its top speed, and at rest the dampener hid it (replay finding 69, seen on
 * 2026-11-26 and explained on 2026-11-27 by reading a running client: {@code docs/progress/no-storm-in-space.md}).
 * <p>{@code mixin/StormInSpaceMixin} and {@code mixin/StormSoundInSpaceMixin} ask this where the addon's client asks whether a level
 * has weather. Its wind turbines ask the addon itself and are left as they are.
 */
public final class StormInSpace {
    private StormInSpace() {}

    /** Whether the addon's storm acts on a player in {@code level}: what the addon says ({@code addonSays}), except in deep space, never. */
    public static boolean blows(Level level, boolean addonSays) {
        return addonSays && !ModDimensions.isDeepSpace(level);
    }
}
