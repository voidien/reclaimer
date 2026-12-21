package com.voidreclaimer.replicator;

import com.voidreclaimer.api.milestone.MilestoneContext;
import com.voidreclaimer.api.milestone.MilestoneCriterion;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.resources.ResourceLocation;

/**
 * Says, one line per part, what a milestone's criterion asks for and how far a player has come: for
 * {@code /void_reclaimer milestone why}. Plain text, for a debug command, and pure, so it is unit-tested.
 */
public final class MilestoneWhy {
    private MilestoneWhy() {}

    public static List<String> explain(MilestoneCriterion criterion, MilestoneContext context) {
        List<String> lines = new ArrayList<>();
        explain(criterion, context, "", lines);
        return lines;
    }

    private static void explain(MilestoneCriterion criterion, MilestoneContext context, String indent, List<String> lines) {
        String mark = criterion.isReached(context) ? "[met] " : "[ ]   ";
        if (criterion instanceof MilestoneCriteria.AllOf all) {
            lines.add(indent + mark + "all of these:");
            for (MilestoneCriterion part : all.criteria()) {
                explain(part, context, indent + "  ", lines);
            }
            return;
        }
        lines.add(indent + mark + describe(criterion, context));
    }

    private static String describe(MilestoneCriterion criterion, MilestoneContext context) {
        if (criterion instanceof MilestoneCriteria.MilestoneReached after) {
            return "milestone " + after.milestone() + (context.reached().contains(after.milestone()) ? " reached" : " not reached yet");
        }
        if (criterion instanceof MilestoneCriteria.DustCollected dust) {
            float gathered = dust.kind().map(k -> context.collected().get(k))
                    .orElseGet(() -> dust.ofOneKind() ? context.collected().most() : context.collected().total());
            String which = dust.kind().map(ResourceLocation::toString).orElse(dust.ofOneKind() ? "the most of one kind" : "all kinds together");
            return "dust gathered, " + which + ": " + whole(gathered) + "/" + whole(dust.amount());
        }
        if (criterion instanceof MilestoneCriteria.DustKindsHeld kinds) {
            return "kinds of dust gathered: " + context.collected().kindsHeld() + "/" + kinds.count();
        }
        if (criterion instanceof MilestoneCriteria.DustFull full) {
            float held = full.kind().map(k -> context.dust().get(k)).orElseGet(() -> context.dust().most());
            return "dust store full, " + full.kind().map(ResourceLocation::toString).orElse("any kind") + ": " + whole(held) + "/" + whole(context.dustCapacity());
        }
        if (criterion instanceof MilestoneCriteria.BlocksPlaced blocks) {
            return "blocks placed: " + Math.min(context.blocksPlaced(), blocks.count()) + "/" + blocks.count();
        }
        if (criterion instanceof MilestoneCriteria.DysonTier tier) {
            return "Dyson Sphere tier: " + context.dysonTier() + "/" + tier.tier();
        }
        if (criterion instanceof MilestoneCriteria.DysonTrusses trusses) {
            return "Dyson truss modules launched: " + Math.min(context.dysonTrusses(), trusses.count()) + "/" + trusses.count();
        }
        if (criterion instanceof MilestoneCriteria.DysonLaunched launched) {
            return "Dyson satellites launched ever: " + Math.min(context.dysonLaunched(), launched.count()) + "/" + launched.count();
        }
        if (criterion instanceof MilestoneCriteria.ItemsMade made) {
            List<ResourceLocation> missing = made.items().stream().filter(id -> !context.itemsMade().contains(id)).toList();
            return "items made: " + (made.items().size() - missing.size()) + "/" + made.items().size() + (missing.isEmpty() ? "" : ", missing " + missing);
        }
        if (criterion instanceof MilestoneCriteria.DimensionVisited visited) {
            return "set foot in " + visited.dimension() + (context.dimensionsVisited().contains(visited.dimension()) ? "" : ": not yet");
        }
        if (criterion instanceof MilestoneCriteria.Discovered found) {
            return "found a " + found.discoveryType() + (context.discovered().contains(found.discoveryType()) ? "" : ": not yet");
        }
        if (criterion instanceof MilestoneCriteria.SectorsRestored sectors) {
            return "sectors restored: " + context.sectorsRestored() + "/" + sectors.count();
        }
        if (criterion instanceof MilestoneCriteria.LogDecoded log) {
            return "logs of " + log.kind() + " decoded: " + context.logsDecoded().getOrDefault(log.kind(), 0) + "/" + log.order();
        }
        if (criterion instanceof MilestoneCriteria.ShieldRaised) {
            return "the Climate Shield raised" + (context.shieldUp() ? "" : ": not yet");
        }
        if (criterion instanceof MilestoneCriteria.ArchiveComplete) {
            return "every log in the archive decoded" + (context.archiveComplete() ? "" : ": not yet");
        }
        if (criterion instanceof MilestoneCriteria.Taught) {
            return "taught by a schematic found in a wreck";
        }
        if (criterion instanceof MilestoneCriteria.Always) {
            return "reached on coming online";
        }
        if (criterion instanceof MilestoneCriteria.Never) {
            return "granted by the game when it happens, never by a check";
        }
        return criterion.getClass().getSimpleName();
    }

    private static String whole(float amount) {
        return Integer.toString((int) Math.floor(amount + 1.0E-4f));
    }
}
