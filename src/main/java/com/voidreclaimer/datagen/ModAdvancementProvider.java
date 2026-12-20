package com.voidreclaimer.datagen;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.api.milestone.Milestone;
import com.voidreclaimer.registry.ModItems;
import com.voidreclaimer.replicator.MilestoneTrigger;
import com.voidreclaimer.replicator.Milestones;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Consumer;
import net.minecraft.advancements.Advancement;
import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.advancements.AdvancementType;
import net.minecraft.core.HolderLookup;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.ItemLike;
import net.neoforged.neoforge.common.data.AdvancementProvider;
import net.neoforged.neoforge.common.data.ExistingFileHelper;

/**
 * The milestone tab (docs/design/ui.md, "Advancements"): one advancement per built-in milestone, met by the
 * {@code void_reclaimer:milestone} trigger, so the vanilla advancement screen (L) shows the milestones as a tree in the order of play
 * (docs/progression.md). The mod's own milestone toast already speaks, so these show no toast and no chat line. Schematics and logs
 * stay hidden until found. A built-in milestone without a place in the tree fails datagen, so a new one can't be forgotten.
 */
public final class ModAdvancementProvider implements AdvancementProvider.AdvancementGenerator {
    /** The tab's background: plain black, the void. */
    private static final ResourceLocation BACKGROUND = ResourceLocation.withDefaultNamespace("textures/block/black_concrete.png");

    private record Node(ResourceKey<Milestone> parent, ItemLike icon, AdvancementType type, boolean hidden) {}

    @Override
    public void generate(HolderLookup.Provider registries, Consumer<AdvancementHolder> saver, ExistingFileHelper files) {
        Map<ResourceKey<Milestone>, AdvancementHolder> made = new HashMap<>();
        AdvancementHolder root = Advancement.Builder.advancement()
                .display(ModItems.CORE_MK1, Component.translatable("advancement.void_reclaimer.root.title"),
                        Component.translatable("advancement.void_reclaimer.root.description"), BACKGROUND, AdvancementType.TASK,
                        false, false, false)
                .addCriterion("reached", MilestoneTrigger.reached(Milestones.AWAKENING))
                .build(id("root"));
        saver.accept(root);
        made.put(Milestones.AWAKENING, root);
        for (Map.Entry<ResourceKey<Milestone>, Node> entry : tree().entrySet()) {
            ResourceKey<Milestone> key = entry.getKey();
            Node node = entry.getValue();
            Milestone milestone = Milestones.BUILTIN.get(key);
            AdvancementHolder parent = made.get(node.parent());
            if (milestone == null || parent == null) {
                throw new IllegalStateException("Milestone tab: " + key.location() + " is not built in, or comes before its parent");
            }
            AdvancementHolder holder = Advancement.Builder.advancement()
                    .parent(parent)
                    .display(node.icon(), milestone.title(key.location()), milestone.hint(key.location()), null, node.type(),
                            false, false, node.hidden())
                    .addCriterion("reached", MilestoneTrigger.reached(key))
                    .build(id(key.location().getPath()));
            saver.accept(holder);
            made.put(key, holder);
        }
        for (ResourceKey<Milestone> key : Milestones.BUILTIN.keySet()) {
            if (!made.containsKey(key)) {
                throw new IllegalStateException("Milestone tab: built-in milestone " + key.location() + " has no place in the tree");
            }
        }
    }

