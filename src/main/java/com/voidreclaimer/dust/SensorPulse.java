package com.voidreclaimer.dust;

import com.voidreclaimer.Config;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.api.dust.DustView;
import com.voidreclaimer.energy.Energy;
import com.voidreclaimer.network.SensorEchoPayload;
import com.voidreclaimer.registry.ModAttachments;
import com.voidreclaimer.registry.ModSounds;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * The Dust Sensor pulse: a deliberate, costly ping that answers "roughly which way is the nearest cloud of the dust I
 * hold least of, or else the nearest cloud?" ({@link #scarcest}; the owner's answer of 2026-11-24, row
 * {@code n1123p-pulse-same-kind}) and nothing more. The echo returns after a delay that grows with distance, points in a direction blurred by an error
 * that grows with distance, and only says how strong it was. Finding the cloud is up to the player (pulse again,
 * triangulate, then follow the hum).
 */
@EventBusSubscriber(modid = VoidReclaimer.MOD_ID)
public final class SensorPulse {
    private static final double MIN_ERROR_DEGREES = 6.0;
    private static final double MAX_EXTRA_ERROR_DEGREES = 24.0;
    private static final int MIN_DELAY_TICKS = 20;
    private static final double BLOCKS_PER_DELAY_TICK = 40.0;
    /** Two amounts of dust this close count as the same: the reserve is shown in tenths. */
    private static final float SAME_AMOUNT = 0.05f;

    private SensorPulse() {}

    public enum Strength {
        NONE, FAINT, MODERATE, STRONG;

        /** A cloud under this fraction of the pulse's range answers STRONG. */
        private static final double STRONG_UNDER = 0.25;
        /** A cloud under this fraction answers MODERATE, and one beyond it FAINT. */
        private static final double MODERATE_UNDER = 0.6;

        static Strength forDistance(double distance, double range) {
            double fraction = distance / range;
            if (fraction < STRONG_UNDER) {
                return STRONG;
            }
            return fraction < MODERATE_UNDER ? MODERATE : FAINT;
        }

        /** The farthest a cloud can be and still answer with this strength, for a pulse of {@code range} blocks (none answers nothing: 0). */
        public double farthest(double range) {
            return switch (this) {
                case NONE -> 0.0;
                case STRONG -> STRONG_UNDER * range;
                case MODERATE -> MODERATE_UNDER * range;
                case FAINT -> range;
            };
        }
    }

    /**
     * An echo: a blurred unit direction (zero for NONE), its strength, its travel time, and the kind of dust of the cloud it came
     * from (none for NONE), which the HUD shows as the colour of the echo's mark (the owner's answer of 2026-11-24, row
     * {@code n1123p-pulse-same-kind}): the kind is seen before the flight, the place is still rough.
     */
    public record Echo(Vec3 direction, Strength strength, int delayTicks, Optional<ResourceLocation> kind) {}

    /** Result of a pulse request. */
    public enum Result { SENT, NO_SENSOR, COOLING_DOWN, LOW_POWER }

    /** Handles a pulse request from a player. */
    public static Result pulse(ServerPlayer player) {
        if (!DustSensor.has(player)) {
            return reply(player, Result.NO_SENSOR, "message.void_reclaimer.sensor_missing");
        }
        SensorState state = player.getData(ModAttachments.SENSOR_STATE);
        long now = player.level().getGameTime();
        if (now < state.nextPulseTick) {
            return reply(player, Result.COOLING_DOWN, "message.void_reclaimer.sensor_cooldown");
        }
        if (!Energy.canPowerSystems(player)) {
            return reply(player, Result.LOW_POWER, "message.void_reclaimer.sensor_low_power");
        }
        Energy.consume(player, Config.PULSE_ENERGY_COST.get().floatValue());
        state.nextPulseTick = now + Config.PULSE_COOLDOWN_SECONDS.get() * 20L;
        player.level().playSound(null, player.getX(), player.getY(), player.getZ(), ModSounds.SENSOR_PULSE.get(), SoundSource.PLAYERS, 1f, 1f);

        DustField field = DustField.of(player.level());
        double range = Config.PULSE_RANGE.get();
        Echo echo = field == null
                ? new Echo(Vec3.ZERO, Strength.NONE, delayFor(range), Optional.empty())
                : computeEcho(field, player.getEyePosition(), range, player.getRandom(),
                        scarcest(player.getData(ModAttachments.DUST), DustKinds.all(player.level().registryAccess())));
        state.pendingEcho = echo;
        state.echoDueTick = now + echo.delayTicks();
        return Result.SENT;
    }

