package com.voidreclaimer.helper;

import com.voidreclaimer.Config;
import com.voidreclaimer.ship.Ships;
import com.voidreclaimer.weather.DebrisRock;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Which debris rocks a player's HUD marks for their watch drones (the watch drone, PR 4, 2026-11-19): each rock on course for a pad one
 * of the player's own drones watches from, as {@link WatchSight#onCourse} reads it, within {@link #REACH} of the player. On either side:
 * the client reads the drones it is sent, with their synced owner and links. Entity lookups only, so nothing is loaded.
 */
public final class WatchMarks {
    private WatchMarks() {}

    /** As far as a client is sent a Helper Drone (its tracking range, 10 chunks), so the server answers as the client would. */
    public static final double REACH = 160.0;

    /** The rocks on course for the pads {@code player}'s watching drones watch from, each once. */
    public static List<DebrisRock> onCourse(Level level, Player player) {
        Set<DebrisRock> rocks = new LinkedHashSet<>();
        double range = Config.HELPER_WATCH_RANGE.get();
        for (HelperDrone drone : level.getEntitiesOfClass(HelperDrone.class, player.getBoundingBox().inflate(REACH),
                drone -> drone.watchPhase() == Watching.Phase.WATCHING && drone.syncedOwner().filter(player.getUUID()::equals).isPresent())) {
            drone.syncedLinks().watch().ifPresent(pad -> {
                Vec3 place = Ships.worldCentre(level, pad);
                rocks.addAll(level.getEntitiesOfClass(DebrisRock.class, new AABB(place, place).inflate(range * 2),
                        rock -> WatchSight.onCourse(rock.position(), rock.getDeltaMovement(), rock.ticksLeft(), place, range)));
            });
        }
        return List.copyOf(rocks);
    }
}
