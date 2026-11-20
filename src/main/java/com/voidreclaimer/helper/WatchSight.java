package com.voidreclaimer.helper;

import com.voidreclaimer.api.event.WatchDroneWarningEvent.Kind;
import com.voidreclaimer.weather.WeatherState;
import java.util.Optional;
import net.minecraft.world.phys.Vec3;

/**
 * What a watch drone sees and when it tells (the watch drone, PR 2, 2026-11-19), pure: the stage of its level's weather, rocks on course
 * for the place it watches, and what changed since the last second. It tells once per change, never every second.
 */
public final class WatchSight {
    /** Seconds without a rock on course before the next rock is news again: a storm's rocks come and go, and one line covers them. */
    public static final int ROCKS_QUIET_SECONDS = 10;

    private WatchSight() {}

    /**
     * The stage of {@code state} as the watch sees it, empty for calm: weather here, its warning, or weather due within {@code lead}
     * seconds (the Storm Scanner's lead, {@code StormScanner.LEAD_SECONDS}).
     */
    public static Optional<Kind> stage(WeatherState state, int lead) {
        if (state.active()) {
            return Optional.of(Kind.ACTIVE);
        }
        if (state.warning()) {
            return Optional.of(Kind.WARNING);
        }
        return state.weather().isEmpty() && state.nextIn() > 0 && state.nextIn() <= lead ? Optional.of(Kind.FORMING) : Optional.empty();
    }

    /** The seconds that go with {@code stage}: until it comes, or until it ends; 0 for none. */
    public static int seconds(WeatherState state, Optional<Kind> stage) {
        return stage.map(kind -> switch (kind) {
            case FORMING -> state.nextIn();
            case WARNING -> state.warningLeft();
            case ACTIVE -> state.activeLeft();
            default -> 0;
        }).orElse(0);
    }

    /**
     * What to tell when the stage went from {@code before} to {@code now}: the new stage, or that the storm is over when a warned or
     * active one ends. Weather that formed and then did not come (nothing could come) is no news.
     */
    public static Optional<Kind> news(Optional<Kind> before, Optional<Kind> now) {
        if (before.equals(now)) {
            return Optional.empty();
        }
        if (now.isPresent()) {
            return now;
        }
        return before.filter(kind -> kind == Kind.WARNING || kind == Kind.ACTIVE).map(kind -> Kind.OVER);
    }

    /**
     * Whether a rock at {@code rock}, moving {@code motion} blocks a tick for {@code ticksLeft} more ticks in a straight line, comes within
     * {@code range} of {@code place}. A rock already within it counts.
     */
    public static boolean onCourse(Vec3 rock, Vec3 motion, int ticksLeft, Vec3 place, double range) {
        Vec3 path = motion.scale(Math.max(ticksLeft, 0));
        double length = path.lengthSqr();
        double along = length < 1.0E-9 ? 0.0 : Math.clamp(place.subtract(rock).dot(path) / length, 0.0, 1.0);
        return rock.add(path.scale(along)).distanceToSqr(place) <= range * range;
    }

    /** The slowest a drifting rock goes, in blocks a second, and still counts as coming: slower is still (a drift is 0.2 at least). */
    public static final double SLOWEST_DRIFT = 0.05;

    /**
     * Whether a drifting rock at {@code rock}, going {@code velocity} blocks a second, is on course for {@code place} (drifting asteroids
     * PR 3, 2026-11-19): it is coming nearer and its straight path within {@code seconds} passes within {@code range}. Unlike a debris rock,
     * one already within the range counts only while it comes nearer: a drifting rock drifts on for good, so one that is still, or going
     * away, is no news.
     */
    public static boolean driftOnCourse(Vec3 rock, Vec3 velocity, int seconds, Vec3 place, double range) {
        if (velocity.lengthSqr() < SLOWEST_DRIFT * SLOWEST_DRIFT || place.subtract(rock).dot(velocity) <= 0.0) {
            return false;
        }
        return onCourse(rock, velocity, seconds, place, range);
    }

    /**
     * The redstone strength a watch drone's pad gives (the watch drone, PR 3, 2026-11-19): 5 while weather forms, 10 under its warning,
     * 15 while it is here, and 15 while rocks are on course (and through the quiet spell after the last one); 0 when all is calm.
     */
    public static int signal(Optional<Kind> stage, boolean rocks) {
        int weather = stage.map(kind -> switch (kind) {
            case FORMING -> 5;
            case WARNING -> 10;
            case ACTIVE -> 15;
            default -> 0;
        }).orElse(0);
        return rocks ? 15 : weather;
    }

    /** The rocks the watch has told of: whether it has, and the seconds since the last one on course. */
    public record Rocks(boolean told, int quiet) {
        public static final Rocks NONE = new Rocks(false, 0);

        /** A second later, with {@code onCourse} rocks on course now. */
        public Rocks next(int onCourse) {
            if (onCourse > 0) {
                return new Rocks(true, 0);
            }
            return told && quiet + 1 < ROCKS_QUIET_SECONDS ? new Rocks(true, quiet + 1) : NONE;
        }

        /** Whether going to {@code after} is news: rocks on course after a quiet spell. */
        public boolean news(Rocks after) {
            return after.told && !told;
        }
    }
}
