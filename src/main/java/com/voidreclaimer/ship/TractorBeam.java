package com.voidreclaimer.ship;

import com.voidreclaimer.Config;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.body.Modules;
import com.voidreclaimer.body.ToolModules;
import com.voidreclaimer.energy.Energy;
import com.voidreclaimer.api.body.FlightStats;
import dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import java.util.List;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import org.joml.Quaterniond;
import org.joml.Vector3d;

/**
 * The Tractor Beam. While it is the active tool it draws in the loose items around a body, for energy, and leaves one that has only just been
 * dropped. Used on a small ship, it drags the ship toward the body, up to a walking pace. The ship goes by the same impulse a body's push does.
 */
@EventBusSubscriber(modid = VoidReclaimer.MOD_ID)
public final class TractorBeam {
    /** How fast it draws an item in, blocks a tick. */
    private static final double ITEM_SPEED = 0.4;
    /** How much speed one use gives a ship, blocks a second. */
    private static final double DRAG_STEP = 0.5;
    private static final double DRAG_TOP = 5.0;

    private TractorBeam() {}

    @SubscribeEvent
    static void onPlayerTick(PlayerTickEvent.Post event) {
        if (event.getEntity() instanceof ServerPlayer player && Modules.activeType(player) == ToolModules.TRACTOR_BEAM.get()) {
            draw(player);
        }
    }

    /** One tick of drawing in. Returns how many items it moved. */
    public static int draw(ServerPlayer player) {
        if (!Energy.canPowerSystems(player)) {
            return 0;
        }
        Vec3 middle = player.getBoundingBox().getCenter();
        double reach = Config.TRACTOR_REACH.get();
        List<ItemEntity> items = player.serverLevel().getEntitiesOfClass(ItemEntity.class, new AABB(middle, middle).inflate(reach),
                item -> !item.hasPickUpDelay() && item.position().distanceTo(middle) <= reach);
        for (ItemEntity item : items) {
            item.setDeltaMovement(middle.subtract(item.position()).normalize().scale(ITEM_SPEED));
            item.hasImpulse = true;
        }
        if (!items.isEmpty()) {
            com.voidreclaimer.body.Modules.spend(player, Config.TRACTOR_ENERGY.get().floatValue() / (float) FlightStats.TICKS_PER_SECOND);
        }
        return items.size();
    }

    /** One use: a tug on the ship ahead, if there is one and it is small enough. */
    public static boolean drag(ServerPlayer player) {
        if (!Energy.canPowerSystems(player)) {
            return false;
        }
        HitResult hit = player.pick(Config.TRACTOR_REACH.get(), 1f, false);
        ServerSubLevel ship = hit instanceof BlockHitResult block && hit.getType() == HitResult.Type.BLOCK ? Ships.shipAt(player.serverLevel(), block.getBlockPos()) : null;
        if (ship == null || ship.getMassTracker() == null) {
            return false;
        }
        double mass = ship.getMassTracker().getMass();
        if (mass > Config.TRACTOR_MOST_MASS.get()) {
            player.displayClientMessage(Component.translatable("message.void_reclaimer.tractor_beam.too_heavy"), true);
            return false;
        }
        RigidBodyHandle body = RigidBodyHandle.of(ship);
        if (body == null || !body.isValid()) {
            return false;
        }
        var centre = ship.logicalPose().position();
        Vec3 home = player.getBoundingBox().getCenter().subtract(centre.x(), centre.y(), centre.z());
        if (home.lengthSqr() < 1.0E-6) {
            return false;
        }
        Vec3 way = home.normalize();
        Vector3d speed = body.getLinearVelocity(new Vector3d());
        double closing = speed.x * way.x + speed.y * way.y + speed.z * way.z;
        if (closing >= DRAG_TOP) {
            return true;
        }
        double step = Math.min(DRAG_STEP, DRAG_TOP - closing) * mass;
        Vector3d inShip = new Quaterniond(Ships.orientation(ship)).conjugate().transform(new Vector3d(way.x, way.y, way.z)).mul(step);
        body.applyLinearImpulse(inShip);
        com.voidreclaimer.body.Modules.spend(player, Config.TRACTOR_ENERGY.get().floatValue());
        return true;
    }
}
