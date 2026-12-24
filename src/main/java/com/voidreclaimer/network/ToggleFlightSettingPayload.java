package com.voidreclaimer.network;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.flight.FlightSettings;
import com.voidreclaimer.registry.ModAttachments;
import io.netty.buffer.ByteBuf;
import java.util.function.IntFunction;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.ByIdMap;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** Client to server: flip one flight toggle. The server owns the settings and syncs them back. */
public record ToggleFlightSettingPayload(Setting setting) implements CustomPacketPayload {
    public static final Type<ToggleFlightSettingPayload> TYPE = new Type<>(VoidReclaimer.id("toggle_flight_setting"));
    public static final StreamCodec<ByteBuf, ToggleFlightSettingPayload> STREAM_CODEC =
            Setting.STREAM_CODEC.map(ToggleFlightSettingPayload::new, ToggleFlightSettingPayload::setting);

    public enum Setting {
        DAMPENER,
        CREATIVE_THRUSTERS,
        RCS_LOCK,
        AIM_STEERING,
        /** Not the player's own: the parking hold of the Helm they fly by ({@code HelmBlockEntity.togglePark}). */
        PARKING_HOLD,
        /** Not the player's own either: the speed match of the Helm they fly by ({@code HelmBlockEntity.toggleMatch}). */
        MATCH_SPEED,
        /** Every body switches its thrusters off or on ({@code FlightSettings.thrustersOff}; the owner's answer of 2026-11-11, {@code ThrusterFlight.hasSwitch}). */
        THRUSTERS,
        /** Not the player's own: every Mag Clamp aboard the vessel they fly ({@code ship/MagClamps.toggleAtHelm}). */
        MAG_CLAMPS;

        /** Whether in a vessel's chair it is the vessel's flight it changes: only whoever flies may. */
        boolean ofAVessel() {
            return this != CREATIVE_THRUSTERS && this != THRUSTERS;
        }

        private static final IntFunction<Setting> BY_ID = ByIdMap.continuous(Enum::ordinal, values(), ByIdMap.OutOfBoundsStrategy.ZERO);
        static final StreamCodec<ByteBuf, Setting> STREAM_CODEC = ByteBufCodecs.idMapper(BY_ID, Enum::ordinal);
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    /** Runs on the server thread. */
    static void handle(ToggleFlightSettingPayload payload, IPayloadContext context) {
        if (context.player() instanceof ServerPlayer player) {
            toggle(player, payload);
        }
    }

    /** Toggles {@code payload}'s setting for {@code player}, as its key did. */
    public static void toggle(ServerPlayer player, ToggleFlightSettingPayload payload) {
        if (payload.setting().ofAVessel() && com.voidreclaimer.ship.CrewControls.refuses(player)) {
            com.voidreclaimer.ship.CrewControls.tellRefused(player);
            return;
        }
        if (payload.setting() == Setting.PARKING_HOLD) {
            com.voidreclaimer.ship.HelmBlockEntity helm = com.voidreclaimer.ship.HelmBlockEntity.togglePark(player);
            if (helm != null) {
                player.displayClientMessage(Component.translatable(helm.parked()
                        ? "message.void_reclaimer.parking_hold_on" : "message.void_reclaimer.parking_hold_off").withStyle(ChatFormatting.AQUA), true);
            }
            return;
        }
        if (payload.setting() == Setting.MAG_CLAMPS) {
            com.voidreclaimer.ship.MagClamps.Toggled toggled = com.voidreclaimer.ship.MagClamps.toggleAtHelm(player);
            if (toggled != null) {
                Component said = toggled.clamps() == 0 ? Component.translatable("message.void_reclaimer.mag_clamps_none")
                        : toggled.on() ? Component.translatable("message.void_reclaimer.mag_clamps_on", toggled.clamps())
                        : toggled.keptOn() > 0 ? Component.translatable("message.void_reclaimer.mag_clamps_off_redstone", toggled.clamps(), toggled.keptOn())
                        : Component.translatable("message.void_reclaimer.mag_clamps_off", toggled.clamps());
                player.displayClientMessage(said.copy().withStyle(ChatFormatting.AQUA), true);
            }
            return;
        }
        if (payload.setting() == Setting.MATCH_SPEED) {
            com.voidreclaimer.ship.HelmBlockEntity.Match match = com.voidreclaimer.ship.HelmBlockEntity.toggleMatch(player);
            if (match != null) {
                Component said = !match.found() ? Component.translatable("message.void_reclaimer.match_speed_none", Math.round(com.voidreclaimer.Config.HELM_MATCH_RANGE.get()))
                        : match.vessel() == null ? Component.translatable("message.void_reclaimer.match_speed_off")
                        : match.vessel().getName() == null || match.vessel().getName().isBlank() ? Component.translatable("message.void_reclaimer.match_speed_unnamed")
                        : Component.translatable("message.void_reclaimer.match_speed_on", match.vessel().getName());
                player.displayClientMessage(said.copy().withStyle(ChatFormatting.AQUA), true);
            }
            return;
        }
        FlightSettings settings = player.getData(ModAttachments.FLIGHT_SETTINGS);
        switch (payload.setting()) {
            case DAMPENER -> {
                settings = settings.withDampener(!settings.dampener());
                player.displayClientMessage(Component.translatable(settings.dampener()
                        ? "message.void_reclaimer.dampener_on" : "message.void_reclaimer.dampener_off").withStyle(ChatFormatting.AQUA), true);
            }
            case RCS_LOCK -> {
                settings = settings.withRcsLock(!settings.rcsLock());
                player.displayClientMessage(Component.translatable(settings.rcsLock()
                        ? "message.void_reclaimer.rcs_lock_on" : "message.void_reclaimer.rcs_lock_off").withStyle(ChatFormatting.AQUA), true);
            }
            case PARKING_HOLD, MATCH_SPEED, MAG_CLAMPS -> { }
            case THRUSTERS -> {
                settings = settings.withThrustersOff(!settings.thrustersOff());
                // A body with no legs doesn't walk or jump: it is told what it does do.
                String off = com.voidreclaimer.body.Bodies.walks(player) ? "message.void_reclaimer.thrusters_off" : "message.void_reclaimer.thrusters_off.adrift";
                player.displayClientMessage(Component.translatable(settings.thrustersOff() ? off : "message.void_reclaimer.thrusters_on")
                        .withStyle(ChatFormatting.AQUA), true);
            }
            case AIM_STEERING -> {
                settings = settings.withAimSteering(!settings.aimSteering());
                player.displayClientMessage(Component.translatable(settings.aimSteering()
                        ? "message.void_reclaimer.aim_steering" : "message.void_reclaimer.mouse_steering"), true);
            }
            case CREATIVE_THRUSTERS -> {
                if (!player.isCreative()) {
                    player.displayClientMessage(Component.translatable("message.void_reclaimer.creative_only"), true);
                    return;
                }
                settings = settings.withCreativeThrusters(!settings.creativeThrusters());
                if (settings.creativeThrusters() && player.getAbilities().flying) {
                    player.getAbilities().flying = false;
                    player.onUpdateAbilities();
                }
                player.displayClientMessage(Component.translatable(settings.creativeThrusters()
                        ? "message.void_reclaimer.creative_thrusters_on" : "message.void_reclaimer.creative_thrusters_off").withStyle(ChatFormatting.AQUA), true);
            }
        }
        player.setData(ModAttachments.FLIGHT_SETTINGS, settings);
    }
}
