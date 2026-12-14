package com.voidreclaimer.compat.cc;

import com.voidreclaimer.api.body.BodyStats;
import com.voidreclaimer.api.body.FlightStats;
import com.voidreclaimer.body.BodyData;
import com.voidreclaimer.dust.DustData;
import com.voidreclaimer.energy.EnergyData;
import com.voidreclaimer.space.GravityAt;
import com.voidreclaimer.space.GravityField;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import javax.annotation.Nullable;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;

/**
 * What the cortex (a pocket computer upgrade, CC track item 9) tells its computer about the body that holds it, as the plain tables Lua gets.
 * No CC class here, so the numbers and the names can be unit tested. Only readings: nothing here, and nothing the cortex has, reaches
 * flight input or changes the body (the item's own rule). The cloud around the body is {@link SkyReadings#cloud}, the same table the Sky
 * Sensor gives, and the weather is {@link SkyReadings#weather}, the Sky Sensor's table. The gravity table ({@link #gravity}) is the Helm's too.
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
     * (blocks a second, each second); {@code docked}, the size class of the body docked in it as its core (the modular body), only
     * while one is: a frame's stats are the two's, run on the docked core; and {@code hudLink}, whether a working core carries a HUD Link.
     */
    static Map<String, Object> body(BodyStats stats, @Nullable ResourceLocation docked, boolean hudLink) {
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
        if (docked != null) {
            out.put("docked", docked.toString());
        }
        out.put("hudLink", hudLink);
        return out;
    }

    /** {@link #body(BodyStats, ResourceLocation, boolean)} with no HUD Link. */
    static Map<String, Object> body(BodyStats stats, @Nullable ResourceLocation docked) {
        return body(stats, docked, false);
    }

    /** {@link #body(BodyStats, ResourceLocation, boolean)} with nothing docked and no HUD Link. */
    static Map<String, Object> body(BodyStats stats) {
        return body(stats, null, false);
    }

    /**
     * What is fitted to the body, by item id: {@code coreSocket} (the socket that holds the core section, {@code ""} on an empty body),
     * {@code sections} (each socket's id to its section's item id, sorted by socket), {@code modules} (a list of {@code {socket, kind,
     * index, item}}, one for each mount with a module in it, sorted by socket, then kind, then index) and {@code activeTool} (the index of
     * the tool module in use). An empty mount is left out. The ids are those of the items, so a program can tell a Thruster from a Drill
     * without a name table; what an item does is not here.
     */
    static Map<String, Object> parts(String coreSocket, Map<String, ResourceLocation> sections, Map<BodyData.Mount, ResourceLocation> modules,
            int activeTool) {
        Map<String, Object> sorted = new LinkedHashMap<>();
        sections.keySet().stream().sorted().forEach(socket -> sorted.put(socket, sections.get(socket).toString()));
        List<Map<String, Object>> fitted = new ArrayList<>();
        modules.keySet().stream()
                .sorted(Comparator.comparing(BodyData.Mount::socket).thenComparing(mount -> mount.kind().ordinal()).thenComparingInt(BodyData.Mount::index))
                .forEach(mount -> {
                    Map<String, Object> one = new LinkedHashMap<>();
                    one.put("socket", mount.socket());
                    one.put("kind", mount.kind().getSerializedName());
                    one.put("index", mount.index());
                    one.put("item", modules.get(mount).toString());
                    fitted.add(one);
                });
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("coreSocket", coreSocket);
        out.put("sections", sorted);
        out.put("modules", fitted);
        out.put("activeTool", activeTool);
        return out;
    }

    /**
     * {@code x}, {@code y}, {@code z} along the world's axes and {@code value} its length, all as shares of normal gravity; and
     * {@code sources}, a list of {@code {kind, from, x, y, z, value}}, one for each source that pulls there, in the order they were added:
     * {@code kind} is {@code "field"} (a Gravity Generator's or an addon's), {@code "asteroid"} (a big asteroid's own), {@code "spin"} (a
     * spinning vessel's), {@code "black_hole"} or {@code "boots"} (the body's Mag Boots while they hold it), and {@code from} the id of the
     * vessel it comes from, {@code ""} for the world's own or a black hole. All 0 and an empty list where nothing pulls.
     */
    public static Map<String, Object> gravity(GravityAt.Reading reading) {
        Map<String, Object> out = shares(reading.total());
        List<Map<String, Object>> sources = new ArrayList<>();
        for (GravityAt.Source source : reading.sources()) {
            Map<String, Object> one = new LinkedHashMap<>();
            one.put("kind", source.kind());
            one.put("from", source.from());
            one.putAll(shares(source.pull()));
            sources.add(one);
        }
        out.put("sources", sources);
        return out;
    }

    private static Map<String, Object> shares(Vec3 pull) {
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("x", pull.x / GravityField.NORMAL);
        out.put("y", pull.y / GravityField.NORMAL);
        out.put("z", pull.z / GravityField.NORMAL);
        out.put("value", pull.length() / GravityField.NORMAL);
        return out;
    }
}
