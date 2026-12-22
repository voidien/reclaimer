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
 * has weather.
 * <p>Its wind turbines find no wind in deep space either (the owner's answer of 2026-11-27, row n1127a-wind-turbines-in-space: there
 * is no air to move): {@code mixin/WindInSpaceMixin} asks {@link #wind} before a turbine works out its wind, and a turbine with no wind
 * makes nothing. On ruined Earth, as in any other dimension, the addon's own sum stands.
 * <p>On ruined Earth the storm blows until the Climate Shield is up, which ends every storm there (the owner's answer of 2026-12-21, row
 * n1221j-storm-on-earth: "The storms are over"). Only what it does to a player ends: a turbine's wind is still the addon's.
 */
public final class StormInSpace {
    private StormInSpace() {}

    /** Whether the addon's wind turbines find wind in {@code level}: everywhere but deep space. */
    public static boolean wind(Level level) {
        return !ModDimensions.isDeepSpace(level);
    }

    /**
     * Whether the addon's storm acts on a player in {@code level} (its push, gusts and wind sound): what the addon says ({@code addonSays}),
     * but never in deep space, nor on ruined Earth once the Climate Shield is up.
     */
    public static boolean blows(Level level, boolean addonSays) {
        return blows(addonSays, ModDimensions.isDeepSpace(level), com.voidreclaimer.earth.ClimateShield.isUp(level));
    }

    static boolean blows(boolean addonSays, boolean deepSpace, boolean shieldUp) {
        return addonSays && !deepSpace && !shieldUp;
    }

    /**
     * Whether the addon's storm pushes a body that its client finds under the open sky of {@code dimension}. Ruined Earth's weather moves
     * nothing grounded ({@code docs/design/earth.md}, "Weather"), so there it pushes only a body flying on its thrusters: one on foot slid
     * along the ground at 0.6 to 0.9 blocks a second with no key held, for as long as the storm lasted, and its clicks missed (known issue
     * walking-mech-drifts, 2026-12-20). Elsewhere the addon decides.
     */
    public static boolean pushes(net.minecraft.resources.ResourceKey<Level> dimension, boolean onThrusters) {
        return onThrusters || !com.voidreclaimer.earth.RuinedEarth.DIMENSION.equals(dimension);
    }
}
