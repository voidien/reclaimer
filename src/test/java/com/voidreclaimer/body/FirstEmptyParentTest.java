package com.voidreclaimer.body;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.voidreclaimer.api.body.Chassis;
import com.voidreclaimer.api.body.Socket;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

/**
 * Which socket to fit first under an empty one ({@link BodyRules#firstEmptyParent}). First-hour pass, 2026-11-21: a fresh Mech's empty
 * foot offered to queue a foot, which its empty shin and thigh would refuse, and nothing said to fit the thigh first.
 */
class FirstEmptyParentTest {
    private static final Chassis LEG = new Chassis(TestBigBodies.FREIGHTER.chassis.sizeClass(), "torso", List.of(
            socket("torso", null), socket("pelvis", "torso"), socket("thigh", "pelvis"), socket("shin", "thigh"), socket("foot", "shin"),
            socket("loose", "gone")));

    private static Socket socket(String id, String parent) {
        return new Socket(id, List.of(), false, Optional.ofNullable(parent), Vec3.ZERO, "body");
    }

    private static Optional<String> first(String socket, String... filled) {
        Set<String> there = Set.of(filled);
        return BodyRules.firstEmptyParent(LEG, socket, there::contains);
    }

    @Test
    void theEmptyParentNearestTheCoreComesFirst() {
        assertEquals(Optional.of("thigh"), first("foot", "torso", "pelvis"), "shin and thigh empty: the thigh first");
        assertEquals(Optional.of("shin"), first("foot", "torso", "pelvis", "thigh"), "only the shin empty: the shin");
        assertEquals(Optional.of("pelvis"), first("foot", "torso"), "the pelvis too");
    }

    @Test
    void nothingWhenTheParentIsThere() {
        assertEquals(Optional.empty(), first("foot", "torso", "pelvis", "thigh", "shin"), "its shin is there");
        assertEquals(Optional.empty(), first("pelvis", "torso"), "it hangs on the core socket");
        assertEquals(Optional.empty(), first("pelvis"), "the core socket counts as there, as the install check has it");
        assertEquals(Optional.empty(), first("loose"), "a parent the layout doesn't have counts as there");
        assertEquals(Optional.empty(), first("torso"), "the core socket hangs on nothing");
    }
}
