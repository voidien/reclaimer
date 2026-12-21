package com.voidreclaimer.debug;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;

/**
 * Which face of a block the debug aids use and aim at (aim-face, 2026-12-20): {@code debug use}, {@code debug look <pos> <face>} and
 * {@code debug faces}. A face is open when the block beside it is air or can be replaced, buried when rock or anything solid stands
 * there: a click can only reach an open face, and a block placed against a buried one has nowhere to go. Pure: the level's part (which
 * faces are open) is passed in.
 */
public final class FaceChoice {
    private FaceChoice() {}

    /**
     * The six faces of the block at {@code pos}, the one nearest {@code eyes} first. Nearest by the distance from the eyes to the face's
     * centre, which orders the faces as the eyes' offset from the block's centre along each face's outward step does; a tie keeps the
     * game's order of the directions (down, up, north, south, west, east), so the first is the face {@code Direction.getNearest} names.
     */
    public static List<Direction> byNearness(Vec3 eyes, BlockPos pos) {
        Vec3 from = eyes.subtract(Vec3.atCenterOf(pos));
        List<Direction> faces = new ArrayList<>(Arrays.asList(Direction.values()));
        faces.sort(Comparator.comparingDouble((Direction face) -> -(from.x * face.getStepX() + from.y * face.getStepY() + from.z * face.getStepZ())));
        return faces;
    }

    /** The open face nearest {@code eyes}, or null when every face is buried. */
    @Nullable
    public static Direction pick(Vec3 eyes, BlockPos pos, Set<Direction> open) {
        for (Direction face : byNearness(eyes, pos)) {
            if (open.contains(face)) {
                return face;
            }
        }
        return null;
    }

    /** The centre of the block's {@code face}: where a use on that face clicks and where the look on it aims. */
    public static Vec3 centre(BlockPos pos, Direction face) {
        return Vec3.atCenterOf(pos).add(face.getStepX() * 0.5, face.getStepY() * 0.5, face.getStepZ() * 0.5);
    }

    /**
     * The face {@code debug use} takes: {@code asked} when one was named (null if it is buried, so the use is refused), else the open face
     * nearest the eyes, else, with every face buried, the nearest face, as the command did before faces were weighed.
     */
    @Nullable
    public static Direction forUse(Vec3 eyes, BlockPos pos, Set<Direction> open, @Nullable Direction asked) {
        if (asked != null) {
            return open.contains(asked) ? asked : null;
        }
        Direction face = pick(eyes, pos, open);
        return face != null ? face : byNearness(eyes, pos).get(0);
    }

    /**
     * The line {@code debug faces} says after the block's name: each face, nearest the eyes first, open or buried (by what stands
     * against it, from {@code buried}), then the face {@code debug use} with no face named would take.
     */
    public static String facesLine(List<Direction> order, Map<Direction, String> buried) {
        StringBuilder line = new StringBuilder();
        Direction first = null;
        for (Direction face : order) {
            if (!line.isEmpty()) {
                line.append(", ");
            }
            String against = buried.get(face);
            line.append(face.getName()).append(against == null ? " open" : " buried (" + against + ")");
            if (first == null && against == null) {
                first = face;
            }
        }
        return line + (first != null
                ? String.format(Locale.ROOT, "; debug use takes its %s face", first.getName())
                : String.format(Locale.ROOT, "; every face is buried, so debug use takes the nearest, %s", order.get(0).getName()));
    }
}
