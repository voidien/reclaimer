package com.voidreclaimer.client.render;

import com.voidreclaimer.hull.BellShape;
import java.util.ArrayList;
import java.util.List;

/**
 * An Engine Bell's faces, worked out from {@link BellShape}'s lines and kept by its size and how long it can be: across, out from the mount's
 * foot and up, in sixteenths of a block, as it stands on a floor. Every ring of the wall takes its own strip of a texture, so nothing is
 * stretched on a big bell or squeezed on a small one.
 */
final class BellMesh {
    /** The textures, by number. */
    static final int WALL = 0, INSIDE = 1, TRIM = 2, TEXTURES = 3;
    static final String[] NAMES = {"engine_bell", "engine_bell_inside", "engine_bell_trim"};
    /** Rows of the trim's texture: copper from the top, brass from the middle. */
    private static final float COPPER = 0, BRASS = 8;
    private static final BellMesh[][] MADE = new BellMesh[7][7];

    final List<List<RoundMesh.Face>> faces = new ArrayList<>();
    /** The inside's rings from the throat to the lip: height and radius to the middle of a side. */
    final float[][] inside;
    final int sides;
    final float middle;

    static BellMesh of(int size, int rows) {
        int cut = Math.min(rows, BellShape.rows(size));
        BellMesh made = MADE[size][cut];
        if (made == null) {
            made = MADE[size][cut] = new BellMesh(size, cut);
        }
        return made;
    }

    private BellMesh(int size, int rows) {
        for (int i = 0; i < TEXTURES; i++) {
            faces.add(new ArrayList<>());
        }
        sides = BellShape.sides(size);
        middle = 8 * size;
        float length = BellShape.length(size, rows);
        float throatAt = BellShape.throatAt(length);
        float thick = BellShape.thick(size);
        float chamber = BellShape.chamber(size), throat = BellShape.throat(size);
        float shoulder = BellShape.MOUNT + (throatAt - BellShape.MOUNT) * 0.6f;
        // The chamber on its collar, narrowing to the throat.
        band(WALL, chamber, BellShape.MOUNT, chamber, shoulder, 0, true, 0.75f, 0.8f);
        band(WALL, chamber, shoulder, throat, throatAt, 8, true, 0.7f, 0.6f);
        hoop(chamber, chamber, BellShape.MOUNT, BellShape.MOUNT + 0.8f + 0.2f * size, thick, BRASS);
        // The wall, out and up from the throat, with a hoop on every other joint.
        int rings = size == 1 ? 4 : size + 3;
        float lipFoot = length - (0.6f + 0.4f * size);
        inside = new float[rings + 1][];
        float row = 0;
        for (int i = 0; i <= rings; i++) {
            float at = throatAt + (length - throatAt) * (float) Math.pow(i / (double) rings, 1.4);
            float radius = BellShape.wall(size, length, at);
            inside[i] = new float[] {at, radius - thick * (i == 0 ? 0.6f : 1)};
            if (i == 0) {
                continue;
            }
            float before = inside[i - 1][0], narrow = BellShape.wall(size, length, before);
            float along = (float) Math.hypot(at - before, radius - narrow);
            row = row + along > 16 ? 0 : row;
            float share = (i - 1) / (float) rings, next = i / (float) rings;
            band(WALL, narrow, before, radius, at, row, true, 0.7f + 0.3f * share, 0.7f + 0.3f * next);
            band(INSIDE, inside[i - 1][1], before, inside[i][1], at, row, false, 0.4f + 0.5f * share * share, 0.4f + 0.5f * next * next);
            row += along;
            if (i % 2 == 0 && i < rings) {
                float half = 0.4f + 0.12f * size;
                hoop(BellShape.wall(size, length, at - half), BellShape.wall(size, length, at + half), at - half, at + half, thick, BRASS);
            }
        }
        // The lip, copper, and the dark plate at the bottom of the throat.
        float lip = BellShape.lip(size), hole = inside[rings][1];
        band(TRIM, BellShape.wall(size, length, lipFoot) - 0.1f, lipFoot, lip, lipFoot, COPPER, true, 0.8f, 0.8f);
        band(TRIM, lip, lipFoot, lip, length, COPPER, true, 1, 1);
        band(TRIM, hole, length, lip, length, COPPER, false, 1, 1);
        band(INSIDE, 0, throatAt, inside[0][1], throatAt, 0, false, 0.3f, 0.4f);
    }

    /** A ring that stands {@code out} from a wall between two heights. */
    private void hoop(float low, float high, float from, float to, float out, float row) {
        float radius = Math.max(low, high) + out * 0.7f;
        band(TRIM, low, from, radius, from, row, true, 0.8f, 0.8f);
        band(TRIM, radius, from, radius, to, row, true, 1, 1);
        band(TRIM, high, to, radius, to, row, false, 1, 1);
    }

    private void band(int texture, float r0, float h0, float r1, float h1, float row, boolean out, float light0, float light1) {
        faces.get(texture).addAll(RoundMesh.band(sides, middle, r0, h0, r1, h1, row, out, light0, light1));
    }

    /** A corner of the ring of a radius and height. */
    float[] corner(float radius, float height, int side) {
        return RoundMesh.corner(sides, middle, radius, height, side);
    }
}
