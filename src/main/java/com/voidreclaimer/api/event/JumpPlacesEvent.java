package com.voidreclaimer.api.event;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.UUID;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.Event;

/**
 * A level's jump places are listed (the jump drive's known places, {@code ship/jump/JumpVisits}): once a second, on the game bus and the
 * server side. The level's stations and Relays are in the list already; an addon adds its own block's or entity's place with
 * {@link #add} (the owner's answer of 2026-11-21, row {@code n1120j-jump-place-tag}). A listed place becomes known to a player when a
 * body of theirs comes within {@code jump.knownReach} of it, and a place known already takes its name and position from the list each
 * time the list has it; one left off the list stays known where it was last seen.
 */
public class JumpPlacesEvent extends Event {
    private final ServerLevel level;
    private final List<Place> places;

    /**
     * One place a vessel may jump to.
     *
     * @param kind what made it, an id in the maker's namespace: the jump list shows the lang line
     *             {@code screen.void_reclaimer.jump_list.kind.<namespace>.<path>}, or the id itself when there is none
     * @param id   its id for good, the same each time it is listed: a place is known by its kind and id together
     * @param name what it is called now; formatting codes and control characters are dropped and it is cut to 50 characters
     * @param at   where it is now, in this level
     */
    public record Place(ResourceLocation kind, UUID id, String name, Vec3 at) {}

    public JumpPlacesEvent(ServerLevel level, List<Place> places) {
        this.level = level;
        this.places = new ArrayList<>(places);
    }

    /** The level whose places these are. */
    public ServerLevel getLevel() {
        return level;
    }

    /** Every place listed so far, the stations and Relays first. */
    public List<Place> getPlaces() {
        return Collections.unmodifiableList(places);
    }

    /** Lists one more place; a second with the same kind and id as one listed already is left out. */
    public void add(ResourceLocation kind, UUID id, String name, Vec3 at) {
        if (places.stream().noneMatch(place -> place.kind().equals(kind) && place.id().equals(id))) {
            places.add(new Place(kind, id, name, at));
        }
    }
}
