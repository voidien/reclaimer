package com.voidreclaimer.ship;

import com.voidreclaimer.VoidReclaimer;
import dev.ryanhcode.sable.api.sublevel.SubLevelObserver;
import dev.ryanhcode.sable.platform.SableEventPlatform;
import dev.ryanhcode.sable.sublevel.SubLevel;
import dev.ryanhcode.sable.sublevel.storage.SubLevelRemovalReason;
import java.util.UUID;
import net.minecraft.server.level.ServerLevel;

/**
 * Says in the log when a ship joins a level and when it leaves, with the game tick (i020). With the GameTests' "failed in
 * game tick" line, a failure that depends on two things landing in the same tick can be read out of a CI log. It only
 * writes lines, at debug level, in the real game too (the owner's answers of 2026-11-12): a player's latest.log stays
 * quiet, and debug.log and every dev and test run have them.
 */
public final class ShipLog {
    private ShipLog() {}

    /** Called when the mod is constructed, before any level has a ship. */
    public static void init() {
        SableEventPlatform.INSTANCE.onSubLevelContainerReady((level, container) -> {
            if (level instanceof ServerLevel server) {
                String where = server.dimension().location().toString();
                container.addObserver(new SubLevelObserver() {
                    @Override
                    public void onSubLevelAdded(SubLevel ship) {
                        VoidReclaimer.LOGGER.debug(added(ship.getUniqueId(), where, server.getGameTime()));
                    }

                    @Override
                    public void onSubLevelRemoved(SubLevel ship, SubLevelRemovalReason reason) {
                        VoidReclaimer.LOGGER.debug(removed(ship.getUniqueId(), where, server.getGameTime(),
                                reason == SubLevelRemovalReason.UNLOADED));
                    }
                });
            }
        });
    }

    /** The line for a ship that has just joined a level, newly assembled or loaded from the save. */
    static String added(UUID ship, String level, long gameTick) {
        return "[ships] " + name(ship) + " added to " + level + " in game tick " + gameTick;
    }

    /** The line for a ship that has just left a level: unloaded (it is still in the save), or removed for good. */
    static String removed(UUID ship, String level, long gameTick, boolean unloaded) {
        return "[ships] " + name(ship) + (unloaded ? " unloaded from " : " removed from ") + level + " in game tick " + gameTick;
    }

    /** The first eight characters of the id, as the debug commands print a ship. */
    private static String name(UUID ship) {
        return "ship " + ship.toString().substring(0, 8);
    }
}
