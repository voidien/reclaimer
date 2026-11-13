package com.voidreclaimer.compat.cc;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

/** What an Ore Prospector tells a computer: each ore as blocks from the one who asks, its id and how far off it is. */
class ProspectorReadingsTest {
    private static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath("void_reclaimer", path);
    }

    @Test
    void nothingMarkedIsAnEmptyList() {
        assertTrue(ProspectorReadings.marks(List.of(), BlockPos.ZERO, Vec3.ZERO).isEmpty());
    }

    @Test
    void aMarkIsAnOffsetFromTheOriginWithItsBlockAndDistance() {
        BlockPos origin = new BlockPos(100, 64, -20);
        Vec3 from = Vec3.atCenterOf(origin);
        List<Map<String, Object>> out = ProspectorReadings.marks(List.of(new ProspectorReadings.Seen(new BlockPos(103, 64, -24), id("asteroid_iron_ore"))), origin, from);
        assertEquals(1, out.size());
        Map<String, Object> mark = out.get(0);
        assertEquals(3, mark.get("x"));
        assertEquals(0, mark.get("y"));
        assertEquals(-4, mark.get("z"));
        assertEquals("void_reclaimer:asteroid_iron_ore", mark.get("block"));
        assertEquals(5.0, (Double) mark.get("distance"), 1e-9);
    }

    @Test
    void theOrderTheProspectorGaveIsKeptAndEveryMarkHasItsOwnTable() {
        BlockPos origin = BlockPos.ZERO;
        List<Map<String, Object>> out = ProspectorReadings.marks(List.of(
                new ProspectorReadings.Seen(new BlockPos(0, 2, 0), id("a")),
                new ProspectorReadings.Seen(new BlockPos(-7, 0, 0), id("b"))), origin, Vec3.atCenterOf(origin));
        assertEquals(2, out.size());
        assertEquals("void_reclaimer:a", out.get(0).get("block"));
        assertEquals(2, out.get(0).get("y"));
        assertEquals("void_reclaimer:b", out.get(1).get("block"));
        assertEquals(-7, out.get(1).get("x"));
    }

    @Test
    void theDistanceIsFromTheViewpointNotTheOrigin() {
        // A vessel's viewpoint is a point in the world and the origin the block it falls in: the distance is from the point.
        BlockPos origin = new BlockPos(0, 0, 0);
        Vec3 from = new Vec3(0.9, 0.5, 0.5);
        Map<String, Object> mark = ProspectorReadings.marks(List.of(new ProspectorReadings.Seen(new BlockPos(3, 0, 0), id("c"))), origin, from).get(0);
        assertEquals(2.6, (Double) mark.get("distance"), 1e-9);
        assertEquals(3, mark.get("x"));
    }
}
