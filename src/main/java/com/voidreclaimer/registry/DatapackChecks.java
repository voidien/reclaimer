package com.voidreclaimer.registry;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.api.VoidReclaimerRegistries;
import com.voidreclaimer.api.body.ModuleStats;
import com.voidreclaimer.api.weather.SpaceWeather;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import javax.annotation.Nullable;
import net.minecraft.core.Registry;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.server.ServerStartedEvent;

/**
 * The ids in the loaded data that name nothing, said once in the log as a server starts (2026-11-12). An id in a data file is
 * read as written and looked up only when it is used, so a typo loads without a word: a recipe whose milestone does not exist
 * is locked for good, a chassis whose size class does not exist fails when a body is first built on it. A datapack maker sees
 * each one here, with the file it is in, before a player meets it. This warns and changes nothing: the entry stays as loaded.
 */
@EventBusSubscriber(modid = VoidReclaimer.MOD_ID)
public final class DatapackChecks {
    private DatapackChecks() {}

    /** Collects one line for each id that is not among the ones known. */
    public static final class Found {
        private final List<String> lines = new ArrayList<>();

        /**
         * @param owner what holds the id, as a reader finds it: {@code "Replicator recipe void_reclaimer:replicator/drill"}
         * @param field the field of the data file the id is written in
         * @param kind  what the id should name: {@code "milestone"}
         */
        public void need(String owner, String field, ResourceLocation id, String kind, Collection<ResourceLocation> known) {
            if (!known.contains(id)) {
                lines.add(owner + " names the " + kind + " " + id + " in \"" + field + "\", which does not exist");
            }
        }

        public void need(String owner, String field, Optional<ResourceLocation> id, String kind, Collection<ResourceLocation> known) {
            id.ifPresent(present -> need(owner, field, present, kind, known));
        }

        public List<String> lines() {
            return List.copyOf(lines);
        }
    }

    private static <T> Set<ResourceLocation> ids(RegistryAccess access, ResourceKey<? extends Registry<T>> registry) {
        return access.registry(registry).map(Registry::keySet).orElse(Set.of());
    }

    /** The {@code min_size} of the module {@code result} is, where a recipe gives it another module component than its item's own (which is said once, of the item). */
    private static void minSize(Found found, String owner, ItemStack result, Set<ResourceLocation> sizeClasses) {
        ModuleStats module = result.get(ModDataComponents.MODULE.get());
        if (!Objects.equals(module, result.getPrototype().get(ModDataComponents.MODULE.get()))) {
            minSize(found, owner, module, sizeClasses);
        }
    }

    /** A module that asks for a size class nothing loaded has fits no body ({@code BodyRules.Check.UNKNOWN_SIZE}). */
    private static void minSize(Found found, String owner, @Nullable ModuleStats module, Set<ResourceLocation> sizeClasses) {
        if (module != null) {
            found.need(owner, "min_size", module.minSize().map(ResourceKey::location), "size class", sizeClasses);
        }
    }

