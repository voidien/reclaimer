package com.voidreclaimer.api.relic;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.Map;
import java.util.Optional;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.resources.ResourceLocation;

/**
 * A kind of signal a wreck's beacon sends (the owner's answer n1207d-signal-kinds: distress from ships, industrial from freighters and
 * platforms, anomaly from the earlier minds), from the datapack registry {@code void_reclaimer:relic_signal}
 * ({@code data/<namespace>/void_reclaimer/relic_signal/<name>.json}). Synced: the client draws it. A {@link RelicDesign} names its signal by
 * id ({@link RelicDesign#signal()}); an id no pack registers is kept as loaded, and the server warns of it once at load.
 *
 * @param color the colour a HUD marks it with, as 0xRRGGBB
 * @param name  what it is called; without one, the translation {@code relic_signal.<namespace>.<path>}
 */
public record RelicSignal(int color, Optional<Component> name) {
    /** A ship calling for help: the ships that fled. */
    public static final ResourceLocation DISTRESS = ResourceLocation.fromNamespaceAndPath("void_reclaimer", "distress");
    /** Machinery still running: freighters and platforms. */
    public static final ResourceLocation INDUSTRIAL = ResourceLocation.fromNamespaceAndPath("void_reclaimer", "industrial");
    /** Something no ship would send: the earlier minds. */
    public static final ResourceLocation ANOMALY = ResourceLocation.fromNamespaceAndPath("void_reclaimer", "anomaly");

    /** The three that ship, by id, with their colours (placeholders, row n1208k-signal-colours). */
    public static final Map<ResourceLocation, RelicSignal> BUILTIN = Map.of(
            DISTRESS, new RelicSignal(0xE0533D, Optional.empty()),
            INDUSTRIAL, new RelicSignal(0xE0A030, Optional.empty()),
            ANOMALY, new RelicSignal(0x9A6CFF, Optional.empty()));

    public static final Codec<RelicSignal> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Codec.INT.optionalFieldOf("color", 0xFFFFFF).forGetter(RelicSignal::color),
            ComponentSerialization.CODEC.optionalFieldOf("name").forGetter(RelicSignal::name)
    ).apply(instance, RelicSignal::new));

    /** What the signal {@code id} is called: its own name, or its translation. */
    public Component nameOf(ResourceLocation id) {
        return name.orElseGet(() -> Component.translatable("relic_signal." + id.getNamespace() + "." + id.getPath()));
    }
}
