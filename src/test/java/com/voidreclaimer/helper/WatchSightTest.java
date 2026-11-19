package com.voidreclaimer.helper;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.voidreclaimer.api.event.WatchDroneWarningEvent.Kind;
import com.voidreclaimer.weather.WeatherState;
import java.util.Optional;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

/** What a watch drone sees and when it tells (the watch drone, PR 2). */
class WatchSightTest {
    private static final Optional<ResourceLocation> STORM = Optional.of(ResourceLocation.fromNamespaceAndPath("void_reclaimer", "solar_flare"));
    private static final int LEAD = 300;

    @Test
    void theWeatherIsSeenAsEarlyAsTheStormScannerSeesIt() {
        assertEquals(Optional.empty(), WatchSight.stage(WeatherState.NONE, LEAD), "no storm planned");
        assertEquals(Optional.empty(), WatchSight.stage(new WeatherState(Optional.empty(), 0, 0, 0f, LEAD + 1), LEAD), "seen before the Scanner sees it");
        WeatherState forming = new WeatherState(Optional.empty(), 0, 0, 0f, LEAD);
        assertEquals(Optional.of(Kind.FORMING), WatchSight.stage(forming, LEAD));
        assertEquals(LEAD, WatchSight.seconds(forming, Optional.of(Kind.FORMING)));
        WeatherState warning = new WeatherState(STORM, 20, 60, 0.7f, -1);
        assertEquals(Optional.of(Kind.WARNING), WatchSight.stage(warning, LEAD));
        assertEquals(20, WatchSight.seconds(warning, Optional.of(Kind.WARNING)), "a warning counts down to the storm");
        WeatherState active = new WeatherState(STORM, 0, 45, 0.7f, -1);
        assertEquals(Optional.of(Kind.ACTIVE), WatchSight.stage(active, LEAD));
        assertEquals(45, WatchSight.seconds(active, Optional.of(Kind.ACTIVE)), "a storm counts down to its end");
        assertEquals(0, WatchSight.seconds(WeatherState.NONE, Optional.empty()));
    }

    @Test
    void eachChangeIsToldOnceAndOnlyAStormThatCameIsOver() {
        Optional<Kind> calm = Optional.empty();
        assertEquals(Optional.empty(), WatchSight.news(calm, calm));
        assertEquals(Optional.of(Kind.FORMING), WatchSight.news(calm, Optional.of(Kind.FORMING)));
        assertEquals(Optional.empty(), WatchSight.news(Optional.of(Kind.FORMING), Optional.of(Kind.FORMING)), "the same stage was told twice");
        assertEquals(Optional.of(Kind.WARNING), WatchSight.news(Optional.of(Kind.FORMING), Optional.of(Kind.WARNING)));
        assertEquals(Optional.of(Kind.ACTIVE), WatchSight.news(Optional.of(Kind.WARNING), Optional.of(Kind.ACTIVE)));
        assertEquals(Optional.of(Kind.OVER), WatchSight.news(Optional.of(Kind.ACTIVE), calm), "the end of a storm was not told");
        assertEquals(Optional.of(Kind.OVER), WatchSight.news(Optional.of(Kind.WARNING), calm), "a warned storm called off was not told");
        assertEquals(Optional.empty(), WatchSight.news(Optional.of(Kind.FORMING), calm), "weather that never came was told as over");
    }

    @Test
    void aRockIsOnCourseWhenItsStraightPathComesWithinReach() {
        Vec3 place = new Vec3(0, 80, 0);
        // 40 blocks out, at a block a tick toward the place: it gets there.
        assertTrue(WatchSight.onCourse(new Vec3(40, 80, 0), new Vec3(-1, 0, 0), 200, place, 8));
        // The same rock passing 20 blocks to the side: within 32 but not within 8.
        assertTrue(WatchSight.onCourse(new Vec3(40, 80, 20), new Vec3(-1, 0, 0), 200, place, 32));
        assertFalse(WatchSight.onCourse(new Vec3(40, 80, 20), new Vec3(-1, 0, 0), 200, place, 8), "a rock passing wide was on course");
        // Flying away, or gone before it gets there.
        assertFalse(WatchSight.onCourse(new Vec3(40, 80, 0), new Vec3(1, 0, 0), 200, place, 8), "a rock flying away was on course");
        assertFalse(WatchSight.onCourse(new Vec3(40, 80, 0), new Vec3(-1, 0, 0), 20, place, 8), "a rock that ends 20 blocks off was on course");
        // Already here, even standing still.
        assertTrue(WatchSight.onCourse(new Vec3(3, 80, 0), Vec3.ZERO, 0, place, 8));
    }