    /** One line for each dangling id in the recipes, the modules and datapack registries {@code server} loaded. */
    public static List<String> problems(MinecraftServer server) {
        RegistryAccess access = server.registryAccess();
        Set<ResourceLocation> milestones = ids(access, VoidReclaimerRegistries.MILESTONE);
        Set<ResourceLocation> categories = ids(access, VoidReclaimerRegistries.REPLICATOR_CATEGORY);
        Set<ResourceLocation> sizeClasses = ids(access, VoidReclaimerRegistries.SIZE_CLASS);
        Set<ResourceLocation> conditions = ids(access, VoidReclaimerRegistries.HINT_CONDITION);
        Set<ResourceLocation> exposures = ids(access, VoidReclaimerRegistries.WEATHER_EXPOSURE_TYPE);
        Set<ResourceLocation> effects = ids(access, VoidReclaimerRegistries.WEATHER_EFFECT_TYPE);
        Set<ResourceLocation> codexCategories = ids(access, VoidReclaimerRegistries.CODEX_CATEGORY);
        Collection<ResourceLocation> lootTables = server.reloadableRegistries().getKeys(Registries.LOOT_TABLE);
        Found found = new Found();

        server.getRecipeManager().getAllRecipesFor(ModRecipeTypes.REPLICATOR.get()).forEach(holder -> {
            String owner = "Replicator recipe " + holder.id();
            found.need(owner, "category", holder.value().category().location(), "replicator category", categories);
            found.need(owner, "milestone", holder.value().milestone().location(), "milestone", milestones);
            holder.value().results().forEach(result -> minSize(found, owner, result, sizeClasses));
        });
        server.getRecipeManager().getAllRecipesFor(ModRecipeTypes.FABRICATING.get()).forEach(holder -> {
            String owner = "Fabricating recipe " + holder.id();
            found.need(owner, "milestone", holder.value().milestone().map(ResourceKey::location), "milestone", milestones);
            holder.value().results().forEach(result -> minSize(found, owner, result, sizeClasses));
        });
        BuiltInRegistries.ITEM.forEach(item -> minSize(found, "Module " + BuiltInRegistries.ITEM.getKey(item),
                item.components().get(ModDataComponents.MODULE.get()), sizeClasses));
        access.registry(VoidReclaimerRegistries.CHASSIS).ifPresent(registry -> registry.entrySet().forEach(entry ->
                found.need("Chassis " + entry.getKey().location(), "size_class", entry.getValue().sizeClass().location(), "size class",
                        sizeClasses)));
        access.registry(VoidReclaimerRegistries.SPACE_WEATHER).ifPresent(registry -> registry.entrySet().forEach(entry -> {
            String owner = "Space weather " + entry.getKey().location();
            SpaceWeather weather = entry.getValue();
            found.need(owner, "milestone", weather.milestone(), "milestone", milestones);
            found.need(owner, "exposure", weather.exposure(), "weather exposure type", exposures);
            weather.effects().forEach(effect -> found.need(owner, "effects", effect.type(), "weather effect type", effects));
        }));
        access.registry(VoidReclaimerRegistries.MILESTONE).ifPresent(registry -> registry.entrySet().forEach(entry ->
                found.need("Milestone " + entry.getKey().location(), "reward", entry.getValue().reward().map(ResourceKey::location), "loot table", lootTables)));
        access.registry(VoidReclaimerRegistries.HINT).ifPresent(registry -> registry.entrySet().forEach(entry -> {
            String owner = "Hint " + entry.getKey().location();
            found.need(owner, "when", entry.getValue().when(), "hint condition", conditions);
            found.need(owner, "until", entry.getValue().until(), "hint condition", conditions);
            found.need(owner, "after", entry.getValue().after().map(ResourceKey::location), "milestone", milestones);
        }));
        access.registry(VoidReclaimerRegistries.CODEX).ifPresent(registry -> registry.entrySet().forEach(entry -> {
            String owner = "Codex entry " + entry.getKey().location();
            found.need(owner, "after", entry.getValue().after().map(ResourceKey::location), "milestone", milestones);
            found.need(owner, "category", entry.getValue().category().map(ResourceKey::location), "codex category", codexCategories);
        }));
        Set<ResourceLocation> dustKinds = ids(access, VoidReclaimerRegistries.DUST_KIND);
        access.registry(VoidReclaimerRegistries.BLACK_HOLE_KIND).ifPresent(registry -> registry.entrySet().forEach(entry ->
                entry.getValue().extractor().ifPresent(extractor -> {
                    String owner = "Black hole kind " + entry.getKey().location();
                    found.need(owner, extractor.lootTable().isPresent() ? "extractor.loot_table" : "extractor",
                            extractor.lootTable(entry.getKey().location()).location(), "loot table", lootTables);
                    extractor.dustPerMinute().keySet().forEach(dust -> found.need(owner, "extractor.dust_per_minute", dust, "dust kind", dustKinds));
                })));
        BuiltInRegistries.BLOCK.getDataMap(ModDataMaps.ROCK_DUST).forEach((block, rock) ->
                found.need("rock_dust entry for block " + block.location(), "kind", rock.kind(), "dust kind", dustKinds));
        Set<ResourceLocation> relicSignals = ids(access, VoidReclaimerRegistries.RELIC_SIGNAL);
        access.registry(VoidReclaimerRegistries.RELIC).ifPresent(registry -> registry.entrySet().forEach(entry -> {
            String owner = "Relic " + entry.getKey().location();
            found.need(owner, "loot", entry.getValue().loot().location(), "loot table", lootTables);
            found.need(owner, "prize", entry.getValue().prize().map(ResourceKey::location), "loot table", lootTables);
            found.need(owner, "signal", entry.getValue().signal(), "relic signal", relicSignals);
        }));
        return found.lines();
    }

    /**
     * One line for each block that is ground to dust ({@code #void_reclaimer:asteroid_blocks}, which takes in the ores and rich rock) but
     * has no {@code rock_dust} entry, so grinding it gives no dust (n1201d-rockdust-startup-log). That is allowed ({@link
     * com.voidreclaimer.api.dust.RockDust}), but in a pack it is more often a forgotten entry, so it is said at start-up beside the
     * dangling ids; {@code debug rockdust} reads one block's whole case.
     */
    public static List<String> rockDustGaps() {
        List<String> lines = new ArrayList<>();
        BuiltInRegistries.BLOCK.getTagOrEmpty(ModBlocks.ASTEROID_BLOCKS).forEach(holder -> {
            if (holder.getData(ModDataMaps.ROCK_DUST) == null) {
                lines.add("Block " + holder.unwrapKey().map(key -> key.location().toString()).orElse("?")
                        + " is ground to dust (#void_reclaimer:asteroid_blocks) but has no rock_dust entry, so grinding it gives no dust");
            }
        });
        return lines;
    }

    @SubscribeEvent
    public static void onServerStarted(ServerStartedEvent event) {
        problems(event.getServer()).forEach(VoidReclaimer.LOGGER::warn);
        rockDustGaps().forEach(VoidReclaimer.LOGGER::warn);
    }
}
