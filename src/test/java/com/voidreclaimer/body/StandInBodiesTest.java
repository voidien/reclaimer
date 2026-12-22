package com.voidreclaimer.body;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.voidreclaimer.api.body.Chassis;
import com.voidreclaimer.api.body.ModuleKind;
import com.voidreclaimer.api.body.SizeClass;
import com.voidreclaimer.api.body.Socket;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import net.minecraft.resources.ResourceKey;
import org.junit.jupiter.api.Test;

/** The test pack's big flying bodies as unit tests read them ({@link TestBigBodies}). */
class StandInBodiesTest {
    private static final List<TestBigBodies> ALL = List.of(TestBigBodies.SKIFF, TestBigBodies.FREIGHTER, TestBigBodies.LEVIATHAN);

    /** What a test takes a stand-in for: a body that is only its hit boxes, parks aboard and has a cockpit, with a section and one core mount for all its sockets. */
    @Test
    void eachIsAWholeBigBodyWithOneCore() {
        for (TestBigBodies body : ALL) {
            String who = body.chassis.sizeClass().location().toString();
            assertEquals(BodyBoxes.Kind.BOXES, BodyBoxes.kind(body.chassis), who);
            assertTrue(body.size.parksAboard(), who);
            assertTrue(body.chassis.cockpit().isPresent(), who);
            assertTrue(body.chassis.halfOf().isEmpty(), who + " is a part of another body");
            assertEquals(body.chassis.sockets().stream().map(Socket::id).collect(Collectors.toSet()), body.sections.keySet(), who);
            assertEquals(1, body.sections.values().stream().mapToInt(section -> section.mounts(ModuleKind.CORE)).sum(), who + "'s cores");
            assertTrue(body.sections.get(body.chassis.coreSocket()).isCore(), who);
            body.sections.forEach((socket, section) -> assertTrue(body.chassis.socket(socket).accepts(section.socketType()), who + "'s " + socket));
        }
        assertTrue(TestBigBodies.FREIGHTER.chassis.trim());
        assertFalse(TestBigBodies.SKIFF.chassis.trim());
        assertFalse(TestBigBodies.LEVIATHAN.chassis.trim());
        assertFalse(TestBigBodies.SKIFF.size.staysInOrbit(), "the skiff is the one that goes through the portal");
        assertTrue(TestBigBodies.FREIGHTER.size.staysInOrbit() && TestBigBodies.LEVIATHAN.size.staysInOrbit());
    }

    /** Each has the boxes, joints and size of the body it was copied from, so a test's measured heights and speeds hold. Goes with those bodies. */
    @Test
    void eachHasTheShapeOfTheBodyItWasCopiedFrom() {
        Map.of(TestBigBodies.SKIFF, BuiltinBodies.SHUTTLE, TestBigBodies.FREIGHTER, BuiltinBodies.SHIP, TestBigBodies.LEVIATHAN, BuiltinBodies.TITAN)
                .forEach(StandInBodiesTest::sameShape);
    }

    private static void sameShape(TestBigBodies body, ResourceKey<Chassis> key) {
        Chassis old = BuiltinBodies.CHASSIS.get(key);
        SizeClass size = BuiltinBodies.SIZE_CLASSES.get(old.sizeClass());
        assertEquals(size, body.size, key.location().toString());
        assertEquals(old.cockpit(), body.chassis.cockpit(), key.location().toString());
        assertEquals(old.docks(), body.chassis.docks(), key.location().toString());
        assertEquals(old.sockets().stream().map(StandInBodiesTest::shape).toList(), body.chassis.sockets().stream().map(StandInBodiesTest::shape).toList());
    }

    /** A socket but for what it accepts. */
    private static Socket shape(Socket socket) {
        return new Socket(socket.id(), List.of(), socket.required(), socket.parent(), socket.pivot(), socket.area(), socket.mirror(), socket.boxes());
    }
}
