package com.voidreclaimer.api.codex;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.voidreclaimer.api.VoidReclaimerRegistries;
import com.voidreclaimer.api.milestone.Milestone;
import com.voidreclaimer.registry.ModCodecs;
import java.util.List;
import java.util.Optional;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;

/**
 * One page of the Codex: a system the AI has, in its own voice, with the keys that work it and where to see more (docs/design/ui.md,
 * "The Codex"). Entries live in the synced datapack registry {@code void_reclaimer:codex}, so a datapack or addon adds pages for its own
 * systems.
 *
 * <p>Texts default to translation keys from the id ({@code codex.<ns>.<path>.title} and {@code .text}); a datapack without a resource
 * pack can give them inline. A text that names a key gives it as a keybind component ({@code {"keybind": "key.jump"}}), so it names the
 * key the player has bound. Every id here is read as ours when bare, and an id nothing has (a removed mod's item) is kept: the page
 * then shows no icon or link for it, and the entry still loads.
 *
 * @param after   a milestone the player must have reached before the page shows; none shows it from the start
 * @param order   where it sits in the list (lower first; ties sort by id)
 * @param icon    the item drawn beside the title
 * @param keys    the key mappings the page lists with the keys the player has bound, by name ({@code key.void_reclaimer.recall}); a
 *                name no key mapping has is left out
 * @param ponder  an item or block whose Ponder scenes the page opens
 * @param recipes an item whose recipes the page opens in JEI, when JEI is installed, and whose uses too when it has no {@code uses}
 * @param category the {@link CodexCategory} the Systems list shows the page under; none, or one no pack has, puts it under "Other"
 * @param sprite  a GUI sprite drawn in place of {@code icon}'s item, 16 by 16 ({@code textures/gui/sprites/<path>.png} in a resource
 *                pack), for a system with no item of its own, such as the Replicator; one no resource pack has falls back to the item
 * @param uses    an item whose uses the page's Uses button opens in JEI (the owner's answer of 2026-11-07: Uses as its own field); none uses
 *                {@code recipes}
 */
public record CodexEntry(Optional<ResourceKey<Milestone>> after, int order, Optional<ResourceLocation> icon, List<String> keys,
                         Optional<ResourceLocation> ponder, Optional<ResourceLocation> recipes, Optional<Component> title,
                         Optional<Component> text, Optional<ResourceKey<CodexCategory>> category, Optional<ResourceLocation> sprite,
                         Optional<ResourceLocation> uses) {
    public static final int DEFAULT_ORDER = 100;

    public static final Codec<CodexEntry> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            ModCodecs.key(VoidReclaimerRegistries.MILESTONE).optionalFieldOf("after").forGetter(CodexEntry::after),
            Codec.INT.optionalFieldOf("order", DEFAULT_ORDER).forGetter(CodexEntry::order),
            ModCodecs.ID.optionalFieldOf("icon").forGetter(CodexEntry::icon),
            Codec.STRING.listOf().optionalFieldOf("keys", List.of()).forGetter(CodexEntry::keys),
            ModCodecs.ID.optionalFieldOf("ponder").forGetter(CodexEntry::ponder),
            ModCodecs.ID.optionalFieldOf("recipes").forGetter(CodexEntry::recipes),
            ComponentSerialization.CODEC.optionalFieldOf("title").forGetter(CodexEntry::title),
            ComponentSerialization.CODEC.optionalFieldOf("text").forGetter(CodexEntry::text),
            ModCodecs.key(VoidReclaimerRegistries.CODEX_CATEGORY).optionalFieldOf("category").forGetter(CodexEntry::category),
            ModCodecs.ID.optionalFieldOf("sprite").forGetter(CodexEntry::sprite),
            ModCodecs.ID.optionalFieldOf("uses").forGetter(CodexEntry::uses)
    ).apply(instance, CodexEntry::new));

    public CodexEntry {
        keys = List.copyOf(keys);
    }

    /** A page under no category (it shows under "Other"): the constructor from before categories, kept for addons that call it. */
    public CodexEntry(Optional<ResourceKey<Milestone>> after, int order, Optional<ResourceLocation> icon, List<String> keys,
                      Optional<ResourceLocation> ponder, Optional<ResourceLocation> recipes, Optional<Component> title, Optional<Component> text) {
        this(after, order, icon, keys, ponder, recipes, title, text, Optional.empty(), Optional.empty());
    }

    /** A page with no sprite: the constructor from before sprites, kept for addons that call it. */
    public CodexEntry(Optional<ResourceKey<Milestone>> after, int order, Optional<ResourceLocation> icon, List<String> keys,
                      Optional<ResourceLocation> ponder, Optional<ResourceLocation> recipes, Optional<Component> title, Optional<Component> text,
                      Optional<ResourceKey<CodexCategory>> category) {
        this(after, order, icon, keys, ponder, recipes, title, text, category, Optional.empty());
    }

    /** A page with no uses item of its own: the constructor from before {@code uses}, kept for addons that call it. */
    public CodexEntry(Optional<ResourceKey<Milestone>> after, int order, Optional<ResourceLocation> icon, List<String> keys,
                      Optional<ResourceLocation> ponder, Optional<ResourceLocation> recipes, Optional<Component> title, Optional<Component> text,
                      Optional<ResourceKey<CodexCategory>> category, Optional<ResourceLocation> sprite) {
        this(after, order, icon, keys, ponder, recipes, title, text, category, sprite, Optional.empty());
    }

    /** The item whose uses the page's Uses button opens: its own {@code uses}, else its {@code recipes} item. */
    public Optional<ResourceLocation> usesItem() {
        return uses.or(() -> recipes);
    }

    /** What the page's title says. */
    public Component title(ResourceLocation id) {
        return title.orElseGet(() -> Component.translatable(key(id, ".title")));
    }

    /** What the page says, naming the bound keys. */
    public Component text(ResourceLocation id) {
        return text.orElseGet(() -> Component.translatable(key(id, ".text")));
    }

    /** The lang key of an entry's {@code suffix} text: {@code codex.<ns>.<path><suffix>}. */
    public static String key(ResourceLocation id, String suffix) {
        return "codex." + id.getNamespace() + "." + id.getPath() + suffix;
    }
}
