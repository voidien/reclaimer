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
    /**
     * The share of the push it gives now: the holding computer's, else all of it. Set on the server, read by Sable's physics tick; sent to
     * the client in the block's update packet, so the goggles' thrust line, which reads {@link #getThrust} there, scales too (known issue
     * {@code prop-share-client}).
     */
    private volatile double share = 1.0;
    /** Whether the share changed since the client was last told: the next server tick sends it. */
    private volatile boolean shareChanged;
    /** The update packet's key for the share; only in client packets, never saved. */
    private static final String SHARE_KEY = "void_reclaimer_share";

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

    /** The share of its push it gives now, 0 to 1: a computer's, else all of it (on a client, the last share the server sent). */
    public double share() {
        refreshShare();
        return share;
    }

    /** The server's share from its computer; a client's copy keeps what the server sent, as it holds no computer. */
    private void refreshShare() {
        if (level == null || level.isClientSide) {
            return;
        }
        Double held = computer.held();
        double now = held == null ? 1.0 : held;
        if (now != share) {
            share = now;
            shareChanged = true;
        }
    }

    /** Each server tick, a computer that went gives the push back in full. */
    @Override
    public void tick() {
        super.tick();
        if (level != null && !level.isClientSide) {
            refreshShare();
            if (shareChanged) {
                shareChanged = false;
                sendData();
            }
        }
    }

    /** Aeronautics' push at this shaft speed, by the share a computer allows: what Sable's physics tick pushes with, and CC's {@code getThrust}. */
    @Override
    public double getThrust() {
        return super.getThrust() * share;
    }

    @Override
    protected void write(net.minecraft.nbt.CompoundTag tag, net.minecraft.core.HolderLookup.Provider registries, boolean clientPacket) {
        super.write(tag, registries, clientPacket);
        if (clientPacket) {
            tag.putDouble(SHARE_KEY, share);
        }
    }

    @Override
    protected void read(net.minecraft.nbt.CompoundTag tag, net.minecraft.core.HolderLookup.Provider registries, boolean clientPacket) {
        super.read(tag, registries, clientPacket);
        if (clientPacket && tag.contains(SHARE_KEY)) {
            share = Math.max(0.0, Math.min(1.0, tag.getDouble(SHARE_KEY)));
        }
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
