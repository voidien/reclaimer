package com.voidreclaimer.api.blackhole;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.voidreclaimer.registry.ModCodecs;
import java.util.Collections;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.storage.loot.LootTable;

/**
 * What a Matter Extractor working a black hole of one kind yields at full output (black holes Phase 6): the optional {@code extractor}
 * block of a kind's file. A kind without one yields nothing. Less than full output, deeper or shallower in the working band, shared or
 * short of power, is worked out from these by the extractor's rules.
 *
 * <pre>{@code
 * "extractor": {
 *   "loot_table": "void_reclaimer:black_hole/small",
 *   "rolls_per_minute": 4,
 *   "dust_per_minute": {"void_reclaimer:metallic": 60, "void_reclaimer:silicate": 60}
 * }
 * }</pre>
 *
 * @param lootTable      the loot table rolled; when the file names none, {@code <namespace>:black_hole/<kind>} for the kind registered
 *                       under {@code <namespace>:<kind>} ({@link #lootTable(ResourceLocation)})
 * @param rollsPerMinute how many times a minute that table is rolled at full output
 * @param dustPerMinute  how much of each dust kind, by its id, goes into the extractor's dust store a minute at full output; an id no
 *                       dust kind has is kept as written and gives nothing
 */
public record ExtractorYield(Optional<ResourceKey<LootTable>> lootTable, double rollsPerMinute, Map<ResourceLocation, Float> dustPerMinute) {
    /** Twenty rolls a second: past this the extractor's once-a-second pass would roll more than a stack of tables at a time. */
    public static final double MAX_ROLLS_PER_MINUTE = 1_200.0;
    public static final float MAX_DUST_PER_MINUTE = 1_000_000f;

    public static final Codec<ExtractorYield> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            ModCodecs.key(Registries.LOOT_TABLE).optionalFieldOf("loot_table").forGetter(ExtractorYield::lootTable),
            Codec.doubleRange(0.0, MAX_ROLLS_PER_MINUTE).fieldOf("rolls_per_minute").forGetter(ExtractorYield::rollsPerMinute),
            ModCodecs.eachEntryOnItsOwn(ModCodecs.ID, Codec.floatRange(0f, MAX_DUST_PER_MINUTE), "A black hole kind's extractor dust")
                    .optionalFieldOf("dust_per_minute", Map.of()).forGetter(ExtractorYield::dustPerMinute)
    ).apply(instance, ExtractorYield::new));

    public ExtractorYield {
        dustPerMinute = Collections.unmodifiableMap(new TreeMap<>(dustPerMinute));
    }

    /** A yield rolling the kind's own table, {@code <namespace>:black_hole/<kind>}. */
    public static ExtractorYield of(double rollsPerMinute, Map<ResourceLocation, Float> dustPerMinute) {
        return new ExtractorYield(Optional.empty(), rollsPerMinute, dustPerMinute);
    }

    /** The loot table rolled for the kind registered under {@code kind}: the one the file names, or the kind's own. */
    public ResourceKey<LootTable> lootTable(ResourceLocation kind) {
        return lootTable.orElseGet(() -> defaultLootTable(kind));
    }

    /** The kind's own table, {@code <namespace>:black_hole/<kind>}, rolled when its file names none. */
    public static ResourceKey<LootTable> defaultLootTable(ResourceLocation kind) {
        return ResourceKey.create(Registries.LOOT_TABLE, ResourceLocation.fromNamespaceAndPath(kind.getNamespace(), "black_hole/" + kind.getPath()));
    }
}
