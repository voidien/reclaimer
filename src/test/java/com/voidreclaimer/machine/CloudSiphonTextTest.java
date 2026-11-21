package com.voidreclaimer.machine;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import org.junit.jupiter.api.Test;

/** A Cloud Siphon's goggles say what it makes and how fast, or why it stands still (the machine-readout scan, 2026-11-21). */
class CloudSiphonTextTest {
    private static final String PREFIX = "goggles.void_reclaimer.siphon.";
    private static final double MIN = 0.4;
    private static final double RATE = 0.5;
    private static final Component GRIT = Component.literal("Silicon Grit");

    private static Path root() {
        Path path = Path.of("").toAbsolutePath();
        while (!Files.exists(path.resolve("CLAUDE.md"))) {
            path = path.getParent();
        }
        return path;
    }

    private static List<Component> status(String state, Component item, float perSecond) {
        List<Component> lines = new ArrayList<>();
        SiphonGoggles.status(lines, state, item, perSecond, MIN);
        return lines;
    }

    private static TranslatableContents only(List<Component> lines) {
        assertEquals(1, lines.size(), "lines: " + lines);
        return (TranslatableContents) lines.get(0).getContents();
    }

    @Test
    void anywhereButInACloudItHasNothingToCondense() {
        assertEquals(CloudSiphonMath.NO_CLOUD, CloudSiphonMath.state(false, 0.0, MIN, true, 1f));
        // Whatever else is true: a full output or no power does not matter where there is no cloud.
        assertEquals(CloudSiphonMath.NO_CLOUD, CloudSiphonMath.state(false, 0.0, MIN, false, 0f));
    }

    @Test
    void thinDustIsSaidBeforeAFullOutputOrNoPower() {
        assertEquals(CloudSiphonMath.THIN, CloudSiphonMath.state(true, 0.39, MIN, true, 1f));
        assertEquals(CloudSiphonMath.THIN, CloudSiphonMath.state(true, 0.39, MIN, false, 0f));
        assertEquals(CloudSiphonMath.THIN, CloudSiphonMath.state(true, 0.0, 0.0, true, 1f));
    }

    @Test
    void aFullOutputIsSaidBeforeNoPower() {
        assertEquals(CloudSiphonMath.FULL, CloudSiphonMath.state(true, 0.8, MIN, false, 1f));
        assertEquals(CloudSiphonMath.FULL, CloudSiphonMath.state(true, 0.8, MIN, false, 0f));
    }

    @Test
    void noPowerWithRoomAndDenseDustIsSaidAsSuch() {
        assertEquals(CloudSiphonMath.NO_POWER, CloudSiphonMath.state(true, 0.8, MIN, true, 0f));
        assertEquals(CloudSiphonMath.NO_POWER, CloudSiphonMath.state(true, 0.8, MIN, true, -1f));
    }

    @Test
    void theMinimumDensityItselfIsMaking() {
        assertEquals(CloudSiphonMath.MAKING, CloudSiphonMath.state(true, MIN, MIN, true, 1f));
    }

    /** The line says "making" exactly when the rate is above 0, so it never says a rate of 0 or nothing for a siphon that makes something. */
    @Test
    void makingIsExactlyWhenTheRateIsAboveZero() {
        for (double density : new double[] {0.0, 0.1, 0.39, 0.4, 0.41, 0.8, 1.0}) {
            for (float power : new float[] {-1f, 0f, 0.05f, 0.5f, 1f, 2f}) {
                boolean making = CloudSiphonMath.MAKING.equals(CloudSiphonMath.state(true, density, MIN, true, power));
                assertEquals(CloudSiphonMath.itemsPerSecond(density, power, MIN, RATE) > 0f, making, "density " + density + ", power " + power);
            }
        }
    }

    @Test
    void makingNamesTheItemAndTheRateAMinute() {
        TranslatableContents line = only(status(CloudSiphonMath.MAKING, GRIT, 0.4f));
        assertEquals(PREFIX + "making", line.getKey());
        assertEquals(2, line.getArgs().length);
        assertEquals("Silicon Grit", ((Component) line.getArgs()[0]).getString());
        assertEquals("24", line.getArgs()[1]);
    }

    @Test
    void makingWithNoItemSaysNothingRatherThanNameNothing() {
        assertTrue(status(CloudSiphonMath.MAKING, null, 0.4f).isEmpty());
    }

    @Test
    void thinSaysTheDensityItNeedsAsAPercent() {
        TranslatableContents line = only(status(CloudSiphonMath.THIN, GRIT, 0f));
        assertEquals(PREFIX + "thin", line.getKey());
        assertEquals(1, line.getArgs().length);
        assertEquals(40L, line.getArgs()[0]);
    }

    @Test
    void theOtherIdleStatesSayTheirOwnLineWithNoArguments() {
        for (String state : new String[] {CloudSiphonMath.NO_CLOUD, CloudSiphonMath.NO_POWER, CloudSiphonMath.FULL}) {
            TranslatableContents line = only(status(state, null, 0f));
            assertEquals(PREFIX + state, line.getKey());
            assertEquals(0, line.getArgs().length, state);
        }
    }

    @Test
    void aStateNobodyKnowsSaysNothing() {
        assertTrue(status("", GRIT, 1f).isEmpty());
        assertTrue(status("exploding", GRIT, 1f).isEmpty());
    }

    @Test
    void theRateReadsWholeFromTenAMinuteAndWithATenthBelow() {
        assertEquals("60", SiphonGoggles.perMinute(1f));
        assertEquals("24", SiphonGoggles.perMinute(0.4f));
        assertEquals("10", SiphonGoggles.perMinute(10f / 60f));
        assertEquals("6", SiphonGoggles.perMinute(0.1f));
        assertEquals("16", SiphonGoggles.perMinute(0.26f));
        assertEquals("3.5", SiphonGoggles.perMinute(0.0583f));
        assertEquals("1.5", SiphonGoggles.perMinute(0.025f));
        assertEquals("0.6", SiphonGoggles.perMinute(0.01f));
    }

    /** Jade draws energy, tanks and items itself and hides those lines; the siphon's own status line is none of them, so Jade keeps it. */
    @Test
    void jadeKeepsTheStatusLine() {
        for (String state : new String[] {CloudSiphonMath.MAKING, CloudSiphonMath.THIN, CloudSiphonMath.NO_CLOUD, CloudSiphonMath.NO_POWER, CloudSiphonMath.FULL}) {
            List<Component> lines = MachineGoggles.forJade(out -> SiphonGoggles.status(out, state, GRIT, 0.4f, MIN));
            assertEquals(1, lines.size(), state);
        }
    }

    @Test
    void everyStateHasALineInTheLangFile() throws IOException {
        JsonObject lang = JsonParser.parseString(Files.readString(root().resolve("src/generated/resources/assets/void_reclaimer/lang/en_us.json"))).getAsJsonObject();
        for (String state : new String[] {CloudSiphonMath.MAKING, CloudSiphonMath.THIN, CloudSiphonMath.NO_CLOUD, CloudSiphonMath.NO_POWER, CloudSiphonMath.FULL}) {
            assertTrue(lang.has(PREFIX + state), "no line for " + state);
        }
        // The rate is said in a whole word of its own: "a minute", never "a second", which the numbers here are not.
        assertTrue(lang.get(PREFIX + "making").getAsString().endsWith("a minute"));
        assertTrue(lang.get(PREFIX + "thin").getAsString().contains("%s%%"));
    }
}
