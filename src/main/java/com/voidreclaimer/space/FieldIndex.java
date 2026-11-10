package com.voidreclaimer.space;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/**
 * A level's gravity fields by place (held bodies plan step 3.4): space is cut into cubes {@value #CELL} blocks wide and each field is
 * listed in every cube its sphere's box touches, so asking which fields reach a point reads one cube's list instead of every field in the
 * level. Built once a tick with the fields ({@link GravityFields}); pure, so it is unit tested.
 */
public final class FieldIndex {
    /** A cube's width in blocks: the widest generator field (64 blocks' reach) touches at most 27. */
    public static final int CELL = 64;

    public static final FieldIndex EMPTY = new FieldIndex(Map.of());

    private final Map<Long, List<GravityFields.Field>> cells;

    private FieldIndex(Map<Long, List<GravityFields.Field>> cells) {
        this.cells = cells;
    }

    /** An index of {@code fields}; a field that pulls nothing anywhere (no reach, or a reach that is not a number) is left out. */
    public static FieldIndex of(List<GravityFields.Field> fields) {
        if (fields.isEmpty()) {
            return EMPTY;
        }
        Map<Long, List<GravityFields.Field>> cells = new HashMap<>();
        for (GravityFields.Field field : fields) {
            double reach = field.radius();
            Vec3 centre = field.centre();
            if (!(reach > 0.0) || !Double.isFinite(reach) || !Double.isFinite(centre.lengthSqr())) {
                continue;
            }
            int x0 = cell(centre.x - reach), x1 = cell(centre.x + reach);
            int y0 = cell(centre.y - reach), y1 = cell(centre.y + reach);
            int z0 = cell(centre.z - reach), z1 = cell(centre.z + reach);
            for (int x = x0; x <= x1; x++) {
                for (int y = y0; y <= y1; y++) {
                    for (int z = z0; z <= z1; z++) {
                        cells.computeIfAbsent(key(x, y, z), key -> new ArrayList<>(2)).add(field);
                    }
                }
            }
        }
        return new FieldIndex(cells);
    }

    /** The fields whose sphere holds {@code at}, in the order they were given: every field that can pull there, and no other sphere. */
    public List<GravityFields.Field> at(Vec3 at) {
        List<GravityFields.Field> here = cells.get(key(cell(at.x), cell(at.y), cell(at.z)));
        if (here == null) {
            return List.of();
        }
        List<GravityFields.Field> out = null;
        for (GravityFields.Field field : here) {
            if (at.distanceToSqr(field.centre()) <= field.radius() * field.radius()) {
                if (out == null) {
                    out = new ArrayList<>(here.size());
                }
                out.add(field);
            }
        }
        return out == null ? List.of() : out;
    }

    private static int cell(double coordinate) {
        return Mth.floor(coordinate / CELL);
    }

    /** An exact key: 22 bits for x and z (cubes out to 134 million blocks), 20 for y. */
    private static long key(int x, int y, int z) {
        return (x & 0x3FFFFFL) << 42 | (z & 0x3FFFFFL) << 20 | (y & 0xFFFFFL);
    }
}
