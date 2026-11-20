package com.voidreclaimer.ship.jump;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.voidreclaimer.registry.ModCodecs;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.UUIDUtil;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * The places a player's jump drives may jump to (the Jump Drive page, row {@code n1119l-jump-places}): the marks the player named, and
 * the places a body of theirs has been to. Saved on the player and kept on death. Pure.
 *
 * @param marks the player's own marks, in the order made, each name once
 * @param known the places a body of theirs has been near, each kind and id once, in the order first found
 */
public record JumpPlaces(List<Mark> marks, List<Known> known, List<Tag> unreadMarks) {
    public static final JumpPlaces EMPTY = new JumpPlaces(List.of(), List.of());
    /** The longest name a place keeps, in characters: an anvil's. */
    public static final int LONGEST_NAME = 50;

    /** A point the player marked and named: "Mark here". */
    public record Mark(String name, ResourceKey<Level> dimension, Vec3 at) {
        public static final Codec<Mark> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                Codec.STRING.fieldOf("name").forGetter(Mark::name),
                ResourceKey.codec(Registries.DIMENSION).fieldOf("dimension").forGetter(Mark::dimension),
                Vec3.CODEC.fieldOf("at").forGetter(Mark::at)
        ).apply(instance, Mark::new));

        /** The name is kept clean ({@link #cleanName}): a long one saved before is cut, never lost. */
        public Mark {
            name = cleanName(name);
        }
    }

    /**
     * A place that made itself known when a body of the player's came near it.
     *
     * @param kind      what made it: {@code void_reclaimer:station} or {@code void_reclaimer:relay}; kept as saved for a kind no mod knows now
     * @param id        its id for good: a station's vessel, a Relay's own id
     * @param dimension where it is
     * @param name      what it is called, as last seen
     * @param lastSeen  where it was last seen, in the world; a vessel's place moves with it
     */
    public record Known(ResourceLocation kind, UUID id, ResourceKey<Level> dimension, String name, Vec3 lastSeen) {
        public static final Codec<Known> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                ModCodecs.ID.fieldOf("kind").forGetter(Known::kind),
                UUIDUtil.CODEC.fieldOf("id").forGetter(Known::id),
                ResourceKey.codec(Registries.DIMENSION).fieldOf("dimension").forGetter(Known::dimension),
                Codec.STRING.optionalFieldOf("name", "").forGetter(Known::name),
                Vec3.CODEC.fieldOf("last_seen").forGetter(Known::lastSeen)
        ).apply(instance, Known::new));

        /** The name is kept clean ({@link #cleanName}). */
        public Known {
            name = cleanName(name);
        }

        boolean same(Known other) {
            return kind.equals(other.kind) && id.equals(other.id);
        }
    }

    /**
     * Saved: the marks a row at a time, one that can't be read kept as saved and written back (the player named it by hand: extensibility
     * rule 9); the known places a row at a time, one that can't be read dropped, as a body coming near makes it known again.
     */
    public static final Codec<JumpPlaces> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            ModCodecs.keepingUnread(Mark.CODEC, "A jump mark").lenientOptionalFieldOf("marks", new ModCodecs.Kept<>(List.of(), List.of()))
                    .forGetter(places -> new ModCodecs.Kept<>(places.marks, places.unreadMarks)),
            ModCodecs.eachOnItsOwn(Known.CODEC, "a known jump place").lenientOptionalFieldOf("known", List.of()).forGetter(JumpPlaces::known)
    ).apply(instance, (marks, known) -> new JumpPlaces(marks.read(), known, marks.unread())));

    /**
     * @param marks       the points the player marked and named
     * @param known       the places that made themselves known
     * @param unreadMarks marks that could not be read, kept as saved
     */
    public JumpPlaces {
        marks = List.copyOf(marks);
        known = List.copyOf(known);
        unreadMarks = unreadMarks.stream().map(Tag::copy).toList();
    }

    public JumpPlaces(List<Mark> marks, List<Known> known) {
        this(marks, known, List.of());
    }

    /**
     * A place's name as kept: no formatting codes (a section sign and the character after it), no control characters, no spaces at either
     * end, at most {@link #LONGEST_NAME} characters.
     * Empty for a name with nothing left, which a mark refuses.
     */
    public static String cleanName(String raw) {
        StringBuilder out = new StringBuilder();
        raw.replaceAll("\u00a7.?", "").codePoints().filter(c -> !Character.isISOControl(c)).forEach(out::appendCodePoint);
        String stripped = out.toString().strip();
        return stripped.codePointCount(0, stripped.length()) <= LONGEST_NAME ? stripped
                : stripped.substring(0, stripped.offsetByCodePoints(0, LONGEST_NAME)).strip();
    }

    /** The mark named {@code name}, ignoring case. */
    public Optional<Mark> mark(String name) {
        return marks.stream().filter(mark -> mark.name().equalsIgnoreCase(name)).findFirst();
    }

    /** A place to jump to: its name as the player knows it, its level and its point. */
    public record Target(String name, ResourceKey<Level> dimension, Vec3 at) {}

    /** The place named {@code name}, ignoring case: a mark of the player's first, then a known place, the first listed of either. */
    public Optional<Target> named(String name) {
        Optional<Target> marked = mark(name).map(mark -> new Target(mark.name(), mark.dimension(), mark.at()));
        if (marked.isPresent()) {
            return marked;
        }
        return known.stream().filter(place -> place.name().equalsIgnoreCase(name)).findFirst()
                .map(place -> new Target(place.name(), place.dimension(), place.lastSeen()));
    }

    /**
     * With {@code mark} added, or put in place of the one with its name; empty when that would be more than {@code most} marks, so a
     * new mark past the last is refused, never one dropped for it. Empty too for a mark whose name is empty once clean.
     */
    public Optional<JumpPlaces> withMark(Mark mark, int most) {
        if (mark.name().isEmpty()) {
            return Optional.empty();
        }
        List<Mark> next = new ArrayList<>(marks);
        int at = indexOf(mark.name());
        if (at >= 0) {
            next.set(at, mark);
        } else if (next.size() >= most) {
            return Optional.empty();
        } else {
            next.add(mark);
        }
        return Optional.of(new JumpPlaces(next, known, unreadMarks));
    }

    /** Without the mark named {@code name}; the same when there is none. */
    public JumpPlaces withoutMark(String name) {
        int at = indexOf(name);
        if (at < 0) {
            return this;
        }
        List<Mark> next = new ArrayList<>(marks);
        next.remove(at);
        return new JumpPlaces(next, known, unreadMarks);
    }

    /** With {@code place} known: a new one goes last, one known already takes its new name and place where it was. */
    public JumpPlaces withKnown(Known place) {
        List<Known> next = new ArrayList<>(known);
        for (int i = 0; i < next.size(); i++) {
            if (next.get(i).same(place)) {
                if (next.get(i).equals(place)) {
                    return this;
                }
                next.set(i, place);
                return new JumpPlaces(marks, next, unreadMarks);
            }
        }
        next.add(place);
        return new JumpPlaces(marks, next, unreadMarks);
    }

    /**
     * After a look round: each of {@code near}, the places a body of the player's is near now, becomes known, and each place known
     * already that {@code listed} (the level's lists) still has takes its name and place from there. The same object when nothing changed.
     */
    public JumpPlaces seen(Collection<Known> near, Collection<Known> listed) {
        JumpPlaces next = this;
        for (Known place : listed) {
            if (next.known.stream().anyMatch(place::same)) {
                next = next.withKnown(place);
            }
        }
        for (Known place : near) {
            next = next.withKnown(place);
        }
        return next;
    }

    private int indexOf(String name) {
        for (int i = 0; i < marks.size(); i++) {
            if (marks.get(i).name().equalsIgnoreCase(name)) {
                return i;
            }
        }
        return -1;
    }
}
