package com.voidreclaimer.command;

import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.voidreclaimer.api.discovery.Discovery;
import com.voidreclaimer.api.discovery.DiscoveryRun;
import com.voidreclaimer.discovery.DiscoveryClock;
import com.voidreclaimer.discovery.DiscoverySchedule;
import com.voidreclaimer.discovery.DiscoveryTicker;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.commands.arguments.ResourceLocationArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.Vec3;

/**
 * {@code debug discovery list|start ID|end|next}: the discovery clock of the level the command runs in. {@code list} and {@code next} only
 * read; {@code start} starts one now where the command runs (its type may move the spot), {@code end} ends every run under way here.
 */
final class DiscoveryCommand {
    private DiscoveryCommand() {}

    static LiteralArgumentBuilder<CommandSourceStack> node() {
        return Commands.literal("discovery")
                .then(Commands.literal("list").executes(ctx -> list(ctx.getSource())))
                .then(Commands.literal("next").executes(ctx -> next(ctx.getSource())))
                .then(Commands.literal("end").executes(ctx -> end(ctx.getSource())))
                .then(Commands.literal("found").executes(ctx -> found(ctx.getSource())))
                .then(Commands.literal("start")
                        .then(Commands.argument("id", ResourceLocationArgument.id())
                                .suggests((ctx, builder) -> SharedSuggestionProvider.suggestResource(DiscoveryTicker.registry(ctx.getSource().getLevel()).keySet(), builder))
                                .executes(ctx -> start(ctx.getSource(), ResourceLocationArgument.getId(ctx, "id")))));
    }

    /** Each line of {@code list} for {@code level}: every entry of this dimension, every run, saved rows no pack has, and rocks waiting to load. */
    static List<String> lines(ServerLevel level) {
        var registry = DiscoveryTicker.registry(level);
        long now = level.getGameTime();
        DiscoveryClock clock = DiscoveryClock.of(level);
        List<String> lines = new ArrayList<>();
        for (var holder : registry.entrySet()) {
            Discovery entry = holder.getValue();
            if (!entry.dimensions().contains(level.dimension())) {
                continue;
            }
            ResourceLocation id = holder.getKey().location();
            Long next = clock.next().get(id);
            String when = next == null ? "not planned yet" : next == DiscoverySchedule.NEVER ? "only by command"
                    : "next in " + Math.max(0, (next - now) / DiscoverySchedule.TICKS_A_SECOND) + " s";
            lines.add(id + " (" + com.voidreclaimer.registry.ModRegistries.DISCOVERY_TYPES.getKey(entry.settings().type()) + "): " + when);
        }
        for (DiscoveryRun run : clock.runs()) {
            Discovery entry = registry.get(run.entry());
            // Where it is now, which for a comet or a drifting wreck is not where it was planned.
            String place = entry == null ? ", no pack has it: kept as saved" : ", now at " + spot(entry.settings().where(level, run, entry));
            lines.add("under way: " + run.entry() + ", ends in " + Math.max(0, (run.endTick() - now) / DiscoverySchedule.TICKS_A_SECOND) + " s, planned at "
                    + spot(run.spot()) + place);
        }
        for (Map.Entry<ResourceLocation, Long> row : clock.next().entrySet()) {
            if (!registry.containsKey(row.getKey())) {
                lines.add("kept: " + row.getKey() + ", no pack has it, never started");
            }
        }
        List<DiscoveryClock.Orphan> orphans = clock.orphans();
        if (!orphans.isEmpty()) {
            lines.add("rocks of ended runs waiting to load, kept as drifting rocks then: " + orphans.size() + ": " + String.join(", ",
                    orphans.stream().limit(5).map(row -> row.ship().toString().substring(0, 8)).toList()) + (orphans.size() > 5 ? ", ..." : ""));
        }
        if (lines.isEmpty()) {
            lines.add("No discoveries in " + level.dimension().location());
        }
        return lines;
    }

    private static String spot(Vec3 at) {
        return String.format(java.util.Locale.ROOT, "%.0f %.0f %.0f", at.x, at.y, at.z);
    }

    private static int list(CommandSourceStack source) {
        List<String> lines = lines(source.getLevel());
        lines.forEach(line -> source.sendSuccess(() -> Component.literal(line), false));
        return lines.size();
    }

    private static int next(CommandSourceStack source) {
        ServerLevel level = source.getLevel();
        var soonest = DiscoveryTicker.soonest(level);
        if (soonest.isEmpty()) {
            source.sendSuccess(() -> Component.literal("Nothing planned in " + level.dimension().location()), false);
            return 0;
        }
        long seconds = Math.max(0, (soonest.get().getValue() - level.getGameTime()) / DiscoverySchedule.TICKS_A_SECOND);
        source.sendSuccess(() -> Component.literal("Next: " + soonest.get().getKey() + " in " + seconds + " s"), false);
        return 1;
    }

    /** Read-only: the kinds of discovery the player running it has found, in the order found. */
    private static int found(CommandSourceStack source) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        java.util.List<ResourceLocation> types = source.getPlayerOrException().getData(com.voidreclaimer.registry.ModAttachments.DISCOVERY_FINDS).types();
        source.sendSuccess(() -> Component.literal(types.isEmpty() ? "Found nothing yet"
                : "Found " + types.size() + ": " + String.join(", ", types.stream().map(ResourceLocation::toString).toList())), false);
        return types.size();
    }

    private static int end(CommandSourceStack source) {
        int ended = DiscoveryTicker.endAll(source.getLevel());
        source.sendSuccess(() -> Component.literal("Ended " + ended + " discovery run" + (ended == 1 ? "" : "s")), true);
        return ended;
    }

    private static int start(CommandSourceStack source, ResourceLocation typed) {
        ServerLevel level = source.getLevel();
        // "comet" is ours.
        ResourceLocation id = BareIds.ours(typed, DiscoveryTicker.registry(level)::containsKey);
        var run = DiscoveryTicker.start(level, id, source.getPosition());
        if (run.isEmpty()) {
            source.sendFailure(Component.literal("Not started: " + id + " (no such discovery in " + level.dimension().location() + ", or a listener said no)"));
            return 0;
        }
        source.sendSuccess(() -> Component.literal("Started " + id + ", ends in " + (run.get().endTick() - run.get().startTick()) / DiscoverySchedule.TICKS_A_SECOND + " s"), true);
        return 1;
    }
}
