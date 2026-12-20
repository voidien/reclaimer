package com.voidreclaimer.replicator;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.api.VoidReclaimerRegistries;
import com.voidreclaimer.api.milestone.MilestoneContext;
import com.voidreclaimer.api.milestone.MilestoneCriterion;
import com.voidreclaimer.registry.ModCodecs;
import java.util.Optional;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.ExtraCodecs;
import net.neoforged.neoforge.registries.DeferredRegister;

/** The built-in milestone criterion types. */
public final class MilestoneCriteria {
    public static final DeferredRegister<MapCodec<? extends MilestoneCriterion>> TYPES =
            DeferredRegister.create(VoidReclaimerRegistries.MILESTONE_CRITERION_TYPE, VoidReclaimer.MOD_ID);

    static {
        TYPES.register("always", () -> Always.CODEC);
        TYPES.register("never", () -> Never.CODEC);
        TYPES.register("dust_collected", () -> DustCollected.CODEC);
        TYPES.register("dust_kinds_held", () -> DustKindsHeld.CODEC);
        TYPES.register("blocks_placed", () -> BlocksPlaced.CODEC);
        TYPES.register("dust_full", () -> DustFull.CODEC);
        TYPES.register("dyson_tier", () -> DysonTier.CODEC);
        TYPES.register("dyson_trusses", () -> DysonTrusses.CODEC);
        TYPES.register("dyson_launched", () -> DysonLaunched.CODEC);
        TYPES.register("items_made", () -> ItemsMade.CODEC);
        TYPES.register("dimension_visited", () -> DimensionVisited.CODEC);
        TYPES.register("discovered", () -> Discovered.CODEC);
        TYPES.register("sectors_restored", () -> SectorsRestored.CODEC);
        TYPES.register("shield_raised", () -> ShieldRaised.CODEC);
        TYPES.register("log_decoded", () -> LogDecoded.CODEC);
        TYPES.register("taught", () -> Taught.CODEC);
        TYPES.register("archive_complete", () -> ArchiveComplete.CODEC);
        TYPES.register("milestone_reached", () -> MilestoneReached.CODEC);
        TYPES.register("all_of", () -> AllOf.CODEC);
    }

    private MilestoneCriteria() {}

    /**
     * A criterion and every part of it in turn ({@link MilestoneCriterion#children}, an addon's combining criterion too): what a
     * milestone asks for, however it is put together.
     */
    public static java.util.List<MilestoneCriterion> parts(MilestoneCriterion criterion) {
        java.util.List<MilestoneCriterion> parts = new java.util.ArrayList<>();
        java.util.ArrayDeque<MilestoneCriterion> open = new java.util.ArrayDeque<>(java.util.List.of(criterion));
        while (!open.isEmpty()) {
            MilestoneCriterion next = open.poll();
            parts.add(next);
            open.addAll(next.children());
        }
        return parts;
    }

