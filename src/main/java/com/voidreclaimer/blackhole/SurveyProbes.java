package com.voidreclaimer.blackhole;

import com.voidreclaimer.Config;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.api.event.BlackHoleFoundEvent;
import com.voidreclaimer.api.event.ProbeLandedEvent;
import com.voidreclaimer.registry.ModTags;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;

/**
 * A Survey Probe (black holes Phase 3 PR 4, the owner's answers of 2026-11-14): a probe payload tagged
 * {@code #void_reclaimer:black_hole_surveys} that, where it lands, finds every black hole within {@code blackHoles.surveyProbeRange} blocks for
 * good ({@link BlackHoles#find}, {@link BlackHoleFoundEvent#SURVEYED}), and tells its owner how many. It is used up
 * ({@code #void_reclaimer:used_up_on_landing}, so the probe puts nothing out). Only where the level has black holes: deep space.
 */
@EventBusSubscriber(modid = VoidReclaimer.MOD_ID)
public final class SurveyProbes {
    private SurveyProbes() {}

    @SubscribeEvent
    static void onProbeLanded(ProbeLandedEvent event) {
        if (!event.payload().is(ModTags.BLACK_HOLE_SURVEYS)) {
            return;
        }
        ServerLevel level = event.level();
        ServerPlayer owner = event.owner() == null ? null : level.getServer().getPlayerList().getPlayer(event.owner());
        int range = Config.SURVEY_PROBE_RANGE.get();
        List<BlackHoles.Hole> within = survey(level, Vec3.atCenterOf(event.pos()), range, owner);
        if (owner != null) {
            owner.displayClientMessage(told(within.size(), range).withStyle(ChatFormatting.LIGHT_PURPLE), false);
        }
    }

    /** What a probe tells its owner: none within the range, one, or how many, so it reads "felt one black hole", not "1 black holes". */
    static MutableComponent told(int holes, int range) {
        if (holes == 0) {
            return Component.translatable("message.void_reclaimer.survey_probe.none", range);
        }
        return Component.translatable(holes == 1 ? "message.void_reclaimer.survey_probe.some_one" : "message.void_reclaimer.survey_probe.some", holes, range);
    }

    /**
     * Finds every black hole of {@code level} within {@code range} blocks of {@code at}, by its true distance, for good, with
     * {@code finder} as who found it; returns those within range, found before or now, nearest first. None where the level has none.
     */
    public static List<BlackHoles.Hole> survey(ServerLevel level, Vec3 at, double range, @Nullable ServerPlayer finder) {
        BlackHoleField field = BlackHoles.fieldOf(level);
        List<BlackHoles.Hole> within = new ArrayList<>();
        if (field == null || range <= 0) {
            return within;
        }
        for (BlackHoleField.Spot spot : field.near(at.x, at.z, range)) {
            if (spot.centre().distanceTo(at) <= range) {
                BlackHoles.Hole hole = BlackHoles.of(level, spot);
                if (hole != null) {
                    within.add(hole);
                }
            }
        }
        within.sort(Comparator.comparingDouble(hole -> hole.centre().distanceTo(at)));
        within.forEach(hole -> BlackHoles.find(level, hole, BlackHoleFoundEvent.SURVEYED, finder));
        return within;
    }
}
