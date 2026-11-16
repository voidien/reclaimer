package com.voidreclaimer.command;

import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.voidreclaimer.api.body.Chassis;
import com.voidreclaimer.body.BuiltinBodies;
import com.voidreclaimer.debug.showcase.Exhibit;
import com.voidreclaimer.debug.showcase.Showcase;
import com.voidreclaimer.debug.showcase.ShowcaseBuilder;
import com.voidreclaimer.debug.showcase.ShowcaseGrid;
import com.voidreclaimer.debug.showcase.ShowcaseKit;
import com.voidreclaimer.debug.showcase.ShowcaseState;
import com.voidreclaimer.debug.showcase.Site;
import com.voidreclaimer.debug.showcase.Tour;
import com.voidreclaimer.debug.showcase.Wing;
import com.voidreclaimer.debug.showcase.factory.FactoryRuns;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Stream;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;

/**
 * {@code /void_reclaimer showcase}: the showcase world (the owner's plan of 2026-11-04), {@code docs/showcase/README.md}. Exhibit and
 * wing names are arguments, so a new exhibit adds no command word.
 * <ul>
 *   <li>{@code showcase build [all|hub|<wing>|<exhibit>]}: builds it (again), a little at a time</li>
 *   <li>{@code showcase tour [next|prev|hub|<wing>|<exhibit>]}: goes there and reads its label</li>
 *   <li>{@code showcase run <exhibit>}: starts a built factory exhibit as its label says, motors up and fed</li>
 *   <li>{@code showcase list}: what is built, and what the builder is doing</li>
 *   <li>{@code showcase kit [drone|mech|ship|shuttle|titan]}: every milestone, full reserves, a full body (Mech unless named)</li>
 *   <li>{@code showcase cancel}: drops every build waiting or under way</li>
 * </ul>
 */
final class ShowcaseCommand {
    private static final Map<String, ResourceKey<Chassis>> CHASSIS = new LinkedHashMap<>();

    static {
        CHASSIS.put("drone", BuiltinBodies.DRONE);
        CHASSIS.put("mech", BuiltinBodies.MECH);
        CHASSIS.put("ship", BuiltinBodies.SHIP);
        CHASSIS.put("shuttle", BuiltinBodies.SHUTTLE);
        CHASSIS.put("titan", BuiltinBodies.TITAN);
    }

    private ShowcaseCommand() {}

    static LiteralArgumentBuilder<CommandSourceStack> node() {
        return Commands.literal("showcase")
                .then(Commands.literal("build")
                        .executes(ctx -> build(ctx.getSource(), "all"))
                        .then(Commands.argument("target", StringArgumentType.word())
                                .suggests((ctx, builder) -> SharedSuggestionProvider.suggest(targets(true), builder))
                                .executes(ctx -> build(ctx.getSource(), StringArgumentType.getString(ctx, "target")))))
                .then(Commands.literal("tour")
                        .executes(ctx -> tour(ctx.getSource(), "hub"))
                        .then(Commands.argument("where", StringArgumentType.word())
                                .suggests((ctx, builder) -> SharedSuggestionProvider.suggest(Stream.concat(Stream.of("next", "prev"), targets(false).stream()), builder))
                                .executes(ctx -> tour(ctx.getSource(), StringArgumentType.getString(ctx, "where")))))
                .then(Commands.literal("run")
                        .then(Commands.argument("exhibit", StringArgumentType.word())
                                .suggests((ctx, builder) -> SharedSuggestionProvider.suggest(FactoryRuns.ids(), builder))
                                .executes(ctx -> run(ctx.getSource(), StringArgumentType.getString(ctx, "exhibit")))))
                .then(Commands.literal("list").executes(ctx -> list(ctx.getSource())))
                .then(Commands.literal("what").executes(ctx -> what(ctx.getSource())))
                .then(Commands.literal("kit")
                        .executes(ctx -> kit(ctx.getSource(), "mech"))
                        .then(Commands.argument("chassis", StringArgumentType.word())
                                .suggests((ctx, builder) -> SharedSuggestionProvider.suggest(CHASSIS.keySet(), builder))
                                .executes(ctx -> kit(ctx.getSource(), StringArgumentType.getString(ctx, "chassis")))))
                .then(Commands.literal("cancel").executes(ctx -> {
                    ShowcaseBuilder.queue().cancel();
                    ctx.getSource().sendSuccess(() -> Component.literal("Showcase: every build dropped"), true);
                    return 1;
                }));
    }

    /** Everything a build or tour can name: the wings, then every exhibit, and {@code all} for a build. */
    private static List<String> targets(boolean all) {
        List<String> targets = new ArrayList<>();
        if (all) {
            targets.add("all");
        }
        for (Wing wing : Wing.values()) {
            if (wing != Wing.HUB) {
                targets.add(wing.id());
            }
        }
        Showcase.all().forEach(exhibit -> targets.add(exhibit.id()));
        return targets;
    }

    /** The exhibits a target names, or none. */
    private static List<Exhibit> named(String target) {
        if (target.equals("all")) {
            return Showcase.all();
        }
        for (Wing wing : Wing.values()) {
            if (wing.id().equals(target)) {
                return Showcase.byWing(wing);
            }
        }
        return Showcase.byId(target).map(List::of).orElse(List.of());
    }

