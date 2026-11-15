package com.voidreclaimer.compat.cc;

import com.voidreclaimer.api.body.BodyStats;
import com.voidreclaimer.api.body.FlightStats;
import com.voidreclaimer.dust.DustData;
import com.voidreclaimer.energy.EnergyData;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;

/**
 * What the cortex (a pocket computer upgrade, CC track item 9) tells its computer about the body that holds it, as the plain tables Lua gets.
 * No CC class here, so the numbers and the names can be unit tested. Only readings: nothing here, and nothing the cortex has, reaches
 * flight input or changes the body (the item's own rule). The cloud around the body is {@link SkyReadings#cloud}, the same table the Sky
 * Sensor gives.
 */
public final class CortexReadings {
    private CortexReadings() {}

    /** The body's energy: {@code energy} and {@code capacity} (the units the HUD meter counts), {@code fraction} (0 to 1) and {@code lowPower}. */
    static Map<String, Object> energy(EnergyData data) {
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("energy", (double) data.energy());
        out.put("capacity", (double) data.capacity());
        out.put("fraction", (double) data.fraction());
        out.put("lowPower", data.lowPower());
        return out;
    }

    /**
     * The dust the body holds: {@code kinds}, each kind's id to how much of it, for every kind in {@code order} (a kind it holds none of
     * reads 0, so a program need not test for a missing key), then {@code total} of them and {@code capacity}, the most one kind can hold.
     * A kind held that is not in {@code order} (an addon's that is gone) is kept, after the others.
     */
    static Map<String, Object> dust(DustData data, List<ResourceLocation> order, float capacity) {
        Map<String, Object> kinds = new LinkedHashMap<>();
        for (ResourceLocation kind : order) {
            kinds.put(kind.toString(), (double) data.get(kind));
        }
        data.amounts().keySet().stream().sorted().forEach(kind -> kinds.putIfAbsent(kind.toString(), (double) data.get(kind)));
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("kinds", kinds);
        out.put("total", (double) data.total());
        out.put("capacity", (double) capacity);
        return out;
    }

    /** Where the body is in the world: {@code x}, {@code y}, {@code z}. On a vessel it is the vessel's place in the world, not its plot's. */
    static Map<String, Object> position(Vec3 at) {
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("x", at.x);
        out.put("y", at.y);
        out.put("z", at.z);
        return out;
    }

    /**
     * What the body is made of, from its stats: {@code size} (the size class's id), {@code scale}, {@code mass} and {@code massBudget}
     * with {@code overloaded}, {@code coreTier}, {@code maxHealth}, {@code energyCapacity}, {@code dustCapacity} (extra, from storage
     * parts), {@code slots} (inventory slots in use), and its flight: {@code maxSpeed} (blocks a second) and {@code acceleration}
     * (blocks a second, each second).
     */
    static Map<String, Object> body(BodyStats stats) {
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("size", stats.size().location().toString());
        out.put("scale", stats.scale());
        out.put("mass", (double) stats.mass());
        out.put("massBudget", (double) stats.massBudget());
        out.put("overloaded", stats.overloaded());
        out.put("coreTier", stats.coreTier());
        out.put("maxHealth", (double) stats.maxHealth());
        out.put("energyCapacity", (double) stats.energyCapacity());
        out.put("dustCapacity", (double) stats.dustCapacity());
        out.put("slots", stats.inventorySlots());
        FlightStats flight = stats.flight();
        out.put("maxSpeed", flight == null ? 0.0 : flight.maxSpeed() * FlightStats.TICKS_PER_SECOND);
        out.put("acceleration", flight == null ? 0.0 : flight.acceleration() * FlightStats.TICKS_PER_SECOND * FlightStats.TICKS_PER_SECOND);
        return out;
    }
}
