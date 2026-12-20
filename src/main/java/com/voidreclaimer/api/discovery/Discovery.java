package com.voidreclaimer.api.discovery;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.voidreclaimer.registry.ModCodecs;
import com.voidreclaimer.registry.ModRegistries;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.Level;

/**
 * Something that happens now and then in a level, in the synced datapack registry {@code void_reclaimer:discovery}
 * ({@code data/<ns>/void_reclaimer/discovery/<name>.json}). Each level keeps its own clock of when each entry comes next
 * ({@code discovery/DiscoveryClock}).
 *
 * @param dimensions      where it happens
 * @param milestone       the milestone a player in the dimension must have reached for it to come, and to be near it
 * @param everySeconds    the mean gap between two runs, in seconds of game time (times {@code discovery.rateScale}); 0 means only by command
 * @param jitter          how far a gap may stray from the mean, as a share of it, 0 to 1
 * @param warningSeconds  how long ahead a Storm Scanner sees it coming (the HUD, a later PR)
 * @param durationSeconds how long a run lasts
 * @param color           the HUD's colour, as 0xRRGGBB
 * @param name            what the HUD calls it; the lang key {@code discovery.<ns>.<path>} if left out
 * @param settings        the type's own fields, with the type ({@code "type"} in the file)
 */
public record Discovery(List<ResourceKey<Level>> dimensions, Optional<ResourceLocation> milestone, int everySeconds, float jitter, int warningSeconds,
                        int durationSeconds, int color, Optional<Component> name, DiscoveryType.Settings settings) {
    private static final MapCodec<DiscoveryType.Settings> SETTINGS =
            ModCodecs.byName(ModRegistries.DISCOVERY_TYPES).dispatchMap("type", DiscoveryType.Settings::type, DiscoveryType::codec);

    public static final Codec<Discovery> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            ResourceKey.codec(Registries.DIMENSION).listOf().fieldOf("dimensions").forGetter(Discovery::dimensions),
            ModCodecs.ID.optionalFieldOf("milestone").forGetter(Discovery::milestone),
            Codec.intRange(0, Integer.MAX_VALUE).fieldOf("every_seconds").forGetter(Discovery::everySeconds),
            Codec.floatRange(0f, 1f).optionalFieldOf("jitter", 0f).forGetter(Discovery::jitter),
            Codec.intRange(0, Integer.MAX_VALUE).optionalFieldOf("warning_seconds", 0).forGetter(Discovery::warningSeconds),
            Codec.intRange(1, Integer.MAX_VALUE).fieldOf("duration_seconds").forGetter(Discovery::durationSeconds),
            Codec.INT.optionalFieldOf("color", 0xFFFFFF).forGetter(Discovery::color),
            ComponentSerialization.CODEC.optionalFieldOf("name").forGetter(Discovery::name),
            SETTINGS.forGetter(Discovery::settings)
    ).apply(instance, Discovery::new));

    /** What the HUD calls the entry {@code id}: its name, or its lang key. */
    public Component displayName(ResourceLocation id) {
        return name.orElseGet(() -> Component.translatable(nameKey(id)));
    }

    /** The lang key of an entry with no name of its own. */
    public static String nameKey(ResourceLocation id) {
        return "discovery." + id.getNamespace() + "." + id.getPath();
    }
}