    /** Another milestone reached first, so one milestone can follow another. */
    public record MilestoneReached(ResourceLocation milestone) implements MilestoneCriterion {
        public static final MapCodec<MilestoneReached> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
                ModCodecs.ID.fieldOf("milestone").forGetter(MilestoneReached::milestone)
        ).apply(instance, MilestoneReached::new));

        @Override
        public boolean isReached(MilestoneContext context) {
            return context.reached().contains(milestone);
        }

        @Override
        public MapCodec<MilestoneReached> codec() {
            return CODEC;
        }
    }

    /** Every one of {@code criteria} at once. */
    public record AllOf(java.util.List<MilestoneCriterion> criteria) implements MilestoneCriterion {
        public static final MapCodec<AllOf> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
                MilestoneCriterion.CODEC.listOf(1, Integer.MAX_VALUE).fieldOf("criteria").forGetter(AllOf::criteria)
        ).apply(instance, AllOf::new));

        public AllOf {
            criteria = java.util.List.copyOf(criteria);
        }

        @Override
        public java.util.List<MilestoneCriterion> children() {
            return criteria;
        }

        @Override
        public boolean isReached(MilestoneContext context) {
            for (MilestoneCriterion criterion : criteria) {
                if (!criterion.isReached(context)) {
                    return false;
                }
            }
            return true;
        }

        @Override
        public MapCodec<AllOf> codec() {
            return CODEC;
        }
    }

    /** A log: reached once {@code order} logs of {@code kind} have been decoded, so the log's own place in its kind is its order, from 1. */
    public record LogDecoded(ResourceLocation kind, int order) implements MilestoneCriterion {
        public static final MapCodec<LogDecoded> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
                com.voidreclaimer.registry.ModCodecs.ID.fieldOf("kind").forGetter(LogDecoded::kind),
                com.mojang.serialization.Codec.intRange(1, Integer.MAX_VALUE).fieldOf("order").forGetter(LogDecoded::order)
        ).apply(instance, LogDecoded::new));

        @Override
        public boolean isReached(MilestoneContext context) {
            return context.logsDecoded().getOrDefault(kind, 0) >= order;
        }

        @Override
        public MapCodec<LogDecoded> codec() {
            return CODEC;
        }
    }

    /**
     * Never reached by itself: only a schematic found in a wreck gives this milestone, so a recipe or a look that asks for it can come no other way.
     *
     * @param kind      the kind of wreck that can hold it, or any
     * @param minLength the shortest wreck that can hold it
     */
    public record Taught(java.util.Optional<ResourceLocation> kind, int minLength) implements MilestoneCriterion {
        public static final MapCodec<Taught> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
                com.voidreclaimer.registry.ModCodecs.ID.optionalFieldOf("kind").forGetter(Taught::kind),
                com.mojang.serialization.Codec.INT.optionalFieldOf("min_length", 0).forGetter(Taught::minLength)
        ).apply(instance, Taught::new));

        /** Whether a wreck of {@code kind} and {@code length} can hold it. */
        public boolean liesIn(ResourceLocation wreck, int length) {
            return length >= minLength && kind.map(wreck::equals).orElse(true);
        }

        @Override
        public boolean isReached(MilestoneContext context) {
            return false;
        }

        @Override
        public MapCodec<Taught> codec() {
            return CODEC;
        }
    }

    /** Every log there is has been decoded. */
    public record ArchiveComplete() implements MilestoneCriterion {
        public static final MapCodec<ArchiveComplete> CODEC = MapCodec.unit(new ArchiveComplete());

        @Override
        public boolean isReached(MilestoneContext context) {
            return context.archiveComplete();
        }

        @Override
        public MapCodec<ArchiveComplete> codec() {
            return CODEC;
        }
    }

    /** Reached immediately (the AI comes online). */
    public record Always() implements MilestoneCriterion {
        public static final Always INSTANCE = new Always();
        public static final MapCodec<Always> CODEC = MapCodec.unit(INSTANCE);

        @Override
        public boolean isReached(MilestoneContext context) {
            return true;
        }

        @Override
        public MapCodec<Always> codec() {
            return CODEC;
        }
    }

    /** Never reached by looking: a milestone that code grants ({@code Replicator.grant}), as the first Monolith's log is when one rises. */
    public record Never() implements MilestoneCriterion {
        public static final Never INSTANCE = new Never();
        public static final MapCodec<Never> CODEC = MapCodec.unit(INSTANCE);

        @Override
        public boolean isReached(MilestoneContext context) {
            return false;
        }

        @Override
        public MapCodec<Never> codec() {
            return CODEC;
        }
    }

    /** At least {@code count} sectors of ruined Earth restored, by anyone. */
    public record SectorsRestored(int count) implements MilestoneCriterion {
        public static final MapCodec<SectorsRestored> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
                ExtraCodecs.POSITIVE_INT.fieldOf("count").forGetter(SectorsRestored::count)
        ).apply(instance, SectorsRestored::new));

        @Override
        public boolean isReached(MilestoneContext context) {
            return context.sectorsRestored() >= count;
        }

        @Override
        public MapCodec<SectorsRestored> codec() {
            return CODEC;
        }
    }

    /** The Climate Shield is up, by anyone. */
    public record ShieldRaised() implements MilestoneCriterion {
        public static final MapCodec<ShieldRaised> CODEC = MapCodec.unit(new ShieldRaised());

        @Override
        public boolean isReached(MilestoneContext context) {
            return context.shieldUp();
        }

        @Override
        public MapCodec<ShieldRaised> codec() {
            return CODEC;
        }
    }

    /**
     * Having gathered at least {@code amount} dust of {@code kind} (from clouds or drilling). With no kind: of all kinds together,
     * or, with {@code ofOneKind}, of any one kind.
     */
    public record DustCollected(Optional<ResourceLocation> kind, float amount, boolean ofOneKind) implements MilestoneCriterion {
        public static final MapCodec<DustCollected> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
                ModCodecs.ID.optionalFieldOf("kind").forGetter(DustCollected::kind),
                ExtraCodecs.POSITIVE_FLOAT.fieldOf("amount").forGetter(DustCollected::amount),
                com.mojang.serialization.Codec.BOOL.optionalFieldOf("of_one_kind", false).forGetter(DustCollected::ofOneKind)
        ).apply(instance, DustCollected::new));

        public DustCollected(Optional<ResourceLocation> kind, float amount) {
            this(kind, amount, false);
        }

        @Override
        public boolean isReached(MilestoneContext context) {
            float gathered = kind.map(k -> context.collected().get(k))
                    .orElseGet(() -> ofOneKind ? context.collected().most() : context.collected().total());
            return gathered + 1.0E-4f >= amount;
        }

        @Override
        public MapCodec<DustCollected> codec() {
            return CODEC;
        }
    }

    /** Having gathered some dust of at least {@code count} different kinds. (The id keeps its old name, `dust_kinds_held`.) */
    public record DustKindsHeld(int count) implements MilestoneCriterion {
        public static final MapCodec<DustKindsHeld> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
                ExtraCodecs.POSITIVE_INT.fieldOf("count").forGetter(DustKindsHeld::count)
        ).apply(instance, DustKindsHeld::new));

        @Override
        public boolean isReached(MilestoneContext context) {
            return context.collected().kindsHeld() >= count;
        }

        @Override
        public MapCodec<DustKindsHeld> codec() {
            return CODEC;
        }
    }

    /** Having placed at least {@code count} blocks (by hand or with the Nanite Swarm). */
    public record BlocksPlaced(int count) implements MilestoneCriterion {
        public static final MapCodec<BlocksPlaced> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
                ExtraCodecs.POSITIVE_INT.fieldOf("count").forGetter(BlocksPlaced::count)
        ).apply(instance, BlocksPlaced::new));

        @Override
        public boolean isReached(MilestoneContext context) {
            return context.blocksPlaced() >= count;
        }

        @Override
        public MapCodec<BlocksPlaced> codec() {
            return CODEC;
        }
    }

    /** {@code kind} (or any kind when none is given) filled to capacity. */
    public record DustFull(Optional<ResourceLocation> kind) implements MilestoneCriterion {
        public static final MapCodec<DustFull> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
                ModCodecs.ID.optionalFieldOf("kind").forGetter(DustFull::kind)
        ).apply(instance, DustFull::new));

        @Override
        public boolean isReached(MilestoneContext context) {
            return kind.map(k -> context.dust().get(k) >= context.dustCapacity() - 1.0E-3f)
                    .orElseGet(() -> context.dust().anyKindFull(context.dustCapacity()));
        }

        @Override
        public MapCodec<DustFull> codec() {
            return CODEC;
        }
    }

    /**
     * At least {@code count} Dyson Shell Truss Modules have been launched, for everyone in the world: the first truss is a milestone of
     * its own (the owner's answer of 2026-11-24, Running page row n1123o-receiver-card), between the tiers, which count in fifties.
     */
    public record DysonTrusses(int count) implements MilestoneCriterion {
        public static final MapCodec<DysonTrusses> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
                ExtraCodecs.POSITIVE_INT.fieldOf("count").forGetter(DysonTrusses::count)
        ).apply(instance, DysonTrusses::new));

        @Override
        public boolean isReached(MilestoneContext context) {
            return context.dysonTrusses() >= count;
        }

        @Override
        public MapCodec<DysonTrusses> codec() {
            return CODEC;
        }
    }

    /**
     * At least {@code count} Dyson Swarm satellites have been launched ever, worn out ones too, for everyone in the world: the swarm's
     * logs at 100, 250 and 500 (the owner's answer of 2026-12-06, n1206f-swarm-log-count: launched ever, not alive).
     */
    public record DysonLaunched(long count) implements MilestoneCriterion {
        public static final MapCodec<DysonLaunched> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
                com.mojang.serialization.Codec.LONG.validate(value -> value > 0 ? com.mojang.serialization.DataResult.success(value)
                        : com.mojang.serialization.DataResult.error(() -> "count must be positive: " + value)).fieldOf("count").forGetter(DysonLaunched::count)
        ).apply(instance, DysonLaunched::new));

        @Override
        public boolean isReached(MilestoneContext context) {
            return context.dysonLaunched() >= count;
        }

        @Override
        public MapCodec<DysonLaunched> codec() {
            return CODEC;
        }
    }

    /** The Dyson Sphere has reached skybox tier {@code tier} (1 to 4), for everyone in the world. */
    public record DysonTier(int tier) implements MilestoneCriterion {
        public static final MapCodec<DysonTier> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
                com.mojang.serialization.Codec.intRange(1, 4).fieldOf("tier").forGetter(DysonTier::tier)
        ).apply(instance, DysonTier::new));

        @Override
        public boolean isReached(MilestoneContext context) {
            return context.dysonTier() >= tier;
        }

        @Override
        public MapCodec<DysonTier> codec() {
            return CODEC;
        }
    }

    /**
     * The player has held every item in {@code items} at some point (made, crafted, taken from a machine or picked up; the
     * Replicator checks the inventory about once a second).
     */
    public record ItemsMade(java.util.List<ResourceLocation> items) implements MilestoneCriterion {
        public static final MapCodec<ItemsMade> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
                ExtraCodecs.nonEmptyList(ModCodecs.ID.listOf()).fieldOf("items").forGetter(ItemsMade::items)
        ).apply(instance, ItemsMade::new));

        @Override
        public boolean isReached(MilestoneContext context) {
            return context.itemsMade().containsAll(items);
        }

        @Override
        public MapCodec<ItemsMade> codec() {
            return CODEC;
        }
    }

    /** The player has set foot in a dimension (recorded on every dimension change and login). */
    public record DimensionVisited(ResourceLocation dimension) implements MilestoneCriterion {
        public static final MapCodec<DimensionVisited> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
                ModCodecs.ID.fieldOf("dimension").forGetter(DimensionVisited::dimension)
        ).apply(instance, DimensionVisited::new));

        @Override
        public boolean isReached(MilestoneContext context) {
            return context.dimensionsVisited().contains(dimension);
        }

        @Override
        public MapCodec<DimensionVisited> codec() {
            return CODEC;
        }
    }

    /**
     * The player has found a kind of discovery: been near a run of it while it was under way ({@code discovery/DiscoveryFinds}). The id is a
     * {@code void_reclaimer:discovery_type}, such as {@code void_reclaimer:comet}; a bare one is ours.
     */
    public record Discovered(ResourceLocation discoveryType) implements MilestoneCriterion {
        public static final MapCodec<Discovered> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
                ModCodecs.ID.fieldOf("discovery_type").forGetter(Discovered::discoveryType)
        ).apply(instance, Discovered::new));

        @Override
        public boolean isReached(MilestoneContext context) {
            return context.discovered().contains(discoveryType);
        }

        @Override
        public MapCodec<Discovered> codec() {
            return CODEC;
        }
    }
}
