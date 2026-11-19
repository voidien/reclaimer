package com.voidreclaimer.helper;

import java.util.UUID;
import javax.annotation.Nullable;

/**
 * Whose a Helper Drone is when something releases it (the owner's answer, Known Issue Calls page, 2026-11-19, {@code n1118g-drone-deployer}).
 * A player's drone is that player's. A drone a fake player releases (a Create Deployer) is the one who placed the Deployer's, when the
 * Deployer knows who that was; when it does not, the nearest real player's; when there is none, no one's. The choice is here, apart from
 * the game, so a test can run every case ({@code DroneOwnerTest}); {@link HelperDroneItem} asks the game for the facts.
 */
public final class DroneOwner {
    private DroneOwner() {}

    /**
     * @param releaser    the UUID the releasing player reports (for a Deployer, its placer's when it has one, else a shared fallback)
     * @param fake        whether the releaser is a fake player, not a person
     * @param placerKnown whether {@code releaser} is a real placer's UUID, not the fake player's own stand-in; only read for a fake player
     * @param nearest     the nearest real player to where the drone was put down, or null when there is none
     * @return who the drone belongs to, or null for no one
     */
    @Nullable
    public static UUID pick(@Nullable UUID releaser, boolean fake, boolean placerKnown, @Nullable UUID nearest) {
        if (!fake) {
            return releaser;
        }
        return placerKnown ? releaser : nearest;
    }
}
