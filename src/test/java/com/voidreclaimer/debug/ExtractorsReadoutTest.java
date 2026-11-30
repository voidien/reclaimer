package com.voidreclaimer.debug;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.voidreclaimer.api.blackhole.VesselStanding.Standing;
import com.voidreclaimer.blackhole.ExtractorReading;
import com.voidreclaimer.blackhole.ExtractorReading.Why;
import com.voidreclaimer.debug.ExtractorsReadout.Row;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

/** The words of {@code debug extractor} ({@link ExtractorsReadout}): an extractor working, stopped with and without a standing, and the list. */
class ExtractorsReadoutTest {
    private static final BlockPos AT = new BlockPos(12, 64, 8);
    private static final ResourceLocation METALLIC = ResourceLocation.fromNamespaceAndPath("void_reclaimer", "metallic");
    private static final ResourceLocation PLASMA = ResourceLocation.fromNamespaceAndPath("void_reclaimer_test", "plasma");
    private static final ExtractorReading WORKING = new ExtractorReading(Why.WORKING, Standing.HELD, 1.5, 11L, 1.0, 1, 2.0, 10.0);
    private static final ExtractorReading FULL = new ExtractorReading(Why.FULL, Standing.HELD, 1.5, 11L, 0.0, 0, 0.0, 10.0);
    private static final ExtractorReading UNFORMED = new ExtractorReading(Why.NOT_FORMED, Standing.NONE, Double.NaN, Long.MIN_VALUE, 0.0, 0, 0.0,
            Double.NaN);

    private static Row row(String ship, double distance, ExtractorReading reading, int items, Map<ResourceLocation, Float> dust) {
        return new Row(ship, AT, distance, reading != UNFORMED, 4_000, 100_000, reading, items == 0 ? 0 : 1, 9, items, 0, dust, 1.0 / 30.0);
    }

    @Test
    void aWorkingExtractorSaysWhereItStandsAndWhatItHolds() {
        assertEquals("Alpha: extractor at 12, 64, 8, 5 blocks away, formed, 4000 of 100000 FE: working (held, 1.5 into a working band of 10, "
                        + "black hole 11, a share of 1.000 with 1 working there, 2.00 rolls a minute); output 1 of 9 slots, 3 items, 0 waiting; "
                        + "dust void_reclaimer:metallic 0.25, void_reclaimer_test:plasma 15; carries 0.033 of a roll",
                ExtractorsReadout.line(row("Alpha", 5, WORKING, 3, Map.of(PLASMA, 15f, METALLIC, 0.25f))));
    }

    @Test
    void aStoppedExtractorSaysWhyAndItsStandingWhenItHasOne() {
        assertEquals("on no ship: extractor at 12, 64, 8, 2.5 blocks away, formed, 4000 of 100000 FE: stopped, full (held, 1.5 into a working "
                        + "band of 10, black hole 11); output 1 of 9 slots, 1 item, 0 waiting; dust none; carries 0.033 of a roll",
                ExtractorsReadout.line(row(null, 2.5, FULL, 1, Map.of())));
        assertEquals("an unnamed ship: extractor at 12, 64, 8, 7 blocks away, not formed, 4000 of 100000 FE: stopped, not formed; output 0 of 9 "
                        + "slots, 0 items, 0 waiting; dust none; carries 0.033 of a roll",
                ExtractorsReadout.line(row("", 7, UNFORMED, 0, Map.of())));
    }

    @Test
    void theListGoesNearestFirstAndSaysHowManyItLeftOut() {
        assertEquals(List.of("No Matter Extractor is loaded in this level (one shows a second after it loads)"), ExtractorsReadout.format(List.of(), 20));
        List<String> lines = ExtractorsReadout.format(List.of(row("Far", 30, FULL, 0, Map.of()), row("Near", 3, FULL, 0, Map.of()),
                row("Middle", 9, FULL, 0, Map.of())), 2);
        assertEquals(4, lines.size(), String.join("\n", lines));
        assertEquals("3 Matter Extractors loaded in this level, nearest first", lines.get(0));
        assertEquals(true, lines.get(1).startsWith("  Near: ") && lines.get(2).startsWith("  Middle: "), String.join("\n", lines));
        assertEquals("  and 1 more, farther off", lines.get(3));
        assertEquals("1 Matter Extractor loaded in this level, nearest first", ExtractorsReadout.format(List.of(row("Near", 3, FULL, 0, Map.of())), 20).get(0));
    }
}