    /** Every built-in milestone but Awakening (the root), each after its parent. */
    private static Map<ResourceKey<Milestone>, Node> tree() {
        Map<ResourceKey<Milestone>, Node> tree = new LinkedHashMap<>();
        // The trunk, in the order of play.
        task(tree, Milestones.FIRST_DUST, Milestones.AWAKENING, ModItems.DUST_SENSOR);
        task(tree, Milestones.DIVERSIFIED, Milestones.FIRST_DUST, ModItems.CLOUD_SIPHON);
        task(tree, Milestones.FIRST_STRUCTURE, Milestones.DIVERSIFIED, ModItems.BACKUP_CORE);
        task(tree, Milestones.EXPANSION, Milestones.FIRST_STRUCTURE, ModItems.MECH_TORSO);
        task(tree, Milestones.STARSHIP, Milestones.EXPANSION, ModItems.SHIP_KEEL);
        task(tree, Milestones.DYSON_TIER_1, Milestones.STARSHIP, ModItems.LAUNCH_CONTROLLER);
        // Black holes Phase 3 PR 5: come within one's pull, a starship's reach.
        task(tree, Milestones.EVENT_HORIZON, Milestones.STARSHIP, ModItems.GRAVIMETER);
        // Black holes Phase 6: the first matter an extractor draws, after the black hole that gives it.
        task(tree, Milestones.FIRST_DRAW, Milestones.EVENT_HORIZON, ModItems.MATTER_EXTRACTOR);
        task(tree, Milestones.DYSON_TIER_2, Milestones.DYSON_TIER_1, ModItems.PORTAL_FRAME);
        // The first truss in orbit, which a Quantum Receiver can already drink from.
        task(tree, Milestones.FIRST_TRUSS, Milestones.DYSON_TIER_2, ModItems.QUANTUM_RECEIVER);
        // The swarm's logs at 100, 250 and 500 satellites launched ever, a branch of their own after tier 2.
        task(tree, Milestones.SWARM_100, Milestones.DYSON_TIER_2, com.voidreclaimer.registry.ModMaterials.DYSON_SWARM_SATELLITE_PAYLOAD);
        task(tree, Milestones.SWARM_250, Milestones.SWARM_100, com.voidreclaimer.registry.ModMaterials.DYSON_SWARM_SATELLITE_PAYLOAD);
        tree.put(Milestones.SWARM_500, new Node(Milestones.SWARM_250, com.voidreclaimer.registry.ModMaterials.DYSON_SWARM_SATELLITE_PAYLOAD, AdvancementType.GOAL, false));
        // The sky: the last two Dyson tiers.
        task(tree, Milestones.DYSON_TIER_3, Milestones.DYSON_TIER_2, ModItems.TITAN_SAUCER);
        tree.put(Milestones.DYSON_TIER_4, new Node(Milestones.DYSON_TIER_3, ModItems.QUANTUM_RECEIVER, AdvancementType.CHALLENGE, false));
        // Earth.
        tree.put(Milestones.EARTHFALL, new Node(Milestones.DYSON_TIER_2, ModItems.AIRSHIP_ENVELOPE, AdvancementType.GOAL, false));
        task(tree, Milestones.FIRST_GREEN, Milestones.EARTHFALL, ModItems.BIO_ENGINE);
        // The Cargo Relay: Earth reached after tier 2, which Earthfall already follows.
        task(tree, Milestones.CARGO_RELAY, Milestones.EARTHFALL, ModItems.CARGO_RELAY);
        task(tree, Milestones.MONOLITH_RISEN, Milestones.FIRST_GREEN, ModItems.DATA_MONOLITH);
        tree.put(Milestones.RESTORATION, new Node(Milestones.EARTHFALL, ModItems.TERRAFORMING_SPIRE, AdvancementType.GOAL, false));
        task(tree, Milestones.CLIMATE_SHIELD, Milestones.RESTORATION, ModItems.SHIELD_PYLON);
        task(tree, Milestones.SHIELD_THANKS, Milestones.CLIMATE_SHIELD, ModItems.PYLON_STONE);
        // The archive's logs, hidden until decoded; the whole archive is the challenge.
        Milestones.BUILTIN.entrySet().stream()
                .filter(e -> e.getKey().location().getPath().startsWith("relic_log_") && !e.getKey().equals(Milestones.ARCHIVE_COMPLETE))
                .sorted(Comparator.comparingInt((Map.Entry<ResourceKey<Milestone>, Milestone> e) -> e.getValue().order())
                        .thenComparing(e -> e.getKey().location()))
                .forEach(e -> tree.put(e.getKey(), new Node(Milestones.EARTHFALL, ModItems.DATA_MONOLITH, AdvancementType.TASK, true)));
        tree.put(Milestones.ARCHIVE_COMPLETE, new Node(Milestones.EARTHFALL, ModItems.RELIC_ARRAY, AdvancementType.CHALLENGE, true));
        // Schematics found in wrecks, hidden until found: a part shows itself, a paint shows plating.
        schematic(tree, Milestones.PART_RUNAWAY_THRUSTER, ModItems.RUNAWAY_THRUSTER);
        schematic(tree, Milestones.PART_ARK_CELL, ModItems.ARK_CELL);
        schematic(tree, Milestones.PART_CARGO_HOLD, ModItems.CARGO_HOLD);
        schematic(tree, Milestones.PART_CUTTING_TORCH, ModItems.CUTTING_TORCH);
        schematic(tree, Milestones.PART_MINDS_EYE, ModItems.MINDS_EYE);
        schematic(tree, Milestones.PART_SEED_VAULT, ModItems.SEED_VAULT);
        schematic(tree, Milestones.PAINT_FUGITIVE_RUST, ModItems.HULL_PLATING_MK1);
        schematic(tree, Milestones.PAINT_ARK_WHITE, ModItems.HULL_PLATING_MK1);
        schematic(tree, Milestones.PAINT_MIND_BLACK, ModItems.HULL_PLATING_MK1);
        schematic(tree, Milestones.PAINT_HAZARD_STRIPES, ModItems.HULL_PLATING_MK1);
        // The discovery log: each kind of discovery found, hidden until found, as the schematics; the icon is its Codex page's.
        found(tree, Milestones.FOUND_COMET, "asteroid_packed_ice");
        found(tree, Milestones.FOUND_ROGUE_WRECK, "relic_hull");
        found(tree, Milestones.FOUND_ROCK_SHOWER, "asteroid_iron_ore");
        found(tree, Milestones.FOUND_CLOUD_BLOOM, "metallic_grains");
        found(tree, Milestones.FOUND_WRECK_SURFACING, "relic_scrap");
        return tree;
    }

    private static void task(Map<ResourceKey<Milestone>, Node> tree, ResourceKey<Milestone> key, ResourceKey<Milestone> parent, ItemLike icon) {
        tree.put(key, new Node(parent, icon, AdvancementType.TASK, false));
    }

    private static void schematic(Map<ResourceKey<Milestone>, Node> tree, ResourceKey<Milestone> key, ItemLike icon) {
        tree.put(key, new Node(Milestones.AWAKENING, icon, AdvancementType.TASK, true));
    }

    private static void found(Map<ResourceKey<Milestone>, Node> tree, ResourceKey<Milestone> key, String icon) {
        tree.put(key, new Node(Milestones.AWAKENING, net.minecraft.core.registries.BuiltInRegistries.ITEM.get(VoidReclaimer.id(icon)),
                AdvancementType.TASK, true));
    }

    private static ResourceLocation id(String name) {
        return VoidReclaimer.id("milestones/" + name);
    }
}
