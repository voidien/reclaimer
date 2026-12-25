package com.voidreclaimer.hull.tube;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.world.phys.Vec3;

/** A solid with flat sides and no hollows, by the planes that bound it; and the cutting of flat shapes that a tube's sides are made with. In blocks. */
record Convex(List<Side> sides) {
    static final double NEAR = 1e-6;

    /**
     * A plane with the solid behind it.
     *
     * @param out    the way it faces, a block long
     * @param far    how far along {@code out} it lies
     * @param along  what a point is multiplied with to get where it is on the texture, one a block, across the picture
     * @param across the same, down the picture
     * @param shift  what is taken from {@code along}'s number
     */
    record Side(Vec3 out, double far, TubeSkin skin, Vec3 along, Vec3 across, double shift) {
        double over(Vec3 at) {
            return out.dot(at) - far;
        }
    }

    boolean holds(Vec3 at) {
        return sides.stream().allMatch(side -> side.over(at) <= NEAR);
    }

    Convex and(Side... more) {
        List<Side> all = new ArrayList<>(sides);
        all.addAll(List.of(more));
        return new Convex(all);
    }

    /** The whole of {@code side} that belongs to this solid; fewer than three corners for none. */
    List<Vec3> face(Side side) {
        List<Vec3> face = sheet(side.out, side.far);
        for (Side other : sides) {
            if (other != side) {
                face = clip(face, other.out, other.far);
            }
        }
        return face;
    }

    /** What of {@code face} lies in this solid. */
    List<Vec3> within(List<Vec3> face) {
        for (Side side : sides) {
            face = clip(face, side.out, side.far);
        }
        return face;
    }

    /** What of {@code face}, which looks {@code out}, is left once this solid covers it. A face in one of this solid's sides stays if it looks the same way and {@code keepShared}. */
    void uncovered(List<Vec3> face, Vec3 out, boolean keepShared, List<List<Vec3>> into) {
        List<List<Vec3>> pieces = new ArrayList<>();
        boolean shared = false;
        for (Side side : sides) {
            if (face.size() < 3) {
                break;
            }
            double most = Double.NEGATIVE_INFINITY;
            double least = Double.POSITIVE_INFINITY;
            for (Vec3 at : face) {
                most = Math.max(most, side.over(at));
                least = Math.min(least, side.over(at));
            }
            if (Math.max(Math.abs(most), Math.abs(least)) < NEAR) {
                shared |= side.out.dot(out) > 0;
                continue;
            }
            List<Vec3> beyond = clip(face, side.out.scale(-1), -side.far);
            if (beyond.size() >= 3) {
                pieces.add(beyond);
            }
            face = clip(face, side.out, side.far);
        }
        if (face.size() >= 3 && shared && keepShared) {
            pieces.add(face);
        }
        into.addAll(pieces);
    }

    /** A big square in a plane, its corners running so that it looks {@code out}. */
    static List<Vec3> sheet(Vec3 out, double far) {
        Vec3 a = (Math.abs(out.y) > 0.9 ? new Vec3(1, 0, 0) : new Vec3(0, 1, 0)).cross(out).normalize().scale(64);
        Vec3 b = out.cross(a);
        Vec3 at = out.scale(far);
        return List.of(at.subtract(a).subtract(b), at.add(a).subtract(b), at.add(a).add(b), at.subtract(a).add(b));
    }

    /** What of {@code face} is no farther along {@code out} than {@code far}; an empty list for nothing, or a line. */
    static List<Vec3> clip(List<Vec3> face, Vec3 out, double far) {
        List<Vec3> kept = new ArrayList<>();
        for (int i = 0; i < face.size(); i++) {
            Vec3 a = face.get(i);
            Vec3 b = face.get((i + 1) % face.size());
            double overA = out.dot(a) - far;
            double overB = out.dot(b) - far;
            if (overA <= NEAR) {
                add(kept, a);
            }
            if (overA > NEAR && overB < -NEAR || overA < -NEAR && overB > NEAR) {
                add(kept, a.add(b.subtract(a).scale(overA / (overA - overB))));
            }
        }
        if (kept.size() > 1 && kept.get(0).distanceTo(kept.get(kept.size() - 1)) < 1e-5) {
            kept.remove(kept.size() - 1);
        }
        return kept.size() < 3 || area(kept) < 1e-6 ? List.of() : kept;
    }

    private static void add(List<Vec3> kept, Vec3 at) {
        if (kept.isEmpty() || kept.get(kept.size() - 1).distanceTo(at) >= 1e-5) {
            kept.add(at);
        }
    }

    static double area(List<Vec3> face) {
        Vec3 sum = Vec3.ZERO;
        for (int i = 1; i + 1 < face.size(); i++) {
            sum = sum.add(face.get(i).subtract(face.get(0)).cross(face.get(i + 1).subtract(face.get(0))));
        }
        return sum.length() / 2;
    }
}
