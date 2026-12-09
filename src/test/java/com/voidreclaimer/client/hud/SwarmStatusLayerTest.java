package com.voidreclaimer.client.hud;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;

import com.voidreclaimer.client.screen.Kit;
import com.voidreclaimer.network.SwarmStatusPayload;
import java.util.List;
import net.minecraft.network.chat.contents.TranslatableContents;
import org.junit.jupiter.api.Test;

/** A Swarm Uplink's lines on the HUD (the Dyson plan's swarm-hud-module): the swarm and its tier, then the flare coming, here or none. */
class SwarmStatusLayerTest {
    private static TranslatableContents words(SwarmStatusLayer.Line line) {
        return (TranslatableContents) line.text().getContents();
    }

    @Test
    void theFirstLineIsTheLiveSwarmAndItsTier() {
        List<SwarmStatusLayer.Line> lines = SwarmStatusLayer.lines(new SwarmStatusPayload.Status(51, 2, 0, 0));
        assertEquals(2, lines.size());
        assertEquals("hud.void_reclaimer.swarm_uplink.swarm", words(lines.get(0)).getKey());
        assertArrayEquals(new Object[] {51L, 2}, words(lines.get(0)).getArgs());
        assertEquals(Kit.TEXT, lines.get(0).colour());
    }

    @Test
    void aCalmSkyReadsNoFlareSeen() {
        SwarmStatusLayer.Line flare = SwarmStatusLayer.lines(new SwarmStatusPayload.Status(12, 0, 0, 0)).get(1);
        assertEquals("hud.void_reclaimer.swarm_uplink.no_flare", words(flare).getKey());
        assertEquals(Kit.DIM, flare.colour());
    }

    @Test
    void aWarningCountsDownToTheFlareInAmber() {
        SwarmStatusLayer.Line flare = SwarmStatusLayer.lines(new SwarmStatusPayload.Status(51, 2, 75, 0)).get(1);
        assertEquals("hud.void_reclaimer.swarm_uplink.flare_in", words(flare).getKey());
        assertArrayEquals(new Object[] {75}, words(flare).getArgs());
        assertEquals(Kit.CAUTION, flare.colour());
    }

    @Test
    void aFlareThatHasStartedSaysWhatItHasLeftInRed() {
        SwarmStatusLayer.Line flare = SwarmStatusLayer.lines(new SwarmStatusPayload.Status(51, 2, 0, 30)).get(1);
        assertEquals("hud.void_reclaimer.swarm_uplink.flare_here", words(flare).getKey());
        assertArrayEquals(new Object[] {30}, words(flare).getArgs());
        assertEquals(Kit.CRITICAL, flare.colour());
    }

    @Test
    void theLinesGoUnderTheMapOrTheBarsOrAtTheMargin() {
        assertEquals(6, SwarmStatusLayer.top(0, 0), "nothing over them: the corner's margin");
        assertEquals(25, SwarmStatusLayer.top(21, 0), "under the signal bars");
        assertEquals(104, SwarmStatusLayer.top(21, 100), "under the map, which is under the bars");
    }
}
