package com.voidreclaimer.debug;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.voidreclaimer.api.body.Chassis;
import com.voidreclaimer.body.BuiltinBodies;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import org.junit.jupiter.api.Test;

/** The bodies the debug commands name: every built-in one, the smallest class first. */
class BodyNamesTest {
    @Test
    void everyBuiltInBodyHasItsName() {
        assertEquals(BuiltinBodies.CHASSIS.keySet(), new HashSet<>(BodyNames.all().values()));
        BodyNames.all().forEach((name, key) -> assertEquals(key.location().getPath(), name));
        assertTrue(BodyNames.all().keySet().containsAll(List.of("drone", "diver", "mech", "colossus")), "named: " + BodyNames.all().keySet());
    }

    @Test
    void theyComeSmallestClassFirst() {
        List<Integer> ranks = BodyNames.all().values().stream()
                .map(key -> BuiltinBodies.SIZE_CLASSES.get(BuiltinBodies.CHASSIS.get(key).sizeClass()).rank()).toList();
        List<Integer> sorted = new ArrayList<>(ranks);
        sorted.sort(null);
        assertEquals(sorted, ranks);
        assertEquals("drone", BodyNames.all().keySet().iterator().next());
    }
}
