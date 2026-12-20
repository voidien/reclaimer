package com.voidreclaimer.replicator;

import com.voidreclaimer.api.milestone.MilestoneContext;
import com.voidreclaimer.api.milestone.MilestoneCriterion;
import com.voidreclaimer.dyson.DysonSphereData;
import com.voidreclaimer.dyson.DysonTiers;
import java.util.ArrayList;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

/**
 * How far a player has come toward a milestone, part by part, for the Objectives panel (the owner's answers of 2026-11-04): a share
 * from 0 to 1 and a line with the real numbers, "143 / 200 Metallic dust", "3 of 4 items made". Pure: names come through
 * {@link Names}, so a unit test needs no game. {@link MilestoneWhy} is the plain-text debug twin.
 */
public final class MilestoneProgress {
    private MilestoneProgress() {}

    /** What a line needs to name things: a dust kind, an item, a dimension, another milestone. */
    public interface Names {
        Component dustKind(ResourceLocation kind);

        Component item(ResourceLocation item);

        Component dimension(ResourceLocation dimension);
    }

    /** One part of what a milestone asks for: how far, from 0 to 1, and a line that says so. */
    public record Part(float share, Component line) {
        public boolean met() {
            return share >= 1f;
        }
    }

    /**
     * The parts a milestone's criterion asks for, an "all of" spread into its own parts. A part that waits on another milestone is left
     * out: the Objectives panel only shows a milestone once those are reached.
     */
    public static List<Part> parts(MilestoneCriterion criterion, MilestoneContext context, Names names) {
        return parts(criterion, context, names, null);
    }

    /**
     * The same, with the Dyson Sphere's counts when the caller knows them: a tier's part then counts launches, "1 / 51 satellites (tier 2)", and
     * its share is the launches' (n1123d-objective-bar-launches). With none it counts tiers, as a context alone can.
     */
    public static List<Part> parts(MilestoneCriterion criterion, MilestoneContext context, Names names, @Nullable DysonSphereData dyson) {
        List<Part> parts = new ArrayList<>();
        collect(criterion, context, names, dyson, parts);
        return parts;
    }

    /** The whole milestone's share: its parts' average, or all of it with no parts. */
    public static float share(List<Part> parts) {
        if (parts.isEmpty()) {
            return 1f;
        }
        float sum = 0f;
        for (Part part : parts) {
            sum += part.share();
        }
        return sum / parts.size();
    }

    /** The line to show for a milestone: its first part not yet met, or its first part if all are. */
    public static Component line(List<Part> parts) {
        for (Part part : parts) {
            if (!part.met()) {
                return part.line();
            }
        }
        return parts.isEmpty() ? Component.empty() : parts.get(0).line();
    }

    private static void collect(MilestoneCriterion criterion, MilestoneContext context, Names names, @Nullable DysonSphereData dyson, List<Part> parts) {
        if (criterion instanceof MilestoneCriteria.AllOf all) {
            for (MilestoneCriterion part : all.criteria()) {
                collect(part, context, names, dyson, parts);
            }
            return;
        }
        if (criterion instanceof MilestoneCriteria.MilestoneReached) {
            return;
        }
        if (dyson != null && criterion instanceof MilestoneCriteria.DysonTier tier) {
            parts.add(dysonPart(tier.tier(), context.dysonTier(), dyson));
            return;
        }
        parts.add(part(criterion, context, names));
    }

    /** A Dyson tier counted in launches: the tier reached is all of it, whatever got it there (trusses take over from satellites). */
    private static Part dysonPart(int asked, int tierNow, DysonSphereData dyson) {
        DysonTiers.Toward toward = DysonTiers.toward(asked, dyson.satellites(), dyson.trusses(), dyson.latticeStart(), dyson.shellTotal(), dyson.tierReached());
        boolean met = tierNow >= asked;
        long have = met ? toward.need() : toward.have();
        boolean one = toward.need() == 1;
        String name = toward.trusses() ? one ? "dyson_truss" : "dyson_trusses" : one ? "dyson_satellite" : "dyson_satellites";
        return new Part(met ? 1f : toward.share(), key(name, Math.min(tierNow, asked), asked, have, toward.need()));
    }

