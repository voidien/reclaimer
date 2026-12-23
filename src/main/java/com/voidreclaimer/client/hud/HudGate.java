package com.voidreclaimer.client.hud;

import com.voidreclaimer.Config;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.api.body.HudLink;
import com.voidreclaimer.body.BodyData;
import com.voidreclaimer.body.Bodies;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import javax.annotation.Nullable;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.resources.ResourceLocation;

/**
 * The HUD waits for the HUD Link (docs/design/ui.md, "HUD Link", the owner's rule of 2026-12-14: "there is no waypoint system or not a
 * complete HUD until you can unlock this"). Until a working core of the player's body carries one ({@link HudLink#fitted}), read from the
 * body the server synced, the HUD shows only health, energy and the dust meter, the hint cards and the boot, the danger warnings and each
 * fitted sensor module's own display; every piece in {@link #WAITS}, and every line in {@link #LINES} marked as waiting, waits. The server's
 * config {@code hud.needsLink} turns the gate off: it is in the main config, which {@code ConfigSync} sends every player who does not own
 * the world, so a player's own file can't skip it.
 *
 * <p>Each piece of {@link HudPieces#ALL} is on one side: {@link #SHOWN}, {@link #WAITS} (the whole layer, cancelled by {@link HiddenLayers}
 * as a hidden one is), or {@link #PART}, a cluster some of whose lines wait ({@link #LINES}, asked by the cluster as it gathers them with
 * {@link #shows(String)}). {@code HudGateTest} holds the table. Read many times a frame, so {@link #complete()} is allocation-free: the
 * body's Link is worked out again only when the synced body changes (a docked body's would allocate).
 */
public final class HudGate {
    /** Pieces that draw without the Link: the meters, the hints and boot, the warnings and the effects, and the sensors' own displays. */
    static final Set<ResourceLocation> SHOWN = ids("dust_meter", "falling", "hint", "signal_mapper", "swarm_status", "rock_markers",
            "wreck_finder", "gravimeter", "relic_scanner", "ore_prospector", "dust_sensor", "g_force_edge", "link_static", "boot", "top_centre",
            "minecraft:player_health", "minecraft:food_level");
    /** Pieces that wait for the Link, whole. */
    static final Set<ResourceLocation> WAITS = ids("toggle_icons", "pilot", "held_down", "flight", "prograde", "drift", "lead", "docking", "planetary_grid",
            "pinned_objective", "signal_bars", "black_hole_marks", "discovery_marks", "death_marker", "way_home", "station_markers", "contacts", "radar", "pinned_blocks", "orbit_burn", "program_panels",
            "minecraft:experience_bar");
    /** Clusters some of whose lines wait ({@link #LINES}). */
    static final Set<ResourceLocation> PART = ids("bottom_left", "right_of_hotbar");

    /** The body's cluster's flight readouts: the dampener's or hover's line, the speed, the speed limit near vessels, the afterburner. */
    public static final String FLIGHT_LINES = "bottom_left/flight";
    /** The flight's line when it is a warning: no power ("THRUSTERS OFFLINE"), no thrusters, falling, falling fast or too heavy. */
    public static final String FLIGHT_WARNING = "bottom_left/flight_warning";
    /** The body's cluster's active tool line. */
    public static final String TOOL_LINE = "bottom_left/tool";
    /** The pilot's rows at a Helm, in the vessel's cluster. */
    public static final String PILOT_ROWS = "right_of_hotbar/pilot";
    /** The gravity felt (and the held down mark in its place), in the vessel's cluster. */
    public static final String GRAVITY_ROW = "right_of_hotbar/gravity";

    /**
     * Every line of a {@link #PART} piece, and of the top centre's stack, with whether it waits for the Link: true waits. A line that
     * waits asks {@link #shows(String)} where it is gathered; the rest are listed so each is decided.
     */
    static final Map<String, Boolean> LINES = lines();

    @Nullable
    private static BodyData seenBody;
    private static boolean seenFitted;
    private static boolean seenAr;

    private HudGate() {}

    private static Map<String, Boolean> lines() {
        Map<String, Boolean> lines = new LinkedHashMap<>();
        lines.put(FLIGHT_LINES, true);
        lines.put(FLIGHT_WARNING, false);
        lines.put(TOOL_LINE, true);
        lines.put("bottom_left/band_flight_warning", false);
        lines.put("bottom_left/band_tether", false);
        lines.put("bottom_left/band_black_hole", false);
        lines.put("bottom_left/band_orbital_computer", false);
        lines.put(ClosingHudLine.LINE, true);
        lines.put("bottom_left/band_g_force", false);
        lines.put(PILOT_ROWS, true);
        lines.put(GRAVITY_ROW, true);
        lines.put("right_of_hotbar/ring_stop", false);
        lines.put("right_of_hotbar/orbit_camera", false);
        lines.put("top_centre/home_unreadable", false);
        lines.put("top_centre/dust_sensor", false);
        lines.put("top_centre/ore", false);
        lines.put("top_centre/weather", false);
        return java.util.Collections.unmodifiableMap(lines);
    }

