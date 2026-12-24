package com.voidreclaimer.ship;

import com.voidreclaimer.Config;
import com.voidreclaimer.registry.ModBlockEntities;
import dev.ryanhcode.sable.physics.config.dimension_physics.DimensionPhysicsData;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3d;

/** An Ion Thruster: the main electric engine. Air weakens it ({@code ionAirThrust}): full in space, a fifth in full air, and it draws the same share. */
public class IonThrusterBlockEntity extends ElectricThrusterBlockEntity {
    /** Ticks between two looks at the air: it changes only as a ship climbs or a sector is restored. */
    private static final int AIR_TICKS = 20;
    private double air = Double.NaN;
    private long airAt;

    public IonThrusterBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.ION_THRUSTER.get(), pos, state);
    }

    @Override
    protected boolean enabled() {
        return Config.isEnabled("ionThruster");
    }

    @Override
    protected double baseForce() {
        return Config.ION_THRUST.get();
    }

    @Override
    protected int fePerTick() {
        return Config.ION_FE_PER_TICK.get();
    }

    @Override
    protected int feBuffer() {
        return Config.ION_FE_BUFFER.get();
    }

    @Override
    protected double airShareAt(net.minecraft.server.level.ServerLevel there, org.joml.Vector3dc at) {
        return ThrusterMath.airShare(DimensionPhysicsData.getAirPressure(there, at), Config.ION_AIR_THRUST.get());
    }

    /** Sable's air pressure where it is in the world (on a ship, where the ship has it now), looked at once a second. */
    @Override
    protected double airShare() {
        if (level == null || level.isClientSide) {
            return 1.0;
        }
        long now = level.getGameTime();
        if (Double.isNaN(air) || now - airAt >= AIR_TICKS || now < airAt) {
            Vec3 at = Ships.worldCentre(level, worldPosition);
            if (at == null) {
                at = Vec3.atCenterOf(worldPosition);
            }
            air = ThrusterMath.airShare(DimensionPhysicsData.getAirPressure(level, new Vector3d(at.x, at.y, at.z)), Config.ION_AIR_THRUST.get());
            airAt = now;
        }
        return air;
    }

    @Override
    public EnginePlume plume() {
        return EnginePlume.ION;
    }
}
