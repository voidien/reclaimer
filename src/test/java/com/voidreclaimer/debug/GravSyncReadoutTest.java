package com.voidreclaimer.debug;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.voidreclaimer.space.GravityMode;
import com.voidreclaimer.space.GravitySync;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

class GravSyncReadoutTest {
    private static final UUID SHIP = UUID.fromString("1a2b3c4d-0000-0000-0000-000000000001");

    @Test
    void aPlayerSentNothingSaysSo() {
        assertEquals(List.of("Nothing sent to Dev about gravity fields since they came (one list goes at their first tick, then one on each change)."),
                GravSyncReadout.lines("Dev", Optional.empty(), 40L));
    }

    @Test
    void theFirstLineSaysWhenTheLastListWentAndHowOften() {
        assertEquals("Last sent to Dev on tick 300 (20 ticks ago), in void_reclaimer:deep_space: 2 fields, 1 far vessel place. 5 lists since tick 100,"
                        + " one every 50.0 ticks.",
                GravSyncReadout.header("Dev", "void_reclaimer:deep_space", 2, 1, 300L, 100L, 5, 320L));
        assertEquals("Last sent to Dev on tick 7 (0 ticks ago), in minecraft:overworld: 0 fields, 0 far vessel places. 1 list since tick 7.",
                GravSyncReadout.header("Dev", "minecraft:overworld", 0, 0, 7L, 7L, 1, 7L));
    }

    @Test
    void eachFieldAndFarPlaceGetsALine() {
        GravitySync.Sent world = new GravitySync.Sent(GravityMode.POINT, Optional.empty(), new Vec3(10.5, 230.5, -4.5), Direction.UP, 16.0, 0.08,
                Optional.empty());
        GravitySync.Sent aboard = new GravitySync.Sent(GravityMode.PLANE, Optional.of(SHIP), new Vec3(1.5, 64.5, 2.5), Direction.DOWN, 6.0, 0.5,
                Optional.of(new Vec3(5.0, 3.0, 7.0)));
        GravitySync.Far far = new GravitySync.Far(SHIP, new Vec3(100.0, 80.25, -20.0), 0.0, 0.0, 0.0, 1.0, Vec3.ZERO, new Vec3(1.0, 1.0, 1.0));
        Set<GravitySync.Sent> fields = new LinkedHashSet<>(List.of(world, aboard));
        Map<UUID, GravitySync.Far> places = new LinkedHashMap<>(Map.of(SHIP, far));
        var deepSpace = ResourceKey.create(Registries.DIMENSION, ResourceLocation.parse("void_reclaimer:deep_space"));
        List<String> lines = GravSyncReadout.lines("Dev", Optional.of(new GravitySync.Told(deepSpace, fields, places, 300L, 300L, 1)), 300L);
        assertEquals(List.of("Last sent to Dev on tick 300 (0 ticks ago), in void_reclaimer:deep_space: 2 fields, 1 far vessel place. 1 list since tick 300.",
                "  Point field in the world at 10.5 230.5 -4.5, facing up, reach 16.0, pull 0.080",
                "  Plane field on vessel 1a2b3c4d at 1.5 64.5 2.5 in its own blocks, facing down, a box 5.0 x 3.0 x 7.0, pull 0.500",
                "  Far vessel 1a2b3c4d sent at 100.0 80.3 -20.0"), lines);
    }
}
