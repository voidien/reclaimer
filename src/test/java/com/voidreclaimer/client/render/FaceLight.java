package com.voidreclaimer.client.render;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.Polygon;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import net.minecraft.core.Direction;

/**
 * How light Sodium draws a face our code makes, worked out with no client (the owner's yes to q-9q3tv, 2026-12-25): what stands in open space in full
 * light, so a face that comes out dark here is dark everywhere. {@link FaceLightTest} asks it of every shape, and {@code tools/face_light.sh} draws them.
 */
final class FaceLight {
    /** Darker than this, of 255, no face of ours is meant to be: the foot of a block, the darkest side there is, has 127. */
    static final int DARK = 100;

    /** One face of a shape: its corners in blocks (x, y, z each) and the way it says it faces, as they go into {@link ShapedPlateModel#quad}. */
    record Face(float[] corners, float nx, float ny, float nz) {}

    private FaceLight() {}

    /** What the face's own colour is multiplied by before Sodium's light: as {@link ShapedPlateModel#quad} has it. */
    private static float painted(Face face) {
        return flat(face) ? 1 : ShapedPlateModel.shade(face.nx, face.ny, face.nz);
    }

    /** Whether the game shades it by its side, as a whole block's. */
    private static boolean flat(Face face) {
        return Math.abs(face.nx) > 0.999f || Math.abs(face.ny) > 0.999f || Math.abs(face.nz) > 0.999f;
    }

    /** How light it is drawn, 0 to 255. */
    static int light(Face face) {
        return light(WindowSides.packed(face.nx, face.ny, face.nz), flat(face), painted(face));
    }

    /**
     * The same from the way its vertices keep ({@code packed}). A flat face gets the game's light for its side. For a slanting one Sodium 0.8.13 takes the
     * sides it looks toward, each weighed by the square of its part of the way, and the middle of that sum and the lightest of them; in full light each is 1.
     * It keeps the outcome times 255 in one byte and drops what is over, so from 256 on it begins again at 0.
     */
    static int light(int packed, boolean flat, float painted) {
        float x = (byte) packed / 127f;
        float y = (byte) (packed >> 8) / 127f;
        float z = (byte) (packed >> 16) / 127f;
        if (flat) {
            return Math.round(255 * (Math.abs(y) > 0.9f ? y > 0 ? 1f : 0.5f : Math.abs(z) > 0.9f ? 0.8f : 0.6f));
        }
        int byItsWay = (int) ((x * x + y * y + z * z + 1) / 2 * 255) & 0xFF;
        return Math.round(byItsWay * painted);
    }

    /** What is wrong with the face, or null: too dark, or its corners go round the other way than it says it faces, so it is seen from its back only. */
    @javax.annotation.Nullable
    static String wrong(Face face) {
        double[] round = round(face.corners);
        double size = Math.sqrt(round[0] * round[0] + round[1] * round[1] + round[2] * round[2]);
        if (size > 1e-6 && round[0] * face.nx + round[1] * face.ny + round[2] * face.nz < 0.9 * size) {
            return "faces another way than its corners go round";
        }
        int light = light(face);
        return light < DARK ? "is dark: " + light + " of 255" : null;
    }

    /** The way the corners go round against the clock, twice their size long (Newell's sum, so that a corner given twice does no harm). */
    private static double[] round(float[] at) {
        double[] out = new double[3];
        for (int i = 0; i < at.length; i += 3) {
            int next = (i + 3) % at.length;
            out[0] += (at[i + 1] - at[next + 1]) * (at[i + 2] + at[next + 2]);
            out[1] += (at[i + 2] - at[next + 2]) * (at[i] + at[next]);
            out[2] += (at[i] - at[next]) * (at[i + 1] + at[next + 1]);
        }
        return out;
    }

    /** The shape from above at a corner and from below at the one across, side by side, each {@code size} wide; a face that is wrong is ringed in red. */
    static BufferedImage picture(List<Face> faces, int size) {
        BufferedImage out = new BufferedImage(2 * size, size, BufferedImage.TYPE_INT_RGB);
        Graphics2D on = out.createGraphics();
        on.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        on.setColor(new Color(0x30465A));
        on.fillRect(0, 0, 2 * size, size);
        draw(on, faces, size, 0, Math.toRadians(35), Math.toRadians(30));
        draw(on, faces, size, size, Math.toRadians(215), Math.toRadians(-30));
        on.dispose();
        return out;
    }

    private static void draw(Graphics2D on, List<Face> faces, int size, int left, double about, double over) {
        double[] middle = new double[3];
        double far = 0;
        int count = 0;
        for (Face face : faces) {
            for (int i = 0; i < face.corners.length; i++, count++) {
                middle[i % 3] += face.corners[i];
            }
        }
        for (int axis = 0; axis < 3; axis++) {
            middle[axis] /= count / 3.0;
        }
        for (Face face : faces) {
            for (int i = 0; i < face.corners.length; i += 3) {
                far = Math.max(far, Math.hypot(Math.hypot(face.corners[i] - middle[0], face.corners[i + 1] - middle[1]), face.corners[i + 2] - middle[2]));
            }
        }
        // To the right, up and toward the eye.
        double[] right = {Math.cos(about), 0, -Math.sin(about)};
        double[] eye = {Math.sin(about) * Math.cos(over), Math.sin(over), Math.cos(about) * Math.cos(over)};
        double[] up = {eye[1] * right[2] - eye[2] * right[1], eye[2] * right[0] - eye[0] * right[2], eye[0] * right[1] - eye[1] * right[0]};
        record Drawn(double near, Polygon shape, Face face) {}
        List<Drawn> drawn = new ArrayList<>();
        double scale = size * 0.46 / far;
        for (Face face : faces) {
            double[] round = round(face.corners);
            if (round[0] * eye[0] + round[1] * eye[1] + round[2] * eye[2] <= 0) {
                continue;
            }
            Polygon shape = new Polygon();
            double near = 0;
            for (int i = 0; i < face.corners.length; i += 3) {
                double[] at = {face.corners[i] - middle[0], face.corners[i + 1] - middle[1], face.corners[i + 2] - middle[2]};
                shape.addPoint(left + (int) Math.round(size / 2.0 + scale * dot(at, right)), (int) Math.round(size / 2.0 - scale * dot(at, up)));
                near += dot(at, eye) / (face.corners.length / 3.0);
            }
            drawn.add(new Drawn(near, shape, face));
        }
        drawn.sort(Comparator.comparingDouble(Drawn::near));
        for (Drawn each : drawn) {
            int light = light(each.face);
            on.setColor(new Color(light, light, light));
            on.fill(each.shape);
            boolean wrong = wrong(each.face) != null;
            on.setStroke(new BasicStroke(wrong ? 3 : 1));
            on.setColor(wrong ? Color.RED : new Color(light * 3 / 4, light * 3 / 4, light * 3 / 4));
            on.draw(each.shape);
        }
    }

    private static double dot(double[] a, double[] b) {
        return a[0] * b[0] + a[1] * b[1] + a[2] * b[2];
    }

    /** The name of a side or a half, as a shape's own name takes it. */
    static String name(Enum<?> value) {
        return value instanceof Direction way ? way.getName() : value.name().toLowerCase(java.util.Locale.ROOT);
    }
}
