package com.voidreclaimer.ship.jump;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.voidreclaimer.marks.Waypoint;
import com.voidreclaimer.registry.ModCodecs;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.UUIDUtil;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * The places a player's jump drives know by themselves (the Jump Drive page, row {@code n1119l-jump-places}): the places a body of theirs
 * has been to. Saved on the player and kept on death. Pure.
 *
 * <p>The player's own marks left this list for their waypoints on 2026-12-14 (the owner's answer: one list, a jump mark is a waypoint
 * you can also jump to; {@link com.voidreclaimer.marks.Waypoints}). A save from before still holds them under {@code marks}: they are
 * read here as waypoints ({@link #oldMarks}, one that can't be read kept as saved in {@link #unreadOldMarks}) and moved to the waypoints
 * once, the first time the server reads the player's waypoints ({@link com.voidreclaimer.marks.PlayerWaypoints#of}); until then they are
 * written back as they were, so none is lost.
 *
 * @param known          the places a body of theirs has been near, each kind and id once, in the order first found
 * @param oldMarks       marks from a save before the waypoints, waiting to join them; empty once they have
 * @param unreadOldMarks such marks that could not be read, kept as saved, to join the waypoints' unread ones
 */
public record JumpPlaces(List<Known> known, List<Waypoint> oldMarks, List<Tag> unreadOldMarks) {
    public static final JumpPlaces EMPTY = new JumpPlaces(List.of(), List.of(), List.of());
    /** The longest name a place keeps, in characters: a waypoint's. */
    public static final int LONGEST_NAME = Waypoint.LONGEST_NAME;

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
     * Saved: the known places a row at a time, one that can't be read dropped, as a body coming near makes it known again; and the old
     * marks, until they join the waypoints, a row at a time, one that can't be read kept as saved (the player named it by hand:
     * extensibility rule 9). Once they have joined, {@code marks} is written empty.
     */
    public static final Codec<JumpPlaces> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            ModCodecs.keepingUnread(Waypoint.CODEC, "A jump mark").lenientOptionalFieldOf("marks", ModCodecs.Kept.none())
                    .forGetter(places -> new ModCodecs.Kept<>(places.oldMarks, places.unreadOldMarks)),
            ModCodecs.eachOnItsOwn(Known.CODEC, "a known jump place").lenientOptionalFieldOf("known", List.of()).forGetter(JumpPlaces::known)
    ).apply(instance, (marks, known) -> new JumpPlaces(known, marks.read(), marks.unread())));

    public JumpPlaces {
        known = List.copyOf(known);
        oldMarks = List.copyOf(oldMarks);
        unreadOldMarks = unreadOldMarks.stream().map(Tag::copy).toList();
    }

    /** Known places and no old marks: a list made since the waypoints. */
    public JumpPlaces(List<Known> known) {
        this(known, List.of(), List.of());
    }

    /** Whether marks from a save before the waypoints are still waiting to join them. */
    public boolean hasOldMarks() {
        return !oldMarks.isEmpty() || !unreadOldMarks.isEmpty();
    }

    /** These places with the old marks gone, once they have joined the waypoints. */
    public JumpPlaces withoutOldMarks() {
        return hasOldMarks() ? new JumpPlaces(known) : this;
    }

    /** A place's name as kept ({@link Waypoint#cleanName}); empty for a name with nothing left. */
    public static String cleanName(String raw) {
        return Waypoint.cleanName(raw);
    }

    /** With no known places; the old marks, if any still wait, stay to join the waypoints. */
    public JumpPlaces cleared() {
        return new JumpPlaces(List.of(), oldMarks, unreadOldMarks);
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
                return new JumpPlaces(next, oldMarks, unreadOldMarks);
            }
        }
        next.add(place);
        return new JumpPlaces(next, oldMarks, unreadOldMarks);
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
}