    private static Set<ResourceLocation> ids(String... names) {
        List<ResourceLocation> ids = new ArrayList<>(names.length);
        for (String name : names) {
            ids.add(name.contains(":") ? ResourceLocation.parse(name) : VoidReclaimer.id(name));
        }
        return Set.copyOf(ids);
    }

    // ---- pure ------------------------------------------------------------------------------------------------

    /** Whether the HUD is complete: the gate is off ({@code hud.needsLink} false) or the body's core carries a Link. */
    static boolean complete(boolean needsLink, boolean fitted) {
        return !needsLink || fitted;
    }

    /** Whether the piece {@code id} waits while the HUD is {@code complete} or not. Other mods' layers and vanilla's own never wait. */
    static boolean waits(ResourceLocation id, boolean complete) {
        return !complete && WAITS.contains(id);
    }

    /** Whether the line {@code line} shows while the HUD is {@code complete} or not; a line not in {@link #LINES} shows. */
    static boolean shows(String line, boolean complete) {
        return complete || !LINES.getOrDefault(line, false);
    }

    /** What {@code /vrclient hudgate} says. */
    static List<String> report(boolean needsLink, boolean fromServer, boolean fitted, boolean drawsAr) {
        List<String> out = new ArrayList<>();
        boolean complete = complete(needsLink, fitted);
        out.add("hud.needsLink: " + needsLink + (fromServer ? " (the server's)" : " (this game's file)"));
        out.add("HUD Link fitted: " + (fitted ? "yes" : "no") + "; HUD complete: " + (complete ? "yes" : "no"));
        // Whether the fitted Link draws AR (#void_reclaimer:ar_links, the HUD Link Mk II), as the synced body says: the first check when AR
        // shapes do not show (2026-12-15, hudgate-ar).
        out.add("AR drawn (#void_reclaimer:ar_links): " + (drawsAr ? "yes" : "no"));
        if (!complete) {
            out.add("Waiting pieces: " + String.join(", ", WAITS.stream().map(ResourceLocation::toString).sorted().toList()));
            out.add("Waiting lines: " + String.join(", ", LINES.entrySet().stream().filter(Map.Entry::getValue).map(Map.Entry::getKey).toList()));
        }
        return out;
    }

    // ---- in the game -----------------------------------------------------------------------------------------

    /** Whether the HUD is complete this frame: the server's {@code hud.needsLink} is off, or the local player's body carries a Link. */
    public static boolean complete() {
        return complete(Config.HUD_NEEDS_LINK.get(), fitted());
    }

    /** Whether the piece {@code id} waits for the Link this frame ({@link HiddenLayers} cancels it, the HUD screen shows it locked). */
    public static boolean waits(ResourceLocation id) {
        return WAITS.contains(id) && !complete();
    }

    /** Whether some lines of the piece {@code id} wait this frame: a {@link #PART} piece while the HUD is not complete. */
    public static boolean partWaits(ResourceLocation id) {
        return PART.contains(id) && !complete();
    }

    /** Whether the line {@code line} of a cluster shows this frame. */
    public static boolean shows(String line) {
        return !LINES.getOrDefault(line, false) || complete();
    }

    /** Whether the local player's synced body carries a Link, worked out again only when the body changes. */
    static boolean fitted() {
        return seen() && seenFitted;
    }

    /** Whether the local player's synced body carries a HUD Link that draws AR ({@link HudLink#drawsAr}), worked out with {@link #fitted}. */
    public static boolean drawsAr() {
        return seen() && seenAr;
    }

    private static boolean seen() {
        LocalPlayer player = Minecraft.getInstance().player;
        if (player == null) {
            return false;
        }
        BodyData body = Bodies.data(player);
        if (body != seenBody) {
            seenBody = body;
            seenFitted = HudLink.fitted(body);
            seenAr = HudLink.drawsAr(body);
        }
        return true;
    }

    /** {@code /vrclient hudgate}'s lines now. */
    public static List<String> report() {
        return report(Config.HUD_NEEDS_LINK.get(), com.voidreclaimer.ConfigSync.fromServer(), fitted(), drawsAr());
    }
}
