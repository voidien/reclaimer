package com.voidreclaimer.client.render;

import com.voidreclaimer.hull.OnFace;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;

/** Many-sided rings standing round an upright line, in sixteenths of a block: what an Engine Bell and a Strapped Fuel Tank are made of. */
final class RoundMesh {
    private RoundMesh() {}

    /** Four corners going round against the clock seen from outside: places (12), texture (8, in texels), the way it faces (3) and each corner's light. */
    record Face(float[] at, float[] uv, float[] way, float[] light) {}

    /**
     * All sides of the ring round {@code middle} from one radius (to the middle of a side) and height to another. {@code out}: seen from outside
     * or below, else from inside or above. The texture's {@code row} lies at the second height and it runs on toward the first, a texel a texel;
     * across, a side takes the middle of it.
     */
    static List<Face> band(int sides, float middle, float r0, float h0, float r1, float h1, float row, boolean out, float light0, float light1) {
        List<Face> faces = new ArrayList<>();
        double step = 2 * Math.PI / sides;
        float along = (float) Math.hypot(r1 - r0, h1 - h0);
        float outward = (h1 - h0) / along, upward = -(r1 - r0) / along;
        float turn = out ? 1 : -1;
        float half0 = Math.min(8, r0 * (float) Math.tan(step / 2)), half1 = Math.min(8, r1 * (float) Math.tan(step / 2));
        float foot = Math.min(16, row + along);
        for (int side = 0; side < sides; side++) {
            float[] a = corner(sides, middle, r1, h1, side + 1), b = corner(sides, middle, r0, h0, side + 1);
            float[] c = corner(sides, middle, r0, h0, side), d = corner(sides, middle, r1, h1, side);
            double mid = (side + 1) * step;
            float[] way = {(float) Math.cos(mid) * outward * turn, upward * turn, (float) Math.sin(mid) * outward * turn};
            float[] at = out ? join(a, b, c, d) : join(d, c, b, a);
            float[] uv = out ? new float[] {8 - half1, row, 8 - half0, foot, 8 + half0, foot, 8 + half1, row}
                    : new float[] {8 + half1, row, 8 + half0, foot, 8 - half0, foot, 8 - half1, row};
            faces.add(new Face(at, uv, way, new float[] {light1, light0, light0, light1}));
        }
        return faces;
    }

    /** A corner of the ring of a radius and height. */
    static float[] corner(int sides, float middle, float radius, float height, int side) {
        double at = (side + 0.5) * 2 * Math.PI / sides;
        double far = radius / Math.cos(Math.PI / sides);
        return new float[] {middle + (float) (far * Math.cos(at)), height, middle + (float) (far * Math.sin(at))};
    }

    /** Faces within one block as quads of its model, as if it stood on a floor and was then put on the face {@code facing} ({@link OnFace}). */
    static List<BakedQuad> quads(List<Face> faces, Direction facing, TextureAtlasSprite sprite) {
        List<BakedQuad> quads = new ArrayList<>();
        for (Face face : faces) {
            float[] at = new float[12], u = new float[4], v = new float[4];
            for (int i = 0; i < 4; i++) {
                Vec3 spot = OnFace.turned(facing, new Vec3(face.at()[3 * i] / 16, face.at()[3 * i + 1] / 16, face.at()[3 * i + 2] / 16));
                at[3 * i] = (float) spot.x;
                at[3 * i + 1] = (float) spot.y;
                at[3 * i + 2] = (float) spot.z;
                u[i] = face.uv()[2 * i] / 16;
                v[i] = face.uv()[2 * i + 1] / 16;
            }
            Vec3 way = OnFace.way(facing, new Vec3(face.way()[0], face.way()[1], face.way()[2]));
            quads.add(ShapedPlateModel.quad(at, u, v, (float) way.x, (float) way.y, (float) way.z, sprite, -1));
        }
        return quads;
    }

    private static float[] join(float[]... corners) {
        float[] out = new float[12];
        for (int i = 0; i < 4; i++) {
            System.arraycopy(corners[i], 0, out, 3 * i, 3);
        }
        return out;
    }
}
