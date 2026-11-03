package com.voidreclaimer.relic;

import com.voidreclaimer.api.VoidReclaimerRegistries;
import com.voidreclaimer.api.body.ModuleStats;
import com.voidreclaimer.api.body.SectionStats;
import com.voidreclaimer.api.relic.ArtifactStat;
import com.voidreclaimer.api.relic.ArtifactTrait;
import com.voidreclaimer.body.Parts;
import com.voidreclaimer.registry.ModDataComponents;
import com.voidreclaimer.registry.ModTags;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import net.minecraft.ChatFormatting;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/** Rolling an artifact: a part from a wreck with a tier and some traits, worked into its stats so every rule of the body picks them up by itself. */
public final class Artifacts {
    private static final ChatFormatting[] COLOURS = {ChatFormatting.GRAY, ChatFormatting.WHITE, ChatFormatting.AQUA, ChatFormatting.LIGHT_PURPLE, ChatFormatting.GOLD};

    /** A trait with its name. */
    public record Entry(ResourceLocation id, ArtifactTrait trait) {}

    /** No trait takes a stat below this, however a pack's numbers add up: a stat at nothing or below it would run backwards. */
    private static final float SMALLEST = 0.05f;

    private Artifacts() {}

    public static List<Entry> traits(RegistryAccess access) {
        return access.registryOrThrow(VoidReclaimerRegistries.ARTIFACT_TRAIT).entrySet().stream()
                .map(entry -> new Entry(entry.getKey().location(), entry.getValue()))
                .sorted(Comparator.comparing(Entry::id)).toList();
    }

    /** The parts a wreck of {@code level}, from 1, can give: those of that tier or below. */
    public static List<Item> bases(int level) {
        return BuiltInRegistries.ITEM.getTag(ModTags.ARTIFACT_BASES).stream().flatMap(set -> set.stream()).map(holder -> holder.value())
                .filter(item -> tierOf(item.getDefaultInstance()) <= level).toList();
    }

    private static int tierOf(ItemStack stack) {
        ModuleStats module = Parts.module(stack);
        SectionStats section = Parts.section(stack);
        return module != null ? module.tier() : section != null ? section.tier() : Integer.MAX_VALUE;
    }

    /** Whether {@code stat} means anything on {@code stack}. */
    public static boolean applies(ArtifactStat stat, ItemStack stack) {
        ModuleStats module = Parts.module(stack);
        SectionStats section = Parts.section(stack);
        var tool = Parts.toolType(stack);
        return switch (stat) {
            case MASS -> true;
            case THRUST, TOP_SPEED -> module != null && module.thruster().isPresent();
            case ENERGY_CAPACITY, SOLAR -> module != null && module.core().isPresent();
            case STORAGE -> module != null && module.storage().isPresent();
            case MAX_HEALTH -> section != null && section.maxHealth() > 0f;
            case REACH -> section != null && section.reach() > 0f;
            case WORK_SPEED, USE_ENERGY, MISFIRE -> tool != null && tool.takes(stat);
            case WEAR -> tool != null && tool.takes(stat) || section != null && section.wearResistance() < 1f;
            case DRAIN -> module != null;
        };
    }

    /** {@code base} as an artifact of {@code tier}, or as it is if no trait fits it. */
    public static ItemStack roll(ItemStack base, int tier, List<Entry> traits, RandomSource random) {
        List<Entry> good = pick(traits, base, true, ArtifactRolls.buffs(tier), random);
        List<Entry> bad = pick(traits, base, false, ArtifactRolls.debuffs(random), random);
        return make(base, tier, good, bad);
    }

    /** {@code base} as an artifact of {@code tier} with these traits, or as it is with none. */
    public static ItemStack make(ItemStack base, int tier, List<Entry> good, List<Entry> bad) {
        if (good.isEmpty() && bad.isEmpty()) {
            return base;
        }
        Map<ArtifactStat, Float> multipliers = new EnumMap<>(ArtifactStat.class);
        add(multipliers, good, ArtifactRolls.strength(tier), base);
        add(multipliers, bad, 1f, base);
        multipliers.replaceAll((stat, by) -> Math.max(SMALLEST, by));
        ItemStack stack = base.copy();
        stack.set(ModDataComponents.ARTIFACT.get(), new Artifact(tier, good.stream().map(Entry::id).toList(), bad.stream().map(Entry::id).toList(), multipliers, false));
        return stack;
    }

