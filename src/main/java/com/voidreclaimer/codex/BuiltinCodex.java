package com.voidreclaimer.codex;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.api.VoidReclaimerRegistries;
import com.voidreclaimer.api.codex.CodexCategory;
import com.voidreclaimer.api.codex.CodexEntry;
import com.voidreclaimer.api.milestone.Milestone;
import com.voidreclaimer.replicator.Milestones;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;

/**
 * The mod's own Codex pages, written by datagen to {@code data/void_reclaimer/void_reclaimer/codex/}, each opening at the milestone that
 * opens its system (docs/progression.md, "The order of play"). A text that names a key gives it as a keybind component, so the page names
 * the key as the player has it bound (docs/design/ui.md, "Keys in text"); {@code keys} lists only our own mappings, as vanilla's names
 * ("Jump") read wrong in space. Each page sits under one of the built-in {@link #CATEGORIES} (the owner's answer of 2026-11-07, "Add
 * categories"), written to {@code data/void_reclaimer/void_reclaimer/codex_category/}.
 */
public final class BuiltinCodex {
    public static final ResourceKey<CodexEntry> FLIGHT = key("flight");
    public static final ResourceKey<CodexEntry> ENERGY = key("energy");
    public static final ResourceKey<CodexEntry> DUST = key("dust");
    public static final ResourceKey<CodexEntry> DUST_SENSOR = key("dust_sensor");
    public static final ResourceKey<CodexEntry> REPLICATOR = key("replicator");
    /** The AI core glyph, a GUI sprite: the Replicator's own mark, on its Codex page and its JEI category. */
    public static final ResourceLocation AI_CORE = VoidReclaimer.id("icon/ai_core");
    public static final ResourceKey<CodexEntry> BODY = key("body");
    public static final ResourceKey<CodexEntry> TOOLS = key("tools");
    public static final ResourceKey<CodexEntry> BACKUP_CORE = key("backup_core");
    public static final ResourceKey<CodexEntry> TETHER = key("tether");
    public static final ResourceKey<CodexEntry> MACHINES = key("machines");
    /** Rock and ore: what a rock holds and what takes it, opened by the Mech (the owner's answer of 2026-11-24, n1124c-no-word-of-rocks). */
    public static final ResourceKey<CodexEntry> ROCK = key("rock");
    /** How blocks become a flying vessel, step by step, over the Helm's own page (first-vessel-words, 2026-12-22). */
    public static final ResourceKey<CodexEntry> FIRST_VESSEL = key("first_vessel");
    public static final ResourceKey<CodexEntry> HELM = key("helm");
    public static final ResourceKey<CodexEntry> EARTH = key("earth");
    /** The Discoveries pages (discovery-log), each shown once the player has found that kind of discovery. */
    public static final ResourceKey<CodexEntry> COMET = key("comet");
    public static final ResourceKey<CodexEntry> ROGUE_WRECK = key("rogue_wreck");
    public static final ResourceKey<CodexEntry> ROCK_SHOWER = key("rock_shower");
    public static final ResourceKey<CodexEntry> CLOUD_BLOOM = key("cloud_bloom");
    public static final ResourceKey<CodexEntry> WRECK_SURFACING = key("wreck_surfacing");

    /** What the AI is and how it gets about: flight, energy, dust and the sensor. */
    public static final ResourceKey<CodexCategory> BASICS = category("basics");
    /** What the AI makes things with: the Replicator, tools and machines. */
    public static final ResourceKey<CodexCategory> MAKING = category("making");
    /** The AI's body and what keeps it going: the body, Backup Cores and the tether. */
    public static final ResourceKey<CodexCategory> SELF = category("self");
    /** Ships built from blocks, and their Helm. */
    public static final ResourceKey<CodexCategory> VESSELS = category("vessels");
    /** Earth and its restoration. */
    public static final ResourceKey<CodexCategory> RESTORATION = category("restoration");
    /** What the AI has found out there: comets, rogue wrecks and the other kinds of discovery. */
    public static final ResourceKey<CodexCategory> DISCOVERIES = category("discoveries");

    /** The built-in categories, ten apart so a pack can put its own between them. */
    public static final Map<ResourceKey<CodexCategory>, CodexCategory> CATEGORIES = Map.of(
            BASICS, new CodexCategory(0, Optional.empty()),
            MAKING, new CodexCategory(10, Optional.empty()),
            SELF, new CodexCategory(20, Optional.empty()),
            VESSELS, new CodexCategory(30, Optional.empty()),
            RESTORATION, new CodexCategory(40, Optional.empty()),
            DISCOVERIES, new CodexCategory(50, Optional.empty()));

