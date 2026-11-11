package com.voidreclaimer.space;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

class FieldIndexTest {
    private static final int[] RADII = {4, 8, 16, 24, 32, 48, 64, 96, 128};

    private static GravityFields.Field field(Vec3 centre, double radius) {
        return new GravityFields.Field(GravityMode.POINT, centre, new Vec3(0, 1, 0), radius, 1.0, null, Direction.UP, centre, null);
    }

    private static List<GravityFields.Field> everyOneThatReaches(List<GravityFields.Field> fields, Vec3 at) {
        List<GravityFields.Field> out = new ArrayList<>();
        for (GravityFields.Field field : fields) {
            if (at.distanceToSqr(field.centre()) <= field.radius() * field.radius()) {
                out.add(field);
            }
        }
        return out;
    }

    @Test
    void theIndexGivesTheSameFieldsAsReadingThemAllInTheSameOrder() {
        Random random = new Random(34);
        List<GravityFields.Field> fields = new ArrayList<>();
        for (int i = 0; i < 300; i++) {
            Vec3 centre = new Vec3(random.nextDouble() * 800 - 400, random.nextDouble() * 800 - 400, random.nextDouble() * 800 - 400);
            fields.add(field(centre, RADII[random.nextInt(RADII.length)]));
        }
        FieldIndex index = FieldIndex.of(fields);
        int reached = 0;
        for (int i = 0; i < 5000; i++) {
            Vec3 at = new Vec3(random.nextDouble() * 1000 - 500, random.nextDouble() * 1000 - 500, random.nextDouble() * 1000 - 500);
            List<GravityFields.Field> all = everyOneThatReaches(fields, at);
            assertEquals(all, index.at(at), "at " + at);
            reached += all.size();
        }
        assertTrue(reached > 1000, "the points were in fields often enough to show anything: " + reached);
    }

    @Test
    void aFieldIsFoundRightUpToItsEdgeAcrossCubesAndFarFromTheOrigin() {
        for (Vec3 centre : new Vec3[] {new Vec3(0.5, 0.5, 0.5), new Vec3(-63.5, -0.5, 63.5), new Vec3(29_999_000.5, 300.5, -29_999_000.5)}) {
            GravityFields.Field one = field(centre, 64);
            FieldIndex index = FieldIndex.of(List.of(one));
            for (Direction way : Direction.values()) {
                Vec3 out = new Vec3(way.getStepX(), way.getStepY(), way.getStepZ());
                assertEquals(List.of(one), index.at(centre.add(out.scale(63.99))), "just inside, " + way + " of " + centre);
                assertEquals(List.of(), index.at(centre.add(out.scale(64.01))), "just outside, " + way + " of " + centre);
                assertEquals(List.of(), index.at(centre.add(out.scale(200.0))), "far outside, " + way + " of " + centre);
            }
        }
    }

    @Test
    void aFieldWithNoReachIsLeftOut() {
        FieldIndex index = FieldIndex.of(List.of(field(Vec3.ZERO, 0.0), field(Vec3.ZERO, Double.NaN), field(new Vec3(Double.NaN, 0, 0), 8)));
        assertEquals(List.of(), index.at(Vec3.ZERO));
        assertEquals(List.of(), FieldIndex.EMPTY.at(Vec3.ZERO));
    }
}