    @Test
    void aDriftingRockIsOnCourseOnlyWhileItComesNearerWithinTheLead() {
        Vec3 place = new Vec3(0, 80, 0);
        // 200 blocks out at half a block a second: there in 400 s, so on course within 500 s and not within 300.
        assertTrue(WatchSight.driftOnCourse(new Vec3(200, 80, 0), new Vec3(-0.5, 0, 0), 500, place, 64));
        assertFalse(WatchSight.driftOnCourse(new Vec3(200, 80, 0), new Vec3(-0.5, 0, 0), 200, place, 64), "a rock 272 s from reach was on course in 200 s");
        // Passing 50 blocks to the side: within 64, not within 32.
        assertTrue(WatchSight.driftOnCourse(new Vec3(100, 80, 50), new Vec3(-1, 0, 0), 300, place, 64));
        assertFalse(WatchSight.driftOnCourse(new Vec3(100, 80, 50), new Vec3(-1, 0, 0), 300, place, 32), "a rock passing wide was on course");
        // Within reach: coming nearer counts, going away or still does not, unlike a debris rock.
        assertTrue(WatchSight.driftOnCourse(new Vec3(12, 88, 0), new Vec3(-0.5, 0, 0), 300, place, 64));
        assertFalse(WatchSight.driftOnCourse(new Vec3(-12, 88, 0), new Vec3(-0.5, 0, 0), 300, place, 64), "a rock going away was on course");
        assertFalse(WatchSight.driftOnCourse(new Vec3(0, 88, 12), Vec3.ZERO, 300, place, 64), "a still rock was on course");
        assertFalse(WatchSight.driftOnCourse(new Vec3(12, 88, 0), new Vec3(-0.04, 0, 0), 300, place, 64), "a rock slower than a drift was on course");
        assertTrue(WatchSight.onCourse(new Vec3(-12, 88, 0), new Vec3(-0.5, 0, 0), 300, place, 64), "a debris rock within reach always counts");
    }

    @Test
    void rocksAreToldWhenTheyComeAndAgainOnlyAfterAQuietSpell() {
        WatchSight.Rocks none = WatchSight.Rocks.NONE;
        WatchSight.Rocks first = none.next(3);
        assertTrue(none.news(first), "the first rocks were not told");
        WatchSight.Rocks more = first.next(5);
        assertFalse(first.news(more), "more rocks of the same storm were told again");
        WatchSight.Rocks gap = more;
        for (int second = 1; second < WatchSight.ROCKS_QUIET_SECONDS; second++) {
            gap = gap.next(0);
            assertTrue(gap.told(), "rocks forgotten after " + second + " quiet seconds");
        }
        WatchSight.Rocks back = gap.next(2);
        assertFalse(gap.news(back), "a rock after a short gap was told again");
        WatchSight.Rocks quiet = back;
        for (int second = 0; second < WatchSight.ROCKS_QUIET_SECONDS; second++) {
            quiet = quiet.next(0);
        }
        assertEquals(WatchSight.Rocks.NONE, quiet);
        assertTrue(quiet.news(quiet.next(1)), "rocks after a quiet spell were not told");
    }

    @Test
    void thePadsSignalGrowsWithTheWeatherAndRocksAreFull() {
        assertEquals(0, WatchSight.signal(Optional.empty(), false), "calm gave a signal");
        assertEquals(5, WatchSight.signal(Optional.of(Kind.FORMING), false));
        assertEquals(10, WatchSight.signal(Optional.of(Kind.WARNING), false));
        assertEquals(15, WatchSight.signal(Optional.of(Kind.ACTIVE), false));
        assertEquals(15, WatchSight.signal(Optional.empty(), true), "rocks on course are not full strength");
        assertEquals(15, WatchSight.signal(Optional.of(Kind.FORMING), true), "rocks gave less while weather formed");
    }
}