    private static int build(CommandSourceStack source, String target) {
        List<Exhibit> exhibits = named(target);
        if (exhibits.isEmpty()) {
            source.sendFailure(Component.literal("Showcase: no exhibit or wing called " + target + "; see showcase list"));
            return 0;
        }
        UUID owner = source.getEntity() instanceof ServerPlayer player ? player.getUUID() : null;
        int queued = 0;
        for (Exhibit exhibit : exhibits) {
            Site site = Showcase.site(source.getServer(), exhibit, ShowcaseGrid.WORLD, owner, Set.of());
            if (site == null) {
                source.sendFailure(Component.literal("Showcase: no level for " + exhibit.id()));
                continue;
            }
            ShowcaseBuilder.build(site, text -> source.sendSuccess(() -> Component.literal("Showcase: " + text), false));
            queued++;
        }
        int count = queued;
        source.sendSuccess(() -> Component.literal("Showcase: building " + count + " exhibit" + (count == 1 ? "" : "s")
                + "; tour them with showcase tour, or watch showcase list"), true);
        return count;
    }

    private static int tour(CommandSourceStack source, String where) throws CommandSyntaxException {
        ServerPlayer player = source.getPlayerOrException();
        if (com.voidreclaimer.link.Links.state(player).linked()) {
            source.sendFailure(Component.literal("Showcase: come back from your shell first"));
            return 0;
        }
        Exhibit exhibit = switch (where) {
            case "next" -> Tour.step(player, 1);
            case "prev" -> Tour.step(player, -1);
            default -> named(where).stream().findFirst().orElse(null);
        };
        if (exhibit == null) {
            source.sendFailure(Component.literal("Showcase: no exhibit or wing called " + where));
            return 0;
        }
        return Tour.go(player, exhibit) ? 1 : 0;
    }

    /** Starts a built factory exhibit as a visitor following its label would (i093): a quick look without the steps. */
    private static int run(CommandSourceStack source, String id) {
        Exhibit exhibit = Showcase.byId(id).orElse(null);
        if (exhibit == null || !FactoryRuns.ids().contains(id)) {
            source.sendFailure(Component.literal("Showcase: " + id + " has nothing to start; these do: " + String.join(", ", FactoryRuns.ids())));
            return 0;
        }
        if (ShowcaseState.of(source.getServer()).of(id).isEmpty()) {
            source.sendFailure(Component.literal("Showcase: " + id + " is not built; build it with showcase build " + id));
            return 0;
        }
        UUID owner = source.getEntity() instanceof ServerPlayer player ? player.getUUID() : null;
        Site site = Tour.site(source.getServer(), exhibit, owner);
        if (site == null) {
            source.sendFailure(Component.literal("Showcase: no level for " + id));
            return 0;
        }
        FactoryRuns.Outcome outcome = FactoryRuns.begin(site);
        if (!outcome.started()) {
            source.sendFailure(Component.literal("Showcase: " + outcome.text()));
            return 0;
        }
        source.sendSuccess(() -> Component.literal("Showcase: " + outcome.text()), true);
        return 1;
    }

    private static int what(CommandSourceStack source) throws CommandSyntaxException {
        ServerPlayer player = source.getPlayerOrException();
        Tour.Answer answer = Tour.what(player, exhibit -> Tour.site(player, exhibit));
        if (!answer.named()) {
            source.sendFailure(Component.literal("Showcase: " + answer.text()));
            return 0;
        }
        source.sendSuccess(() -> Component.literal("Showcase: " + answer.text()), false);
        return 1;
    }

    private static int list(CommandSourceStack source) {
        var queue = ShowcaseBuilder.queue();
        String working = queue.working();
        source.sendSuccess(() -> Component.literal("Showcase builder: " + (working == null ? "idle" : "building " + working + ", " + queue.waiting() + " waiting")), false);
        ShowcaseState state = ShowcaseState.of(source.getServer());
        String version = ShowcaseBuilder.version();
        for (Exhibit exhibit : Showcase.all()) {
            String status = state.of(exhibit.id()).map(built -> (built.version().equals(version) ? "built" : "built by " + built.version())
                    + " at " + built.anchor().toShortString()).orElse("not built");
            // Where its view is, for tools/showcase.sh's photographs: x y z yaw pitch, in its own dimension.
            Site site = Tour.site(source.getServer(), exhibit, null);
            String view = site == null ? "" : viewLine(exhibit.view(site));
            source.sendSuccess(() -> Component.literal(exhibit.wing().id() + " " + exhibit.id() + ": " + status + view), false);
        }
        return Showcase.all().size();
    }

    private static String viewLine(com.voidreclaimer.debug.TestScenes.View view) {
        return String.format(java.util.Locale.ROOT, ", view %.1f %.1f %.1f %.0f %.0f", view.at().x, view.at().y, view.at().z, view.yaw(), view.pitch());
    }

    private static int kit(CommandSourceStack source, String chassis) throws CommandSyntaxException {
        ServerPlayer player = source.getPlayerOrException();
        ResourceKey<Chassis> key = CHASSIS.get(chassis);
        if (key == null) {
            source.sendFailure(Component.literal("Showcase: no body called " + chassis + "; try " + String.join(", ", CHASSIS.keySet())));
            return 0;
        }
        ShowcaseKit.apply(player, key);
        source.sendSuccess(() -> Component.literal("Showcase: every milestone, full dust and energy, and a full " + chassis), true);
        return 1;
    }
}
