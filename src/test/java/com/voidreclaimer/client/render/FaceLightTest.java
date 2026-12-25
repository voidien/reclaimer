package com.voidreclaimer.client.render;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.voidreclaimer.client.render.FaceLight.Face;
import com.voidreclaimer.hull.DomeShape;
import com.voidreclaimer.hull.PlateShape;
import com.voidreclaimer.hull.tube.TubeKind;
import com.voidreclaimer.hull.tube.TubePart;
import com.voidreclaimer.hull.tube.TubeTurn;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import javax.imageio.ImageIO;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

/**
 * No shape our code draws has a side Sodium would make black, or one seen from its back only: every hull shape and window in all its turns, every dome
 * the six ways it can rise, and every tube piece in all its turns. A new kind of drawn shape goes into {@link #shapes}. With {@code VR_FACES} set
 * ({@code tools/face_light.sh}) the shapes it names are drawn too, into {@code build/face-light}.
 */
class FaceLightTest {
    /** Every drawn shape in every turn, by a name such as {@code plate/slope/north/bottom}. */
    private static Map<String, List<Face>> shapes() {
        Map<String, List<Face>> out = new LinkedHashMap<>();
        for (PlateShape shape : PlateShape.CUT) {
            for (Direction facing : Direction.Plane.HORIZONTAL) {
                for (Half half : Half.values()) {
                    String turn = "/" + FaceLight.name(shape) + "/" + facing.getName() + "/" + half.getSerializedName();
                    out.put("plate" + turn, sides(shape.sides(facing, half)));
                    if (PlateShape.GLAZED.contains(shape)) {
                        out.put("window" + turn, sides(WindowSides.of(shape, facing, half)));
                    }
                }
            }
        }
        for (int width = DomeShape.LEAST; width <= DomeShape.MOST; width += 2) {
            for (Direction up : Direction.values()) {
                List<Face> faces = new ArrayList<>();
                DomeShape.of(width).cells().forEach((cell, what) -> what.parts().forEach(part -> faces.add(turned(part, cell.getX(), cell.getY(), cell.getZ(), up))));
                out.put("dome/" + width + "/" + up.getName(), faces);
            }
        }
        for (TubeKind kind : TubeKind.values()) {
            for (int width : widths(kind)) {
                TubePart part = new TubePart(kind, width);
                for (int turn = 0; turn < part.turns().size(); turn++) {
                    TubeTurn way = part.turns().get(turn);
                    List<Face> faces = new ArrayList<>();
                    for (int spot = 0; spot < part.cells().size(); spot++) {
                        var at = way.turn(part.cells().get(spot));
                        for (TubePart.Face face : part.faces(spot)) {
                            faces.add(face(face.corners().stream().map(way::point).map(point -> point.add(at.getX(), at.getY(), at.getZ())).toList(), way.turn(face.out())));
                        }
                    }
                    out.put("tube/" + FaceLight.name(kind) + "_" + width + "/" + turn, faces);
                }
            }
        }
        return out;
    }

    private static int[] widths(TubeKind kind) {
        return kind == TubeKind.COLLAR ? new int[] {3} : new int[] {3, 5};
    }

    private static List<Face> sides(List<PlateShape.Side> sides) {
        return sides.stream().map(side -> new Face(side.corners(), side.nx(), side.ny(), side.nz())).toList();
    }

    private static Face turned(DomeShape.Part part, int x, int y, int z, Direction up) {
        float[] corners = new float[part.corners().length];
        for (int i = 0; i < corners.length; i += 3) {
            DomeShape.turn(part.corners()[i] + x, part.corners()[i + 1] + y, part.corners()[i + 2] + z, up, corners, i);
        }
        float[] way = new float[3];
        DomeShape.turn(part.nx(), part.ny(), part.nz(), up, way, 0);
        return new Face(corners, way[0], way[1], way[2]);
    }

    private static Face face(List<Vec3> at, Vec3 out) {
        float[] corners = new float[3 * at.size()];
        for (int i = 0; i < at.size(); i++) {
            corners[3 * i] = (float) at.get(i).x;
            corners[3 * i + 1] = (float) at.get(i).y;
            corners[3 * i + 2] = (float) at.get(i).z;
        }
        return new Face(corners, (float) out.x, (float) out.y, (float) out.z);
    }

    @Test
    void noDrawnShapeHasADarkSideOrOneTheWrongWayRound() throws IOException {
        Map<String, List<Face>> shapes = shapes();
        String wanted = System.getenv("VR_FACES");
        if (wanted != null) {
            draw(shapes, wanted);
        }
        List<String> wrong = new ArrayList<>();
        shapes.forEach((name, faces) -> {
            assertFalse(faces.isEmpty(), name + " has no sides");
            faces.stream().map(FaceLight::wrong).filter(java.util.Objects::nonNull).distinct().forEach(why -> wrong.add(name + ": a side " + why));
        });
        assertTrue(wrong.isEmpty(), wrong.size() + " (tools/face_light.sh NAME draws one):\n  " + String.join("\n  ", wrong.subList(0, Math.min(20, wrong.size()))));
    }

    /** The black ribs of 2026-12-25: rounded to the nearest and not toward nought, a slanting way can come out longer than 1, and its light goes round to nought. */
    @Test
    void aWayAHairTooLongIsBlack() {
        float x = 72.55f / 127;
        float y = 73.55f / 127;
        float z = (float) Math.sqrt(1 - x * x - y * y);
        int nearest = Math.round(x * 127) | Math.round(y * 127) << 8 | Math.round(z * 127) << 16;
        assertEquals(0, FaceLight.light(nearest, false, 1), "73, 74 and 74 of 127 are 1.0094 long, squared");
        assertTrue(FaceLight.light(WindowSides.packed(x, y, z), false, 1) > 245, "rounded toward nought it is light");
    }

    @Test
    void aSideTheWrongWayRoundIsNamed() {
        float[] top = {0, 1, 0, 0, 1, 1, 1, 1, 1, 1, 1, 0};
        assertNull(FaceLight.wrong(new Face(top, 0, 1, 0)));
        assertNotNull(FaceLight.wrong(new Face(top, 0, -1, 0)));
    }

    private static void draw(Map<String, List<Face>> shapes, String wanted) throws IOException {
        Path top = Path.of("").toAbsolutePath();
        while (!Files.exists(top.resolve("CLAUDE.md"))) {
            top = top.getParent();
        }
        Path folder = Files.createDirectories(top.resolve("build/face-light"));
        var glob = java.nio.file.FileSystems.getDefault().getPathMatcher("glob:" + wanted);
        for (Map.Entry<String, List<Face>> shape : shapes.entrySet()) {
            if (glob.matches(Path.of(shape.getKey()))) {
                ImageIO.write(FaceLight.picture(shape.getValue(), 480), "png", folder.resolve(shape.getKey().replace('/', '-') + ".png").toFile());
            }
        }
    }
}
