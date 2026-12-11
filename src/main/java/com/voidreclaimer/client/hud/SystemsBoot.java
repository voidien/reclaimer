package com.voidreclaimer.client.hud;

import com.voidreclaimer.api.body.SystemKind;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;
import javax.annotation.Nullable;
import net.minecraft.resources.ResourceLocation;

/**
 * The HUD's "systems online" boot (docs/design/ui.md, "Systems online"): when it plays, and how it looks at each moment of its second.
 * Pure, for the tests; {@link BootLayer} watches the body and draws it.
 */
public final class SystemsBoot {
    /** How long the boot lasts, in ticks: a second. */
    public static final int TICKS = 20;
    /** The share of the boot the scan line takes to cross the screen. */
    static final double SWEEP = 0.5;
    /** The share at each end over which the text fades in or out. */
    static final double FADE = 0.25;
    /** While the scan line runs, the text blinks this many ticks on, then as many off. */
    static final int BLINK_HALF = 2;

    private SystemsBoot() {}

    /**
     * What to boot for when the server's log of systems online ({@code body/OnlineSystems}, first time ever) grew from {@code before}
     * entries to {@code log}, so the boot and the Journal's row match one for one (i005): a frame among the new entries wins, since a new
     * frame brings its own parts; else the newest. Null when the log did not grow, and at the first look ({@code before} below 0: the
     * player has only just joined or come back), when the whole log arrives at once.
     */
    @Nullable
    public static <E> E grown(int before, List<E> log, Predicate<E> isFrame) {
        if (before < 0 || log.size() <= before) {
            return null;
        }
        E newest = null;
        for (int i = before; i < log.size(); i++) {
            E entry = log.get(i);
            if (isFrame.test(entry) || newest == null || !isFrame.test(newest)) {
                newest = entry;
            }
        }
        return newest;
    }

    /**
     * Whether the body has just docked into a frame, which boots as a frame does ("Mech frame online", the Modular Body page, rows
     * {@code n1119k-body-*}): it holds a docked body now and did not at the last look. Nothing at the first look ({@code before} null), when a
     * player joins or comes back already docked. Each dock boots; only a frame's first time ever is a Journal row.
     */
    public static boolean docked(@Nullable Boolean before, boolean now) {
        return before != null && !before && now;
    }

    /** The text of a frame's Journal row when it has no line of its own. */
    public static final String FRAME_LOG = "hud.void_reclaimer.boot.log.frame";

    /**
     * The lang key of the AI's own line about the thing named by {@code descriptionId} coming online, kept as a row in the Codex's Journal:
     * the item's description id (or a size class's name key, {@link #frameId}) and {@code .online}. A pack or an addon gives its sensor or
     * frame a line by adding that key.
     */
    public static String onlineKey(String descriptionId) {
        return descriptionId + ".online";
    }

    /** The name key a size class's line hangs from: {@code body.<namespace>.size.<path>}. */
    public static String frameId(ResourceLocation size) {
        return "body." + size.getNamespace() + ".size." + size.getPath();
    }

    /**
     * The lang key of the Journal row's text for a system that came online, named by {@code descriptionId}: its own line, else for a frame
     * the frame line; null for a sensor with none, such as an addon's, which gets no row.
     */
    @Nullable
    public static String rowKey(SystemKind kind, String descriptionId, Predicate<String> exists) {
        return logKey(onlineKey(descriptionId), kind == SystemKind.FRAME ? FRAME_LOG : null, exists);
    }

    /**
     * The keys our own lines name, by line (the owner's answer of 2026-11-07: name the keys in our own lines): key mappings by name, given to
     * the line in this order as keybind arguments, so it names each key as the player has it bound. A pack's or an addon's line has none
     * here, since nothing could pass it a key, and names none.
     */
    private static final Map<String, List<String>> KEYS = Map.of(
            "item.void_reclaimer.dust_sensor.online", List.of("key.void_reclaimer.sensor_pulse"),
            "item.void_reclaimer.signal_mapper.online", List.of("key.void_reclaimer.signal_map"),
            "item.void_reclaimer.ore_prospector.online", List.of("key.void_reclaimer.prospector_ore"),
            "item.void_reclaimer.minds_eye.online", List.of("key.void_reclaimer.prospector_ore"),
            "item.void_reclaimer.relic_scanner.online", List.of("key.void_reclaimer.relic_scan"));

    /** The key mappings the line {@code lineKey} names, in its placeholders' order; none for a line not ours or naming no key. */
    public static List<String> keys(String lineKey) {
        return KEYS.getOrDefault(lineKey, List.of());
    }

    /** The line the AI keeps: its own when the language has it, else {@code fallback}, which is null when there is none and so no line. */
    @Nullable
    public static String logKey(String own, @Nullable String fallback, Predicate<String> exists) {
        return exists.test(own) ? own : fallback;
    }

    /** How the boot looks: where the scan line is, as a share of the screen's height down (-1 when there is none), and the text's alpha (0 to 1). */
    public record Look(double scan, double text) {}

    /**
     * The boot {@code t} of the way through (0 to 1), {@code tick} ticks in. A scan line crosses the screen top to bottom over the first half
     * while the text blinks, then the text holds and fades out. With flashing reduced there is no line and no blink: the text fades in and out.
     */
    public static Look at(double t, boolean reduceFlashing, int tick) {
        double fadeOut = Math.max(0.0, Math.min(1.0, (1.0 - t) / FADE));
        if (reduceFlashing) {
            return new Look(-1, Math.min(Math.max(0.0, Math.min(1.0, t / FADE)), fadeOut));
        }
        if (t < SWEEP) {
            return new Look(Math.max(0.0, t) / SWEEP, Flashing.shown(false, tick, BLINK_HALF) ? 1.0 : 0.0);
        }
        return new Look(-1, fadeOut);
    }

    /**
     * How lit a HUD cluster's edge is during the boot (the UI redo, the 12-02 audit's "the boot visibly turns on the new cluster"), 0 to 1,
     * for a cluster whose top is {@code top} of the way down the screen, at {@code look}: off until the scan line reaches the cluster's top,
     * then on while the line runs on below it; after the sweep, and with flashing reduced (no line), it fades with the text.
     */
    public static double clusterLight(Look look, double top) {
        if (look.scan() >= 0) {
            return look.scan() >= top ? 1.0 : 0.0;
        }
        return look.text();
    }
}
