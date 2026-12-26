package com.voidreclaimer.client.camera;

import com.voidreclaimer.ship.HelmSeat;
import com.voidreclaimer.ship.Ships;
import dev.ryanhcode.sable.api.SubLevelHelper;
import dev.ryanhcode.sable.companion.math.BoundingBox3dc;
import dev.ryanhcode.sable.mixinterface.clip_overwrite.ClipContextExtension;
import dev.ryanhcode.sable.sublevel.SubLevel;
import java.util.Collection;
import javax.annotation.Nullable;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.Vec3;

/**
 * The third-person camera of a pilot seated at a Helm (F5 and the orbit camera): it stands back by the ship's size
 * ({@link HelmCameraMath}), and its pull-in ray (vanilla's {@code Camera.getMaxZoom}, which Sable makes hit ships too) passes through
 * the pilot's own ship and whatever is joined to it, while other blocks, a station or a rock, still stop it
 * ({@code mixin/CameraShipClipMixin}). First person and every camera away from a Helm are left alone.
 */
public final class HelmCamera {
    private HelmCamera() {}

    /** The ship the entity sits at the Helm of, or null: also for one in a Bunk, whose camera stays in the cabin. */
    @Nullable
    public static SubLevel pilotedShip(@Nullable Entity entity) {
        if (!(entity instanceof Player player) || !(player.getVehicle() instanceof HelmSeat seat) || seat.inBunk()) {
            return null;
        }
        return Ships.shipAt(player.level(), seat.helmPos());
    }

    /** The camera's distance in blocks for a body that would have {@code bodyBlocks} on its own, its eyes at {@code eye}. */
    public static float distance(@Nullable Entity entity, Vec3 eye, float bodyBlocks) {
        SubLevel ship = pilotedShip(entity);
        BoundingBox3dc box = ship == null ? null : ship.boundingBox();
        if (box == null) {
            return bodyBlocks;
        }
        double radius = HelmCameraMath.radius(box.maxX() - box.minX(), box.maxY() - box.minY(), box.maxZ() - box.minZ());
        Vec3 middle = new Vec3((box.minX() + box.maxX()) * 0.5, (box.minY() + box.maxY()) * 0.5, (box.minZ() + box.maxZ()) * 0.5);
        return HelmCameraMath.distance(bodyBlocks, radius, eye.distanceTo(middle));
    }

    /** Lets the camera's ray pass through the pilot's own ship and every ship joined to it; nothing changes away from a Helm. */
    public static ClipContext passOwnShip(ClipContext context, @Nullable Entity entity) {
        SubLevel ship = pilotedShip(entity);
        if (ship != null) {
            Collection<SubLevel> chain = SubLevelHelper.getConnectedChain(ship);
            ((ClipContextExtension) context).sable$setSubLevelIgnoring(other -> other == ship || chain.contains(other));
        }
        return context;
    }
}
