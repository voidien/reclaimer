package com.voidreclaimer.client.hud;

import com.voidreclaimer.VoidReclaimer;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.resources.ResourceLocation;

/**
 * The HUD's pieces as the HUD screen lists them (docs/design/ui.md, "HUD screen", row {@code n1202k-ui-hud-editor}): each layer of ours
 * that {@code hud.hiddenLayers} can hide, by where it sits on the screen (the bottom left, the bottom right, the middle (the flight layer: a big body's nose marker, the speed
 * lines being the bottom left's; the centre notification slot, a walking Mech's fall warning), the top, the
 * marks in the world, the effects over everything), and the health bar, the energy cells and the capacity bar, which take vanilla's
 * {@code minecraft:player_health}, {@code minecraft:food_level} and {@code minecraft:experience_bar} slots and hide by those. A new layer goes here as well as in the
 * option's comment; {@code HudPiecesTest} checks the two name the same. Pure, so the toggle is tested without a game.
 */
public final class HudPieces {
    /** Our pieces, by their bare names, in the screen's order. */
    static final List<String> OURS = List.of(
            "bottom_left", "dust_meter", "toggle_icons",
            "right_of_hotbar", "radar", "pilot", "held_down",
            "flight", "falling", "prograde", "drift", "lead", "docking", "planetary_grid",
            "top_centre", "pinned_objective", "hint", "signal_bars", "signal_mapper", "swarm_status",
            "rock_markers", "wreck_finder", "black_hole_marks", "discovery_marks", "gravimeter", "relic_scanner", "ore_prospector", "death_marker", "way_home",
            "station_markers", "contacts", "pinned_blocks", "dust_sensor", "orbit_burn", "program_panels",
            "g_force_edge", "link_static", "boot");
    /** Vanilla's slots that our health bar, energy cells and capacity bar draw in, listed after the bottom left's pieces. */
    static final List<ResourceLocation> VANILLA_SLOTS = List.of(
            ResourceLocation.withDefaultNamespace("player_health"), ResourceLocation.withDefaultNamespace("food_level"),
            ResourceLocation.withDefaultNamespace("experience_bar"));
    /** Where the vanilla slots go in the list: after the bottom left's three. */
    private static final int VANILLA_AT = 3;
    public static final List<ResourceLocation> ALL = all();

    private HudPieces() {}

    private static List<ResourceLocation> all() {
        List<ResourceLocation> all = new ArrayList<>();
        for (String name : OURS) {
            all.add(VoidReclaimer.id(name));
        }
        all.addAll(VANILLA_AT, VANILLA_SLOTS);
        return List.copyOf(all);
    }

    /** The piece's name's lang key: {@code hud.void_reclaimer.layer.<path>}, a vanilla slot's path being ours to name. */
    public static String nameKey(ResourceLocation id) {
        return "hud.void_reclaimer.layer." + id.getPath();
    }

    /** Whether {@code hidden} (the option's list as written) hides {@code id}, by its bare name or its full id. */
    public static boolean listed(List<? extends String> hidden, ResourceLocation id) {
        return HiddenLayers.parse(hidden).contains(id);
    }

    /**
     * The option's list with {@code id} shown again if it was listed (every way of writing it taken out) or hidden if it was not (added at
     * the end, by its bare name if it is ours). The rest stay as written, in their order, other mods' ids and names that are no id included.
     */
    public static List<String> toggled(List<? extends String> hidden, ResourceLocation id) {
        List<String> next = new ArrayList<>();
        boolean was = false;
        for (String name : hidden) {
            if (HiddenLayers.parse(List.of(name)).contains(id)) {
                was = true;
            } else {
                next.add(name);
            }
        }
        if (!was) {
            next.add(id.getNamespace().equals(VoidReclaimer.MOD_ID) ? id.getPath() : id.toString());
        }
        return List.copyOf(next);
    }
}
