package com.voidreclaimer.energy;

import com.voidreclaimer.Config;
import com.voidreclaimer.body.Bodies;
import com.voidreclaimer.registry.ModAttachments;
import io.netty.buffer.ByteBuf;
import java.util.Objects;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;

/**
 * Charging a body from a block with Forge Energy, once a second ({@link #LOOK_TICKS}): the Helm its pilot sits at or the
 * Bunk it lies in ({@code ship/HelmPower}), or the Charging Pad it stands on ({@code helper/ChargingPadBlockEntity}), which charges a parked body too.
 * Server only.
 *
 * <p>The block makes up what sunlight does not give, to its own rate: it never adds to a sun as strong, and takes Forge Energy only for the
 * energy it gave. A body charges from one block at a time: the one that charged it last keeps it while it goes on giving. One whose power
 * ran short of its charge gives way to a block that gives more, so an empty pad's trickle does not hold a body off the full pad beside it.
 */
public final class BodyCharge {
    /** Ticks between a block's looks at its body: a second. A charge not given again by then is over. */
    public static final int LOOK_TICKS = 20;

    private BodyCharge() {}

    /** What one look gave: {@code energy} to the body, for {@code fe} of the block's Forge Energy; {@code cut} when that was all it could pay for. */
    public record Given(float energy, int fe, boolean cut) {
        public static final Given NONE = new Given(0f, 0);

        Given(float energy, int fe) {
            this(energy, fe, false);
        }
    }

    /**
     * The charge a body is on now ({@link ModAttachments#BODY_CHARGE}): neither saved nor kept on death. Its own client hears only
     * {@code perSecond}, for the mark on the energy cells.
     *
     * @param perSecond the energy its block gave at the last look, a second's worth; 0 for none
     * @param from      the block, in its own coordinates (a ship's plot aboard one)
     * @param at        the game time of that look
     * @param cut       whether the block's power ran short of the charge at that look
     */
    public record Now(float perSecond, @Nullable BlockPos from, long at, boolean cut) {
        public static final Now NONE = new Now(0f, null, 0L);
        public static final StreamCodec<ByteBuf, Now> STREAM_CODEC = ByteBufCodecs.FLOAT.map(rate -> new Now(rate, null, 0L), Now::perSecond);

        Now(float perSecond, @Nullable BlockPos from, long at) {
            this(perSecond, from, at, false);
        }

        static Now of(Given given, BlockPos from, long at) {
            return new Now(given.energy(), from.immutable(), at, given.cut());
        }

        public boolean charging() {
            return perSecond > 0f;
        }

        /** Whether this charge is over by game time {@code now}: not given again within a look, or a clock that went back. */
        boolean over(long now) {
            return charging() && (now < at || now - at > LOOK_TICKS);
        }

        /** Whether {@code block}, which would give {@code energy}, may charge the body at {@code now}: nothing else does, or what does is short of power and gave less. */
        boolean open(BlockPos block, long now, float energy) {
            return !charging() || over(now) || Objects.equals(from, block) || cut && energy > perSecond;
        }
    }

    /**
     * A second's charge: what is left of {@code perSecond} after the {@code sun} energy a second the body takes from sunlight, no more than
     * its {@code room}, and no more than {@code stored} Forge Energy pays for at {@code fePerEnergy} (rounded up to a whole one; 0 is free).
     */
    static Given share(double perSecond, double sun, double room, double fePerEnergy, int stored) {
        double wanted = Math.min(perSecond - sun, room);
        if (!(wanted > 0.0)) {
            return Given.NONE;
        }
        if (fePerEnergy <= 0.0) {
            return new Given((float) wanted, 0);
        }
        // Just under a whole number of Forge Energy is that number: 1.5 x 10 must not round up to 16.
        int fe = (int) Math.min(Integer.MAX_VALUE, Math.max(1.0, Math.ceil(wanted * fePerEnergy - 1.0e-3)));
        if (fe <= stored) {
            return new Given((float) wanted, fe);
        }
        return stored <= 0 ? Given.NONE : new Given((float) (stored / fePerEnergy), stored, true);
    }

