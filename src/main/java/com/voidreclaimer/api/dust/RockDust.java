package com.voidreclaimer.api.dust;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.resources.ResourceLocation;

/**
 * What a block of rock grinds to: set per block in the data map {@code void_reclaimer:rock_dust}
 * ({@code data/<ns>/data_maps/block/rock_dust.json}), so a pack's own ore and rock give dust when a drill grinds them. A block with no
 * entry grinds to nothing (a block tagged {@code #void_reclaimer:asteroid_ores} is still ground, but gives no refund).
 *
 * @param kind  the dust kind it gives, by id ({@code "metallic"} means {@code void_reclaimer:metallic}); a kind no pack registers is
 *              kept, as dust of an unknown kind is everywhere else
 * @param yield how much dust, as a share of the config {@code drill.dustYield} (1 = our own rock's); rich rock multiplies it again
 */
public record RockDust(ResourceLocation kind, float yield) {
    public static final Codec<RockDust> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            com.voidreclaimer.registry.ModCodecs.ID.fieldOf("kind").forGetter(RockDust::kind),
            Codec.floatRange(0f, 100f).optionalFieldOf("yield", 1f).forGetter(RockDust::yield)
    ).apply(instance, RockDust::new));

    /** A kind at our own rock's yield. */
    public static RockDust of(ResourceLocation kind) {
        return new RockDust(kind, 1f);
    }
}