    private static List<Entry> pick(List<Entry> traits, ItemStack base, boolean good, int count, RandomSource random) {
        List<Entry> fits = new ArrayList<>(traits.stream().filter(entry -> entry.trait().good() == good)
                .filter(entry -> entry.trait().effects().keySet().stream().anyMatch(stat -> applies(stat, base))).toList());
        List<Entry> picked = new ArrayList<>();
        while (picked.size() < count && !fits.isEmpty()) {
            picked.add(fits.remove(random.nextInt(fits.size())));
        }
        return picked;
    }

    private static void add(Map<ArtifactStat, Float> multipliers, List<Entry> traits, float strength, ItemStack base) {
        for (Entry entry : traits) {
            entry.trait().effects().forEach((stat, effect) -> {
                if (applies(stat, base)) {
                    multipliers.merge(stat, 1f + effect * strength, (now, more) -> now + more - 1f);
                }
            });
        }
    }

    private static float times(Map<ArtifactStat, Float> multipliers, ArtifactStat stat) {
        return multipliers.getOrDefault(stat, 1f);
    }

    /**
     * {@code stats} with {@code stack}'s traits on them. Only the multipliers are kept, so a change to the item's own numbers reaches parts already found.
     * A part rolled before that carries its finished stats in its own component, and those stand as they are.
     */
    public static ModuleStats applied(ItemStack stack, ModuleStats stats) {
        Artifact artifact = Artifact.of(stack);
        return artifact == null || stack.getComponentsPatch().get(ModDataComponents.MODULE.get()) != null ? stats : bake(stats, artifact.multipliers());
    }

    /** As {@link #applied(ItemStack, ModuleStats)}, for a section. */
    public static SectionStats applied(ItemStack stack, SectionStats stats) {
        Artifact artifact = Artifact.of(stack);
        return artifact == null || stack.getComponentsPatch().get(ModDataComponents.SECTION.get()) != null ? stats : bake(stats, artifact.multipliers());
    }

    static ModuleStats bake(ModuleStats stats, Map<ArtifactStat, Float> multipliers) {
        return stats.scaled(times(multipliers, ArtifactStat.MASS), times(multipliers, ArtifactStat.ENERGY_CAPACITY), times(multipliers, ArtifactStat.SOLAR),
                times(multipliers, ArtifactStat.THRUST), times(multipliers, ArtifactStat.TOP_SPEED), times(multipliers, ArtifactStat.STORAGE));
    }

    static SectionStats bake(SectionStats stats, Map<ArtifactStat, Float> multipliers) {
        return stats.scaled(times(multipliers, ArtifactStat.MASS), times(multipliers, ArtifactStat.MAX_HEALTH), times(multipliers, ArtifactStat.REACH));
    }

    /** What to call {@code stack}: its tier and {@code name} for an artifact, and just {@code name} for anything else. */
    public static Component named(ItemStack stack, Component name) {
        Artifact artifact = Artifact.of(stack);
        return artifact == null ? name : Component.translatable("artifact.void_reclaimer.tier." + ArtifactRolls.word(artifact.tier()), name).withStyle(COLOURS[artifact.tier() - 1]);
    }

    /** Its traits, or that they aren't known yet: they show once it has been fitted. */
    public static void describe(ItemStack stack, List<Component> tooltip) {
        Artifact artifact = Artifact.of(stack);
        if (artifact == null) {
            return;
        }
        if (!artifact.seen()) {
            tooltip.add(Component.translatable("artifact.void_reclaimer.unknown").withStyle(ChatFormatting.DARK_GRAY));
            return;
        }
        artifact.good().forEach(trait -> tooltip.add(Component.translatable("artifact.void_reclaimer.good", traitName(trait)).withStyle(ChatFormatting.GREEN)));
        artifact.bad().forEach(trait -> tooltip.add(Component.translatable("artifact.void_reclaimer.bad", traitName(trait)).withStyle(ChatFormatting.RED)));
    }

    private static Component traitName(ResourceLocation trait) {
        return Component.translatable("artifact_trait." + trait.getNamespace() + "." + trait.getPath());
    }
}
