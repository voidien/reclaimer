package com.voidreclaimer.client.input;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;

/**
 * What a press of the Cloud Scanner key does: it shows or hides the outlines of clouds, which only a body with a Dust Sensor sees. Without one
 * the press says so and leaves the setting as it was, so outlines never seen aren't switched off for when a sensor is fitted. Pure.
 *
 * @param on   whether the outlines are shown after the press
 * @param said the action bar's line
 */
record ScannerKey(boolean on, Component said) {
    static ScannerKey press(boolean was, boolean sensor) {
        if (!sensor) {
            return new ScannerKey(was, Component.translatable("message.void_reclaimer.sensor_missing"));
        }
        return new ScannerKey(!was, Component.translatable(was ? "message.void_reclaimer.scanner_off" : "message.void_reclaimer.scanner_on")
                .withStyle(ChatFormatting.AQUA));
    }
}
