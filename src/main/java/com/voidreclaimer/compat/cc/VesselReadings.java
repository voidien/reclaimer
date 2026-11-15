package com.voidreclaimer.compat.cc;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.world.phys.Vec3;

/**
 * What a Vessel Sensor tells a computer, as the plain tables Lua gets: no CC and no Sable class here, so the offsets, the range and the order
 * can be unit tested. Positions are in the world's axes (x east, y up, z south), the contact's as offsets from the sensor.
 */
final class VesselReadings {
    /**
     * One vessel as the sensor sees it: Sable's id for it, its name (empty if it has none), where it is, how fast it goes, how big it is, and
     * the names of the vessels docked at its Docking Clamps (empty when none; a docked vessel with no name is an empty name).
     */
    record Contact(String id, String name, Vec3 at, Vec3 velocity, Vec3 size, double mass, List<String> docked) {
        Contact {
            docked = List.copyOf(docked);
        }

        /** A contact with nothing docked at it. */
        Contact(String id, String name, Vec3 at, Vec3 velocity, Vec3 size, double mass) {
            this(id, name, at, velocity, size, mass, List.of());
        }
    }

    private VesselReadings() {}

    /**
     * What a listening sensor tells between two checks (CC track, item 10, the owner's answer of 2026-11-14): the vessels {@code now} has
     * that {@code before} did not, in {@code now}'s order (nearest first), and the ones {@code before} had that {@code now} does not, in
     * {@code before}'s order. Each map is a vessel's id to its name. A vessel renamed between the two is neither.
     */
    record Changes(List<String> entered, List<String> left) {
        Changes {
            entered = List.copyOf(entered);
            left = List.copyOf(left);
        }

        boolean none() {
            return entered.isEmpty() && left.isEmpty();
        }
    }

    static Changes changes(Map<String, String> before, Map<String, String> now) {
        List<String> entered = new ArrayList<>();
        for (String id : now.keySet()) {
            if (!before.containsKey(id)) {
                entered.add(id);
            }
        }
        List<String> left = new ArrayList<>();
        for (String id : before.keySet()) {
            if (!now.containsKey(id)) {
                left.add(id);
            }
        }
        return new Changes(entered, left);
    }

    /**
     * One table a contact within {@code range} of {@code from}, nearest first: {@code id}, {@code name}, {@code x}, {@code y}, {@code z}
     * (blocks from {@code from} to the vessel's position), {@code vx}, {@code vy}, {@code vz} and {@code speed} (blocks a second), {@code
     * distance}, {@code sizeX}, {@code sizeY}, {@code sizeZ} (the vessel's bounding box in the world's axes, in blocks), {@code mass}, {@code
     * docked} (whether a vessel is docked at one of its Docking Clamps) and {@code dockedNames} (those vessels' names, in no set order).
     */
    static List<Map<String, Object>> contacts(List<Contact> contacts, Vec3 from, double range) {
        List<Contact> near = new ArrayList<>(contacts.size());
        for (Contact contact : contacts) {
            if (contact.at().distanceTo(from) <= range) {
                near.add(contact);
            }
        }
        near.sort(Comparator.comparingDouble((Contact contact) -> contact.at().distanceToSqr(from)).thenComparing(Contact::id));
        List<Map<String, Object>> out = new ArrayList<>(near.size());
        for (Contact contact : near) {
            Map<String, Object> table = new LinkedHashMap<>();
            table.put("id", contact.id());
            table.put("name", contact.name());
            Vec3 offset = contact.at().subtract(from);
            table.put("x", offset.x);
            table.put("y", offset.y);
            table.put("z", offset.z);
            table.put("vx", contact.velocity().x);
            table.put("vy", contact.velocity().y);
            table.put("vz", contact.velocity().z);
            table.put("speed", contact.velocity().length());
            table.put("distance", offset.length());
            table.put("sizeX", contact.size().x);
            table.put("sizeY", contact.size().y);
            table.put("sizeZ", contact.size().z);
            table.put("mass", contact.mass());
            table.put("docked", !contact.docked().isEmpty());
            table.put("dockedNames", contact.docked());
            out.add(table);
        }
        return out;
    }
}
