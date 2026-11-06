package com.voidreclaimer.api.hint;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.voidreclaimer.api.VoidReclaimerRegistries;
import com.voidreclaimer.api.milestone.Milestone;
import com.voidreclaimer.registry.ModCodecs;
import java.util.Optional;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;

/**
 * A one-time hint: a small card above the hotbar, in the AI's voice, the first time something becomes true of a player
 * (docs/design/ui.md, "Hints"). Entries live in the synced datapack registry {@code void_reclaimer:hint}; each is shown to a player once.
 *
 * <p>Texts default to translation keys from the id ({@code hint.<ns>.<path>.title} and {@code .text}); a datapack without a resource
 * pack can give them inline. A text that names a key gives it as a keybind component ({@code {"keybind": "key.jump"}}), so it names the
 * key the player has bound.
 *
 * @param when    the {@link HintCondition} that brings it up, from {@link VoidReclaimerRegistries#HINT_CONDITION}; a bare name is ours
 * @param until   the condition that means the player has done it: the card goes, and it is never shown if this is already true
 * @param after   a milestone the player must have reached first
 * @param order   which comes first when several are due at once (lower first; ties sort by id)
 * @param seconds how long the card stays at most
 */
public record Hint(ResourceLocation when, Optional<ResourceLocation> until, Optional<ResourceKey<Milestone>> after, int order, int seconds,
                   Optional<Component> title, Optional<Component> text) {
    public static final int DEFAULT_ORDER = 100;
    public static final int DEFAULT_SECONDS = 20;

    public static final Codec<Hint> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            ModCodecs.ID.fieldOf("when").forGetter(Hint::when),
            ModCodecs.ID.optionalFieldOf("until").forGetter(Hint::until),
            ModCodecs.key(VoidReclaimerRegistries.MILESTONE).optionalFieldOf("after").forGetter(Hint::after),
            Codec.INT.optionalFieldOf("order", DEFAULT_ORDER).forGetter(Hint::order),
            Codec.intRange(1, 600).optionalFieldOf("seconds", DEFAULT_SECONDS).forGetter(Hint::seconds),
            ComponentSerialization.CODEC.optionalFieldOf("title").forGetter(Hint::title),
            ComponentSerialization.CODEC.optionalFieldOf("text").forGetter(Hint::text)
    ).apply(instance, Hint::new));

    /** A hint whose texts are the lang lines named by its id. */
    public Hint(ResourceLocation when, Optional<ResourceLocation> until, Optional<ResourceKey<Milestone>> after, int order, int seconds) {
        this(when, until, after, order, seconds, Optional.empty(), Optional.empty());
    }

    /** What the card's first line says, in the kit's cyan: what has come online. */
    public Component title(ResourceLocation id) {
        return title.orElseGet(() -> Component.translatable(key(id, ".title")));
    }

    /** What to do, naming the bound key. */
    public Component text(ResourceLocation id) {
        return text.orElseGet(() -> Component.translatable(key(id, ".text")));
    }

    /** The lang key of a hint's {@code suffix} text: {@code hint.<ns>.<path><suffix>}. */
    public static String key(ResourceLocation id, String suffix) {
        return "hint." + id.getNamespace() + "." + id.getPath() + suffix;
    }
}
