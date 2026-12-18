package com.voidreclaimer.client.debug;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.voidreclaimer.hull.HatchMesh;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import org.junit.jupiter.api.Test;

/** {@code /vrclient hatches}'s readout ({@link HatchCheck}): where each hatch's panel is drawn, and how it is told. */
public class HatchCheckTest {
    private static HatchCheck.Hatch hatch(int x, double distance, boolean meshed, boolean holding, int framesSinceBuilt, float heldTicks) {
        return new HatchCheck.Hatch(new BlockPos(x, 64, 0), distance, meshed, holding, framesSinceBuilt, heldTicks);
    }

    @Test
    void aHatchIsInTheMeshOnlyOnceABuildOfItsHandOffHasSettled() {
        int settle = HatchMesh.SETTLE_FRAMES;
        assertEquals("in the mesh", HatchCheck.where(hatch(0, 1, true, false, settle, 0)));
        assertEquals("going into the mesh", HatchCheck.where(hatch(0, 1, true, false, settle - 1, 0)));
        assertEquals("going into the mesh", HatchCheck.where(hatch(0, 1, true, false, -1, 0)));
        assertEquals("held", HatchCheck.where(hatch(0, 1, false, true, 0, 2f)));
        assertEquals("drawn by the renderer", HatchCheck.where(hatch(0, 1, false, false, 9, 0)));
    }

    @Test
    void itCountsEachKindAndListsThoseOutOfTheMeshNearestFirst() {
        List<String> lines = HatchCheck.lines(List.of(hatch(1, 20.25, false, false, -1, 0), hatch(2, 3, true, false, 7, 0),
                hatch(3, 5, true, false, 40, 0), hatch(4, 9.5, false, true, 1, 4.5f), hatch(5, 2, true, false, 1, 0)));
        assertEquals(List.of(
                "Hatches within 64 blocks: 5: 2 in the mesh (the newest read by a build 7 frames ago), 1 going into the mesh, 1 held, 1 drawn by the renderer.",
                "  5 64 0 (2.0 blocks): going into the mesh, a mesh build read it 1 frame ago (the renderer stops at 3 frames)",
                "  4 64 0 (9.5 blocks): held 4.5 ticks (at most 10) for a mesh without it, a mesh build read it 1 frame ago",
                "  1 64 0 (20.3 blocks): drawn by the renderer"), lines);
    }

    @Test
    void aHatchNoBuildHasReadIsSaidSo() {
        assertEquals("  7 64 0 (1.0 blocks): going into the mesh, no mesh build has read it yet (the renderer stops at 3 frames)",
                HatchCheck.lines(List.of(hatch(7, 1, true, false, -1, 0))).get(1));
    }

    @Test
    void withNoHatchesOrAllInTheMeshItSaysSo() {
        assertEquals(List.of("Hatches: none within 64 blocks."), HatchCheck.lines(List.of()));
        assertEquals(List.of("Hatches within 64 blocks: 1: 1 in the mesh (the newest read by a build 3 frames ago), 0 going into the mesh, 0 held, 0 drawn by the renderer."),
                HatchCheck.lines(List.of(hatch(0, 1, true, false, 3, 0))));
    }

    @Test
    void itListsAtMostTwelveAndCountsTheRest() {
        List<HatchCheck.Hatch> many = new ArrayList<>();
        for (int i = 0; i < 15; i++) {
            many.add(hatch(i, i, false, false, -1, 0));
        }
        List<String> lines = HatchCheck.lines(many);
        assertEquals(1 + HatchCheck.MOST_LISTED + 1, lines.size());
        assertEquals("  11 64 0 (11.0 blocks): drawn by the renderer", lines.get(12));
        assertEquals("  and 3 more out of the mesh.", lines.get(13));
    }
}
