package com.voidreclaimer.energy;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.registry.ModAttachments;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.food.FoodData;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LightLayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/**
 * Server-side energy simulation. The AI does not eat: vanilla hunger is pinned full and the HUD shows energy instead.
 *
 * <p>Above the emergency reserve energy drains slowly. Below it, idle drain stops and an always-on trickle charge
 * starts, so idling in darkness can never strand the player. Sunlight charges in proportion to effective sky light.
 * Hitting zero (only possible through active use such as thrust, from Phase 2 on) enters low power mode until energy
 * recovers to the restart threshold.
 */
@EventBusSubscriber(modid = VoidReclaimer.MOD_ID)
public final class EnergyTicker {
    private static final int PERIODIC_SYNC_TICKS = 20;

    private EnergyTicker() {}

    @SubscribeEvent
    static void onPlayerTick(PlayerTickEvent.Post event) {
        long started = com.voidreclaimer.debug.TickCost.start();
        long framed = com.voidreclaimer.debug.FrameCost.start();
        playerTick(event);
        com.voidreclaimer.debug.FrameCost.end(com.voidreclaimer.debug.FrameCost.ENERGY_TICKER_ON_CLIENT, framed);
        com.voidreclaimer.debug.TickCost.end(com.voidreclaimer.debug.TickCost.ENERGY, started);
    }

    private static void playerTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) {
            return;
        }
        pinHunger(player.getFoodData());
        BodyCharge.fade(player);
        if (Energy.isExempt(player)) {
            return;
        }

        EnergyData updated = simulate(player.getData(ModAttachments.ENERGY), bodySun(player), rules(player));
        Energy.update(player, updated, player.tickCount % PERIODIC_SYNC_TICKS == 0);
    }

    /** The rates {@code player}'s body charges and drains by, in this level's Dyson light. */
    private static EnergyRules rules(ServerPlayer player) {
        com.voidreclaimer.dyson.DysonSphereData sphere = com.voidreclaimer.dyson.DysonSphereData.of(player.level());
        return EnergyRules.forBody(com.voidreclaimer.body.Bodies.stats(player), sphere.tier(),
                sphere.lightBonus() * com.voidreclaimer.Config.DYSON_SWARM_SOLAR_BONUS.get().floatValue());
    }

    /** The energy a second {@code player}'s body takes from the sun where it is now: what a block that charges it makes up from ({@link BodyCharge}). */
    static float sunPerSecond(ServerPlayer player) {
        return bodySun(player) * rules(player).sunChargePerTick() * 20f;
    }

    /**
     * The sunlight the body charges on: {@link #sunExposure(ServerPlayer)}, looked at once a second ({@link SunLook#LOOK_TICKS}) and the
     * same answer between, as a Helper Drone and a Solar Panel read theirs. A hull that comes over shades the body within a second.
     */
    public static float bodySun(ServerPlayer player) {
        long now = player.level().getGameTime();
        SunLook last = player.getData(ModAttachments.SUN_LOOK);
        if (!last.due(now, player.level().dimension())) {
            return last.exposure();
        }
        float sun = sunExposure(player);
        player.setData(ModAttachments.SUN_LOOK, new SunLook(sun, now, player.level().dimension()));
        return sun;
    }

    /** One tick of energy simulation. */
    public static EnergyData simulate(EnergyData data, float sunExposure, EnergyRules rules) {
        float capacity = rules.capacity();
        float energy = Math.min(data.energy(), capacity);

        energy += sunExposure * rules.sunChargePerTick();
        if (energy > capacity * rules.reserveFraction()) {
            energy -= rules.idleDrainPerTick();
        } else {
            energy += rules.emergencyChargePerTick();
        }
        energy = Mth.clamp(energy, 0f, capacity);

        boolean lowPower = data.lowPower();
        if (energy <= 0f) {
            lowPower = true;
        } else if (lowPower && energy >= capacity * rules.restartFraction()) {
            lowPower = false;
        }
        return new EnergyData(energy, capacity, lowPower);
    }

    /**
     * 0..1 sunlight at the player's eyes: the sky light as every sunlit thing counts it ({@code Sunlight.litIn}: a lone block more than
     * {@code sunShadeReach} above costs nothing) minus the level's current sky darkening, over full daylight.
     * Deep space's fixed dim sun gives about 2/3 in the open; anything shaded or enclosed gets less or none, and so does a body under
     * a ship's hull, which sky light cannot see.
     */
    public static float sunExposure(ServerPlayer player) {
        return sunExposure(player, player.getEyePosition());
    }

    /** 0..1 sunlight at {@code at} for {@code looker}: anything that runs on sunlight reads the same light as the body. */
    public static float sunExposure(net.minecraft.world.entity.Entity looker, net.minecraft.world.phys.Vec3 at) {
        Level level = looker.level();
        if (!level.dimensionType().hasSkyLight()) {
            return 0f;
        }
        int effective = com.voidreclaimer.machine.Sunlight.litIn(level, BlockPos.containing(at)) - com.voidreclaimer.machine.Sunlight.skyDarken(level);
        if (effective <= 0 || com.voidreclaimer.ship.Ships.hullOverhead(level, at, looker)) {
            return 0f;
        }
        return Mth.clamp(effective / 15f, 0f, 1f);
    }

    /** Vanilla food never matters: keep it full with no saturation so health regenerates at the normal slow rate. */
    private static void pinHunger(FoodData food) {
        if (food.getFoodLevel() != 20) {
            food.setFoodLevel(20);
        }
        food.setSaturation(0f);
        food.setExhaustion(0f);
    }
}
