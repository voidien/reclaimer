package com.voidreclaimer.ship;

import com.voidreclaimer.Config;
import com.voidreclaimer.registry.ModBlockEntities;
import dev.eriksonn.aeronautics.config.AeroConfig;
import dev.eriksonn.aeronautics.content.blocks.propeller.small.BasePropellerBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;

/**
 * A propeller of ours on Aeronautics' thrust code: it needs air and a turning shaft, and it is flown as theirs are, with no Helm. Its push is
 * an Andesite Propeller's by a factor in our config, so it stays in step with whatever a player sets theirs to. A computer may scale its
 * push from none to full ({@code setPower}, the owner's answers {@code n1214e-q-thr-which}) while it holds it; with no computer it pushes
 * fully, as it always has. Sable's physics tick reads {@link #getThrust} ({@code BlockEntitySubLevelPropellerActor}), so the share is a
 * volatile number the server decides.
 */
public class AirshipPropellerBlockEntity extends BasePropellerBlockEntity {
    /** A computer's share of the push, 0 to 1, while it holds it ({@code setPower}); not saved. */
    private final ComputerHold<Double> computer = new ComputerHold<>();
    /** The share of the push it gives now: the holding computer's, else all of it. Set on the server, read by Sable's physics tick. */
    private volatile double share = 1.0;

    public AirshipPropellerBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.AIRSHIP_PROPELLER.get(), pos, state);
    }

    /** {@code by} sets the share of its push, 0 to 1, and holds it until it lets go ({@link #releaseComputer}) or goes ({@link ComputerHold}). */
    public void setComputerShare(HelmBlockEntity.Computer by, double share) {
        computer.set(by, Math.max(0.0, Math.min(1.0, share)));
        refreshShare();
    }

    /** {@code by} lets go, if it holds it; whether it did. Then it pushes fully again. */
    public boolean releaseComputer(HelmBlockEntity.Computer by) {
        boolean let = computer.release(by);
        refreshShare();
        return let;
    }

    /** Whether a computer holds its push now. */
    public boolean computerHeld() {
        return computer.isHeld();
    }

    /** The share of its push it gives now, 0 to 1: a computer's, else all of it. */
    public double share() {
        refreshShare();
        return share;
    }

    private void refreshShare() {
        Double held = computer.held();
        share = held == null ? 1.0 : held;
    }

    /** Each server tick, a computer that went gives the push back in full. */
    @Override
    public void tick() {
        super.tick();
        if (level != null && !level.isClientSide) {
            refreshShare();
        }
    }

    /** Aeronautics' push at this shaft speed, by the share a computer allows: what Sable's physics tick pushes with, and CC's {@code getThrust}. */
    @Override
    public double getThrust() {
        return super.getThrust() * share;
    }

    @Override
    public double getConfigThrust() {
        return AeroConfig.server().physics.andesitePropellerThrust.get() * Config.AIRSHIP_PROPELLER_FACTOR.get();
    }

    @Override
    public double getConfigAirflow() {
        return AeroConfig.server().physics.andesitePropellerAirflow.get() * Config.AIRSHIP_PROPELLER_FACTOR.get();
    }

    @Override
    public float getRadius() {
        return 1f;
    }

    @Override
    public float getOffset() {
        return 0.1875f;
    }
}
