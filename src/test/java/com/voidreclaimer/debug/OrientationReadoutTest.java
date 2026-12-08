package com.voidreclaimer.debug;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.voidreclaimer.body.BodyHeading;
import java.util.List;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaterniond;
import org.junit.jupiter.api.Test;

/** The words of {@code /vrclient orientation} ({@link OrientationReadout}) for known poses: free, held, and a camera turned off the body. */
class OrientationReadoutTest {
    private static OrientationReadout.Pose pose(BodyHeading body, OrientationReadout.Frame frame, Quaterniond camera, Vec3 forward, Vec3 up) {
        return new OrientationReadout.Pose(body.yaw(), body.pitch(), body.roll(), body, false, frame, new Vec3(0, 0, 0.5), camera, forward, up, false);
    }

    @Test
    void aBodyFacingSouthWithItsCameraAtTheEyesReadsInNumbers() {
        // Yaw 0 faces +Z: the body's turn is half a turn about Y from a model built looking along -Z.
        List<String> lines = OrientationReadout.lines(pose(new BodyHeading(0f, 0f), null,
                new Quaterniond().rotationY(Math.PI), new Vec3(0, 0, 1), new Vec3(0, 1, 0)));
        assertEquals(List.of(
                "Orientation, as the last frame had it (read only):",
                "view: yaw 0.0°, pitch 0.0°, roll 0.0°",
                "body: yaw 0.0°, pitch 0.0°, roll 0.0° (the view's)",
                "body turn quat (x 0.0000, y 1.0000, z 0.0000, w 0.0000), forward (0.000, 0.000, 1.000), up (0.000, 1.000, 0.000)",
                "frame: none (not held)",
                "velocity (0.000, 0.000, 0.500) b/t, 10.00 b/s",
                "camera quat (x 0.0000, y 1.0000, z 0.0000, w 0.0000) (at the eyes)",
                "camera forward (0.000, 0.000, 1.000), up (0.000, 1.000, 0.000); off the body's forward 0.0°, off its up 0.0°"), lines);
    }

    @Test
    void aRolledBodyHeldOnAWallSaysItsFrameAndHowFarItsUpLeansOffIt() {
        // Facing east (yaw -90) rolled 90° to the right, its up points south; the camera looks straight up, 90° off its forward.
        OrientationReadout.Frame frame = new OrientationReadout.Frame("ship 1a2b3c4d", "east", new Vec3(1, 0, 0), new Vec3(0, 0, 1), new Vec3(0.1, 0, 0));
        List<String> lines = OrientationReadout.lines(pose(new BodyHeading(-90f, 0f, 90f), frame,
                new Quaterniond(), new Vec3(0, 1, 0), new Vec3(0, 0, -1)));
        assertEquals("body: yaw -90.0°, pitch 0.0°, roll 90.0° (the view's)", lines.get(2));
        assertEquals("body turn quat (x 0.5000, y -0.5000, z -0.5000, w 0.5000), forward (1.000, 0.000, 0.000), up (0.000, 0.000, 1.000)",
                lines.get(3));
        assertEquals("frame: ship 1a2b3c4d, on its east face, exact up (1.000, 0.000, 0.000) in the frame; up in the world (0.000, 0.000, 1.000),"
                + " body up off it 0.0°", lines.get(4));
        assertEquals("frame velocity (0.100, 0.000, 0.000) b/t, 2.00 b/s", lines.get(5));
        assertEquals("camera forward (0.000, 1.000, 0.000), up (0.000, 0.000, -1.000); off the body's forward 90.0°, off its up 180.0°",
                lines.get(8));
    }

    @Test
    void aFrameWhoseShipIsGoneSaysSo() {
        OrientationReadout.Frame frame = new OrientationReadout.Frame("ship 1a2b3c4d", "up", new Vec3(0, 1, 0), null, Vec3.ZERO);
        List<String> lines = OrientationReadout.lines(pose(new BodyHeading(0f, 0f), frame, new Quaterniond(), new Vec3(0, 0, -1), new Vec3(0, 1, 0)));
        assertEquals("frame: ship 1a2b3c4d, on its up face, exact up (0.000, 1.000, 0.000) in the frame; up in the world its ship isn't here", lines.get(4));
    }
}
