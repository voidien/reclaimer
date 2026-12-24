package com.voidreclaimer.hull;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.ArrayList;
import java.util.List;
import java.util.function.UnaryOperator;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.junit.jupiter.api.Test;

/** The strips of a trim lie where they are drawn, go where the click points, and turn with the ship. */
class TrimLineTest {
    private static void same(AABB want, AABB is, String what) {
        for (Direction.Axis axis : Direction.Axis.values()) {
            assertEquals(want.min(axis), is.min(axis), 1e-5, what + ": " + want + " and " + is);
            assertEquals(want.max(axis), is.max(axis), 1e-5, what + ": " + want + " and " + is);
        }
    }

    private static AABB moved(AABB box, UnaryOperator<Vector3f> move) {
        Vector3f a = move.apply(new Vector3f((float) box.minX - 0.5f, (float) box.minY - 0.5f, (float) box.minZ - 0.5f)).add(0.5f, 0.5f, 0.5f);
        Vector3f b = move.apply(new Vector3f((float) box.maxX - 0.5f, (float) box.maxY - 0.5f, (float) box.maxZ - 0.5f)).add(0.5f, 0.5f, 0.5f);
        return new AABB(new Vec3(a), new Vec3(b));
    }

    /** The shapes are turned as the block state file turns the models ({@code ModBlockStateProvider.trim}, the game's own order: x, then y). */
    @Test
    void aStripLiesWhereItsModelIsDrawn() {
        for (Direction facing : Direction.values()) {
            float x = facing == Direction.DOWN ? 180 : facing.getAxis().isHorizontal() ? 90 : 0;
            float y = facing.getAxis().isVertical() ? 0 : ((int) facing.toYRot() + 180) % 360;
            Quaternionf turn = new Quaternionf().rotateYXZ((float) Math.toRadians(-y), (float) Math.toRadians(-x), 0);
            for (TrimLine line : TrimLine.values()) {
                same(moved(line.floor(1), turn::transform), OnFace.turned(facing, line.floor(1)), line + " on " + facing);
            }
        }
    }

    @Test
    void everyWayRoundIsOneOfTheSix() {
        for (Direction facing : Direction.values()) {
            assertEquals(facing, OnFace.world(facing, Direction.UP));
            for (Direction side : Direction.values()) {
                assertEquals(side, OnFace.local(facing, OnFace.world(facing, side)), facing + " " + side);
            }
        }
    }

    /** A click a little inside any strip means that strip, on every face. */
    @Test
    void aClickOnAStripsPlaceMeansThatStrip() {
        BlockPos pos = new BlockPos(-3, 70, 12);
        for (Direction facing : Direction.values()) {
            for (TrimLine line : TrimLine.values()) {
                // A third of the way along: in the middle the two middle lines cross.
                AABB floor = line.floor(1);
                Vec3 at = new Vec3(floor.getXsize() > 0.5 ? 0.34 : floor.getCenter().x, 0, floor.getZsize() > 0.5 ? 0.34 : floor.getCenter().z);
                Vec3 on = OnFace.local(facing, pos, Vec3.atLowerCornerOf(pos).add(OnFace.turned(facing, at)));
                assertEquals(line, TrimLine.at(on.x, on.z), line + " on " + facing);
            }
        }
        assertEquals(TrimLine.NORTH, TrimLine.at(0.5, 0.2));
        assertEquals(TrimLine.ACROSS, TrimLine.at(0.3, 0.45));
        assertEquals(TrimLine.ALONG, TrimLine.at(0.45, 0.3));
        assertEquals(TrimLine.EAST, TrimLine.at(0.95, 0.2));
    }

    /** Turned or mirrored with its ship, a strip is on the same metal as before. */
    @Test
    void aStripTurnsWithTheShip() {
        List<UnaryOperator<Direction>> ways = new ArrayList<>();
        for (Rotation rotation : Rotation.values()) {
            ways.add(rotation::rotate);
        }
        for (Mirror mirror : Mirror.values()) {
            ways.add(mirror::mirror);
        }
        for (int i = 0; i < ways.size(); i++) {
            UnaryOperator<Direction> way = ways.get(i);
            Vector3f east = way.apply(Direction.EAST).step();
            Vector3f south = way.apply(Direction.SOUTH).step();
            for (Direction facing : Direction.values()) {
                for (TrimLine line : TrimLine.values()) {
                    AABB want = moved(OnFace.turned(facing, line.floor(1)),
                            at -> new Vector3f(east).mul(at.x).add(0, at.y, 0).add(new Vector3f(south).mul(at.z)));
                    Direction to = way.apply(facing);
                    same(want, OnFace.turned(to, line.turned(facing, to, way).floor(1)), line + " on " + facing + ", way " + i);
                }
            }
        }
    }
}
