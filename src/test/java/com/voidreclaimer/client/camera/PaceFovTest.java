package com.voidreclaimer.client.camera;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

/**
 * A size class's walking pace does not widen the view; sprinting on top of it still does, as for a player, and the FOV Effects setting
 * weighs both as it does in the game (the event's value starts as {@code 1 + scale * (raw - 1)}).
 */
class PaceFovTest {
    private static final float WALK = 0.1F;

    /** Vanilla's speed share of the view's raw modifier. */
    private static float vanilla(float speed) {
        return (speed / WALK + 1.0F) / 2.0F;
    }

    /** What the event hands its first listener: the raw modifier eased by the FOV Effects setting. */
    private static float eased(float raw, double scale) {
        return (float) (1.0 + scale * (raw - 1.0));
    }

    /** The view as the handler leaves it, for a body walking at {@code speed} with a pace of {@code pace}, at FOV Effects {@code scale}. */
    private static float seen(float raw, float speed, float pace, double scale) {
        return PaceFov.withoutPace(eased(raw, scale), raw, scale, speed, WALK, pace);
    }

    @Test
    void aPacedBodyWalkingSeesAsAPlayerWalking() {
        assertEquals(1.0F, seen(vanilla(0.15F), 0.15F, 1.5F, 1.0), 1e-6);
    }

    @Test
    void aPacedBodySprintingSeesAsAPlayerSprinting() {
        float sprint = 0.1F * 1.3F;
        assertEquals(vanilla(sprint), seen(vanilla(sprint * 1.5F), sprint * 1.5F, 1.5F, 1.0), 1e-6);
    }

    @Test
    void otherSharesOfTheModifierStay() {
        float flying = 1.1F;
        assertEquals(flying * vanilla(0.1F), seen(flying * vanilla(0.15F), 0.15F, 1.5F, 1.0), 1e-6);
    }

    @Test
    void withFovEffectsOffAPacedBodySeesNoChangeAtAll() {
        assertEquals(1.0F, seen(vanilla(0.15F), 0.15F, 1.5F, 0.0), 1e-6);
        float sprint = 0.1F * 1.3F * 1.5F;
        assertEquals(1.0F, seen(vanilla(sprint), sprint, 1.5F, 0.0), 1e-6);
    }

    @Test
    void withFovEffectsAtHalfAPacedBodySeesAsAPlayerAtHalf() {
        assertEquals(1.0F, seen(vanilla(0.15F), 0.15F, 1.5F, 0.5), 1e-6);
        float sprint = 0.1F * 1.3F;
        assertEquals(eased(vanilla(sprint), 0.5), seen(vanilla(sprint * 1.5F), sprint * 1.5F, 1.5F, 0.5), 1e-6);
    }

    @Test
    void anotherListenersChangeBeforeOursIsKept() {
        float raw = vanilla(0.15F);
        assertEquals(1.0F + 0.05F, PaceFov.withoutPace(eased(raw, 1.0) + 0.05F, raw, 1.0, 0.15F, WALK, 1.5F), 1e-6);
    }

    @Test
    void aPlayersPaceOrNoWalkingSpeedChangesNothing() {
        assertEquals(1.2F, PaceFov.withoutPace(1.2F, 1.2F, 1.0, 0.14F, WALK, 1.0F), 1e-6);
        assertEquals(1.0F, PaceFov.withoutPace(1.0F, 1.0F, 1.0, 0.15F, 0.0F, 1.5F), 1e-6);
        assertEquals(1.0F, PaceFov.withoutPace(1.0F, 1.0F, 1.0, 0.15F, WALK, 0.0F), 1e-6);
    }
}
