package com.voidreclaimer.earth;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.space.ModDimensions;
import com.voidreclaimer.ship.CrashTripwire;
import com.voidreclaimer.ship.HelmSeat;
import com.voidreclaimer.ship.PropulsionThrusters;
import com.voidreclaimer.ship.Ships;
import com.voidreclaimer.ship.ThrusterLike;
import com.voidreclaimer.ship.balance.ShipBalance;
import dev.eriksonn.aeronautics.content.blocks.hot_air.BlockEntityLiftingGasProvider;
import dev.ryanhcode.sable.api.block.propeller.BlockEntitySubLevelPropellerActor;
import dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle;
import dev.ryanhcode.sable.companion.math.BoundingBox3dc;
import dev.ryanhcode.sable.physics.config.dimension_physics.DimensionPhysicsData;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.joml.Vector3d;

/**
 * Warns a pilot whose vessel nears an Atmospheric Portal that it can't lift its own weight on Earth (the owner's yes of 2026-12-24,
 * too-heavy-for-earth): the First Ship crosses, and then lies at the gate until it is taken apart. Crossing stays allowed.
 * <p>
 * The words come only when the sum is sure: all the thrusters that push one way together, at full throttle in the air at Earth's gate
 * ({@link ThrusterLike#maxForceAt}), against the vessel's weight there. A vessel that can fly by something this does not add up (a propeller,
 * lifting gas, wings, floating blocks), or with a thruster whose force is not known (no fuel, a Create Propulsion one no Helm has flown yet),
 * is told nothing.
 */
@EventBusSubscriber(modid = VoidReclaimer.MOD_ID)
public final class EarthWeight {
    private EarthWeight() {}

    /** Ticks between looks; the words over the hotbar last 60, so they stay up while the vessel nears. */
    static final int EVERY = 40;
    /** How near a lit portal the vessel's box is when its pilot is told, in blocks. */
    public static final double NEAR = 32.0;
    /** How fast the vessel moves when its pilot is told, in blocks a second: one parked by a portal would hide every other line there. */
    static final double MOVING = 0.2;
    public static final String TOO_HEAVY = "message.void_reclaimer.ship_portal.too_heavy";

    @SubscribeEvent
    static void onTick(ServerTickEvent.Post event) {
        if (event.getServer().getTickCount() % EVERY == 0) {
            CrashTripwire.guard(event.getServer(), "EarthWeight tick", () -> look(event.getServer()));
        }
    }

    private static void look(MinecraftServer server) {
        ServerLevel space = server.getLevel(ModDimensions.DEEP_SPACE);
        ServerLevel earth = server.getLevel(RuinedEarth.DIMENSION);
        if (space == null || earth == null) {
            return;
        }
        for (ServerPlayer player : space.players()) {
            if (player.getVehicle() instanceof HelmSeat seat && Ships.shipAt(space, seat.helmPos()) instanceof ServerSubLevel ship
                    && !ShipPortalTravel.coolingDown(ship, space.getGameTime()) && moving(ship) && nearPortal(space, ship) && tooHeavy(space, ship, earth)) {
                player.displayClientMessage(Component.translatable(TOO_HEAVY).withStyle(ChatFormatting.YELLOW), true);
            }
        }
    }

    private static boolean moving(ServerSubLevel ship) {
        RigidBodyHandle body = RigidBodyHandle.of(ship);
        return body != null && body.isValid() && body.getLinearVelocity(new Vector3d()).length() >= MOVING;
    }

    /** Whether a lit portal's pane is within {@link #NEAR} of {@code ship}'s box on every axis. */
    static boolean nearPortal(ServerLevel level, ServerSubLevel ship) {
        BoundingBox3dc box = ship.boundingBox();
        return box != null && !ShipPortalTravel.rects(level, pane -> near(box, pane)).isEmpty();
    }

    private static boolean near(BoundingBox3dc box, BlockPos pane) {
        return pane.getX() + 1 > box.minX() - NEAR && pane.getX() < box.maxX() + NEAR && pane.getY() + 1 > box.minY() - NEAR
                && pane.getY() < box.maxY() + NEAR && pane.getZ() + 1 > box.minZ() - NEAR && pane.getZ() < box.maxZ() + NEAR;
    }

    /** Whether {@code ship}, now in {@code level}, surely can't hold itself up on {@code earth}, whichever way it turns. */
    public static boolean tooHeavy(ServerLevel level, ServerSubLevel ship, ServerLevel earth) {
        double mass = ship.getMassTracker() == null ? 0.0 : ship.getMassTracker().getMass();
        if (!(mass > 0.0) || !Double.isFinite(mass) || !ship.getPlot().getLiftProviders().isEmpty() || ship.getFloatingBlockController().needsTicking()) {
            return false;
        }
        Vector3d gate = new Vector3d(0.0, RuinedTerrain.BASE_Y + 1, PortalTravel.GATE_Z);
        for (BlockEntity entity : Ships.entitiesOf(level, ship)) {
            if (entity instanceof BlockEntitySubLevelPropellerActor || entity instanceof BlockEntityLiftingGasProvider) {
                return false;
            }
        }
        Ships.Parts parts = Ships.partsOf(level, ship);
        double[] ways = new double[Direction.values().length];
        for (ThrusterLike thruster : parts.thrusters()) {
            double force = thruster.maxForceAt(earth, gate);
            if (!(force > 0.0)) {
                return false;
            }
            ways[thruster.pushDirection().ordinal()] += force;
        }
        for (var other : parts.propulsion()) {
            ShipBalance.Read read = PropulsionThrusters.balanceRead(other);
            if (!(read.maxForce() > 0.0)) {
                return false;
            }
            for (Direction way : Direction.values()) {
                ways[way.ordinal()] += Math.max(0.0, read.push().x * way.getStepX() + read.push().y * way.getStepY() + read.push().z * way.getStepZ())
                        * read.maxForce();
            }
        }
        double weight = mass * DimensionPhysicsData.getGravity(earth, gate).length();
        // Its strongest slantwise push is at most the three strongest that are not opposite, put together.
        double x = Math.max(ways[Direction.EAST.ordinal()], ways[Direction.WEST.ordinal()]);
        double y = Math.max(ways[Direction.UP.ordinal()], ways[Direction.DOWN.ordinal()]);
        double z = Math.max(ways[Direction.SOUTH.ordinal()], ways[Direction.NORTH.ordinal()]);
        return Math.sqrt(x * x + y * y + z * z) < weight;
    }
}
