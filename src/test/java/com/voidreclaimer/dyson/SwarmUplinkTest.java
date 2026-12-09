package com.voidreclaimer.dyson;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.voidreclaimer.network.SwarmStatusPayload;
import com.voidreclaimer.weather.WeatherState;
import java.util.Optional;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

/** What a Swarm Uplink reads (the Dyson plan's swarm-hud-module): the flare it sees, and the swarm's live count and tier. */
class SwarmUplinkTest {
    private static final Optional<ResourceLocation> FLARE = Optional.of(ResourceLocation.fromNamespaceAndPath("void_reclaimer", "solar_flare"));

    @Test
    void aWatchedFlareInItsWarningCountsDownToItsStart() {
        assertEquals(new SwarmUplink.Flare(75, 0), SwarmUplink.flare(new WeatherState(FLARE, 75, 40, 0.8f, -1), true));
    }

    @Test
    void aWatchedFlareThatHasStartedGivesWhatItHasLeft() {
        assertEquals(new SwarmUplink.Flare(0, 40), SwarmUplink.flare(new WeatherState(FLARE, 0, 40, 0.8f, -1), true));
    }

    @Test
    void weatherTheSwarmDoesNotWatchForAndACalmSkyGiveNoFlare() {
        assertEquals(SwarmUplink.Flare.NONE, SwarmUplink.flare(new WeatherState(FLARE, 75, 40, 0.8f, -1), false), "an ion storm is no flare");
        assertEquals(SwarmUplink.Flare.NONE, SwarmUplink.flare(WeatherState.NONE, true));
        assertEquals(SwarmUplink.Flare.NONE, SwarmUplink.flare(new WeatherState(Optional.empty(), 0, 0, 0f, 600), true),
                "the next weather is not picked yet, so no flare is seen");
    }

    @Test
    void theStatusIsTheLiveCountAndTheTierReached() {
        DysonSphereData sphere = new DysonSphereData(40, 0, DysonTiers.DEFAULT_LATTICE_START, DysonTiers.DEFAULT_SHELL_TOTAL, 2);
        assertEquals(new SwarmStatusPayload.Status(40, 2, 15, 0), SwarmUplink.status(sphere, new SwarmUplink.Flare(15, 0)),
                "worn down below 51, the tier reached still reads 2");
    }
}
