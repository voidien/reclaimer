package com.voidreclaimer.replicator;

import com.voidreclaimer.api.milestone.Milestone;
import com.voidreclaimer.api.milestone.MilestoneContext;
import com.voidreclaimer.api.milestone.MilestoneCriterion;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;

/**
 * The milestones a player works toward next, for the Objectives panel at the top of the Codex's Journal (the owner's answers of 2026-11-04):
 * in milestone order, those not reached whose own prerequisites are, leaving out discoveries (what a wreck teaches, relic logs). Pure.
 */
public final class Objectives {
    /** How many the panel shows. */
    public static final int SHOWN = 3;

    private Objectives() {}

    /** One objective: the milestone, how far toward it from 0 to 1, and the line with its numbers. */
    public record Objective(ResourceKey<Milestone> key, float share, Component line) {}

    /** Up to {@code count} objectives, from {@code ordered} (all milestones, in their order) as {@code context} stands. */
    public static List<Objective> next(List<Milestones.Entry> ordered, MilestoneContext context, MilestoneProgress.Names names, int count) {
        return next(ordered, context, names, count, null);
    }

    /** The same, a Dyson tier counted in launches when the sphere's counts are given ({@link MilestoneProgress#parts}). */
    public static List<Objective> next(List<Milestones.Entry> ordered, MilestoneContext context, MilestoneProgress.Names names, int count,
                                       @javax.annotation.Nullable com.voidreclaimer.dyson.DysonSphereData dyson) {
        List<Objective> next = new ArrayList<>();
        for (Milestones.Entry entry : ordered) {
            if (next.size() >= count) {
                break;
            }
            MilestoneCriterion criterion = entry.milestone().criterion();
            if (context.reached().contains(entry.key().location()) || MilestoneProgress.discovery(criterion) || !prerequisitesMet(criterion, context)) {
                continue;
            }
            List<MilestoneProgress.Part> parts = MilestoneProgress.parts(criterion, context, names, dyson);
            next.add(new Objective(entry.key(), MilestoneProgress.share(parts), MilestoneProgress.line(parts)));
        }
        return next;
    }

    /** Whether every milestone {@code criterion} waits on is reached. */
    static boolean prerequisitesMet(MilestoneCriterion criterion, MilestoneContext context) {
        if (criterion instanceof MilestoneCriteria.AllOf all) {
            return all.criteria().stream().allMatch(part -> prerequisitesMet(part, context));
        }
        if (criterion instanceof MilestoneCriteria.MilestoneReached after) {
            return context.reached().contains(after.milestone());
        }
        return true;
    }
}
