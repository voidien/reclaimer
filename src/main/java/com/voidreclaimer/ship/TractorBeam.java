package com.voidreclaimer.ship;

import com.voidreclaimer.Config;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.api.VoidReclaimerRegistries;
import com.voidreclaimer.api.body.SizeClass;
import com.voidreclaimer.body.Bodies;
import com.voidreclaimer.body.Modules;
import com.voidreclaimer.registry.OrderedRegistry;
import com.voidreclaimer.body.ToolModules;
import com.voidreclaimer.energy.Energy;
import com.voidreclaimer.api.body.FlightStats;
import dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import java.util.List;
import net.minecraft.core.RegistryAccess;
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
 * dropped. Used on a small ship, it drags the ship toward the body, up to a walking pace, if the ship is no heavier than the body's size class
 * allows (a Drone 50, a Mech and bigger 200; {@link #mostMass}). The ship goes by the same impulse a body's push does.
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

    /** The heaviest vessel this body's Tractor Beam drags, by its size class ({@link TractorRules#mostMass}). */
    public static double mostMass(ServerPlayer player) {
        RegistryAccess access = player.registryAccess();
        SizeClass own = OrderedRegistry.get(access, VoidReclaimerRegistries.SIZE_CLASS, Bodies.stats(player).size());
        double fallback = Config.TRACTOR_MOST_MASS.get();
        if (own == null) {
            return fallback;
        }
        List<SizeClass> all = access.registry(VoidReclaimerRegistries.SIZE_CLASS).map(registry -> registry.stream().toList()).orElse(List.of());
        return TractorRules.mostMass(own, all, fallback);
    }

    /** One use: a tug on the ship ahead, if there is one and it is small enough. */
    public static boolean drag(ServerPlayer player) {
        HitResult hit = player.pick(Config.TRACTOR_REACH.get(), 1f, false);
        ServerSubLevel ship = hit instanceof BlockHitResult block && hit.getType() == HitResult.Type.BLOCK ? Ships.shipAt(player.serverLevel(), block.getBlockPos()) : null;
        if (ship == null || ship.getMassTracker() == null) {
            return false;
        }
        if (!Energy.canPowerSystems(player)) {
            // Said only with a vessel ahead: any other use of the beam does nothing with power either.
            player.displayClientMessage(Component.translatable("message.void_reclaimer.tractor_beam.no_power"), true);
            return false;
        }
        double mass = ship.getMassTracker().getMass();
        double most = mostMass(player);
        if (mass > most) {
            player.displayClientMessage(Component.translatable("message.void_reclaimer.tractor_beam.too_heavy", Math.round(mass), Math.round(most)), true);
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
