package com.voidreclaimer.client.camera;

import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.client.event.ViewportEvent;
import org.junit.jupiter.api.Test;

/**
 * The orbit turns the view before any camera listener works a roll out from the event's yaw and pitch (known issue L36): at one priority
 * the bus keeps no order a mod can count on, so a held body orbited in a tilted frame rolled for the view before the orbit turned it.
 */
class CameraOrderTest {
    private static EventPriority priority(String name) throws ReflectiveOperationException {
        Class<?> type = Class.forName("com.voidreclaimer.client.camera." + name, false, CameraOrderTest.class.getClassLoader());
        return type.getDeclaredMethod("onCameraAngles", ViewportEvent.ComputeCameraAngles.class).getAnnotation(SubscribeEvent.class).priority();
    }

    @Test
    void theOrbitTurnsTheViewBeforeAnyRollIsWorkedOut() throws ReflectiveOperationException {
        EventPriority orbit = priority("OrbitCamera");
        for (String rolls : List.of("HeldCamera", "ShipCamera", "FlightCamera")) {
            EventPriority roll = priority(rolls);
            assertTrue(orbit.ordinal() < roll.ordinal(), "OrbitCamera (" + orbit + ") does not run before " + rolls + " (" + roll + ")");
        }
    }

    /**
     * The crash shake has no camera listener of its own: {@code CameraSettle} adds it after working out its roll, so at one priority the
     * bus can't run the shake first and have the shaken roll eased as a jump.
     */
    @Test
    void theCrashShakeIsAddedOnlyByCameraSettle() throws ReflectiveOperationException {
        Class<?> type = Class.forName("com.voidreclaimer.client.camera.CrashShake", false, CameraOrderTest.class.getClassLoader());
        for (java.lang.reflect.Method method : type.getDeclaredMethods()) {
            assertTrue(method.getAnnotation(SubscribeEvent.class) == null, "CrashShake." + method.getName() + " listens on the bus itself");
        }
        assertTrue(type.getAnnotation(net.neoforged.fml.common.EventBusSubscriber.class) == null, "CrashShake subscribes itself");
    }
}
