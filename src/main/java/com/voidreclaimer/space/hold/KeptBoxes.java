package com.voidreclaimer.space.hold;

import com.voidreclaimer.api.body.Chassis;
import com.voidreclaimer.api.body.Socket;
import com.voidreclaimer.body.BodyBoxes;
import java.util.Arrays;
import java.util.List;
import java.util.function.Predicate;
import javax.annotation.Nullable;
import net.minecraft.world.phys.Vec3;

/**
 * A parked big body's boxes as {@link BigBoxes#stand} last built them, and all it built them from: asked again with the same, the same
 * boxes are given back, not built again (n1201e-perf-held-client-tick: every held tick built them anew on both sides, before its sweep
 * was answered at rest, a sixth of a parked body's tick there). {@code stand} reads nothing but its arguments, so the boxes given back
 * are the ones a build would give, to the last digit. Each is the same as before: its chassis the same object, each socket fitted or not
 * as it was, the same basis, feet, yaw and scale. The list given is unmodifiable, and the same object while nothing changes, so a
 * {@link RestSweep} that kept it compares it at once. One per hold, on its side's thread; not saved.
 */
final class KeptBoxes {
    @Nullable
    private Chassis chassis;
    private boolean[] fitted = new boolean[0];
    @Nullable
    private FrameLook.Basis basis;
    @Nullable
    private Vec3 feet;
    private float yaw;
    private double scale;
    private List<BodyBoxes.Box> boxes = List.of();
    private boolean built;

    /** {@link BigBoxes#stand}'s boxes for these: the last ones again where every one of these is as it was. */
    List<BodyBoxes.Box> stand(Chassis chassis, Predicate<String> fitted, FrameLook.Basis basis, Vec3 feet, float yaw, double scale) {
        List<Socket> sockets = chassis.sockets();
        boolean[] now = new boolean[sockets.size()];
        for (int i = 0; i < now.length; i++) {
            now[i] = fitted.test(sockets.get(i).id());
        }
        built = chassis != this.chassis || !Arrays.equals(now, this.fitted) || !basis.equals(this.basis) || !feet.equals(this.feet)
                || Float.floatToIntBits(yaw) != Float.floatToIntBits(this.yaw) || Double.doubleToLongBits(scale) != Double.doubleToLongBits(this.scale);
        if (built) {
            this.boxes = List.copyOf(BigBoxes.stand(chassis, fitted, basis, feet, yaw, scale));
            this.chassis = chassis;
            this.fitted = now;
            this.basis = basis;
            this.feet = feet;
            this.yaw = yaw;
            this.scale = scale;
        }
        return boxes;
    }

    /** Whether the last {@link #stand} built its boxes anew, rather than giving the kept ones back. */
    boolean built() {
        return built;
    }
}