    /**
     * Charges {@code body} for a second from the block at {@code from}, which holds {@code stored} Forge Energy, and says what it gave: the
     * block pays {@link Given#fe}. Nothing for a creative or spectator player, a full body, one in sunlight as strong, or one that another
     * block charges.
     */
    public static Given give(ServerPlayer body, BlockPos from, double perSecond, double fePerEnergy, int stored) {
        long now = body.level().getGameTime();
        if (Energy.isExempt(body) || !body.isAlive()) {
            return Given.NONE;
        }
        EnergyData energy = body.getData(ModAttachments.ENERGY);
        Given given = share(perSecond, EnergyTicker.sunPerSecond(body), energy.capacity() - energy.energy(), fePerEnergy, stored);
        if (given.energy() <= 0f || !body.getData(ModAttachments.BODY_CHARGE).open(from, now, given.energy())) {
            return Given.NONE;
        }
        // Low power is lifted by the body's own tick, at the restart share, as sunlight's charge is.
        Energy.update(body, after(energy, given), false);
        body.setData(ModAttachments.BODY_CHARGE, Now.of(given, from, now));
        return given;
    }

    /** Whether {@code body} has room for a whole energy or more: what a block with no power says it can't give. A full body in the sun is only a little short. */
    public static boolean wants(LivingEntity body) {
        EnergyData energy = body instanceof ServerPlayer ? body.getData(ModAttachments.ENERGY) : parked(body);
        return body.isAlive() && energy.capacity() - energy.energy() >= 1f && !(body instanceof ServerPlayer player && Energy.isExempt(player));
    }

    /** As {@link #give}, for a parked body with nobody in it: it takes no sunlight, and has no tick of its own to lift its low power. */
    public static Given giveParked(LivingEntity body, BlockPos from, double perSecond, double fePerEnergy, int stored) {
        long now = body.level().getGameTime();
        if (!body.isAlive()) {
            return Given.NONE;
        }
        EnergyData energy = parked(body);
        Given given = share(perSecond, 0.0, energy.capacity() - energy.energy(), fePerEnergy, stored);
        if (given.energy() <= 0f || !body.getData(ModAttachments.BODY_CHARGE).open(from, now, given.energy())) {
            return Given.NONE;
        }
        body.setData(ModAttachments.ENERGY, restarted(after(energy, given), Config.ENERGY_RESTART_FRACTION.get()));
        body.setData(ModAttachments.BODY_CHARGE, Now.of(given, from, now));
        return given;
    }

    /** What a parked body holds, in the capacity its core gives it: one nobody has linked into yet still has the capacity every body starts with. */
    private static EnergyData parked(LivingEntity body) {
        return fitted(body.getData(ModAttachments.ENERGY), Bodies.stats(body).energyCapacity());
    }

    /** {@code energy} in a body that holds {@code capacity}, as {@link Bodies#apply} fits a player's: what does not fit is gone. */
    static EnergyData fitted(EnergyData energy, float capacity) {
        return energy.capacity() == capacity ? energy : new EnergyData(Math.min(energy.energy(), capacity), capacity, energy.lowPower());
    }

    private static EnergyData after(EnergyData energy, Given given) {
        return new EnergyData(Math.min(energy.capacity(), energy.energy() + given.energy()), energy.capacity(), energy.lowPower());
    }

    /** {@code energy} out of low power once it holds {@code share} of its capacity, as a body in use comes out of it. */
    static EnergyData restarted(EnergyData energy, double share) {
        return energy.lowPower() && energy.energy() >= energy.capacity() * share ? new EnergyData(energy.energy(), energy.capacity(), false) : energy;
    }

    /** Ends a charge its block no longer gives (got up, out of power, full), so the mark goes with it: each player tick. */
    static void fade(ServerPlayer body) {
        if (body.getData(ModAttachments.BODY_CHARGE).over(body.level().getGameTime())) {
            body.setData(ModAttachments.BODY_CHARGE, Now.NONE);
        }
    }
}
