package com.voidreclaimer.api.component;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.voidreclaimer.registry.ModCodecs;
import java.util.Optional;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.resources.ResourceLocation;

/**
 * A kind of component: the plates, motors and circuits that machines and parts are built from (the owner's answers of 2026-11-05,
 * {@code docs/design/plans.md}). Entries live in the synced datapack registry {@code void_reclaimer:component_kind}
 * ({@code data/<namespace>/void_reclaimer/component_kind/<name>.json}).
 *
 * <p>What counts as one is an item tag, never a list here: every kind {@code <namespace>:<name>} has the item tag
 * {@code <namespace>:components/<name>} ({@code component.ComponentKinds#tag}), and a recipe that takes a component takes that tag. A
 * pack adds an iron sheet or another mod's motor to a kind by adding it to the tag.
 *
 * @param item  the item the Fabricator makes for this kind: what lists, JEI and the Codex show for it (kept as an id, so a kind whose
 *              item's mod has gone still loads)
 * @param tier  how late the kind opens, 1 and up: plates, motors and circuits are 1, a power cell 2 and a superconductor 3 (wreck loot
 *              and the Fabricator's recipes go by it)
 * @param name  display name; without one the translation key {@code component.<namespace>.<path>} is used
 * @param order sort position in lists (ties sort by id); the built-in kinds use 0-2
 */
public record ComponentKind(ResourceLocation item, int tier, Optional<Component> name, int order) {
    public static final int DEFAULT_ORDER = 100;
    public static final int MAX_TIER = 100;

    public static final Codec<ComponentKind> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            ModCodecs.ID.fieldOf("item").forGetter(ComponentKind::item),
            Codec.intRange(1, MAX_TIER).optionalFieldOf("tier", 1).forGetter(ComponentKind::tier),
            ComponentSerialization.CODEC.optionalFieldOf("name").forGetter(ComponentKind::name),
            Codec.INT.optionalFieldOf("order", DEFAULT_ORDER).forGetter(ComponentKind::order)
    ).apply(instance, ComponentKind::new));

    public ComponentKind(ResourceLocation item, int tier, int order) {
        this(item, tier, Optional.empty(), order);
    }

    /** The display name of the kind registered under {@code id}. */
    public Component displayName(ResourceLocation id) {
        return name.orElseGet(() -> Component.translatable("component." + id.getNamespace() + "." + id.getPath()));
    }
}
