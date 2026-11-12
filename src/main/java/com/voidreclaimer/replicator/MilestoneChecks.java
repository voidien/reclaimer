package com.voidreclaimer.replicator;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.api.milestone.MilestoneCriterion;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.server.ServerStartedEvent;

/**
 * What is wrong with the milestones a server loaded, said once in the log as it starts: a {@code milestone_reached} that names a
 * milestone nobody registered can never be met, so the milestone behind it (and every recipe it gates) is locked for good, and a
 * datapack maker sees nothing. One that names a milestone ordered after its own still works, but its log entry lands above the
 * one it waited for.
 */
@EventBusSubscriber(modid = VoidReclaimer.MOD_ID)
public final class MilestoneChecks {
    private MilestoneChecks() {}

    /**
     * One line for each {@code milestone_reached} that names an unknown milestone, or one that sorts after the milestone asking.
     *
     * @param entries every milestone, in checking order ({@link Milestones#all})
     */
    public static List<String> problems(List<Milestones.Entry> entries) {
        Map<ResourceLocation, Integer> places = new HashMap<>();
        for (int i = 0; i < entries.size(); i++) {
            places.put(entries.get(i).key().location(), i);
        }
        List<String> problems = new ArrayList<>();
        for (int i = 0; i < entries.size(); i++) {
            ResourceLocation id = entries.get(i).key().location();
            for (MilestoneCriterion part : MilestoneCriteria.parts(entries.get(i).milestone().criterion())) {
                if (part instanceof MilestoneCriteria.MilestoneReached after) {
                    Integer place = places.get(after.milestone());
                    if (place == null) {
                        problems.add("Milestone " + id + " waits for " + after.milestone() + ", which does not exist: it can never be reached");
                    } else if (place > i) {
                        problems.add("Milestone " + id + " waits for " + after.milestone() + ", which is ordered after it: give " + id
                                + " a higher order, or its log entry comes first");
                    } else if (place == i) {
                        problems.add("Milestone " + id + " waits for itself: it can never be reached");
                    }
                }
            }
        }
        return problems;
    }

    @SubscribeEvent
    public static void onServerStarted(ServerStartedEvent event) {
        problems(Milestones.all(event.getServer().registryAccess())).forEach(VoidReclaimer.LOGGER::warn);
    }
}
