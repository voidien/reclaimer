package com.voidreclaimer.client.hud;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.voidreclaimer.relic.RelicScanner;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

/** The Relic Scanner's marks on the marker base (docs/design/ui.md, "Marker layers"): every wreck labelled with its size, as before the move. */
class RelicScannerLayerTest {
    private static final ResourceLocation SIGNAL = ResourceLocation.fromNamespaceAndPath("void_reclaimer", "test");

    private static String size(MarkSource.Mark mark) {
        TranslatableContents label = (TranslatableContents) mark.label().getContents();
        assertEquals("hud.void_reclaimer.relic_scanner", label.getKey());
        return ((TranslatableContents) ((net.minecraft.network.chat.Component) label.getArgs()[0]).getContents()).getKey();
    }

    @Test
    void everyWreckIsLabelledWithItsSizeNearestFirst() {
        List<RelicScanner.Mark> found = List.of(new RelicScanner.Mark(new BlockPos(300, 0, 0), 3, SIGNAL),
                new RelicScanner.Mark(new BlockPos(20, 0, 0), 0, SIGNAL), new RelicScanner.Mark(new BlockPos(90, 0, 0), 1, SIGNAL),
                new RelicScanner.Mark(new BlockPos(150, 0, 0), 2, SIGNAL), new RelicScanner.Mark(new BlockPos(500, 0, 0), 9, SIGNAL));
        List<MarkSource.Mark> marks = RelicScannerLayer.marksOf(found, Vec3.ZERO, text -> 7);
        assertEquals(Vec3.atCenterOf(new BlockPos(20, 0, 0)), marks.get(0).at(), "the nearest first, at its block's centre");
        assertEquals(List.of("small", "medium", "large", "huge", "huge"),
                marks.stream().map(mark -> size(mark).substring("hud.void_reclaimer.relic_scanner.".length())).toList(),
                "each its size, a size this version doesn't know as the largest");
        for (MarkSource.Mark mark : marks) {
            assertEquals(MarkerShape.RELIC, mark.shape());
            assertEquals(RelicScannerLayer.COLOUR, mark.colour());
            assertEquals(7, mark.labelWidth(), "every one labelled");
        }
    }
}
