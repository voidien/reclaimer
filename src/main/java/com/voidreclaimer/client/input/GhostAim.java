package com.voidreclaimer.client.input;

import com.voidreclaimer.Config;
import com.voidreclaimer.client.render.WearGhostRenderer;
import com.voidreclaimer.ship.Ships;
import dev.ryanhcode.sable.sublevel.SubLevel;
import java.util.Set;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;

/**
 * Whether the Swarm's click goes to the ghosts of broken blocks aboard a vessel (block wear PR 6c and 6d, {@code blockwear/SwarmRefill}):
 * a ghost the client draws stands within the Swarm's print reach of the eyes, measured in its vessel's own frame, as printing measures a
 * Monolith's ghost. The server finds which to put back, two a use; there is nothing to aim.
 */
final class GhostAim {
    private GhostAim() {}

    /** Whether any ghost the client draws, its place empty, is within reach of {@code player}'s eyes. */
    static boolean anyInReach(Minecraft mc, LocalPlayer player) {
        ClientLevel level = mc.level;
        if (level == null) {
            return false;
        }
        double reach = Config.PRINT_REACH.get();
        Vec3 eyes = player.getEyePosition();
        for (Set<Long> places : WearGhostRenderer.places().values()) {
            if (places.isEmpty() || !(Ships.shipAt(level, BlockPos.of(places.iterator().next())) instanceof SubLevel ship)) {
                continue;
            }
            Vec3 aboard = ship.logicalPose().transformPositionInverse(eyes);
            for (long place : places) {
                BlockPos pos = BlockPos.of(place);
                if (pos.distToCenterSqr(aboard) <= reach * reach && level.getBlockState(pos).isAir()) {
                    return true;
                }
            }
        }
        return false;
    }
}
