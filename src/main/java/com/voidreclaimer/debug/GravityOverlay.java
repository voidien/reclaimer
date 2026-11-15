package com.voidreclaimer.debug;

import com.voidreclaimer.space.GravityField;
import com.voidreclaimer.space.GravityFields;
import com.voidreclaimer.space.GravityMode;
import com.voidreclaimer.space.ZeroGravity;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import javax.annotation.Nullable;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

/**
 * Gravity Generator fields, for photo mode's overlay: each running field's sphere as three rings (a box field's box as its twelve
 * edges), its pull (a plane's straight onto its surface, a point's inward from six sides) and a label, and the pull on the body itself
 * with whether it can stand under it. Read on the server, from the same fields the bodies feel.
 */
public final class GravityOverlay {
    public static final int FIELD = 0xFFB070FF;
    public static final int PULL = 0xFFFF70D0;
    public static final int BODY = 0xFFFFFFFF;
    private static final int SEGMENTS = 48;
    /** A pull is drawn this many blocks long for normal gravity. */
    private static final double ARROW = 3.0;

    private GravityOverlay() {}

    /** Adds every field whose sphere comes within {@code range} of {@code around}, and the pull on {@code body} if there is one. */
    public static void add(ServerLevel level, Vec3 around, double range, DebugShapes shapes, List<String> facts, @Nullable Entity body) {
        int shown = 0;
        for (GravityFields.Field field : GravityFields.fields(level)) {
            if (field.centre().distanceTo(around) > range + field.radius()) {
                continue;
            }
            shown++;
            if (field.box() != null) {
                shapes.box(boxCorners(field.centre(), field.up(), field.box()), FIELD);
            } else {
                rings(field, shapes);
            }
            if (field.mode() == GravityMode.PLANE) {
                shapes.arrow(field.centre().add(field.up().scale(ARROW)), field.up().scale(-ARROW * field.strength()), PULL);
            } else {
                for (Vec3 side : List.of(new Vec3(1, 0, 0), new Vec3(-1, 0, 0), new Vec3(0, 1, 0), new Vec3(0, -1, 0), new Vec3(0, 0, 1), new Vec3(0, 0, -1))) {
                    Vec3 start = field.centre().add(side.scale(ARROW + 1.0));
                    shapes.arrow(start, side.scale(-ARROW * field.strength()), PULL);
                }
            }
            shapes.text(field.centre().add(0, 1.2, 0), String.format(Locale.ROOT, "%s %s %d%%", field.mode().id(),
                    field.box() == null ? String.format(Locale.ROOT, "r%.0f", field.radius())
                            : String.format(Locale.ROOT, "box %.0fx%.0fx%.0f", field.box().width(), field.box().height(), field.box().depth()),
                    Math.round(field.strength() * 100)), FIELD);
            facts.add(String.format(Locale.ROOT, "Gravity field: %s at %.1f %.1f %.1f, up %.2f %.2f %.2f, radius %.0f, strength %.2f", field.mode().id(),
                    field.centre().x, field.centre().y, field.centre().z, field.up().x, field.up().y, field.up().z, field.radius(), field.strength()));
        }
        if (body != null && body.level() == level) {
            Vec3 at = body.getBoundingBox().getCenter();
            Vec3 pull = ZeroGravity.pullOn(body);
            if (pull.lengthSqr() > 0.0) {
                shapes.arrow(at, pull.scale(ARROW / GravityField.NORMAL), BODY);
                facts.add(String.format(Locale.ROOT, "Gravity here: %.4f %.4f %.4f blocks/tick², %s", pull.x, pull.y, pull.z,
                        ZeroGravity.stands(pull) ? "stands" : "holds to a surface"));
            } else if (shown > 0) {
                facts.add("Gravity here: none");
            }
        }
    }

    /**
     * A box field's eight corners, in {@link DebugShapes#box}'s order: its width along {@code across} (bit 0), out of the face it
     * stands on (bit 1) and its depth along {@code along} (bit 2). They are the room {@link GravityField#inBox} holds: from {@link
     * GravityField#BEHIND} under the face to its height over it, in the box's own turned axes.
     */
    static List<Vec3> boxCorners(Vec3 centre, Vec3 up, GravityField.Box box) {
        Vec3 surface = centre.subtract(up.scale(0.5));
        List<Vec3> corners = new ArrayList<>(8);
        for (int i = 0; i < 8; i++) {
            double across = (i & 1) == 0 ? -box.width() / 2.0 : box.width() / 2.0;
            double out = (i & 2) == 0 ? -GravityField.BEHIND : box.height();
            double along = (i & 4) == 0 ? -box.depth() / 2.0 : box.depth() / 2.0;
            corners.add(surface.add(box.across().scale(across)).add(up.scale(out)).add(box.along().scale(along)));
        }
        return corners;
    }

    /** Three great circles of the field's sphere, square to the world. */
    private static void rings(GravityFields.Field field, DebugShapes shapes) {
        Vec3 c = field.centre();
        double r = field.radius();
        for (int axis = 0; axis < 3; axis++) {
            Vec3 previous = null;
            for (int i = 0; i <= SEGMENTS; i++) {
                double angle = Math.PI * 2 * i / SEGMENTS;
                double a = Math.cos(angle) * r;
                double b = Math.sin(angle) * r;
                Vec3 point = switch (axis) {
                    case 0 -> c.add(a, b, 0);
                    case 1 -> c.add(a, 0, b);
                    default -> c.add(0, a, b);
                };
                if (previous != null) {
                    shapes.line(previous, point, FIELD);
                }
                previous = point;
            }
        }
    }
}