    private static final String[] MOVE = {"key.forward", "key.left", "key.back", "key.right", "key.jump", "key.sneak"};

    public static final Map<ResourceKey<CodexEntry>, CodexEntry> ALL = all();

    private BuiltinCodex() {}

    private static Map<ResourceKey<CodexEntry>, CodexEntry> all() {
        Map<ResourceKey<CodexEntry>, CodexEntry> map = new LinkedHashMap<>();
        map.put(FLIGHT, entry(FLIGHT, BASICS, Milestones.AWAKENING, 0, "thruster_mk1", List.of("key.void_reclaimer.toggle_dampener",
                "key.void_reclaimer.fly_roll_left", "key.void_reclaimer.fly_roll_right", "key.void_reclaimer.inventory",
                "key.void_reclaimer.fly_free_look", "key.void_reclaimer.orbit_camera", "key.void_reclaimer.toggle_speed_limit"), null, "thruster_mk1", with(MOVE, "key.void_reclaimer.toggle_dampener",
                "key.void_reclaimer.fly_roll_left", "key.void_reclaimer.fly_roll_right")));
        map.put(ENERGY, entry(ENERGY, BASICS, Milestones.AWAKENING, 10, "solar_core_mk1", List.of(), null, "solar_core_mk1"));
        // Dust has no recipe of its own; its Uses button shows what grains become (the owner's answer of 2026-11-07: Uses as its own field).
        map.put(DUST, withUses(entry(DUST, BASICS, Milestones.AWAKENING, 20, "metallic_grains", List.of(), null, null), "metallic_grains"));
        map.put(DUST_SENSOR, entry(DUST_SENSOR, BASICS, Milestones.AWAKENING, 30, "dust_sensor", List.of("key.void_reclaimer.sensor_pulse", "key.void_reclaimer.cloud_scanner"), null,
                "dust_sensor", "key.void_reclaimer.sensor_pulse", "key.void_reclaimer.cloud_scanner"));
        // The Replicator is built into the AI and has no item, so its page draws the AI core glyph (the owner's answer of 2026-11-07).
        // K, the terminal, opens these screens on their last tab; the Codex and Control tabs' keys are listed here too (the UI redo,
        // n1202k-ui-terminal-key; control-tab-key).
        map.put(REPLICATOR, withSprite(entry(REPLICATOR, MAKING, Milestones.AWAKENING, 40, null, List.of("key.void_reclaimer.replicator",
                "key.void_reclaimer.terminal", "key.void_reclaimer.codex_tab", "key.void_reclaimer.control_tab"), null,
                null, "key.void_reclaimer.replicator"), AI_CORE));
        // The assembly key is unbound by default (the Body tab has a button), so the text names the tab and the list shows the key.
        map.put(BODY, entry(BODY, SELF, Milestones.AWAKENING, 50, "drone_hull", List.of("key.void_reclaimer.body_tab", "key.void_reclaimer.assembly",
                "key.void_reclaimer.separate"), null, null, "key.use", "key.void_reclaimer.separate"));
        map.put(TOOLS, entry(TOOLS, MAKING, Milestones.FIRST_DUST, 60, "mechanical_drill", List.of("key.void_reclaimer.module_wheel"), null,
                "mechanical_drill", "key.void_reclaimer.module_wheel"));
        map.put(BACKUP_CORE, entry(BACKUP_CORE, SELF, Milestones.FIRST_DUST, 70, "backup_core", List.of(), "backup_core", "backup_core"));
        map.put(TETHER, entry(TETHER, SELF, Milestones.FIRST_STRUCTURE, 80, "tether_anchor", List.of("key.void_reclaimer.recall"), null,
                "tether_anchor", "key.void_reclaimer.recall"));
        map.put(MACHINES, entry(MACHINES, MAKING, Milestones.DIVERSIFIED, 90, "electrolyzer", List.of(), "electrolyzer", "electrolyzer"));
        // After the Mech nothing said that the way on is a rock: the Starship items are pressed, the press is andesite and iron, both are in rock.
        map.put(ROCK, entry(ROCK, MAKING, Milestones.EXPANSION, 100, "asteroid_metallic", List.of(), null, "matter_harvester"));
        // Its scene and recipe are the Station Anchor's: the one way to join a hull with nothing a player in deep space can't make.
        map.put(FIRST_VESSEL, entry(FIRST_VESSEL, VESSELS, Milestones.STARSHIP, 105, "ion_thruster", List.of(), "station_anchor", "station_anchor",
                com.voidreclaimer.blueprint.PackSchematics.AIM_KEY));
        map.put(HELM, entry(HELM, VESSELS, Milestones.STARSHIP, 110, "helm", List.of("key.void_reclaimer.toggle_rcs_lock", "key.void_reclaimer.toggle_parking_hold", "key.void_reclaimer.toggle_match_speed",
                "key.void_reclaimer.toggle_aim_steering", "key.void_reclaimer.free_look", "key.void_reclaimer.leave_seat"), "helm", "helm",
                with(MOVE, "key.void_reclaimer.roll_left", "key.void_reclaimer.roll_right", "key.void_reclaimer.leave_seat",
                        "key.void_reclaimer.free_look")));
        map.put(EARTH, entry(EARTH, RESTORATION, Milestones.EARTHFALL, 120, "portal_frame", List.of(), "terraforming_spire", "terraforming_spire"));
        // The discovery log: each page opens once its kind has been found (discovery-log); no keys, Ponder or recipes.
        map.put(COMET, entry(COMET, DISCOVERIES, Milestones.FOUND_COMET, 130, "asteroid_packed_ice", List.of(), null, null));
        map.put(ROGUE_WRECK, entry(ROGUE_WRECK, DISCOVERIES, Milestones.FOUND_ROGUE_WRECK, 140, "relic_hull", List.of(), null, null));
        map.put(ROCK_SHOWER, entry(ROCK_SHOWER, DISCOVERIES, Milestones.FOUND_ROCK_SHOWER, 150, "asteroid_iron_ore", List.of(), null, null));
        map.put(CLOUD_BLOOM, entry(CLOUD_BLOOM, DISCOVERIES, Milestones.FOUND_CLOUD_BLOOM, 160, "metallic_grains", List.of(), null, null));
        map.put(WRECK_SURFACING, entry(WRECK_SURFACING, DISCOVERIES, Milestones.FOUND_WRECK_SURFACING, 170, "relic_scrap", List.of(), null, null));
        return map;
    }

