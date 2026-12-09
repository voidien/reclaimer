package com.voidreclaimer.compat.cc;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.dust.DustCloud;
import com.voidreclaimer.dust.DustField;
import com.voidreclaimer.dyson.DysonSphereData;
import com.voidreclaimer.weather.WeatherState;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

class SkyReadingsTest {
    private static final DustCloud CLOUD = new DustCloud(new Vec3(0, 0, 0), 200, VoidReclaimer.id("silicate"), 0.8, Vec3.ZERO);

    @Test
    void aCloudReadsItsKindAndDensity() {
        Map<String, Object> out = SkyReadings.cloud(new DustField.Sample(CLOUD, 0.42));
        assertEquals(true, out.get("inside"));
        assertEquals("void_reclaimer:silicate", out.get("kind"));
        assertEquals(0.42, (Double) out.get("density"), 1e-9);
    }

    @Test
    void outsideEveryCloudThereIsNoKindAndNoDensity() {
        Map<String, Object> out = SkyReadings.cloud(DustField.Sample.NONE);
        assertEquals(false, out.get("inside"));
        assertFalse(out.containsKey("kind"));
        assertEquals(0.0, (Double) out.get("density"), 1e-9);
        // A cloud at zero density (its very edge) is not inside it either.
        assertEquals(false, SkyReadings.cloud(new DustField.Sample(CLOUD, 0.0)).get("inside"));
    }

    @Test
    void aCalmSkyHasNoWeather() {
        for (WeatherState calm : new WeatherState[] {WeatherState.NONE, new WeatherState(Optional.empty(), 0, 0, 0f, 600)}) {
            Map<String, Object> out = SkyReadings.weather(calm);
            assertEquals(SkyReadings.CALM, out.get("state"));
            assertEquals(0, out.get("secondsLeft"));
            assertEquals(0.0, (Double) out.get("strength"), 1e-9);
            assertFalse(out.containsKey("id"));
            assertFalse(out.containsKey("nextIn"), "when the next weather is picked is not told");
        }
    }

    @Test
    void aWarningCountsDownToTheStart() {
        Map<String, Object> out = SkyReadings.weather(new WeatherState(Optional.of(VoidReclaimer.id("ion_storm")), 45, 120, 0.5f, -1));
        assertEquals(SkyReadings.WARNING, out.get("state"));
        assertEquals("void_reclaimer:ion_storm", out.get("id"));
        assertEquals(45, out.get("secondsLeft"));
        assertEquals(0.5, (Double) out.get("strength"), 1e-9);
    }

    @Test
    void anActiveWeatherCountsDownToItsEnd() {
        Map<String, Object> out = SkyReadings.weather(new WeatherState(Optional.of(VoidReclaimer.id("ion_storm")), 0, 120, 0.75f, -1));
        assertEquals(SkyReadings.ACTIVE, out.get("state"));
        assertEquals("void_reclaimer:ion_storm", out.get("id"));
        assertEquals(120, out.get("secondsLeft"));
    }

    @Test
    void aWeatherWhoseTimeIsUpIsCalm() {
        // The ticker clears it a second later; until then neither warning nor active holds.
        Map<String, Object> out = SkyReadings.weather(new WeatherState(Optional.of(VoidReclaimer.id("ion_storm")), 0, 0, 0.75f, -1));
        assertEquals(SkyReadings.CALM, out.get("state"));
    }

    @Test
    void aDisplayLinkReadsTheCloudTheWeatherAndTheTier() {
        DysonSphereData data = DysonSphereData.createDefault().withSatellites(60);
        WeatherState storm = new WeatherState(Optional.of(VoidReclaimer.id("ion_storm")), 0, 120, 0.75f, -1);
        assertEquals(List.of("Cloud silicate 42%", "Weather ion_storm 120 s left", "Dyson tier " + data.tier(), "Dyson shell 0%"),
                SkyReadings.lines(new DustField.Sample(CLOUD, 0.42), storm, data));
        WeatherState warning = new WeatherState(Optional.of(VoidReclaimer.id("ion_storm")), 45, 120, 0.5f, -1);
        assertEquals("Weather ion_storm in 45 s", SkyReadings.lines(DustField.Sample.NONE, warning, data).get(1));
    }

    @Test
    void aDisplayLinkInAClearCalmSkySaysSo() {
        DysonSphereData data = DysonSphereData.createDefault();
        assertEquals(List.of("Clear space", "Weather calm", "Dyson tier " + data.tier(), "Dyson shell 0%"),
                SkyReadings.lines(DustField.Sample.NONE, WeatherState.NONE, data));
        // A cloud at zero density (its very edge) is clear space, as it is to the computer.
        assertEquals("Clear space", SkyReadings.lines(new DustField.Sample(CLOUD, 0.0), WeatherState.NONE, data).get(0));
    }

    @Test
    void aDisplayLinkTellsHowMuchOfTheShellIsBuilt() {
        // The shell counts trusses against its total: a quarter of the way is 25%, whatever the thresholds are, and a full shell is 100%.
        DysonSphereData quarter = DysonSphereData.createDefault().withThresholds(50, 200).withSatellites(51).withTrusses(50);
        assertEquals("Dyson shell 25%", SkyReadings.lines(DustField.Sample.NONE, WeatherState.NONE, quarter).get(3));
        assertEquals("Dyson tier 3", SkyReadings.lines(DustField.Sample.NONE, WeatherState.NONE, quarter).get(2));
        DysonSphereData full = quarter.withTrusses(200);
        assertEquals("Dyson shell 100%", SkyReadings.lines(DustField.Sample.NONE, WeatherState.NONE, full).get(3));
        // The swarm is not the shell: satellites alone leave it at 0%.
        assertEquals("Dyson shell 0%", SkyReadings.lines(DustField.Sample.NONE, WeatherState.NONE, DysonSphereData.createDefault().withSatellites(500)).get(3));
    }

    @Test
    void theDysonTableIsTheSpheresCountersAndTier() {
        DysonSphereData data = DysonSphereData.createDefault().withSatellites(60).withTrusses(3);
        Map<String, Object> out = SkyReadings.dyson(data);
        assertEquals(60L, out.get("satellites"));
        assertEquals(3L, out.get("trusses"));
        assertEquals(data.shellTotal(), out.get("shellTotal"));
        assertEquals(data.tier(), out.get("tier"));
        assertEquals(data.sunlight(), ((Double) out.get("sunlight")).floatValue(), 1e-6f);
        assertEquals(data.shellProgress(), ((Double) out.get("shellProgress")).floatValue(), 1e-6f);
        assertTrue(data.tier() >= 2, "60 satellites is past tier 2's 51");
    }

    @Test
    void theDysonTableCountsTheLiveTheLaunchedAndTheWorn() {
        // 60 launched in two goes, the first 40 worn out: 20 live, 60 launched, 40 worn. "satellites" is the live count.
        DysonSphereData data = DysonSphereData.createDefault().withLaunch(40, 0).withLaunch(20, 100 * DysonSphereData.MERGE_TICKS).withoutWorn(1_000, 1_000);
        Map<String, Object> out = SkyReadings.dyson(data);
        assertEquals(20L, out.get("satellites"));
        assertEquals(60L, out.get("satellitesLaunched"));
        assertEquals(40L, out.get("satellitesWorn"));
        assertEquals(List.of("satellites", "trusses", "shellTotal", "tier", "shellProgress", "sunlight", "satellitesLaunched", "satellitesWorn"),
                List.copyOf(out.keySet()), "a key was renamed or moved: scripts read them by name");
    }
}
