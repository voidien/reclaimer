package com.voidreclaimer.api.codex;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.Optional;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.resources.ResourceLocation;

/**
 * A heading the Codex's Systems list groups its pages under (docs/design/ui.md, "The Codex"). Categories live in the synced datapack
 * registry {@code void_reclaimer:codex_category}; a page names its own with {@link CodexEntry#category()}, so a datapack or addon can add a
 * category and fill it, or put its pages under a built-in one. A page with no category, or one no pack has, goes under "Other", last.
 *
 * <p>The title defaults to the translation key {@code codex_category.<ns>.<path>}; a datapack without a resource pack can give it inline.
 *
 * @param order where the heading sits among the others (lower first; ties sort by id)
 * @param title what the heading says
 */
public record CodexCategory(int order, Optional<Component> title) {
    public static final int DEFAULT_ORDER = 100;

    public static final Codec<CodexCategory> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Codec.INT.optionalFieldOf("order", DEFAULT_ORDER).forGetter(CodexCategory::order),
            ComponentSerialization.CODEC.optionalFieldOf("title").forGetter(CodexCategory::title)
    ).apply(instance, CodexCategory::new));

    /** What the heading says. */
    public Component title(ResourceLocation id) {
        return title.orElseGet(() -> Component.translatable(key(id)));
    }

    /** The lang key of a category's title: {@code codex_category.<ns>.<path>}. */
    public static String key(ResourceLocation id) {
        return "codex_category." + id.getNamespace() + "." + id.getPath();
    }
}
