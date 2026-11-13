package com.voidreclaimer.ship.motion;

import com.voidreclaimer.Config;
import com.voidreclaimer.api.ship.ShipSample;
import com.voidreclaimer.ship.Ships;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * A click on a block aboard a moving ship, checked against where the ship was a moment ago (the owner's yes of 2026-11-05;
 * {@code docs/design/plans.md}, "Click rewind on fast ships"). A click names the block by its place in the ship's plot, and the server checks
 * its reach against the ship's pose when the packet arrives; the player aimed at the ship as its client drew it, some ticks earlier, and at
 * 200 blocks a second a tick is 10 blocks against vanilla's 1 block of slack. So a click the plain check refuses is checked again with the
 * ship put back where it was in each of the last {@code ships.clickRewindTicks} ticks of {@link ShipHistory}.
 *
 * <p>Only the packet handlers' checks call this ({@code mixin/ClickReachMixin}): breaking, and placing or using a block. A menu's own reach
 * check ({@code stillValid}) stays strict, and Sable's own change to {@code Player.canInteractWithBlock} is left alone.
 */
public final class ClickRewind {
    private ClickRewind() {}

    /**
     * Whether {@code player}, from where it is now, could reach {@code pos} (a block in a ship's plot) with {@code slack} blocks to spare, the
     * ship being where it was in any of the last {@code ships.clickRewindTicks} ticks; false for a block on no ship.
     */
    public static boolean reachedBefore(ServerPlayer player, BlockPos pos, double slack) {
        int ticks = Config.SHIP_CLICK_REWIND_TICKS.get();
        if (ticks <= 0 || !(player.level() instanceof ServerLevel level)) {
            return false;
        }
        var ship = Ships.shipAt(level, pos);
        if (ship == null) {
            return false;
        }
        var now = ship.logicalPose();
        Vec3 placeNow = new Vec3(now.position().x(), now.position().y(), now.position().z());
        Vec3 eye = player.getEyePosition();
        double reach = player.blockInteractionRange() + slack;
        AABB block = new AABB(pos);
        for (int ago = 0; ago <= ticks; ago++) {
            ShipSample then = ShipHistory.ago(ship, ago);
            if (then == null) {
                break;
            }
            Vec3 seen = ShipKinematics.carried(eye, then.position(), then.orientation(), placeNow, now.orientation());
            if (block.distanceToSqr(now.transformPositionInverse(seen)) < reach * reach) {
                return true;
            }
        }
        return false;
    }
}
