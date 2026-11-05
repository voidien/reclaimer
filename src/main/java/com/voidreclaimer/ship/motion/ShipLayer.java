package com.voidreclaimer.ship.motion;

import com.voidreclaimer.VoidReclaimer;
import dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.neoforge.event.ForgeSablePostPhysicsTickEvent;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import dev.ryanhcode.sable.sublevel.SubLevel;
import dev.ryanhcode.sable.sublevel.system.SubLevelPhysicsSystem;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.server.level.ServerLevel;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;

/**
 * The ship layer's one owner of what it does to ships ({@code ship.motion}): after each of Sable's physics steps, on the server thread, it
 * walks the ships of the level that stepped once, and gives each step its turn in a fixed order, so no two fight over a ship. Through
 * Sable's public API only, which keeps stock Sable and airships working: first the precision corrector, then keeping slow ships moving.
 */
@EventBusSubscriber(modid = VoidReclaimer.MOD_ID)
public final class ShipLayer {
    private ShipLayer() {}

    @SubscribeEvent
    static void afterPhysicsStep(ForgeSablePostPhysicsTickEvent event) {
        ServerLevel level = levelOf(event.getPhysicsSystem());
        if (level == null) {
            return;
        }
        SubLevelContainer container = SubLevelContainer.getContainer(level);
        if (container == null) {
            return;
        }
        double seconds = event.getTimeStep();
        Set<UUID> here = new HashSet<>();
        // A copy: an addon's handler for a ship event may assemble or remove ships while the list is walked.
        for (SubLevel any : new ArrayList<>(container.getAllSubLevels())) {
            if (!(any instanceof ServerSubLevel ship) || ship.isRemoved()) {
                continue;
            }
            RigidBodyHandle handle = RigidBodyHandle.of(ship);
            if (handle == null || !handle.isValid()) {
                continue;
            }
            here.add(ship.getUniqueId());
            ShipPrecision.correct(level, ship, handle, seconds);
            ShipKeeper.keep(level, ship, handle, seconds);
        }
        ShipPrecision.keepOnly(level, here);
        ShipKeeper.keepOnly(level, here);
    }

    /** The level whose physics stepped: Sable's event names its physics system, and each level has one. */
    @Nullable
    private static ServerLevel levelOf(SubLevelPhysicsSystem system) {
        var server = net.neoforged.neoforge.server.ServerLifecycleHooks.getCurrentServer();
        if (server == null || system == null) {
            return null;
        }
        for (ServerLevel level : server.getAllLevels()) {
            if (SubLevelPhysicsSystem.get(level) == system) {
                return level;
            }
        }
        return null;
    }
}
