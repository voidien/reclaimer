package com.voidreclaimer.api.relic;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.voidreclaimer.registry.ModCodecs;
import java.util.List;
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
 * @param palette     what each part of a built shape is made of; a part it doesn't have is left out. A template has its own blocks
 * @param shape       how it is built
 * @param signal      the kind of signal its beacon sends, by id in {@code void_reclaimer:relic_signal} ({@link RelicSignal}); without one,
 *                    {@link RelicSignal#DISTRESS}. An id no pack registers is kept as loaded
 * @param heavyParts  the heavy parts a built shape stands inside it, on its floor, one block each in this order (IDEA-008); none by
 *                    default, and a template places none (its blocks are its own). A block no mod registers costs that entry alone
 * @param crawlspace  the loot of the cache at the end of a crawlspace only a Drone fits, cut into a built shape under its floor (IDEA-008);
 *                    empty for none, the default. A template gets none
 * @param lockedRoom  the loot of the cache in a locked room: a closed space inside a built shape whose door only waking the wreck opens from
 *                    outside. Empty for none, the default; a wreck with no place for one has none. A template has the room its drawing has: a
 *                    Sealed Door, and a locker behind it saved with this table as its {@code LootTable}
 */
public record RelicDesign(ResourceKey<Level> dimension, ResourceLocation kind, int weight, double minDistance, double maxDistance, float damage, ResourceKey<LootTable> loot,
                          Optional<ResourceKey<LootTable>> prize, Map<String, BlockState> palette, Shape shape,
                          ResourceLocation signal, List<BlockState> heavyParts,
                          Optional<ResourceKey<LootTable>> crawlspace, Optional<ResourceKey<LootTable>> lockedRoom) {
    public static final double ANY_DISTANCE = Double.MAX_VALUE;
    public static final ResourceKey<Level> DEEP_SPACE = ResourceKey.create(Registries.DIMENSION, ResourceLocation.fromNamespaceAndPath("void_reclaimer", "deep_space"));

    /**
     * How a design is built: by a {@link RelicShape}, or from a structure template ({@code data/<namespace>/structure/}, a Structure Block's {@code .nbt}),
     * which is the same blocks every time but for its damage. A template's lengths aren't how it is built, only how a Relic Scanner sizes it.
     *
     * @param built     the {@link RelicShape} that makes it, or empty for a template
     * @param template  the structure template that is it, or empty for a built shape
     * @param minLength the shortest it comes
     * @param maxLength the longest it comes
     */
    public record Shape(Optional<ResourceLocation> built, Optional<ResourceLocation> template, int minLength, int maxLength) {
        public static final Codec<Shape> CODEC = RecordCodecBuilder.<Shape>create(instance -> instance.group(
                ModCodecs.ID.optionalFieldOf("built").forGetter(Shape::built),
                ModCodecs.ID.optionalFieldOf("template").forGetter(Shape::template),
                Codec.intRange(4, MOST_LENGTH).optionalFieldOf("min_length").forGetter(shape -> Optional.of(shape.minLength())),
                Codec.intRange(4, MOST_LENGTH).fieldOf("max_length").forGetter(Shape::maxLength)
        ).apply(instance, (built, template, shortest, longest) -> new Shape(built, template, shortest.orElse(longest), longest))).validate(shape -> shape.built().isPresent() != shape.template().isPresent()
                ? DataResult.success(shape) : DataResult.error(() -> "a relic's shape is either built or a template: " + shape));

        public Shape(ResourceLocation built, int minLength, int maxLength) {
            this(Optional.of(built), Optional.empty(), minLength, maxLength);
        }

        /** A shape from {@code template}, {@code length} blocks long. */
        public static Shape ofTemplate(ResourceLocation template, int length) {
            return new Shape(Optional.empty(), Optional.of(template), length, length);
        }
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
            Codec.unboundedMap(Codec.STRING, BlockState.CODEC).optionalFieldOf("palette", Map.of()).forGetter(RelicDesign::palette),
            Shape.CODEC.fieldOf("shape").forGetter(RelicDesign::shape),
            ModCodecs.ID.optionalFieldOf("signal", RelicSignal.DISTRESS).forGetter(RelicDesign::signal),
            ModCodecs.eachOnItsOwn(BlockState.CODEC, "a relic design's heavy part").optionalFieldOf("heavy_parts", List.of())
                    .forGetter(RelicDesign::heavyParts),
            ResourceKey.codec(Registries.LOOT_TABLE).optionalFieldOf("crawlspace").forGetter(RelicDesign::crawlspace),
            ModCodecs.key(Registries.LOOT_TABLE).optionalFieldOf("locked_room").forGetter(RelicDesign::lockedRoom)
    ).apply(instance, RelicDesign::new));

    public RelicDesign {
        palette = Map.copyOf(palette);
        heavyParts = List.copyOf(heavyParts);
    }

    /** A design with no heavy parts. */
    public RelicDesign(ResourceKey<Level> dimension, ResourceLocation kind, int weight, double minDistance, double maxDistance, float damage,
                       ResourceKey<LootTable> loot, Optional<ResourceKey<LootTable>> prize, Map<String, BlockState> palette, Shape shape,
                       ResourceLocation signal) {
        this(dimension, kind, weight, minDistance, maxDistance, damage, loot, prize, palette, shape, signal, List.of());
    }

    /** A design with no crawlspace. */
    public RelicDesign(ResourceKey<Level> dimension, ResourceLocation kind, int weight, double minDistance, double maxDistance, float damage,
                       ResourceKey<LootTable> loot, Optional<ResourceKey<LootTable>> prize, Map<String, BlockState> palette, Shape shape,
                       ResourceLocation signal, List<BlockState> heavyParts) {
        this(dimension, kind, weight, minDistance, maxDistance, damage, loot, prize, palette, shape, signal, heavyParts, Optional.empty());
    }

    /** A design with no locked room. */
    public RelicDesign(ResourceKey<Level> dimension, ResourceLocation kind, int weight, double minDistance, double maxDistance, float damage,
                       ResourceKey<LootTable> loot, Optional<ResourceKey<LootTable>> prize, Map<String, BlockState> palette, Shape shape,
                       ResourceLocation signal, List<BlockState> heavyParts, Optional<ResourceKey<LootTable>> crawlspace) {
        this(dimension, kind, weight, minDistance, maxDistance, damage, loot, prize, palette, shape, signal, heavyParts, crawlspace, Optional.empty());
    }

    /** A design whose beacon sends the usual {@link RelicSignal#DISTRESS}. */
    public RelicDesign(ResourceKey<Level> dimension, ResourceLocation kind, int weight, double minDistance, double maxDistance, float damage,
                       ResourceKey<LootTable> loot, Optional<ResourceKey<LootTable>> prize, Map<String, BlockState> palette, Shape shape) {
        this(dimension, kind, weight, minDistance, maxDistance, damage, loot, prize, palette, shape, RelicSignal.DISTRESS);
    }

    /** The same design, sending {@code signal}. */
    public RelicDesign withSignal(ResourceLocation signal) {
        return new RelicDesign(dimension, kind, weight, minDistance, maxDistance, damage, loot, prize, palette, shape, signal, heavyParts, crawlspace, lockedRoom);
    }

    /** The same design, with these heavy parts. */
    public RelicDesign withHeavyParts(List<BlockState> parts) {
        return new RelicDesign(dimension, kind, weight, minDistance, maxDistance, damage, loot, prize, palette, shape, signal, parts, crawlspace, lockedRoom);
    }

    /** The same design, with a crawlspace to a cache of {@code cache}, or none. */
    public RelicDesign withCrawlspace(Optional<ResourceKey<LootTable>> cache) {
        return new RelicDesign(dimension, kind, weight, minDistance, maxDistance, damage, loot, prize, palette, shape, signal, heavyParts, cache, lockedRoom);
    }

    /** The same design, with a locked room holding a cache of {@code cache}, or none. */
    public RelicDesign withLockedRoom(Optional<ResourceKey<LootTable>> cache) {
        return new RelicDesign(dimension, kind, weight, minDistance, maxDistance, damage, loot, prize, palette, shape, signal, heavyParts, crawlspace, cache);
    }

    /** Whether it can lie {@code distance} blocks from spawn. */
    public boolean liesAt(double distance) {
        return distance >= minDistance && distance <= maxDistance;
    }
}
