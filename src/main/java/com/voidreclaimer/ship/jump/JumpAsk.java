package com.voidreclaimer.ship.jump;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;

/**
 * What a jump asks its pilot before it starts: pure, from what the server found joined to the vessel ({@link Jumps}). A station that would
 * go along is asked about twice, so a jump that takes one is chosen three times (the owner: "just double maybe triple check before moving
 * stations"); a joint that ends on the world refuses the jump once, and choosing the same place again soon after breaks it and jumps ("maybe
 * being able to force the jump is an option"). A vessel with neither is asked nothing.
 *
 * <p>An answer is the same place chosen again with the same vessel, before the time is up ({@code jump.confirmTicks}) and with everything
 * joined to it as it was: any other choice starts over. One that comes within {@link #SOONEST} ticks of its question answers nothing, so a
 * double click is never an answer to a question nobody read. What waits is not saved.
 */
public final class JumpAsk {
    /** Ticks a question stands before an answer to it counts: longer than a double click takes. */
    public static final int SOONEST = 8;

    private JumpAsk() {}

    /** A question put to a pilot, in the order they are asked. Its lower-case name ends its lang keys. */
    public enum Question {
        /** A joint aboard ends on the world: jump and break it? */
        TIED,
        /** A station would go along: take it? */
        STATION,
        /** The same, once more. */
        STATION_SURE;

        /** The end of its lang keys, and with {@code ask_} before it a list row's reason. */
        public String key() {
            return name().toLowerCase(Locale.ROOT);
        }
    }

    /**
     * What is asked about: the vessel, the place chosen, and what is joined to the vessel. Two that are equal are the same jump.
     *
     * @param ship     the vessel
     * @param place    the place's name
     * @param hulls    every hull that would go, the vessel too
     * @param stations those of them that are stations
     * @param ties     the blocks aboard whose joints end on the world
     */
    public record Subject(UUID ship, String place, Set<UUID> hulls, Set<UUID> stations, Set<BlockPos> ties) {
        public Subject {
            hulls = Set.copyOf(hulls);
            stations = Set.copyOf(stations);
            ties = Set.copyOf(ties);
        }

        /** Every question a jump of this asks, in order; empty for a plain vessel, which jumps at once. */
        public List<Question> questions() {
            List<Question> out = new ArrayList<>();
            if (!ties.isEmpty()) {
                out.add(Question.TIED);
            }
            if (!stations.isEmpty()) {
                out.add(Question.STATION);
                out.add(Question.STATION_SURE);
            }
            return out;
        }
    }

    /**
     * A question waiting for its answer.
     *
     * @param subject the jump it is about
     * @param step    which of {@link Subject#questions} it is
     * @param asked   the game tick it was put
     * @param until   the last game tick an answer counts
     */
    public record Pending(Subject subject, int step, long asked, long until) {
        public Question question() {
            return subject.questions().get(step);
        }

        /** Whether it still waits for an answer about {@code subject} at {@code now}. */
        public boolean waits(Subject about, long now) {
            return now >= asked && now <= until && subject.equals(about);
        }
    }

    /**
     * The place of {@code subject} is chosen at {@code now}, with {@code last} the question the pilot was put before, if any: the question
     * to put now, standing for {@code ticks}, or null when all are answered and the jump may start.
     */
    @Nullable
    public static Pending choose(@Nullable Pending last, Subject subject, long now, int ticks) {
        int step = 0;
        if (last != null && last.waits(subject, now)) {
            if (now - last.asked() < SOONEST) {
                return last;
            }
            step = last.step() + 1;
        }
        return step >= subject.questions().size() ? null : new Pending(subject, step, now, now + ticks);
    }
}
