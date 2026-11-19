package com.voidreclaimer.debug;

import com.voidreclaimer.helper.DroneJobs;
import com.voidreclaimer.helper.HelperDrone;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import javax.annotation.Nullable;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * {@code /void_reclaimer debug drone} (block wear PR 8d, the reviewer's idea the owner took on 2026-11-18): the nearest helper drone within
 * {@link #RANGE} blocks, as the server has it: its job, mark and battery, and for a repair drone its phase, the work in hand (where, mend
 * or put back, the ticks worked), what its pad's storage lacks, and the places it leaves alone, each with why and for how long. A stuck
 * repair drone and one with nothing to do look alike in the world; this tells them apart.
 */
public final class DroneDebug {
    /** How far off a drone is looked for, in blocks. */
    static final double RANGE = 32;
    /** The most places left alone listed. */
    static final int MOST_SKIPPED = 6;

    private DroneDebug() {}

    public static int show(CommandSourceStack source) {
        ServerLevel level = source.getLevel();
        HelperDrone drone = nearest(level, source.getPosition());
        if (drone == null) {
            source.sendFailure(Component.literal("No helper drone within " + (int) RANGE + " blocks"));
            return 0;
        }
        List<String> lines = lines(level, drone);
        lines.forEach(line -> source.sendSuccess(() -> Component.literal(line), false));
        return lines.size();
    }

    /** The helper drone nearest {@code at} within {@link #RANGE}, or null. */
    @Nullable
    public static HelperDrone nearest(ServerLevel level, Vec3 at) {
        return level.getEntitiesOfClass(HelperDrone.class, new AABB(at, at).inflate(RANGE)).stream()
                .filter(each -> each.distanceToSqr(at) <= RANGE * RANGE)
                .min(Comparator.comparingDouble(each -> each.distanceToSqr(at))).orElse(null);
    }

    /** What {@code drone} is doing, as lines. */
    public static List<String> lines(ServerLevel level, HelperDrone drone) {
        List<String> lines = new ArrayList<>();
        lines.add("Helper drone " + drone.getUUID().toString().substring(0, 8) + " at " + BlockPos.containing(drone.position()).toShortString()
                + ": job " + DroneJobs.job(drone.links()) + ", " + drone.mark().name().toLowerCase(Locale.ROOT) + ", battery "
                + Math.round(drone.battery() * 100) + "%");
        if (!drone.links().repairing()) {
            return lines;
        }
        HelperDrone.RepairView view = drone.repairView();
        lines.add("Phase " + view.phase().name().toLowerCase(Locale.ROOT) + ", its pad at "
                + drone.links().repair().map(BlockPos::toShortString).orElse("nowhere"));
        lines.add(view.job().map(work -> "In hand: " + (work.ghost() ? "put back" : "mend") + " at " + work.pos().toShortString()
                + ", worked " + view.worked() + " ticks").orElse("In hand: nothing"));
        lines.add(view.wants().map(lack -> "Its pad's storage lacks " + (lack.dust() ? lack.id() + " dust" : lack.id().toString()))
                .orElse("Its pad's storage lacks nothing it needs now"));
        long now = level.getGameTime();
        List<Map.Entry<BlockPos, HelperDrone.Skip>> skipped = view.skipped().entrySet().stream()
                .filter(each -> each.getValue().until() > now)
                .sorted(Comparator.comparingLong(each -> each.getValue().until())).toList();
        lines.add("Left alone: " + skipped.size());
        for (Map.Entry<BlockPos, HelperDrone.Skip> each : skipped.subList(0, Math.min(MOST_SKIPPED, skipped.size()))) {
            lines.add("  " + each.getKey().toShortString() + ": " + each.getValue().why() + ", " + (each.getValue().until() - now + 19) / 20 + " s left");
        }
        return lines;
    }
}