    /**
     * The kinds a reserve holds least of, among the kinds clouds are made of: what a pulse looks for first. Several when they tie (a
     * new body holds none of two kinds), every kind when the reserve is even, none when no kind is in a cloud.
     */
    public static Set<ResourceLocation> scarcest(DustView held, List<DustKinds.Entry> kinds) {
        float least = Float.MAX_VALUE;
        for (DustKinds.Entry entry : kinds) {
            if (entry.kind().cloudWeight() > 0) {
                least = Math.min(least, held.get(entry.id()));
            }
        }
        Set<ResourceLocation> scarcest = new HashSet<>();
        for (DustKinds.Entry entry : kinds) {
            if (entry.kind().cloudWeight() > 0 && held.get(entry.id()) <= least + SAME_AMOUNT) {
                scarcest.add(entry.id());
            }
        }
        return scarcest;
    }

    /** The echo of the nearest cloud of any kind. */
    public static Echo computeEcho(DustField field, Vec3 origin, double range, RandomSource random) {
        return computeEcho(field, origin, range, random, Set.of());
    }

    /**
     * Pure echo computation, used by the pulse and by tests: the nearest cloud of a kind in {@code wanted} within {@code range}, else
     * the nearest cloud of any kind.
     */
    public static Echo computeEcho(DustField field, Vec3 origin, double range, RandomSource random, Set<ResourceLocation> wanted) {
        // Found in the field's own space, pointed at where it is seen: near a black hole they differ (DustBend).
        Optional<DustField.Sighting> target = wanted.isEmpty()
                ? Optional.empty()
                : field.sight(origin, range, true, cloud -> wanted.contains(cloud.kind()));
        if (target.isEmpty()) {
            target = field.sight(origin, range, true);
        }
        if (target.isEmpty()) {
            return new Echo(Vec3.ZERO, Strength.NONE, delayFor(range), Optional.empty());
        }
        double distance = target.get().distance();
        Vec3 exact = target.get().centre().subtract(origin).normalize();
        double maxError = Math.toRadians(MIN_ERROR_DEGREES + MAX_EXTRA_ERROR_DEGREES * Mth.clamp(distance / range, 0.0, 1.0));
        return new Echo(blur(exact, maxError, random), Strength.forDistance(distance, range), delayFor(distance), Optional.of(target.get().cloud().kind()));
    }

    /** Rotates {@code direction} by a random angle up to {@code maxError} radians around a random perpendicular axis. */
    static Vec3 blur(Vec3 direction, double maxError, RandomSource random) {
        Vector3f dir = direction.toVector3f();
        Vector3f helper = Math.abs(dir.y) < 0.9f ? new Vector3f(0, 1, 0) : new Vector3f(1, 0, 0);
        Vector3f axis = new Vector3f(dir).cross(helper).normalize();
        axis.rotateAxis((float) (random.nextDouble() * Math.PI * 2), dir.x, dir.y, dir.z);
        float angle = (float) (random.nextDouble() * maxError);
        Vector3f blurred = new Vector3f(dir).rotate(new Quaternionf().rotationAxis(angle, axis));
        return new Vec3(blurred).normalize();
    }

    static int delayFor(double distance) {
        return MIN_DELAY_TICKS + (int) (distance / BLOCKS_PER_DELAY_TICK);
    }

    /** Delivers echoes when they arrive. */
    @SubscribeEvent
    static void onPlayerTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) {
            return;
        }
        SensorState state = player.getData(ModAttachments.SENSOR_STATE);
        if (state.pendingEcho != null && player.level().getGameTime() >= state.echoDueTick) {
            Echo echo = state.pendingEcho;
            state.pendingEcho = null;
            PacketDistributor.sendToPlayer(player, new SensorEchoPayload(echo.direction(), echo.strength(), echo.kind()));
        }
    }

    private static Result reply(ServerPlayer player, Result result, String key) {
        player.displayClientMessage(Component.translatable(key).withStyle(ChatFormatting.GRAY), true);
        return result;
    }
}
