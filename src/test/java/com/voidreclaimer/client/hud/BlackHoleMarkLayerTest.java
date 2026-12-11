package com.voidreclaimer.client.hud;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.voidreclaimer.network.KnownBlackHolesPayload;
import java.util.List;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

/** The black hole marks on the marker base (docs/design/ui.md, "Marker layers"): shape, colour, labels and when they show, as before the move. */
class BlackHoleMarkLayerTest {
    private static final ResourceLocation KIND = ResourceLocation.fromNamespaceAndPath("void_reclaimer", "small");

    private static KnownBlackHolesPayload.Known hole(double x) {
        return new KnownBlackHolesPayload.Known(new Vec3(x, 0, 0), 8, KIND);
    }

    @Test
    void nearestFirstInLilacAndOnlyTheNearestThreeLabelledWithTheirDistance() {
        List<MarkSource.Mark> marks = BlackHoleMarkLayer.marksOf(List.of(hole(500), hole(100), hole(400), hole(200), hole(300)), Vec3.ZERO, text -> 10);
        assertEquals(5, marks.size());
        assertEquals(100, marks.get(0).at().x, "the nearest first");
        assertEquals(500, marks.get(4).at().x);
        for (int i = 0; i < marks.size(); i++) {
            MarkSource.Mark mark = marks.get(i);
            assertEquals(MarkerShape.BLACK_HOLE, mark.shape());
            assertEquals(BlackHoleMarkLayer.COLOUR, mark.colour());
            assertFalse(mark.outlined());
            if (i < 3) {
                TranslatableContents label = (TranslatableContents) mark.label().getContents();
                assertEquals("hud.void_reclaimer.black_hole_mark", label.getKey());
                assertEquals(100L * (i + 1), label.getArgs()[0], "how far off, in whole blocks");
                assertEquals(10, mark.labelWidth());
            } else {
                assertNull(mark.label(), "past the nearest three, no label");
            }
        }
    }

    @Test
    void shownOnlyUnhiddenWithHolesFoundAndThePlayerInDeepSpace() {
        KnownBlackHolesPayload told = new KnownBlackHolesPayload(List.of(hole(100)), true);
        assertTrue(BlackHoleMarkLayer.shown(false, told, true));
        assertFalse(BlackHoleMarkLayer.shown(true, told, true), "hidden by the key");
        assertFalse(BlackHoleMarkLayer.shown(false, new KnownBlackHolesPayload(List.of(hole(100)), false), true), "the server says elsewhere");
        assertFalse(BlackHoleMarkLayer.shown(false, new KnownBlackHolesPayload(List.of(), true), true), "none found");
        assertFalse(BlackHoleMarkLayer.shown(false, told, false), "the client's own level is not deep space");
    }
}
