package com.voidreclaimer.debug;

import com.voidreclaimer.Config;
import com.voidreclaimer.ship.Ships;
import com.voidreclaimer.station.SensorRay;
import dev.ryanhcode.sable.sublevel.SubLevel;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.Vec3;

/**
 * {@code debug ray <pos> <dx> <dy> <dz> [reach]} (the owner's Build it on n1213a-idea-debug-ray): runs a Vessel Sensor's rangefinder ray
 * from the block at {@code pos} as {@code range()} does ({@link SensorRay#cast}), with no computer, sensor or FE, and says where the ray
 * starts, every chunk column its walk read and whether each is loaded, where it is cut short of an unloaded one, and what it met. Read
 * only: it loads no chunk (the walk asks {@code hasChunk}, as the ray does). The reach is the one asked, else config
 * {@code vesselSensor.rayRange}; a sensor would also cap it at its scan range.
 */
public final class RayReadout {
    private RayReadout() {}

    /** The readout's lines, or one line saying why there is no ray. */
    public static List<String> lines(ServerLevel level, BlockPos pos, double dx, double dy, double dz, double reach) {
        List<String> lines = new ArrayList<>();
        Vec3 dir = SensorRay.direction(dx, dy, dz);
        if (dir == null) {
            lines.add("No ray: the direction " + num(dx) + ", " + num(dy) + ", " + num(dz) + " has no length");
            return lines;
        }
        Vec3 centre = Ships.worldCentre(level, pos);
        if (centre == null) {
            lines.add("No ray: " + pos.toShortString() + " is in a ship's plot with no ship");
            return lines;
        }
        SubLevel own = Ships.shipAt(level, pos);
        lines.add(String.format(Locale.ROOT, "Ray from %s (centre %s in the world%s) along %s, reach %s", pos.toShortString(), vec(centre),
                own == null ? "" : ", aboard " + (own.getName() == null ? own.getUniqueId().toString() : own.getName()), vec(dir), num(reach)));
        List<String> read = new ArrayList<>();
        double end = SensorRay.loadedReach(centre, dir, reach, (cx, cz) -> {
            boolean loaded = level.getChunkSource().hasChunk(cx, cz);
            read.add(cx + " " + cz + (loaded ? "" : " NOT LOADED"));
            return loaded;
        });
        lines.add("Chunk columns read (" + read.size() + "): " + String.join(", ", read));
        lines.add(end >= reach ? "Not cut: every chunk it crosses is loaded"
                : String.format(Locale.ROOT, "Cut at %s blocks, %s short of the first chunk not loaded", num(end), num(SensorRay.margin(reach))));
        SensorRay.Hit hit = SensorRay.cast(level, pos, dir, reach);
        lines.add(hit == null ? "Met nothing" : String.format(Locale.ROOT, "Hit %s at %s, %s blocks from the centre%s", hit.block(), vec(hit.at()),
                num(hit.distance()), hit.vessel() == null ? ", a world block" : ", on the ship " + (hit.vessel().isEmpty() ? "(no name)" : hit.vessel())));
        return lines;
    }

    /** The command: sends the lines. */
    public static int command(CommandSourceStack source, BlockPos pos, double dx, double dy, double dz, @javax.annotation.Nullable Double reach) {
        double far = reach == null ? Config.VESSEL_SENSOR_RAY_RANGE.get() : reach;
        List<String> lines = lines(source.getLevel(), pos, dx, dy, dz, far);
        lines.forEach(line -> source.sendSuccess(() -> Component.literal(line), false));
        return lines.size();
    }

    private static String num(double value) {
        return String.format(Locale.ROOT, "%.3f", value);
    }

    private static String vec(Vec3 v) {
        return num(v.x) + " " + num(v.y) + " " + num(v.z);
    }
}