    private static CodexEntry withSprite(CodexEntry page, ResourceLocation sprite) {
        return new CodexEntry(page.after(), page.order(), page.icon(), page.keys(), page.ponder(), page.recipes(), page.title(), page.text(),
                page.category(), Optional.of(sprite), page.uses());
    }

    private static CodexEntry withUses(CodexEntry page, String uses) {
        return new CodexEntry(page.after(), page.order(), page.icon(), page.keys(), page.ponder(), page.recipes(), page.title(), page.text(),
                page.category(), page.sprite(), id(uses));
    }

    private static String[] with(String[] first, String... more) {
        String[] all = Arrays.copyOf(first, first.length + more.length);
        System.arraycopy(more, 0, all, first.length, more.length);
        return all;
    }

    /**
     * A page opening at {@code after}, its text the lang line with {@code textKeys}, in order, as the placeholders' keybind arguments
     * (none: the default text); a {@code key.keyboard.} name is a key no mapping holds and stays that key. Item names are ours.
     */
    private static CodexEntry entry(ResourceKey<CodexEntry> entry, ResourceKey<CodexCategory> category, ResourceKey<Milestone> after, int order,
                                    String icon, List<String> keys, String ponder, String recipes, String... textKeys) {
        Optional<Component> text = textKeys.length == 0 ? Optional.empty() : Optional.of(Component.translatable(
                CodexEntry.key(entry.location(), ".text"), Arrays.stream(textKeys)
                        .map(name -> name.startsWith("key.keyboard.") ? Component.translatable(name) : Component.keybind(name)).toArray()));
        return new CodexEntry(Optional.of(after), order, id(icon), keys, id(ponder), id(recipes), Optional.empty(), text, Optional.of(category));
    }

    private static Optional<ResourceLocation> id(String name) {
        return Optional.ofNullable(name).map(VoidReclaimer::id);
    }

    private static ResourceKey<CodexEntry> key(String name) {
        return ResourceKey.create(VoidReclaimerRegistries.CODEX, VoidReclaimer.id(name));
    }

    private static ResourceKey<CodexCategory> category(String name) {
        return ResourceKey.create(VoidReclaimerRegistries.CODEX_CATEGORY, VoidReclaimer.id(name));
    }
}
