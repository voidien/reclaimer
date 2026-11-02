package com.voidreclaimer.api.relic;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.voidreclaimer.registry.ModCodecs;
import java.util.Map;
import java.util.Optional;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.loot.LootTable;

/**
 * A kind of wreck, from the datapack registry {@code void_reclaimer:relic} ({@code data/<namespace>/void_reclaimer/relic/<name>.json}). Server only.
 *
 * @param dimension   where it lies
 * @param kind        the kind of logs its core holds, an open id: {@code void_reclaimer:ship} or {@code void_reclaimer:mind} for those that ship
 * @param weight      how often it is picked among the designs that can lie at a place
 * @param minDistance the nearest to spawn it can lie, in blocks
 * @param maxDistance the furthest from spawn it can lie
 * @param damage      how wrecked it is, from 0 for whole to 1
 * @param loot        what its lockers hold
 * @param prize       what one of its lockers holds instead, for what comes by the wreck and not by the locker
 * @param palette     what each part is made of; a part it doesn't have is left out
 * @param shape       how it is built
 */
public record RelicDesign(ResourceKey<Level> dimension, ResourceLocation kind, int weight, double minDistance, double maxDistance, float damage, ResourceKey<LootTable> loot,
                          Optional<ResourceKey<LootTable>> prize, Map<String, BlockState> palette, Shape shape) {
    public static final double ANY_DISTANCE = Double.MAX_VALUE;
    public static final ResourceKey<Level> DEEP_SPACE = ResourceKey.create(Registries.DIMENSION, ResourceLocation.fromNamespaceAndPath("void_reclaimer", "deep_space"));

    /**
     * How a design is built.
     *
     * @param built     the {@link RelicShape} that makes it
     * @param minLength the shortest it comes
     * @param maxLength the longest it comes
     */
    public record Shape(ResourceLocation built, int minLength, int maxLength) {
        public static final Codec<Shape> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                ModCodecs.ID.fieldOf("built").forGetter(Shape::built),
                Codec.intRange(4, MOST_LENGTH).fieldOf("min_length").forGetter(Shape::minLength),
                Codec.intRange(4, MOST_LENGTH).fieldOf("max_length").forGetter(Shape::maxLength)
        ).apply(instance, Shape::new));
    }

    /** The longest a wreck can be, since it has to lie inside its region. */
    public static final int MOST_LENGTH = 200;

    public static final Codec<RelicDesign> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            ResourceKey.codec(Registries.DIMENSION).optionalFieldOf("dimension", DEEP_SPACE).forGetter(RelicDesign::dimension),
            ModCodecs.ID.fieldOf("kind").forGetter(RelicDesign::kind),
            Codec.intRange(1, Integer.MAX_VALUE).optionalFieldOf("weight", 1).forGetter(RelicDesign::weight),
            Codec.DOUBLE.optionalFieldOf("min_distance", 0.0).forGetter(RelicDesign::minDistance),
            Codec.DOUBLE.optionalFieldOf("max_distance", ANY_DISTANCE).forGetter(RelicDesign::maxDistance),
            Codec.floatRange(0f, 1f).optionalFieldOf("damage", 0.3f).forGetter(RelicDesign::damage),
            ResourceKey.codec(Registries.LOOT_TABLE).fieldOf("loot").forGetter(RelicDesign::loot),
            ResourceKey.codec(Registries.LOOT_TABLE).optionalFieldOf("prize").forGetter(RelicDesign::prize),
            Codec.unboundedMap(Codec.STRING, BlockState.CODEC).fieldOf("palette").forGetter(RelicDesign::palette),
            Shape.CODEC.fieldOf("shape").forGetter(RelicDesign::shape)
    ).apply(instance, RelicDesign::new));

    public RelicDesign {
        palette = Map.copyOf(palette);
    }

    /** Whether it can lie {@code distance} blocks from spawn. */
    public boolean liesAt(double distance) {
        return distance >= minDistance && distance <= maxDistance;
    }
}