    private static Part part(MilestoneCriterion criterion, MilestoneContext context, Names names) {
        if (criterion instanceof MilestoneCriteria.DustCollected dust) {
            float gathered = dust.kind().map(kind -> context.collected().get(kind))
                    .orElseGet(() -> dust.ofOneKind() ? context.collected().most() : context.collected().total());
            Component line = dust.kind().isPresent()
                    ? key("dust_kind", whole(gathered), whole(dust.amount()), names.dustKind(dust.kind().get()))
                    : key(dust.ofOneKind() ? "dust_one_kind" : "dust_all", whole(gathered), whole(dust.amount()));
            return new Part(share(gathered, dust.amount()), line);
        }
        if (criterion instanceof MilestoneCriteria.DustKindsHeld kinds) {
            int held = context.collected().kindsHeld();
            return new Part(share(held, kinds.count()), key(kinds.count() == 1 ? "dust_kinds_one" : "dust_kinds", Math.min(held, kinds.count()), kinds.count()));
        }
        if (criterion instanceof MilestoneCriteria.DustFull full) {
            float held = full.kind().map(kind -> context.dust().get(kind)).orElseGet(() -> context.dust().most());
            Component line = full.kind().isPresent()
                    ? key("dust_full_kind", whole(held), whole(context.dustCapacity()), names.dustKind(full.kind().get()))
                    : key("dust_full", whole(held), whole(context.dustCapacity()));
            return new Part(share(held, context.dustCapacity()), line);
        }
        if (criterion instanceof MilestoneCriteria.BlocksPlaced blocks) {
            int placed = Math.min(context.blocksPlaced(), blocks.count());
            return new Part(share(placed, blocks.count()), key("blocks", placed, blocks.count()));
        }
        if (criterion instanceof MilestoneCriteria.DysonTier tier) {
            return new Part(share(context.dysonTier(), tier.tier()), key("dyson", Math.min(context.dysonTier(), tier.tier()), tier.tier()));
        }
        if (criterion instanceof MilestoneCriteria.DysonTrusses trusses) {
            long launched = Math.min(context.dysonTrusses(), trusses.count());
            return new Part(share(launched, trusses.count()), key(trusses.count() == 1 ? "trusses_one" : "trusses", launched, trusses.count()));
        }
        if (criterion instanceof MilestoneCriteria.DysonLaunched launched) {
            long have = Math.min(context.dysonLaunched(), launched.count());
            return new Part(share(have, launched.count()), key("satellites_launched", have, launched.count()));
        }
        if (criterion instanceof MilestoneCriteria.ItemsMade made) {
            List<ResourceLocation> missing = made.items().stream().filter(id -> !context.itemsMade().contains(id)).toList();
            int have = made.items().size() - missing.size();
            Component line = made.items().size() == 1
                    ? key(missing.isEmpty() ? "item_made" : "item_to_make", names.item(made.items().get(0)))
                    : missing.isEmpty() ? key("items", have, made.items().size()) : key("items_next", have, made.items().size(), names.item(missing.get(0)));
            return new Part(share(have, made.items().size()), line);
        }
        if (criterion instanceof MilestoneCriteria.DimensionVisited visited) {
            boolean been = context.dimensionsVisited().contains(visited.dimension());
            return new Part(been ? 1f : 0f, key("dimension", names.dimension(visited.dimension())));
        }
        if (criterion instanceof MilestoneCriteria.SectorsRestored sectors) {
            int restored = Math.min(context.sectorsRestored(), sectors.count());
            return new Part(share(restored, sectors.count()), key("sectors", restored, sectors.count()));
        }
        if (criterion instanceof MilestoneCriteria.ShieldRaised) {
            return new Part(context.shieldUp() ? 1f : 0f, key("shield"));
        }
        boolean met = criterion.isReached(context);
        return new Part(met ? 1f : 0f, key("other"));
    }

    private static Component key(String name, Object... args) {
        return Component.translatable("objective.void_reclaimer." + name, args);
    }

    private static float share(float done, float needed) {
        return needed <= 0f ? 1f : Math.max(0f, Math.min(1f, done / needed));
    }

    private static int whole(float amount) {
        return (int) Math.floor(amount + 1e-4f);
    }

    /**
     * Whether a milestone is a discovery rather than a goal (a schematic a wreck teaches, a relic log, the whole archive, a comet or other
     * discovery found): the Objectives
     * panel leaves those to be found.
     */
    public static boolean discovery(MilestoneCriterion criterion) {
        if (criterion instanceof MilestoneCriteria.AllOf all) {
            return all.criteria().stream().anyMatch(MilestoneProgress::discovery);
        }
        return criterion instanceof MilestoneCriteria.Taught || criterion instanceof MilestoneCriteria.LogDecoded || criterion instanceof MilestoneCriteria.Discovered
                || criterion instanceof MilestoneCriteria.ArchiveComplete || criterion instanceof MilestoneCriteria.Always || criterion instanceof MilestoneCriteria.Never;
    }
}
