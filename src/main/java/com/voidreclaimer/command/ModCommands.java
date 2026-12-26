package com.voidreclaimer.command;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.DoubleArgumentType;
import com.mojang.brigadier.arguments.FloatArgumentType;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.body.Bodies;
import com.voidreclaimer.api.body.BodyStats;
import com.voidreclaimer.core.BackupCores;
import com.voidreclaimer.api.VoidReclaimerRegistries;
import com.voidreclaimer.api.milestone.Milestone;
import com.voidreclaimer.replicator.Milestones;
import net.minecraft.resources.ResourceKey;
import com.voidreclaimer.replicator.Replicator;
import com.voidreclaimer.replicator.ReplicatorData;
import com.voidreclaimer.dust.DustData;
import com.voidreclaimer.asteroid.AsteroidBody;
import com.voidreclaimer.asteroid.AsteroidChunkGenerator;
import com.voidreclaimer.asteroid.AsteroidField;
import com.voidreclaimer.dust.DustField;
import com.mojang.brigadier.arguments.LongArgumentType;
import com.voidreclaimer.dyson.Dyson;
import com.voidreclaimer.dyson.DysonSphereData;
import com.voidreclaimer.dust.DustKinds;
import com.voidreclaimer.energy.Energy;
import com.voidreclaimer.energy.EnergyData;
import com.voidreclaimer.registry.ModAttachments;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.commands.arguments.ResourceLocationArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import java.util.Arrays;
import java.util.Locale;
import java.util.Optional;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

/**
 * Debug commands (op level 2):
 * <ul>
 *   <li>{@code /void_reclaimer energy get|set <player> [amount]}</li>
 *   <li>{@code /void_reclaimer dust get <player>}, {@code dust set <player> <kind> <amount>}</li>
 *   <li>{@code /void_reclaimer dust locate [range]}: nearest cloud from the command position</li>
 *   <li>{@code /void_reclaimer milestone grant|revoke <player> <milestone>} (a revoked milestone whose condition
 *       still holds is granted again at the next check)</li>
 *   <li>{@code /void_reclaimer core charge <player>}: fill every Backup Core the player owns</li>
 *   <li>{@code /void_reclaimer asteroid locate [small|large|giant]}: nearest asteroid from the command position (deep space)</li>
 *   <li>{@code /void_reclaimer asteroid locate hollow|ice_cave|geode}: nearest hollow giant, its cavern, crack mouth and cache</li>
 *   <li>{@code /void_reclaimer sky era get|set <ruined|healing|restored>}: the ruined Earth sky era</li>
 *   <li>{@code /void_reclaimer dyson get}, {@code dyson set satellites|trusses <count>}, {@code dyson set reached <tier>}: Dyson Sphere
 *   counters, tier and the tier reached (which {@code set reached} can lower, for tests)</li>
 *   <li>{@code /void_reclaimer body get|reset <player>}: body summary, or back to the starter drone</li>
 *   <li>{@code /void_reclaimer body remove <player> <socket> [<kind> <index>]}: takes a section or one module off, into the inventory</li>
 *   <li>{@code /void_reclaimer wear <player> <condition>}: sets every section's condition, 1 new and 0 spent</li>
 *   <li>{@code /void_reclaimer link shells <player>}: every shell the player has owned, where it was last seen and how it stands</li>
 *   <li>{@code /void_reclaimer link reach <player> <shell id>}: links to a shell on the player's list, loading its chunks first</li>
 *   <li>{@code /void_reclaimer scene <name>}: builds a ready-made test setup in deep space and moves you to it ({@link com.voidreclaimer.debug.TestScenes})</li>
 * </ul>
 */
@EventBusSubscriber(modid = VoidReclaimer.MOD_ID)
public final class ModCommands {
    private ModCommands() {}

    /** Sets every section and every module on a body (or only one kind) to a condition, 1 new and 0 spent, to look at wear without waiting for it. */
    private static int wear(CommandSourceStack source, ServerPlayer player, float condition, boolean sections, boolean modules) {
        com.voidreclaimer.body.BodyData body = com.voidreclaimer.body.Bodies.data(player);
        if (sections) {
            for (String socket : java.util.List.copyOf(body.sections().keySet())) {
                body = body.withSection(socket, com.voidreclaimer.body.Wear.withCondition(body.section(socket), condition));
            }
        }
        if (modules) {
            for (var mount : java.util.List.copyOf(body.modules().keySet())) {
                body = body.withModule(mount, com.voidreclaimer.body.Wear.withCondition(body.module(mount), condition));
            }
        }
        com.voidreclaimer.body.Bodies.store(player, body);
        return 1;
    }

    /** How the player's link stands, and for a body left through its own Uplink, the vessel it rides (debug/UplinkRideReadout). */
    private static int linkStatus(CommandSourceStack source, ServerPlayer player) {
        var state = com.voidreclaimer.link.Links.state(player);
        source.sendSuccess(() -> state.link().map(link -> Component.translatable("commands.void_reclaimer.link.status.linked",
                link.shell().toString(), link.epoch(), link.from().dimension().location().toString(), link.from().position().toString()))
                .orElse(Component.translatable("commands.void_reclaimer.link.status.home")), false);
        com.voidreclaimer.debug.LinkReachReadout.lines(player).forEach(line -> source.sendSuccess(() -> Component.literal(line), false));
        com.voidreclaimer.debug.UplinkRideReadout.lines(player).forEach(line -> source.sendSuccess(() -> Component.literal(line), false));
        com.voidreclaimer.debug.SeatLinkReadout.lines(player).forEach(line -> source.sendSuccess(() -> Component.literal(line), false));
        return state.linked() ? 1 : 0;
    }

    /** Every shell the player has owned, as their player file has it. The result is how many are still in use: gone ones do not count. */
    private static int linkShells(CommandSourceStack source, ServerPlayer player) {
        var state = com.voidreclaimer.link.Links.state(player);
        if (state.shells().isEmpty()) {
            source.sendSuccess(() -> Component.translatable("commands.void_reclaimer.link.shells.none"), false);
            return 0;
        }
        int count = 0;
        for (var known : state.shells()) {
            boolean inUse = state.link().filter(link -> link.shell().equals(known.shell())).isPresent();
            String how = inUse ? "in_use" : known.gone() ? "gone" : known.wrecked() ? "wrecked" : known.drone() ? "drone" : "idle";
            count += known.gone() ? 0 : 1;
            var at = known.at().position();
            source.sendSuccess(() -> Component.translatable("commands.void_reclaimer.link.shells.entry", known.shell().toString(), known.epoch(),
                    known.at().dimension().location().toString(), String.format(java.util.Locale.ROOT, "%.0f %.0f %.0f", at.x, at.y, at.z),
                    Component.translatable("commands.void_reclaimer.link.shells." + how)), false);
            String relays = "     " + com.voidreclaimer.debug.ShellRelays.line(known, state.link().map(com.voidreclaimer.link.LinkState.Link::shell));
            source.sendSuccess(() -> Component.literal(relays), false);
        }
        return count;
    }

    /** Debug: a link with no seat or signal. The move runs at the end of the tick, so a command's result only says it was asked for. */
    private static int linkForce(CommandSourceStack source, ServerPlayer player, net.minecraft.world.entity.Entity target) {
        if (target instanceof com.voidreclaimer.helper.HelperDrone drone) {
            com.voidreclaimer.link.Links.requestLink(player, drone, result -> reportLink(source, result));
            return 1;
        }
        if (!(target instanceof com.voidreclaimer.link.BodyHost shell)) {
            source.sendFailure(Component.translatable("commands.void_reclaimer.link.not_a_shell"));
            return 0;
        }
        com.voidreclaimer.link.Links.requestLink(player, shell, result -> reportLink(source, result));
        return 1;
    }

    /** Debug: the player climbs into a parked shell of theirs, as a right-click on it does (debug/ClimbDebug). Returns how many lines. */
    private static int linkClimb(CommandSourceStack source, ServerPlayer player, @javax.annotation.Nullable net.minecraft.world.entity.Entity shell) {
        java.util.List<String> lines = com.voidreclaimer.debug.ClimbDebug.climb(player, shell);
        lines.forEach(line -> source.sendSuccess(() -> Component.literal(line), false));
        return lines.size();
    }

    /** Debug: {@link #linkForce} for a shell by its id, wherever it is. The shell's chunks load first, so the report comes later. */
    private static int linkReach(CommandSourceStack source, ServerPlayer player, java.util.UUID shell) {
        com.voidreclaimer.link.Links.requestLink(player, shell, result -> reportLink(source, result));
        return 1;
    }

    /** Debug: a hop from the shell the player is in to a shell by its id, with every rule of a real one (a seat at a station, the signal). */
    private static int linkHop(CommandSourceStack source, ServerPlayer player, java.util.UUID shell) {
        com.voidreclaimer.link.Links.requestHop(player, shell, result -> reportLink(source, result));
        return 1;
    }

    private static int linkWake(CommandSourceStack source, ServerPlayer player) {
        com.voidreclaimer.link.Links.requestWake(player, result -> reportLink(source, result));
        return 1;
    }

    private static void reportLink(CommandSourceStack source, com.voidreclaimer.link.Links.Result result) {
        source.sendSuccess(() -> Component.translatable("commands.void_reclaimer.link.result", result.name()), false);
    }

    private static final java.util.Map<java.util.UUID, com.voidreclaimer.debug.ItemCensus> LAST_CENSUS = new java.util.HashMap<>();
    private static final double CENSUS_RANGE = 32.0;

    /** Each crash-safe copy of a shell the player's link state holds, as the server sees it now (debug/OutboxesReadout). Returns how many. */
    private static int outboxes(CommandSourceStack source, ServerPlayer player) {
        java.util.List<com.voidreclaimer.link.Outboxes.Row> rows = com.voidreclaimer.link.Outboxes.rows(player);
        for (String line : com.voidreclaimer.debug.OutboxesReadout.lines(rows)) {
            source.sendSuccess(() -> Component.literal(line), false);
        }
        return rows.size();
    }

    /** The effects no mod can read that the player's bodies keep as saved (debug/UnreadEffectsReadout). Returns how many lines. */
    /** The ids in the loaded data that name nothing, the start-up check run again now (debug/DatapackReadout). Returns how many. */
    private static int datapack(CommandSourceStack source) {
        java.util.List<String> problems = com.voidreclaimer.registry.DatapackChecks.problems(source.getServer());
        com.voidreclaimer.debug.DatapackReadout.lines(problems).forEach(line -> source.sendSuccess(() -> Component.literal(line), false));
        return problems.size();
    }

    private static int unreadEffects(CommandSourceStack source, ServerPlayer player) {
        java.util.List<String> lines = com.voidreclaimer.debug.UnreadEffectsReadout.lines(player);
        lines.forEach(line -> source.sendSuccess(() -> Component.literal(line), false));
        return lines.size();
    }

    /** Everything seen that keeps the tether anchor at {@code pos}, in the source's level, as its recall point (debug/TetherWho). Returns how many lines. */
    private static int tetherWho(CommandSourceStack source, net.minecraft.core.BlockPos pos) {
        java.util.List<String> lines = com.voidreclaimer.debug.TetherWho.lines(source.getServer(), net.minecraft.core.GlobalPos.of(source.getLevel().dimension(), pos));
        lines.forEach(line -> source.sendSuccess(() -> Component.literal(line), false));
        return lines.size();
    }

    /** Each frame the player's body is docked into, as the link state keeps it (debug/DocksReadout). Returns how many docks. */
    private static int linkDocks(CommandSourceStack source, ServerPlayer player) {
        java.util.List<com.voidreclaimer.link.LinkState.Dock> docks = com.voidreclaimer.link.Links.state(player).docks();
        com.voidreclaimer.debug.DocksReadout.lines(player.getGameProfile().getName(), docks, player.serverLevel().getGameTime(),
                net.minecraft.core.registries.BuiltInRegistries.MOB_EFFECT::containsKey).forEach(line -> source.sendSuccess(() -> Component.literal(line), false));
        return docks.size();
    }

    /** Why the player's body would dock into its parked frame or is refused, by the dock's own gate (debug/DockGateReadout). Returns how many lines. */
    private static int linkDockGate(CommandSourceStack source, ServerPlayer player) {
        java.util.List<String> lines = com.voidreclaimer.debug.DockGateReadout.lines(player);
        lines.forEach(line -> source.sendSuccess(() -> Component.literal(line), false));
        return lines.size();
    }

    /** Each of the player's helper drones as the link state holds it, beside the live drone (debug/DroneTagReadout). Returns how many lines. */
    private static int linkDrone(CommandSourceStack source, ServerPlayer player) {
        java.util.List<String> lines = com.voidreclaimer.debug.DroneTagReadout.lines(player);
        lines.forEach(line -> source.sendSuccess(() -> Component.literal(line), false));
        return lines.size();
    }

    /**
     * Counts everything the player carries, the items near them, lying or in a Fabricator, and the main body waiting in the link while
     * they fly a shell or a drone, and says what changed since the last count. The result is the total.
     */
    private static int census(CommandSourceStack source, ServerPlayer player) {
        var carried = com.voidreclaimer.debug.ItemCensus.of(player);
        var nearby = com.voidreclaimer.debug.ItemCensus.nearby(player, CENSUS_RANGE);
        var inLink = com.voidreclaimer.debug.ItemCensus.inLink(player);
        var total = carried.plus(nearby).plus(inLink);
        var last = LAST_CENSUS.put(player.getUUID(), total);
        source.sendSuccess(() -> Component.translatable("commands.void_reclaimer.link.census", carried.total(), nearby.total()), false);
        if (com.voidreclaimer.link.Links.state(player).linked()) {
            source.sendSuccess(() -> Component.literal("In the main body, waiting in the link: " + inLink.total() + " items."), false);
        }
        if (last != null) {
            var changes = total.since(last);
            source.sendSuccess(() -> changes.isEmpty() ? Component.translatable("commands.void_reclaimer.link.census.same")
                    : Component.translatable("commands.void_reclaimer.link.census.changed", changes.toString()), false);
        }
        return total.total();
    }

    /** Debug: nothing in survival makes a shell yet. */
    private static int spawnShell(CommandSourceStack source, String name, boolean full) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        var chassis = com.voidreclaimer.debug.BodyNames.all().get(name);
        if (chassis == null) {
            source.sendFailure(Component.translatable("commands.void_reclaimer.link.unknown", name));
            return 0;
        }
        com.voidreclaimer.link.BodyHost.shellAhead(source.getPlayerOrException(), com.voidreclaimer.body.Bodies.preset(chassis, full));
        source.sendSuccess(() -> Component.translatable("commands.void_reclaimer.link.spawned", name), true);
        return 1;
    }

    private static int shipSpeed(CommandSourceStack source, net.minecraft.world.phys.Vec3 speed) {
        var ship = com.voidreclaimer.debug.ShipSpeed.nearest(source.getLevel(), source.getPosition());
        if (ship.isEmpty()) {
            source.sendFailure(Component.literal("No ship in this level"));
            return 0;
        }
        com.voidreclaimer.debug.ShipSpeed.set(ship.get(), speed);
        source.sendSuccess(() -> Component.literal(com.voidreclaimer.debug.ShipSpeed.vessel(ship.get().getName(), ship.get().getUniqueId()) + " set to " + speed + " blocks a second"), false);
        return 1;
    }

    /** {@code debug shipjump}: the ship nearest the source jumps to a place, or by an offset, as the jump drive will. */
    private static int shipJump(CommandSourceStack source, net.minecraft.world.phys.Vec3 place, boolean by) {
        var ship = com.voidreclaimer.debug.ShipSpeed.nearest(source.getLevel(), source.getPosition());
        if (ship.isEmpty()) {
            source.sendFailure(Component.literal("No ship in this level"));
            return 0;
        }
        String tied = com.voidreclaimer.debug.ShipJump.tied(source.getLevel(), ship.get());
        if (tied != null) {
            source.sendFailure(Component.literal(com.voidreclaimer.debug.ShipSpeed.vessel(ship.get().getName(), ship.get().getUniqueId()) + " not jumped: " + tied));
            return 0;
        }
        var jumped = by ? com.voidreclaimer.debug.ShipJump.jumpBy(ship.get(), place) : com.voidreclaimer.debug.ShipJump.jump(ship.get(), place);
        source.sendSuccess(() -> Component.literal(String.format(java.util.Locale.ROOT, "%s jumped %.0f blocks to %.1f %.1f %.1f, at %.2f blocks a second (%.2f before)",
                com.voidreclaimer.debug.ShipSpeed.vessel(ship.get().getName(), ship.get().getUniqueId()), jumped.distance(), jumped.to().x, jumped.to().y,
                jumped.to().z, jumped.speedAfter().length(), jumped.speedBefore().length())), false);
        return 1;
    }

    /** {@code debug shiplevel}: the ship nearest the source put back unturned where it is, and stopped ({@link com.voidreclaimer.debug.ShipJump#level}). */
    private static int shipLevel(CommandSourceStack source) {
        var ship = com.voidreclaimer.debug.ShipSpeed.nearest(source.getLevel(), source.getPosition());
        if (ship.isEmpty()) {
            source.sendFailure(Component.literal("No ship in this level"));
            return 0;
        }
        com.voidreclaimer.debug.ShipJump.level(ship.get());
        source.sendSuccess(() -> Component.literal(com.voidreclaimer.debug.ShipSpeed.vessel(ship.get().getName(), ship.get().getUniqueId())
                + " set level and stopped"), false);
        return 1;
    }

    /** {@code debug jumpmark}: "Mark here" for {@code player}, at the middle of the vessel they are aboard or at their own spot. */
    private static int jumpMark(CommandSourceStack source, ServerPlayer player, String name) {
        var mark = com.voidreclaimer.ship.jump.JumpMarks.mark(player, name);
        if (mark.isEmpty()) {
            source.sendFailure(Component.literal(com.voidreclaimer.ship.jump.JumpPlaces.cleanName(name).isEmpty()
                    ? "No name is left of \"" + name + "\" once it is clean"
                    : player.getScoreboardName() + " has " + com.voidreclaimer.marks.PlayerWaypoints.of(player).size() + " waypoints, the most (jump.mostMarks)"));
            return 0;
        }
        var at = mark.get().at();
        source.sendSuccess(() -> Component.literal(String.format(java.util.Locale.ROOT, "Marked %s at %.1f %.1f %.1f in %s", name, at.x, at.y, at.z,
                mark.get().dimension().location())), false);
        return 1;
    }

    /**
     * {@code debug jumpmarkat}: a mark for {@code player} at {@code at} in {@code dimension} (the player's own when null), without going there. The
     * dimension need not be loaded or even exist now; the reply says when no level has it.
     */
    private static int jumpMarkAt(CommandSourceStack source, ServerPlayer player, net.minecraft.world.phys.Vec3 at,
                                  @javax.annotation.Nullable ResourceLocation dimension, String name) {
        ResourceKey<net.minecraft.world.level.Level> key = dimension == null ? player.level().dimension()
                : ResourceKey.create(net.minecraft.core.registries.Registries.DIMENSION, dimension);
        var mark = com.voidreclaimer.ship.jump.JumpMarks.markAt(player, name, key, at);
        if (mark.isEmpty()) {
            source.sendFailure(Component.literal(com.voidreclaimer.ship.jump.JumpPlaces.cleanName(name).isEmpty()
                    ? "No name is left of \"" + name + "\" once it is clean"
                    : player.getScoreboardName() + " has " + com.voidreclaimer.marks.PlayerWaypoints.of(player).size() + " waypoints, the most (jump.mostMarks)"));
            return 0;
        }
        String kept = mark.get().name();
        String where = player.server.getLevel(key) == null ? " (no level has that dimension now)" : "";
        source.sendSuccess(() -> Component.literal(String.format(java.util.Locale.ROOT, "Marked %s at %.1f %.1f %.1f in %s%s", kept, at.x, at.y, at.z,
                key.location(), where)), false);
        return 1;
    }

    /** {@code debug jumpplaces <player> clear}: empties the list the player sees, waypoints and known places; a waypoint that could not be read is left as saved. */
    private static int jumpPlacesClear(CommandSourceStack source, ServerPlayer player) {
        var before = com.voidreclaimer.ship.jump.JumpMarks.clear(player);
        source.sendSuccess(() -> Component.literal("Cleared " + player.getScoreboardName() + ": " + before.waypoints().size() + " waypoints, "
                + before.places().known().size() + " known places" + (before.waypoints().unread().isEmpty() ? ""
                : " (" + before.waypoints().unread().size() + " waypoints that cannot be read are kept as saved)")), false);
        return 1;
    }

    private static int jumpUnmark(CommandSourceStack source, ServerPlayer player, String name) {
        if (!com.voidreclaimer.ship.jump.JumpMarks.unmark(player, name)) {
            source.sendFailure(Component.literal(player.getScoreboardName() + " has no mark " + name));
            return 0;
        }
        source.sendSuccess(() -> Component.literal("Took the mark " + name + " off"), false);
        return 1;
    }

    /** {@code debug jumpplaces}: a player's marks and known jump places, each with how far it is from them (or its dimension, elsewhere). */
    /** {@code debug jumpgo}: starts {@code player}'s jump to a place they know, with the vessel they are aboard, as a pilot would. */
    private static int jumpGo(CommandSourceStack source, ServerPlayer player, String place) {
        var refusal = com.voidreclaimer.ship.jump.Jumps.startFor(player, place);
        if (refusal != null) {
            source.sendFailure(Component.literal("Refused: " + refusal.key()));
            return 0;
        }
        source.sendSuccess(() -> Component.literal("Spooling for " + place), false);
        return 1;
    }

    /** {@code debug jumpstop}: cancels the spool of the vessel {@code player} is aboard; nothing is paid. */
    private static int jumpStop(CommandSourceStack source, ServerPlayer player) {
        var ship = com.voidreclaimer.blackhole.BlackHoleShips.vesselOf(player);
        if (ship == null || !com.voidreclaimer.ship.jump.Jumps.cancel(player.server, ship.getUniqueId())) {
            source.sendFailure(Component.literal(player.getScoreboardName() + "'s vessel is not spooling"));
            return 0;
        }
        source.sendSuccess(() -> Component.literal("Cancelled"), false);
        return 1;
    }

    /**
     * {@code debug jumpcheck}: a dry run of {@code player}'s jump to a place they know ({@code Jumps.check}): every rule's fact, what a start would
     * say, the far end, the spot it would land at and the riders. Nothing is spooled or paid. Gives 1 when a pilot's start would spool, else 0.
     */
    private static int jumpCheck(CommandSourceStack source, ServerPlayer player, String place) {
        var check = com.voidreclaimer.ship.jump.Jumps.check(player, place);
        for (String line : check.lines()) {
            source.sendSuccess(() -> Component.literal(line), false);
        }
        return check.refusals().isEmpty() ? 1 : 0;
    }

    private static int jumpPlaces(CommandSourceStack source, ServerPlayer player) {
        var places = com.voidreclaimer.ship.jump.JumpMarks.of(player);
        var marks = com.voidreclaimer.marks.PlayerWaypoints.of(player).list();
        source.sendSuccess(() -> Component.literal(player.getScoreboardName() + ": " + marks.size() + " marks (their waypoints), " + places.known().size() + " known places"), false);
        for (var mark : marks) {
            source.sendSuccess(() -> Component.literal("  mark " + mark.name() + ": " + jumpPlaceWhere(player, mark.dimension(), mark.at())), false);
        }
        for (var known : places.known()) {
            source.sendSuccess(() -> Component.literal("  " + known.kind() + " " + (known.name().isEmpty() ? known.id().toString().substring(0, 8) : known.name())
                    + ": " + jumpPlaceWhere(player, known.dimension(), known.lastSeen())), false);
        }
        return 1;
    }

    private static String jumpPlaceWhere(ServerPlayer player, net.minecraft.resources.ResourceKey<net.minecraft.world.level.Level> dimension,
                                         net.minecraft.world.phys.Vec3 at) {
        String place = String.format(java.util.Locale.ROOT, "%.0f %.0f %.0f", at.x, at.y, at.z);
        return player.level().dimension().equals(dimension)
                ? place + String.format(java.util.Locale.ROOT, ", %.0f blocks off", player.position().distanceTo(at))
                : place + " in " + dimension.location();
    }

    /** What the Helm under {@code player} is steering like: asked, done and how late. */
    /** How far {@code debug sit} looks for a ship with a Helm. */
    private static final double SIT_REACH = 64.0;

    private static int helm(CommandSourceStack source, net.minecraft.server.level.ServerPlayer player) {
        com.voidreclaimer.ship.HelmBlockEntity helm = com.voidreclaimer.ship.CrewControls.helmOf(player);
        if (helm == null) {
            source.sendFailure(Component.literal(player.getScoreboardName() + " is not at a Helm"));
            return 0;
        }
        helmLines(source, helm);
        return 1;
    }

    /**
     * {@code debug listeners <pos>}, read only: the computers that called {@code listen()} on the block there and the events kept for
     * its place, such as a docked Helm's {@code "docked"} end waiting for its moved computer to start again.
     */
    private static int listeners(CommandSourceStack source, net.minecraft.core.BlockPos at) {
        if (!com.voidreclaimer.compat.cc.CCCompat.isLoaded()) {
            source.sendFailure(Component.literal("CC: Tweaked is not loaded, so no computer listens to anything."));
            return 0;
        }
        java.util.List<String> lines = com.voidreclaimer.compat.cc.ListeningComputers.debugLines(source.getLevel(), at);
        lines.forEach(line -> source.sendSuccess(() -> Component.literal(line), false));
        return lines.size();
    }

    /** {@code debug portal why [player]}: whether the player would cross an Atmospheric Portal with a ship or alone, and why (read only). */
    private static int portalWhy(CommandSourceStack source, ServerPlayer player) {
        var lines = com.voidreclaimer.earth.ShipPortalTravel.whyLines(player.serverLevel(), player);
        lines.forEach(line -> source.sendSuccess(() -> Component.literal(line), false));
        return lines.size();
    }

    /**
     * {@code debug portal settlehold [ticks]}: holds an arrived ship's settle till that many ticks after its usual 2 (0 is off), or says how long it is held
     * now; for known issue tilted-crew-view's held-up settle (backlog n1202d-settle-hold-debug). Not kept: a server start turns it off.
     */
    private static int settleHold(CommandSourceStack source, int ticks) {
        if (ticks >= 0) {
            com.voidreclaimer.earth.SettleHold.setExtra(ticks);
        }
        int now = com.voidreclaimer.earth.SettleHold.extra();
        int waiting = com.voidreclaimer.earth.SettleHold.waiting();
        source.sendSuccess(() -> Component.literal(now == 0
                ? "A crossing ship's settle is not held: it runs as it always does; " + waiting + " held earlier still waiting"
                : "A crossing ship's settle is held till " + (now + 2) + " ticks after it crosses, until a server start or settlehold 0; " + waiting + " waiting"), true);
        return now;
    }

    /** {@code debug portal crew [count]}: each crew member's spot in its ship's frame before and after the last crossings, and how it was aboard (read only). */
    private static int portalCrew(CommandSourceStack source, int count) {
        var lines = com.voidreclaimer.earth.PortalCrew.lines(count);
        lines.forEach(line -> source.sendSuccess(() -> Component.literal(line), false));
        return lines.size();
    }

    /** {@code debug relief [player]}: read only, whether relief would move the player out of blocks and where to ({@code BodyHarm.reliefLines}). */
    private static int relief(CommandSourceStack source, ServerPlayer player) {
        var lines = com.voidreclaimer.body.BodyHarm.reliefLines(player);
        lines.forEach(line -> source.sendSuccess(() -> Component.literal(line), false));
        return lines.size();
    }

    /** {@code debug lifter [player]}: read only, what each Lifter carries and where a move that was cut off left it ({@code LifterReadout}). */
    private static int lifter(CommandSourceStack source, ServerPlayer player) {
        var lines = com.voidreclaimer.body.lifter.LifterReadout.lines(player);
        lines.forEach(line -> source.sendSuccess(() -> Component.literal(line), false));
        return lines.size();
    }

    /** {@code debug held letgo [targets]}, read only: what letting each go now would lift it by ({@code Holds.letGoLines}). */
    private static int heldLetGo(CommandSourceStack source, java.util.Collection<? extends net.minecraft.world.entity.Entity> targets) {
        for (net.minecraft.world.entity.Entity entity : targets) {
            com.voidreclaimer.space.hold.Holds.letGoLines(entity).forEach(line -> source.sendSuccess(() -> Component.literal(line), false));
        }
        return targets.size();
    }

    /** {@code debug helm at <pos>}: the same for a Helm named by where it stands, so one a computer flies, with nobody in its chair, can be read. */
    private static int helmAt(CommandSourceStack source, net.minecraft.core.BlockPos at) {
        if (!(source.getLevel().getBlockEntity(at) instanceof com.voidreclaimer.ship.HelmBlockEntity helm)) {
            source.sendFailure(Component.literal("No Helm at " + at.toShortString()));
            return 0;
        }
        helmLines(source, helm);
        return 1;
    }

    private static final String[] SCRIPT_AXES = {"surge", "sway", "heave", "roll", "pitch", "yaw"};

    /** The six axis arguments of {@code debug helm script <pos> axes}, from {@code first}: each any number (the Helm holds it to -1 to 1, as for a computer). */
    private static com.mojang.brigadier.builder.RequiredArgumentBuilder<CommandSourceStack, Double> scriptAxes(int first) {
        var node = Commands.argument(SCRIPT_AXES[first], DoubleArgumentType.doubleArg());
        if (first < SCRIPT_AXES.length - 1) {
            return node.then(scriptAxes(first + 1));
        }
        return node.executes(ctx -> helmScript(ctx, helm -> {
            com.voidreclaimer.debug.HelmStandIn.axes(helm, new com.voidreclaimer.ship.PilotAxes(DoubleArgumentType.getDouble(ctx, "surge"),
                    DoubleArgumentType.getDouble(ctx, "sway"), DoubleArgumentType.getDouble(ctx, "heave"), DoubleArgumentType.getDouble(ctx, "roll"),
                    DoubleArgumentType.getDouble(ctx, "pitch"), DoubleArgumentType.getDouble(ctx, "yaw")));
            return "The stand-in sets the six axes.";
        }));
    }

    /** A {@code <name> on|off} pair of {@code debug helm script <pos>}, setting the stand-in's own switch of that name. */
    private static com.mojang.brigadier.builder.LiteralArgumentBuilder<CommandSourceStack> scriptOnOff(String name,
            java.util.function.BiConsumer<com.voidreclaimer.ship.HelmBlockEntity, Boolean> set) {
        return Commands.literal(name)
                .then(Commands.literal("on").executes(ctx -> helmScript(ctx, helm -> {
                    set.accept(helm, true);
                    return "The stand-in's " + name + " is on.";
                })))
                .then(Commands.literal("off").executes(ctx -> helmScript(ctx, helm -> {
                    set.accept(helm, false);
                    return "The stand-in's " + name + " is off.";
                })));
    }

    /** What an autopilot command of the stand-in answered: taken, or false (as a script is told), or refused with the call's own reason. */
    private static String scriptCommand(String name, java.util.function.BooleanSupplier run) {
        try {
            return run.getAsBoolean() ? "The stand-in's " + name + " was taken."
                    : name + " answered false: nothing to do it with (the Helm is on no ship, or no vessel or clamp is in range, or the ship is gone).";
        } catch (IllegalArgumentException e) {
            return name + " was refused: " + e.getMessage();
        }
    }

    /**
     * {@code debug helm script <pos> ...} (n1116z-ap-debug-helm-script): the stand-in computer does {@code action} at the Helm that stands
     * at {@code pos} (as {@code debug helm at} names it), then the Helm's own readout says who flies it now.
     */
    private static int helmScript(com.mojang.brigadier.context.CommandContext<CommandSourceStack> ctx,
            java.util.function.Function<com.voidreclaimer.ship.HelmBlockEntity, String> action) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        CommandSourceStack source = ctx.getSource();
        net.minecraft.core.BlockPos at = net.minecraft.commands.arguments.coordinates.BlockPosArgument.getLoadedBlockPos(ctx, "pos");
        if (!(source.getLevel().getBlockEntity(at) instanceof com.voidreclaimer.ship.HelmBlockEntity helm)) {
            source.sendFailure(Component.literal("No Helm at " + at.toShortString()));
            return 0;
        }
        String said = action.apply(helm);
        source.sendSuccess(() -> Component.literal(said), false);
        helm.flyerLines(source.getLevel().getGameTime()).forEach(line -> source.sendSuccess(() -> Component.literal(line), false));
        return 1;
    }

    /** Who flies the Helm, then the last two seconds of its steering. */
    private static void helmLines(CommandSourceStack source, com.voidreclaimer.ship.HelmBlockEntity helm) {
        java.util.List<String> lines = new java.util.ArrayList<>(helm.flyerLines(source.getLevel().getGameTime()));
        lines.addAll(helm.trace().lines((helm.getLevel() != null ? helm.getLevel() : source.getLevel()).getGameTime()));
        lines.forEach(line -> source.sendSuccess(() -> Component.literal(line), false));
    }

    /**
     * {@code debug propulsion [at <pos>] [forget [<index>]]}: the Create Propulsion thrusters a Helm took and has not given back, and a way
     * to give one (or all) back by hand. The Helm is the one {@code at} names, or else the one the player sits at. {@code forget} is the
     * list's index, or -1 for all; null only reads.
     */
    private static int propulsion(CommandSourceStack source, net.minecraft.core.BlockPos at, Integer forget)
            throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        com.voidreclaimer.ship.HelmBlockEntity helm = null;
        if (at != null) {
            helm = source.getLevel().getBlockEntity(at) instanceof com.voidreclaimer.ship.HelmBlockEntity found ? found : null;
        } else {
            net.minecraft.server.level.ServerPlayer player = source.getPlayerOrException();
            helm = com.voidreclaimer.ship.CrewControls.helmOf(player);
        }
        if (helm == null) {
            source.sendFailure(Component.literal(at == null ? "You are not at a Helm: sit at one, or name it with `at <pos>`" : "No Helm at " + at.toShortString()));
            return 0;
        }
        net.minecraft.server.level.ServerLevel level = source.getLevel();
        if (forget != null) {
            int[] done = helm.forgetPropulsion(level, forget);
            source.sendSuccess(() -> Component.literal(com.voidreclaimer.debug.PropulsionReadout.forgot(done[0], done[1])), true);
            return done[0] + done[1];
        }
        com.voidreclaimer.debug.PropulsionReadout.lines(helm.propulsionRows(level)).forEach(line -> source.sendSuccess(() -> Component.literal(line), false));
        return helm.propulsionTaken();
    }

    /** {@code debug landing [player]}: the last hard landings on the deck that holds the player, and what each pushed. */
    private static int landing(CommandSourceStack source, net.minecraft.server.level.ServerPlayer player) {
        com.voidreclaimer.space.hold.Hold hold = com.voidreclaimer.space.hold.Holds.of(player);
        if (hold == null || !(com.voidreclaimer.space.hold.Holds.ship(player.level(), hold.ship) instanceof dev.ryanhcode.sable.sublevel.ServerSubLevel deck)) {
            source.sendFailure(Component.literal(player.getScoreboardName() + " is not held by a ship: stand on a deck"));
            return 0;
        }
        com.voidreclaimer.ship.ShipPush.landingLines(deck, player.level().getGameTime()).forEach(line -> source.sendSuccess(() -> Component.literal(line), false));
        return 1;
    }

    /** {@code debug anchor <pos>}: a Station Anchor's reserve, its station's stops and how far the station has shifted since it took hold. */
    private static int anchorAt(CommandSourceStack source, net.minecraft.core.BlockPos at) {
        if (!(source.getLevel().getBlockEntity(at) instanceof com.voidreclaimer.station.StationAnchorBlockEntity anchor)) {
            source.sendFailure(Component.literal("No Station Anchor at " + at.toShortString()));
            return 0;
        }
        anchor.debugLines().forEach(line -> source.sendSuccess(() -> Component.literal(line), false));
        return 1;
    }

    /**
     * {@code debug anchor} with no position (n1116z-debug-anchor-look): the Station Anchor under the crosshair, read as {@link #anchorAt}. A
     * Station Anchor aboard a station is in its plot, whose position is hard to look up, and the look finds it where it is on show (the
     * same look ray as the photo mode's debug layer, {@link com.voidreclaimer.debug.DebugReadout#target}). Looking at something else says what it is.
     */
    private static int anchorLooked(CommandSourceStack source) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        var player = source.getPlayerOrException();
        var target = com.voidreclaimer.debug.DebugReadout.target(source.getLevel(), player.getEyePosition(), player.getLookAngle());
        if (target.pos() != null && source.getLevel().getBlockEntity(target.pos()) instanceof com.voidreclaimer.station.StationAnchorBlockEntity) {
            return anchorAt(source, target.pos());
        }
        String seen = target.pos() != null ? net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(source.getLevel().getBlockState(target.pos()).getBlock())
                + " at " + target.pos().toShortString() : target.entity() != null ? target.entity().getName().getString() : "nothing";
        source.sendFailure(Component.literal("Look at a Station Anchor (within " + (int) com.voidreclaimer.debug.DebugReadout.REACH + " blocks): you look at " + seen));
        return 0;
    }

    /** {@code debug tug <pos>} (idea n1130e-debug-tug): the Asteroid Tug or Mag Clamp at a position ({@link com.voidreclaimer.debug.TugReadout}). */
    private static int tugAt(CommandSourceStack source, net.minecraft.core.BlockPos at) {
        java.util.List<String> lines = com.voidreclaimer.debug.TugReadout.lines(source.getLevel(), at);
        if (lines.isEmpty()) {
            source.sendFailure(Component.literal("No Asteroid Tug or Mag Clamp at " + at.toShortString()));
            return 0;
        }
        lines.forEach(line -> source.sendSuccess(() -> Component.literal(line), false));
        return 1;
    }

    /** {@code debug tug} with no position: the Asteroid Tug or Mag Clamp under the crosshair, found in a ship's plot as {@link #anchorLooked} finds an Anchor. */
    private static int tugLooked(CommandSourceStack source) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        var player = source.getPlayerOrException();
        var target = com.voidreclaimer.debug.DebugReadout.target(source.getLevel(), player.getEyePosition(), player.getLookAngle());
        if (target.pos() != null && !com.voidreclaimer.debug.TugReadout.lines(source.getLevel(), target.pos()).isEmpty()) {
            return tugAt(source, target.pos());
        }
        String seen = target.pos() != null ? net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(source.getLevel().getBlockState(target.pos()).getBlock())
                + " at " + target.pos().toShortString() : target.entity() != null ? target.entity().getName().getString() : "nothing";
        source.sendFailure(Component.literal("Look at an Asteroid Tug or Mag Clamp (within " + (int) com.voidreclaimer.debug.DebugReadout.REACH + " blocks): you look at " + seen));
        return 0;
    }

    /** {@code debug grid [player]}: what the Control Panel's grid walk finds for a player ({@link com.voidreclaimer.debug.GridReadout}). Returns how many lines. */
    private static int gridReadout(CommandSourceStack source, net.minecraft.server.level.ServerPlayer player) {
        java.util.List<String> lines = com.voidreclaimer.debug.GridReadout.lines(player);
        lines.forEach(line -> source.sendSuccess(() -> Component.literal(line), false));
        return lines.size();
    }

    /** {@code debug tether [player]} (idea n1130a-debug-tether): a player's tether from the clip's side ({@link com.voidreclaimer.debug.TetherReadout}). */
    private static int tetherReadout(CommandSourceStack source, net.minecraft.server.level.ServerPlayer player) {
        com.voidreclaimer.debug.TetherReadout.lines(player).forEach(line -> source.sendSuccess(() -> Component.literal(line), false));
        return 1;
    }

    /** {@code debug issued [player]}: the starter issue a player is on and the issued parts in their body and inventory ({@code body/IssuedParts}). */
    private static int issued(CommandSourceStack source, net.minecraft.server.level.ServerPlayer player) {
        com.voidreclaimer.body.IssuedParts.countLines(player).forEach(line -> source.sendSuccess(() -> Component.literal(line), false));
        return 1;
    }

    /** {@code debug flight [player]}: why the body's thrust is what it is (replay finding 69, row n1126b-crawl-debug-line): {@link com.voidreclaimer.flight.FlightReport}. */
    private static int flightReport(CommandSourceStack source, net.minecraft.server.level.ServerPlayer player) {
        com.voidreclaimer.flight.FlightReport.lines(player).forEach(line -> source.sendSuccess(() -> Component.literal(line), false));
        return 1;
    }

    /** {@code debug frame [player]}: the ship's frame as the server has it, its pose history and its speed three ways (n1130y-debug-frame). */
    private static int frameReport(CommandSourceStack source, net.minecraft.server.level.ServerPlayer player) {
        com.voidreclaimer.flight.FrameReport.lines(player).forEach(line -> source.sendSuccess(() -> Component.literal(line), false));
        return 1;
    }

    private static int speedCheck(CommandSourceStack source, net.minecraft.server.level.ServerPlayer player) {
        var tracker = player.getData(com.voidreclaimer.registry.ModAttachments.FLIGHT_TRACKER);
        tracker.stats().lines(player.getScoreboardName(), player.level().getGameTime())
                .forEach(line -> source.sendSuccess(() -> Component.literal(line), false));
        String carry = tracker.carryLine();
        source.sendSuccess(() -> Component.literal(carry), false);
        return 1;
    }

    /** {@code debug gforce [entity]}: the G-force meter's reading, load and peak for one entity (G-force, step 2). */
    /**
     * {@code debug gforce ship}: what the blocks of the vessel nearest within 64 blocks feel (block wear PR 9a, {@code ship/motion/ShipG}),
     * and whether that wears them (PR 9b, {@code blockwear/ShipGWear}).
     */
    private static int shipG(CommandSourceStack source) {
        net.minecraft.server.level.ServerLevel level = source.getLevel();
        Vec3 at = source.getPosition();
        var ship = com.voidreclaimer.debug.ShipSpeed.nearest(level, at)
                .filter(near -> near.logicalPose().position().distanceSquared(at.x, at.y, at.z) <= 64 * 64);
        if (ship.isEmpty()) {
            source.sendFailure(Component.literal("No vessel within 64 blocks"));
            return 0;
        }
        var lines = new java.util.ArrayList<>(com.voidreclaimer.ship.motion.ShipG.lines(level, ship.get()));
        lines.add(com.voidreclaimer.blockwear.ShipGWear.line(level, ship.get()));
        lines.forEach(line -> source.sendSuccess(() -> Component.literal(line), false));
        return lines.size();
    }

    private static int gforce(CommandSourceStack source, net.minecraft.world.entity.Entity entity) {
        com.voidreclaimer.flight.GForceTrack track = com.voidreclaimer.flight.GForceMeter.track(entity);
        String name = entity.getName().getString();
        if (track == null) {
            source.sendFailure(Component.literal(name + " feels no G-force: it is not alive and not in #void_reclaimer:feels_g_force"));
            return 0;
        }
        track.lines(name, com.voidreclaimer.Config.GFORCE_HELD_LIMIT.get(), com.voidreclaimer.Config.GFORCE_INSTANT_LIMIT.get(),
                        com.voidreclaimer.flight.GForce.share(com.voidreclaimer.Config.GFORCE_RISE_SECONDS.get()))
                .forEach(line -> source.sendSuccess(() -> Component.literal(line), false));
        return 1;
    }

    private static int sitStation(CommandSourceStack source, net.minecraft.server.level.ServerPlayer player) {
        if (com.voidreclaimer.ship.HelmSeats.sitNearest(player, SIT_REACH, true)) {
            source.sendSuccess(() -> Component.literal(player.getScoreboardName() + " is at a Crew Station"), false);
            return 1;
        }
        source.sendFailure(Component.literal("No ship with a free Crew Station within " + (int) SIT_REACH + " blocks of " + player.getScoreboardName()));
        return 0;
    }

    /** Presses the controls key as {@code player} would (multi-seat bridges), for a stand-in second player, and says who flies then. */
    private static int controls(CommandSourceStack source, net.minecraft.server.level.ServerPlayer player) {
        com.voidreclaimer.ship.CrewControls.key(player);
        var helm = com.voidreclaimer.ship.CrewControls.helmOf(player);
        var pilot = helm == null ? null : helm.pilot();
        source.sendSuccess(() -> Component.literal(player.getScoreboardName() + " pressed the controls key: "
                + (helm == null ? "no Helm" : pilot == null ? "nobody flies" : pilot.getScoreboardName() + " flies")), false);
        return 1;
    }

    private static int sit(CommandSourceStack source, net.minecraft.server.level.ServerPlayer player) {
        if (com.voidreclaimer.ship.HelmSeats.sitNearest(player, SIT_REACH)) {
            source.sendSuccess(() -> Component.literal(player.getScoreboardName() + " is at a Helm"), false);
            return 1;
        }
        source.sendFailure(Component.literal("No ship with a Helm within " + (int) SIT_REACH + " blocks of " + player.getScoreboardName()));
        return 0;
    }

    /**
     * Sits a player in the nearest free Create seat on any loaded ship of its level, a passenger's and not a Helm's (the camera check's
     * {@code seated} case, camcheck-held, whose vessel may have drifted off since an earlier run): moved to it, then seated as a click
     * on it seats one.
     */
    private static int sitSeat(CommandSourceStack source, net.minecraft.server.level.ServerPlayer player) {
        net.minecraft.server.level.ServerLevel level = player.serverLevel();
        net.minecraft.core.BlockPos best = null;
        net.minecraft.world.phys.Vec3 bestAt = null;
        for (var ship : dev.ryanhcode.sable.api.sublevel.SubLevelContainer.getContainer(level).getAllSubLevels()) {
            if (ship instanceof dev.ryanhcode.sable.sublevel.ServerSubLevel server) {
                // Every block of the ship, not only its block entities: a Create seat has none.
                for (net.minecraft.core.BlockPos pos : com.voidreclaimer.station.StationAssembly.blocksOf(level, server)) {
                    if (level.getBlockState(pos).getBlock() instanceof com.simibubi.create.content.contraptions.actors.seat.SeatBlock
                            && !com.simibubi.create.content.contraptions.actors.seat.SeatBlock.isSeatOccupied(level, pos)) {
                        net.minecraft.world.phys.Vec3 at = server.logicalPose().transformPosition(net.minecraft.world.phys.Vec3.atBottomCenterOf(pos));
                        if (bestAt == null || at.distanceToSqr(player.position()) < bestAt.distanceToSqr(player.position())) {
                            best = pos.immutable();
                            bestAt = at;
                        }
                    }
                }
            }
        }
        if (best == null) {
            source.sendFailure(Component.literal("No free seat on a loaded ship in " + player.getScoreboardName() + "'s level"));
            return 0;
        }
        player.stopRiding();
        player.teleportTo(bestAt.x, bestAt.y + 0.5, bestAt.z);
        com.simibubi.create.content.contraptions.actors.seat.SeatBlock.sitDown(level, best, player);
        boolean seated = player.isPassenger();
        net.minecraft.core.BlockPos where = best;
        if (seated) {
            source.sendSuccess(() -> Component.literal(player.getScoreboardName() + " is in the seat at " + where.toShortString() + " (in its ship's plot)"), false);
        } else {
            source.sendFailure(Component.literal("The seat at " + where.toShortString() + " did not take " + player.getScoreboardName()));
        }
        return seated ? 1 : 0;
    }

    private static int shield(CommandSourceStack source, Boolean up) {
        var earth = source.getServer().getLevel(com.voidreclaimer.earth.RuinedEarth.DIMENSION);
        if (earth == null) {
            source.sendFailure(Component.literal("No Earth to shield"));
            return 0;
        }
        if (up != null && up) {
            com.voidreclaimer.earth.ClimateShield.raise(earth);
        } else if (up != null) {
            com.voidreclaimer.earth.ClimateShield.lower(earth);
        }
        source.sendSuccess(() -> Component.literal("Climate Shield " + (com.voidreclaimer.earth.ClimateShield.isUp(earth) ? "up" : "down")
                + ", " + (com.voidreclaimer.earth.ClimateShield.canStart(earth) ? "and it could start" : "and it could not start yet")), false);
        return 1;
    }

    private static int railguns(CommandSourceStack source) {
        var level = source.getLevel();
        var flights = com.voidreclaimer.railgun.RailgunFlights.of(level);
        source.sendSuccess(() -> Component.literal(flights.size() + " crates in this level"), false);
        for (var flight : flights) {
            source.sendSuccess(() -> Component.literal(flight.link().catcher().pos().toShortString() + ": " + flight.stacks().size() + " stacks, "
                    + com.voidreclaimer.railgun.RailgunFlights.stage(flight, level.getGameTime())), false);
        }
        // The Cargo Relays in orbit, whichever level this runs in: they are kept with deep space (relays-readout).
        var holder = com.voidreclaimer.railgun.CargoRelays.holder(source.getServer());
        if (holder != null) {
            var relays = holder.getData(com.voidreclaimer.registry.ModAttachments.CARGO_RELAYS);
            // Crates on their way through each relay, from every world's list: a relay's flight is kept with its Catcher's world.
            java.util.Map<java.util.UUID, Integer> onTheWay = new java.util.HashMap<>();
            for (var each : source.getServer().getAllLevels()) {
                com.voidreclaimer.railgun.RailgunFlights.of(each).stream().filter(flight -> !flight.done())
                        .forEach(flight -> flight.relay().ifPresent(id -> onTheWay.merge(id, 1, Integer::sum)));
            }
            com.voidreclaimer.debug.RelayReadout.lines(relays.read(), relays.unread().size(), holder.getGameTime(),
                            com.voidreclaimer.Config.RAILGUN_RELAY_WARN_TICKS.get(), onTheWay)
                    .forEach(line -> source.sendSuccess(() -> Component.literal(line), false));
        }
        return flights.size();
    }

    /** Blocks ahead of the source that {@code debug crates make} sets a crate down, and how fast it drifts, in blocks a tick: slow enough to look at. */
    private static final double CRATE_AHEAD = 4.0;
    private static final double CRATE_DRIFT = 0.02;

    private static int crates(CommandSourceStack source) {
        var level = source.getLevel();
        var rows = com.voidreclaimer.railgun.CrateList.of(level);
        source.sendSuccess(() -> Component.literal(rows.size() + " crates in this level"), false);
        for (var row : rows) {
            boolean here = level.getEntity(row.id()) != null;
            source.sendSuccess(() -> Component.literal(row.at().toShortString() + ": " + row.stacks() + " stacks, " + (here ? "loaded" : "not loaded, last seen there")
                    + row.owner().map(owner -> ", for " + owner).orElse("")), false);
        }
        return rows.size();
    }

    /** One Railgun Crate with {@code stacks} full stacks of {@code item}, made as a flight that was knocked off course makes it, drifting slowly the way the source looks. */
    private static int makeCrate(CommandSourceStack source, net.minecraft.world.item.ItemStack item, int stacks, @javax.annotation.Nullable net.minecraft.core.BlockPos at) {
        var level = source.getLevel();
        var ahead = net.minecraft.world.phys.Vec3.directionFromRotation(source.getRotation());
        var where = at == null ? source.getPosition().add(ahead.scale(CRATE_AHEAD)) : net.minecraft.world.phys.Vec3.atCenterOf(at);
        var load = java.util.Collections.nCopies(stacks, item.copyWithCount(item.getMaxStackSize())).stream().map(stack -> stack.save(level.registryAccess())).toList();
        var player = source.getPlayer();
        var crate = com.voidreclaimer.railgun.CargoCrate.make(level, where, ahead.scale(CRATE_DRIFT), load, java.util.UUID.randomUUID(), player == null ? null : player.getUUID());
        if (crate == null) {
            source.sendFailure(Component.literal("The level refused the crate"));
            return 0;
        }
        source.sendSuccess(() -> Component.empty().append(crate.getName()).append(" at " + crate.blockPosition().toShortString() + ": " + stacks + " stacks of ").append(item.getHoverName()), false);
        return 1;
    }

    private static int probes(CommandSourceStack source) {
        var level = source.getLevel();
        var flights = com.voidreclaimer.probe.ProbeFlights.of(level);
        source.sendSuccess(() -> Component.literal(flights.size() + " probes in this level"), false);
        for (var flight : flights) {
            long left = (flight.spot().isPresent() ? flight.until() : flight.landsAt()) - level.getGameTime();
            String state = flight.waitsUnread() ? "waiting: what it carries can't be read" : flight.delivered() ? "holding its chunk" : flight.spot().isPresent() ? "opening at " + flight.spot().get().toShortString() : "on its way";
            source.sendSuccess(() -> Component.literal(flight.target().toShortString() + ": " + state + ", " + Math.max(0L, left) + " ticks left, "
                    + flight.unread().map(saved -> saved.getString("id")).orElse(flight.payload().getHoverName().getString())), false);
        }
        return flights.size();
    }

    private static int pylon(CommandSourceStack source) {
        var level = source.getLevel();
        var pylon = com.voidreclaimer.debug.PylonReadout.pylon(level, net.minecraft.core.BlockPos.containing(source.getPosition()));
        if (pylon == null) {
            source.sendFailure(Component.literal("No Shield Pylon in this sector, or its chunk isn't loaded"));
            return 0;
        }
        com.voidreclaimer.debug.PylonReadout.lines(level, pylon).forEach(line -> source.sendSuccess(() -> Component.literal(line), false));
        return 1;
    }

    private static int held(CommandSourceStack source, java.util.Collection<? extends net.minecraft.world.entity.Entity> targets) {
        for (var entity : targets) {
            com.voidreclaimer.space.hold.HoldReadout.lines(entity).forEach(line -> source.sendSuccess(() -> Component.literal(line), false));
        }
        return targets.size();
    }

    private static int charge(CommandSourceStack source, int radius) {
        var charged = com.voidreclaimer.debug.DebugCharge.near(source.getLevel(), source.getPosition(), radius);
        com.voidreclaimer.debug.DebugCharge.lines(charged, radius, 12).forEach(line -> source.sendSuccess(() -> Component.literal(line), false));
        return charged.size();
    }

    private static int village(CommandSourceStack source, String action) {
        var level = source.getLevel();
        var monolith = com.voidreclaimer.debug.VillageReadout.monolith(level, net.minecraft.core.BlockPos.containing(source.getPosition()));
        if (monolith == null) {
            source.sendFailure(Component.literal("No Data Monolith in this sector, or its chunk isn't loaded"));
            return 0;
        }
        switch (action) {
            case "raise" -> com.voidreclaimer.debug.VillageReadout.raise(level, monolith);
            case "power" -> com.voidreclaimer.debug.VillageReadout.power(monolith);
            case "hurry" -> com.voidreclaimer.debug.VillageReadout.hurry(level, monolith);
            default -> {
                if (action.startsWith("trust ") && !monolith.debugStandFor(Integer.parseInt(action.substring(6)))) {
                    source.sendFailure(Component.literal("It isn't raised yet, or trust per day is 0 in the config"));
                    return 0;
                }
            }
        }
        com.voidreclaimer.debug.VillageReadout.lines(level, monolith).forEach(line -> source.sendSuccess(() -> Component.literal(line), false));
        return 1;
    }

    private static int prospect(CommandSourceStack source, net.minecraft.server.level.ServerPlayer player) {
        net.minecraft.world.phys.Vec3 eyes = player.getEyePosition();
        int range = com.voidreclaimer.Config.PROSPECTOR_RANGE.get();
        long started = System.nanoTime();
        var marks = com.voidreclaimer.asteroid.OreProspector.scan(player.serverLevel(), eyes, range);
        long micros = (System.nanoTime() - started) / 1_000L;
        source.sendSuccess(() -> Component.literal(marks.size() + " ores within " + range + " blocks of " + player.getScoreboardName() + ", in " + micros + " microseconds"), false);
        marks.forEach(mark -> source.sendSuccess(() -> Component.literal(net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(mark.block()) + " at " + mark.at().toShortString()
                + ", " + Math.round(Math.sqrt(mark.at().distToCenterSqr(eyes))) + " blocks"), false));
        return 1;
    }

    /** Times the covered tick handlers over {@code ticks} ticks from the next one; the report comes to chat and the log when they end. */
    private static int tickCost(CommandSourceStack source, int ticks) {
        String refused = com.voidreclaimer.debug.TickCost.begin(source.getServer(), ticks,
                lines -> lines.forEach(line -> source.sendSuccess(() -> Component.literal(line), false)));
        if (refused != null) {
            source.sendFailure(Component.literal(refused));
            return 0;
        }
        source.sendSuccess(() -> Component.literal(String.format(java.util.Locale.ROOT, "Timing %d of our tick handlers over %d ticks; the report follows",
                com.voidreclaimer.debug.TickCost.COVERED.size(), ticks)), false);
        return 1;
    }

    /** Counts the attachment syncs sent over {@code seconds} seconds from the next tick; the report comes to chat and the log when they end. */
    private static int syncCount(CommandSourceStack source, int seconds) {
        String refused = com.voidreclaimer.debug.SyncCount.begin(source.getServer(), seconds,
                result -> result.lines().forEach(line -> source.sendSuccess(() -> Component.literal(line), false)));
        if (refused != null) {
            source.sendFailure(Component.literal(refused));
            return 0;
        }
        source.sendSuccess(() -> Component.literal(String.format(java.util.Locale.ROOT,
                "Counting the attachment syncs sent over %d s; the report follows", seconds)), false);
        return 1;
    }

    private static int shipCost(CommandSourceStack source) {
        for (String line : com.voidreclaimer.debug.ShipCost.lines(source.getServer())) {
            source.sendSuccess(() -> Component.literal(line), false);
            VoidReclaimer.LOGGER.info(line);
        }
        return 1;
    }

    /**
     * The ship named {@code name} in this level (as {@code debug sweep} names them, by its own name or by the start of its id), or the nearest
     * ship when it is null. Says so when there is none.
     */
    private static java.util.Optional<dev.ryanhcode.sable.sublevel.ServerSubLevel> debugShip(CommandSourceStack source, @javax.annotation.Nullable String name) {
        var level = source.getLevel();
        java.util.Optional<dev.ryanhcode.sable.sublevel.ServerSubLevel> ship = name == null
                ? com.voidreclaimer.debug.ShipSpeed.nearest(level, source.getPosition())
                : sweepShips(level).filter(each -> com.voidreclaimer.ship.motion.ShipSweeper.name(each).equals(name) || name.equals(each.getName())
                        || each.getUniqueId().toString().startsWith(name)).findFirst();
        if (ship.isEmpty()) {
            source.sendFailure(Component.literal(name == null ? "No ship in this level" : "No ship called " + name + " in this level"));
        }
        return ship;
    }

    /** The crash check's last ticks for the ship named {@code name} in this level, or the nearest ship when it is null. */
    private static int crash(CommandSourceStack source, @javax.annotation.Nullable String name) {
        var ship = debugShip(source, name);
        if (ship.isEmpty()) {
            return 0;
        }
        var trace = com.voidreclaimer.ship.ShipCrash.trace(ship.get());
        String called = com.voidreclaimer.ship.motion.ShipSweeper.name(ship.get());
        java.util.List<String> lines = trace == null ? java.util.List.of("Crash of " + called + ": the crash check has kept nothing of it"
                + (com.voidreclaimer.Config.CRASH_BREAKS_BLOCKS.get() ? "" : " (crash.breaksBlocks is off, and then the check does not run)"))
                : trace.lines(called);
        for (String line : lines) {
            source.sendSuccess(() -> Component.literal(line), false);
            VoidReclaimer.LOGGER.info(line);
        }
        return 1;
    }

    /** The sweep of fast ships' last steps for the ship named {@code name} in this level, or the nearest ship when it is null. */
    private static int sweep(CommandSourceStack source, @javax.annotation.Nullable String name) {
        var level = source.getLevel();
        var ship = debugShip(source, name);
        if (ship.isEmpty()) {
            return 0;
        }
        var trace = com.voidreclaimer.ship.motion.ShipSweeper.trace(ship.get());
        String called = com.voidreclaimer.ship.motion.ShipSweeper.name(ship.get());
        java.util.List<String> lines = trace == null ? java.util.List.of("Sweep of " + called + ": the sweep has done nothing with it"
                + (com.voidreclaimer.Config.SHIP_SWEEP.get() ? "" : " (ships.sweepFastShips is off)"))
                : trace.lines(called, com.voidreclaimer.ship.motion.ShipLayer.stepsPerTick(level));
        for (String line : lines) {
            source.sendSuccess(() -> Component.literal(line), false);
            VoidReclaimer.LOGGER.info(line);
        }
        return 1;
    }

    /** Each chunk of the block box of the ship named {@code name} in this level, or of the nearest ship when it is null. */
    private static int plotChunks(CommandSourceStack source, @javax.annotation.Nullable String name) {
        var ship = debugShip(source, name);
        if (ship.isEmpty()) {
            return 0;
        }
        java.util.List<String> lines = com.voidreclaimer.debug.PlotChunksReadout.lines(source.getLevel(), ship.get());
        for (String line : lines) {
            source.sendSuccess(() -> Component.literal(line), false);
        }
        return lines.size();
    }

    /** {@code debug bay hold [margin]}: a Repair Bay's box built round the nearest vessel, or why none was. */
    private static int bayHold(CommandSourceStack source, int margin) {
        var ship = debugShip(source, null);
        if (ship.isEmpty()) {
            return 0;
        }
        var built = com.voidreclaimer.debug.BayTestBox.build(source.getLevel(), ship.get(), margin);
        if (built.bay() == null) {
            source.sendFailure(Component.literal(built.said()));
            return 0;
        }
        source.sendSuccess(() -> Component.literal(built.said()), true);
        return 1;
    }

    /** What a Repair Bay's hold would make of the copy of the ship named {@code name}, or of the nearest ship when it is null; read only. */
    private static int bayDiff(CommandSourceStack source, @javax.annotation.Nullable String name) {
        var ship = debugShip(source, name);
        if (ship.isEmpty()) {
            return 0;
        }
        String called = ship.get().getName() == null ? ship.get().getUniqueId().toString() : ship.get().getName();
        var diff = com.voidreclaimer.station.BayCopies.diff(source.getLevel(), ship.get());
        if (diff.isEmpty()) {
            source.sendSuccess(() -> Component.literal(called + " has no copy at a Repair Bay: a bay takes one when it holds the vessel undamaged."), false);
            return 0;
        }
        java.util.List<String> lines = com.voidreclaimer.debug.BayDiffReadout.lines(called, diff.get());
        for (String line : lines) {
            source.sendSuccess(() -> Component.literal(line), false);
        }
        return diff.get().copied();
    }

    /** Which block data the copy of the ship named {@code name}, or of the nearest ship when it is null, keeps and whether it would load; read only. */
    private static int bayDataCheck(CommandSourceStack source, @javax.annotation.Nullable String name) {
        var ship = debugShip(source, name);
        if (ship.isEmpty()) {
            return 0;
        }
        String called = ship.get().getName() == null ? ship.get().getUniqueId().toString() : ship.get().getName();
        var copy = com.voidreclaimer.station.BayCopies.of(source.getLevel(), ship.get().getUniqueId());
        if (copy.isEmpty()) {
            source.sendSuccess(() -> Component.literal(called + " has no copy at a Repair Bay: a bay takes one when it holds the vessel undamaged."), false);
            return 0;
        }
        var check = com.voidreclaimer.debug.BayDataCheck.check(source.getLevel(), copy.get());
        for (String line : com.voidreclaimer.debug.BayDataCheck.lines(called, check)) {
            source.sendSuccess(() -> Component.literal(line), false);
        }
        return check.kept();
    }

    /** The bill for the rest of the nearest holding Repair Bay's work: items, dust and energy wanted against what is to hand; read only. */
    private static int bayBill(CommandSourceStack source) {
        var bay = com.voidreclaimer.debug.BayBill.nearestHolding(source.getLevel(), source.getPosition());
        var bill = bay.map(com.voidreclaimer.station.RepairBayBlockEntity::bill);
        if (bill.isEmpty()) {
            source.sendFailure(Component.literal("No Repair Bay loaded here holds a vessel"));
            return 0;
        }
        for (String line : com.voidreclaimer.debug.BayBill.lines(com.voidreclaimer.debug.BayBill.head(bay.get()), bill.get(),
                bay.get().fePerBlock(), bay.get().energy().stored())) {
            source.sendSuccess(() -> Component.literal(line), false);
        }
        return bill.get().steps();
    }

    /** Every entity in the plot of the ship named {@code name} in this level, or of the nearest ship when it is null. */
    private static int plotEntities(CommandSourceStack source, @javax.annotation.Nullable String name) {
        var ship = debugShip(source, name);
        if (ship.isEmpty()) {
            return 0;
        }
        java.util.List<String> lines = com.voidreclaimer.debug.PlotEntitiesReadout.lines(source.getLevel(), ship.get());
        for (String line : lines) {
            source.sendSuccess(() -> Component.literal(line), false);
        }
        return lines.size() - 1;
    }

    private static java.util.stream.Stream<dev.ryanhcode.sable.sublevel.ServerSubLevel> sweepShips(net.minecraft.server.level.ServerLevel level) {
        var container = dev.ryanhcode.sable.api.sublevel.SubLevelContainer.getContainer(level);
        return container == null ? java.util.stream.Stream.empty() : container.getAllSubLevels().stream()
                .filter(sub -> sub instanceof dev.ryanhcode.sable.sublevel.ServerSubLevel ship && !ship.isRemoved())
                .map(sub -> (dev.ryanhcode.sable.sublevel.ServerSubLevel) sub);
    }

    private static int chunks(CommandSourceStack source, net.minecraft.world.level.ChunkPos pos) {
        com.voidreclaimer.debug.ChunkReadout.of(source.getLevel(), pos).forEach(line -> source.sendSuccess(() -> Component.literal(line), false));
        return 1;
    }

    /** Builds a test scene; {@code box} asks for its box-field variant, which only {@code frames} has. */
    private static int scene(CommandSourceStack source, String name, boolean box) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        return scene(source, name, box, null);
    }

    /**
     * Builds a test scene; {@code box} asks for its box-field variant, which only {@code frames} has, and {@code ride} for the player or a
     * shell of theirs on one of its decks, which only {@code orbit} has ({@code scene orbit aboard|shell [radius]}).
     */
    private static int scene(CommandSourceStack source, String name, boolean box, @javax.annotation.Nullable com.voidreclaimer.debug.OrbitScene.Ride ride)
            throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        return scene(source, name, box, ride, null);
    }

    /**
     * {@link #scene(CommandSourceStack, String, boolean, com.voidreclaimer.debug.OrbitScene.Ride)} with {@code tilt}, the degrees a ring is
     * tilted by about the east-west line, which only {@code ring} and {@code bigring} have ({@code scene ring tilted [degrees]|inverted}).
     */
    private static int scene(CommandSourceStack source, String name, boolean box, @javax.annotation.Nullable com.voidreclaimer.debug.OrbitScene.Ride ride,
                             @javax.annotation.Nullable Double tilt) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        var scene = java.util.Arrays.stream(com.voidreclaimer.debug.TestScenes.Scene.values()).filter(s -> s.id().equals(name)).findFirst();
        if (scene.isEmpty()) {
            source.sendFailure(Component.translatable("commands.void_reclaimer.scene.unknown", name));
            return 0;
        }
        ServerPlayer player = source.getPlayerOrException();
        net.minecraft.server.level.ServerLevel space = source.getServer().getLevel(com.voidreclaimer.space.ModDimensions.DEEP_SPACE);
        if (space == null) {
            return 0;
        }
        if (box && scene.get() != com.voidreclaimer.debug.TestScenes.Scene.FRAMES) {
            source.sendFailure(Component.translatable("commands.void_reclaimer.scene.no_box", name));
            return 0;
        }
        if (ride != null && scene.get() != com.voidreclaimer.debug.TestScenes.Scene.ORBIT) {
            source.sendFailure(Component.literal("The test scene " + name + " has no " + (ride.shell() ? "shell" : "aboard") + " variant: only orbit has"));
            return 0;
        }
        boolean ringScene = scene.get() == com.voidreclaimer.debug.TestScenes.Scene.RING || scene.get() == com.voidreclaimer.debug.TestScenes.Scene.BIGRING;
        if (tilt != null && !ringScene) {
            source.sendFailure(Component.literal("The test scene " + name + " has no tilted variant: only ring and bigring have"));
            return 0;
        }
        if (ride != null && ride.wake() && com.voidreclaimer.link.Links.state(player).linked()) {
            source.sendFailure(Component.literal("You are linked to a body already: wake first (link wake @s), then scene orbit aboard wake"));
            return 0;
        }
        if (ride != null && !com.voidreclaimer.debug.OrbitScene.hasDeck(ride.radius())) {
            source.sendFailure(Component.literal("The orbit scene has no deck " + ride.radius() + " blocks out: "
                    + java.util.Arrays.toString(com.voidreclaimer.debug.OrbitScene.RADII)));
            return 0;
        }
        // The player goes first and the scene is built once the chunks round it are loaded (idea t1122d-scene-arrive-first): built first, every
        // ship it made was unloaded until the player's chunks came, and a scene that did something in its first ticks met none of them.
        var which = scene.get();
        net.minecraft.core.BlockPos origin = com.voidreclaimer.debug.TestScenes.origin(which);
        Runnable build = () -> {
            if (player.hasDisconnected()) {
                return;
            }
            // The look world says every stop it built and where to look at it from.
            com.voidreclaimer.debug.LookWorld.Built look = which == com.voidreclaimer.debug.TestScenes.Scene.OWED
                    ? com.voidreclaimer.debug.LookWorld.build(space, origin, player.getUUID()) : null;
            // The base scene says what is where and how to fly its vessel.
            com.voidreclaimer.debug.BaseScene.Built base = which == com.voidreclaimer.debug.TestScenes.Scene.BASE
                    ? com.voidreclaimer.debug.BaseScene.build(space, origin, player) : null;
            // The Mk II scene fits the Link and says what its computer draws.
            com.voidreclaimer.debug.Mk2Scene.Built mk2 = which == com.voidreclaimer.debug.TestScenes.Scene.MK2
                    ? com.voidreclaimer.debug.Mk2Scene.build(space, origin, player) : null;
            // The portal flyer scene makes the player its flyer and says how to roll its own view.
            com.voidreclaimer.debug.PortalFlyerScene.Built flyer = which == com.voidreclaimer.debug.TestScenes.Scene.PORTAL_FLYER
                    ? com.voidreclaimer.debug.PortalFlyerScene.build(space, origin, player) : null;
            var view = look != null ? look.view() : base != null ? base.view() : mk2 != null ? mk2.view() : flyer != null ? flyer.view()
                    : box ? com.voidreclaimer.debug.FrameScenes.build(space, origin, true)
                    : ride != null ? com.voidreclaimer.debug.OrbitScene.build(space, origin, ride, player)
                    : tilt != null ? com.voidreclaimer.debug.RingScene.build(space, origin, which == com.voidreclaimer.debug.TestScenes.Scene.BIGRING
                            ? com.voidreclaimer.debug.RingScene.Size.BIG : com.voidreclaimer.debug.RingScene.Size.RING, tilt)
                    : com.voidreclaimer.debug.TestScenes.build(space, which, player.getUUID());
            player.teleportTo(space, view.at().x, view.at().y, view.at().z, view.yaw(), view.pitch());
            source.sendSuccess(() -> Component.translatable("commands.void_reclaimer.scene.built", name), true);
            if (base != null) {
                for (String line : base.lines()) {
                    source.sendSuccess(() -> Component.literal(line), false);
                }
            }
            if (mk2 != null) {
                for (String line : mk2.lines()) {
                    source.sendSuccess(() -> Component.literal(line), false);
                }
            }
            if (flyer != null) {
                for (String line : flyer.lines()) {
                    Component said = com.voidreclaimer.debug.PortalFlyerScene.chat(line);
                    source.sendSuccess(() -> said, false);
                }
            }
            if (look != null) {
                for (String line : look.lines()) {
                    source.sendSuccess(() -> Component.literal(line), false);
                }
            }
            // The display API's perf load, put up for perf_display and taken off the client by every other scene.
            for (String line : com.voidreclaimer.debug.PerfDisplay.show(player, which, view)) {
                source.sendSuccess(() -> Component.literal(line), false);
            }
            // A perf scene says what it built and which readout to run there.
            for (String line : com.voidreclaimer.debug.PerfScenes.notes(space, which, origin, player)) {
                source.sendSuccess(() -> Component.literal(line), false);
            }
            if ((which == com.voidreclaimer.debug.TestScenes.Scene.FRAMES || which == com.voidreclaimer.debug.TestScenes.Scene.BOOTS
                    || which == com.voidreclaimer.debug.TestScenes.Scene.SHIP_ROCK) && !com.voidreclaimer.Config.HOLD_BODIES.get()) {
                source.sendSuccess(() -> Component.literal("Holding bodies is off: /void_reclaimer debug holdbodies on"), false);
            }
        };
        java.util.function.BooleanSupplier chunks = () -> com.voidreclaimer.debug.SceneArrival.chunksLoaded(space, origin, com.voidreclaimer.debug.SceneArrival.radiusFor(which.id()));
        boolean alreadyThere = chunks.getAsBoolean();
        // A player who had to be moved waits a little longer than the chunks: the scene's old ships load after them, and are taken away only once they are back.
        java.util.function.BooleanSupplier loaded = com.voidreclaimer.debug.SceneArrival.afterGrace(chunks, alreadyThere);
        if (!alreadyThere) {
            player.teleportTo(space, origin.getX() + 0.5, origin.getY() + 4, origin.getZ() + 0.5, player.getYRot(), player.getXRot());
            source.sendSuccess(() -> Component.literal("Moved to the " + name + " scene: it is built when the chunks round it are loaded, and its old ships with them (" + com.voidreclaimer.debug.SceneArrival.GRACE_TICKS / 20 + " seconds more)"), false);
        }
        // A scene that takes its old ships away is built half a second after they go (idea t1122b-scene-rebuild-settle): ships assembled in the
        // tick another is removed are pushed about by it.
        Runnable start = () -> {
            int removed = com.voidreclaimer.debug.TestScenes.removeOldShips(space, which, origin);
            if (removed == 0) {
                build.run();
                return;
            }
            source.sendSuccess(() -> Component.literal("Took " + removed + " old ships of the " + name + " scene away: building it " + com.voidreclaimer.debug.TestScenes.SETTLE_TICKS + " ticks later"), false);
            long removedAt = space.getGameTime();
            com.voidreclaimer.debug.SceneArrival.whenLoaded(player.getUUID(), () -> space.getGameTime() - removedAt >= com.voidreclaimer.debug.TestScenes.SETTLE_TICKS, build, () -> {});
        };
        com.voidreclaimer.debug.SceneArrival.whenLoaded(player.getUUID(), loaded, start, () -> {
            if (!chunks.getAsBoolean()) {
                source.sendFailure(Component.literal("The chunks round the " + name + " scene were not loaded after " + com.voidreclaimer.debug.SceneArrival.MOST_TICKS / 20 + " seconds: building it anyway"));
            }
        });
        return 1;
    }

    /**
     * {@code scene orbit aboard|shell [radius]}: the orbit scene with the player, or a shell of theirs, held on the deck of that radius (the
     * first when none is given); {@code scene orbit shell [radius] take} takes that shell over at once by the real link (n1201s-scene-orbit-shell-take);
     * {@code scene orbit aboard [radius] wake} leaves the body on that deck through its Uplink and wakes it there as it goes round (n1201f-orbit-aboard-wake).
     */
    private static com.mojang.brigadier.builder.LiteralArgumentBuilder<CommandSourceStack> sceneRide(String word, boolean shell) {
        var radius = Commands.argument("radius", com.mojang.brigadier.arguments.IntegerArgumentType.integer())
                .suggests((ctx, builder) -> SharedSuggestionProvider.suggest(
                        java.util.Arrays.stream(com.voidreclaimer.debug.OrbitScene.RADII).mapToObj(String::valueOf), builder))
                .executes(ctx -> scene(ctx.getSource(), com.mojang.brigadier.arguments.StringArgumentType.getString(ctx, "name"), false,
                        new com.voidreclaimer.debug.OrbitScene.Ride(shell, com.mojang.brigadier.arguments.IntegerArgumentType.getInteger(ctx, "radius"))));
        var literal = Commands.literal(word)
                .executes(ctx -> scene(ctx.getSource(), com.mojang.brigadier.arguments.StringArgumentType.getString(ctx, "name"), false,
                        new com.voidreclaimer.debug.OrbitScene.Ride(shell, com.voidreclaimer.debug.OrbitScene.RADII[0])));
        if (shell) {
            radius.then(Commands.literal("take")
                    .executes(ctx -> scene(ctx.getSource(), com.mojang.brigadier.arguments.StringArgumentType.getString(ctx, "name"), false,
                            new com.voidreclaimer.debug.OrbitScene.Ride(true, com.mojang.brigadier.arguments.IntegerArgumentType.getInteger(ctx, "radius"), false, true))));
            literal.then(Commands.literal("take")
                    .executes(ctx -> scene(ctx.getSource(), com.mojang.brigadier.arguments.StringArgumentType.getString(ctx, "name"), false,
                            new com.voidreclaimer.debug.OrbitScene.Ride(true, com.voidreclaimer.debug.OrbitScene.RADII[0], false, true))));
        }
        if (!shell) {
            // Stood on the deck at rest, left there through the body's own Uplink, then woken on it once the decks go round (n1201f-orbit-aboard-wake).
            radius.then(Commands.literal("wake")
                    .executes(ctx -> scene(ctx.getSource(), com.mojang.brigadier.arguments.StringArgumentType.getString(ctx, "name"), false,
                            new com.voidreclaimer.debug.OrbitScene.Ride(false, com.mojang.brigadier.arguments.IntegerArgumentType.getInteger(ctx, "radius"), false, false, true))));
            literal.then(Commands.literal("wake")
                    .executes(ctx -> scene(ctx.getSource(), com.mojang.brigadier.arguments.StringArgumentType.getString(ctx, "name"), false,
                            new com.voidreclaimer.debug.OrbitScene.Ride(false, com.voidreclaimer.debug.OrbitScene.RADII[0], false, false, true))));
        }
        return literal.then(radius);
    }

    /** {@code scene orbit hole [aboard|shell [radius]]}: the orbit scene round the nearest small real black hole ({@code OrbitScene.goToHole}). */
    private static int sceneHole(CommandSourceStack source, String name, @javax.annotation.Nullable com.voidreclaimer.debug.OrbitScene.Ride ride)
            throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        return sceneHole(source, name, ride, false);
    }

    /** {@code scene orbit hole ...}, or with {@code launch} {@code scene orbit launch}: one deck at rest by that hole that burns itself into orbit. */
    private static int sceneHole(CommandSourceStack source, String name, @javax.annotation.Nullable com.voidreclaimer.debug.OrbitScene.Ride ride, boolean launch)
            throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        if (!name.equals(com.voidreclaimer.debug.TestScenes.Scene.ORBIT.id())) {
            source.sendFailure(Component.literal("The test scene " + name + " has no " + (launch ? "launch" : "hole") + " variant: only orbit has"));
            return 0;
        }
        ServerPlayer player = source.getPlayerOrException();
        net.minecraft.server.level.ServerLevel space = source.getServer().getLevel(com.voidreclaimer.space.ModDimensions.DEEP_SPACE);
        return space == null ? 0 : com.voidreclaimer.debug.OrbitScene.goToHole(source, player, space, ride, launch);
    }

    /** {@code scene orbit rock aboard}: a deck by the nearest big rock, its Artificial Mass lit, you at its Helm ({@code OrbitRockScene.goTo}). */
    private static int sceneRock(CommandSourceStack source, String name) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        if (!name.equals(com.voidreclaimer.debug.TestScenes.Scene.ORBIT.id())) {
            source.sendFailure(Component.literal("The test scene " + name + " has no rock variant: only orbit has"));
            return 0;
        }
        ServerPlayer player = source.getPlayerOrException();
        net.minecraft.server.level.ServerLevel space = source.getServer().getLevel(com.voidreclaimer.space.ModDimensions.DEEP_SPACE);
        return space == null ? 0 : com.voidreclaimer.debug.OrbitRockScene.goTo(source, player, space);
    }

    /**
     * {@code scene orbit hole aboard|shell [radius]}: a radius of 0 (none given) is the innermost deck; suggested, the nearest small hole's.
     * {@code aboard [radius] stand} stands the player on the deck in place of seating them at its Helm (n1212c-idea-scene-aboard-stand).
     */
    private static com.mojang.brigadier.builder.LiteralArgumentBuilder<CommandSourceStack> sceneHoleRide(String word, boolean shell) {
        var ride = Commands.literal(word)
                .executes(ctx -> sceneHole(ctx.getSource(), com.mojang.brigadier.arguments.StringArgumentType.getString(ctx, "name"),
                        new com.voidreclaimer.debug.OrbitScene.Ride(shell, 0)));
        var radius = Commands.argument("radius", com.mojang.brigadier.arguments.IntegerArgumentType.integer(1));
        if (!shell) {
            ride.then(Commands.literal("stand")
                    .executes(ctx -> sceneHole(ctx.getSource(), com.mojang.brigadier.arguments.StringArgumentType.getString(ctx, "name"),
                            new com.voidreclaimer.debug.OrbitScene.Ride(false, 0, true))));
            radius.then(Commands.literal("stand")
                    .executes(ctx -> sceneHole(ctx.getSource(), com.mojang.brigadier.arguments.StringArgumentType.getString(ctx, "name"),
                            new com.voidreclaimer.debug.OrbitScene.Ride(false, com.mojang.brigadier.arguments.IntegerArgumentType.getInteger(ctx, "radius"), true))));
        }
        return ride
                .then(radius
                        .suggests((ctx, builder) -> {
                            var space = ctx.getSource().getServer().getLevel(com.voidreclaimer.space.ModDimensions.DEEP_SPACE);
                            var hole = space == null ? null : com.voidreclaimer.debug.OrbitScene.nearestSmall(space, ctx.getSource().getPosition());
                            return SharedSuggestionProvider.suggest(hole == null ? java.util.stream.Stream.empty()
                                    : java.util.Arrays.stream(com.voidreclaimer.debug.OrbitScene.holeRadii(hole)).mapToObj(String::valueOf), builder);
                        })
                        .executes(ctx -> sceneHole(ctx.getSource(), com.mojang.brigadier.arguments.StringArgumentType.getString(ctx, "name"),
                                new com.voidreclaimer.debug.OrbitScene.Ride(shell, com.mojang.brigadier.arguments.IntegerArgumentType.getInteger(ctx, "radius")))));
    }

    private static int shipSpin(CommandSourceStack source, net.minecraft.world.phys.Vec3 degrees) {
        var ship = com.voidreclaimer.debug.ShipSpeed.nearest(source.getLevel(), source.getPosition());
        if (ship.isEmpty()) {
            source.sendFailure(Component.literal("No ship in this level"));
            return 0;
        }
        com.voidreclaimer.debug.ShipSpeed.spin(ship.get(), degrees);
        source.sendSuccess(() -> Component.literal(com.voidreclaimer.debug.ShipSpeed.vessel(ship.get().getName(), ship.get().getUniqueId()) + " set turning at " + degrees + " degrees a second"), false);
        return 1;
    }

    /** Holds each target in the frame of the ship nearest it, with {@code up} as up in that ship's own coordinates; or lets it go. */
    /**
     * {@code debug hold <targets> [up|release|park]}: holds each target in the nearest ship's frame, lets it go ({@code up} null), or
     * with {@code parked} holds it as a big body is parked ({@code Holds.holdParked}): on its own hit boxes, never walking, whatever its
     * thruster switch or size class says.
     */
    private static int hold(CommandSourceStack source, java.util.Collection<? extends net.minecraft.world.entity.Entity> targets, @javax.annotation.Nullable net.minecraft.core.Direction up,
            boolean parked) {
        int done = 0;
        int floorless = 0;
        for (net.minecraft.world.entity.Entity target : targets) {
            if (up == null) {
                if (com.voidreclaimer.space.hold.Holds.isHeld(target)) {
                    com.voidreclaimer.space.hold.Holds.release(target);
                    done++;
                }
                continue;
            }
            if (!(target.level() instanceof net.minecraft.server.level.ServerLevel level)) {
                continue;
            }
            var ship = com.voidreclaimer.debug.ShipSpeed.nearest(level, target.position());
            if (ship.isPresent()) {
                com.voidreclaimer.space.hold.Holds.release(target);
                if (parked) {
                    com.voidreclaimer.space.hold.Holds.holdParked(target, ship.get(), up, com.voidreclaimer.space.GravityField.NORMAL);
                } else {
                    com.voidreclaimer.space.hold.Holds.hold(target, ship.get(), up, com.voidreclaimer.space.GravityField.NORMAL);
                }
                if (!deckUnder(level, ship.get(), target.position(), up)) {
                    floorless++;
                }
                done++;
            }
        }
        String reply = com.voidreclaimer.debug.HoldReply.text(up, parked, done, floorless);
        source.sendSuccess(() -> Component.literal(reply), false);
        return done;
    }

    /**
     * Whether a block of {@code ship} lies under {@code at} along {@code up}'s opposite, in the ship's own coordinates, within
     * {@link com.voidreclaimer.debug.HoldReply#DECK_LOOK} blocks: a body held with none falls through the frame without end, since the hold pulls it with no field.
     * Read only.
     */
    static boolean deckUnder(net.minecraft.server.level.ServerLevel level, dev.ryanhcode.sable.sublevel.ServerSubLevel ship, net.minecraft.world.phys.Vec3 at,
            net.minecraft.core.Direction up) {
        net.minecraft.world.phys.Vec3 local = ship.logicalPose().transformPositionInverse(at);
        net.minecraft.core.BlockPos.MutableBlockPos pos = net.minecraft.core.BlockPos.containing(local).mutable();
        for (int i = 0; i <= com.voidreclaimer.debug.HoldReply.DECK_LOOK; i++) {
            if (!level.getBlockState(pos).isAir()) {
                return true;
            }
            pos.move(up.getOpposite());
        }
        return false;
    }

    /** {@code debug spin <rate> [axis]}: sets the vessel here turning, then reads it back. */
    private static int spin(CommandSourceStack source, double rate, net.minecraft.core.Direction.Axis axis) {
        var ship = com.voidreclaimer.debug.SpinReadout.set(source.getLevel(), source.getPosition(), rate, axis);
        if (ship == null) {
            source.sendFailure(Component.literal(String.format(java.util.Locale.ROOT, "No vessel here or within %.0f blocks", com.voidreclaimer.debug.SpinReadout.NEAR)));
            return 0;
        }
        source.sendSuccess(() -> Component.literal(String.format(java.util.Locale.ROOT, "Set %s turning at %.3f rad/s about its own %s",
                ship.getName() == null ? "a vessel" : ship.getName(), rate, axis.getName())), true);
        return 1;
    }

    /** {@code debug gravsync [<player>]}: what the server last sent each of {@code players} about gravity fields. Returns how many were sent any. */
    private static int gravsync(CommandSourceStack source, java.util.Collection<ServerPlayer> players) {
        int sent = 0;
        for (ServerPlayer player : players) {
            com.voidreclaimer.debug.GravSyncReadout.lines(player).forEach(line -> source.sendSuccess(() -> Component.literal(line), false));
            sent += com.voidreclaimer.space.GravitySync.told(player.getUUID()).isPresent() ? 1 : 0;
        }
        if (players.isEmpty()) {
            source.sendFailure(Component.literal("No player is here to have been sent gravity fields"));
        }
        return sent;
    }

    /** {@code debug playercaches}: every sender's memory of what it told each player, and any kept for a player who has left. Returns how many caches. */
    private static int playerCaches(CommandSourceStack source) {
        java.util.Set<java.util.UUID> online = new java.util.HashSet<>();
        for (ServerPlayer player : source.getServer().getPlayerList().getPlayers()) {
            online.add(player.getUUID());
        }
        var lines = com.voidreclaimer.debug.PlayerCachesReadout.lines(online);
        lines.forEach(line -> source.sendSuccess(() -> Component.literal(line), false));
        return com.voidreclaimer.network.PlayerCache.rows().size();
    }

    /** {@code debug thrusters on|off}: the thruster switch (X on foot) set without a key, for client checks and scripts. */
    private static int thrusters(CommandSourceStack source, boolean on) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        ServerPlayer player = source.getPlayerOrException();
        player.setData(ModAttachments.FLIGHT_SETTINGS, player.getData(ModAttachments.FLIGHT_SETTINGS).withThrustersOff(!on));
        boolean has = com.voidreclaimer.flight.ThrusterFlight.hasSwitch(player);
        source.sendSuccess(() -> Component.literal(player.getScoreboardName() + "'s thrusters are switched " + (on ? "on" : "off")
                + (has || on ? "" : "; this body has no thruster switch, so it flies on")), false);
        return has || on ? 1 : 0;
    }

    private static int holdBodies(CommandSourceStack source, boolean on) {
        com.voidreclaimer.Config.HOLD_BODIES.set(on);
        source.sendSuccess(() -> Component.literal("Holding bodies in ships' frames is " + (on ? "on" : "off")), false);
        return 1;
    }

    @SubscribeEvent
    static void onRegisterCommands(RegisterCommandsEvent event) {
        register(event.getDispatcher(), event.getBuildContext());
    }

    private static int weatherStatus(CommandSourceStack source) {
        var state = com.voidreclaimer.weather.SpaceWeatherTicker.of(source.getLevel());
        source.sendSuccess(() -> Component.literal(state.weather().map(id -> id + (state.warning() ? ", starts in " + state.warningLeft() + " s" : ", ends in " + state.activeLeft() + " s")
                + ", strength " + state.strength()).orElse("Calm, next in " + state.nextIn() + " s")), false);
        return 1;
    }

    private static int weatherStart(CommandSourceStack source, net.minecraft.resources.ResourceLocation typed) {
        // "ion_storm" is ours.
        net.minecraft.resources.ResourceLocation id = BareIds.ours(typed, com.voidreclaimer.weather.SpaceWeatherTicker.registry(source.getLevel())::containsKey);
        if (!com.voidreclaimer.weather.SpaceWeatherTicker.start(source.getLevel(), id)) {
            source.sendFailure(Component.literal("No such weather: " + id));
            return 0;
        }
        return 1;
    }

    /** {@code debug snapshot save NAME [radius]}: the cube round where the command runs, to the world's {@code void_reclaimer/snapshots}. */
    private static int snapshotSave(CommandSourceStack source, String name, int radius) {
        String refused = com.voidreclaimer.debug.WorldSnapshot.refusal(name, radius);
        if (refused != null) {
            source.sendFailure(Component.literal(refused));
            return 0;
        }
        net.minecraft.core.BlockPos centre = net.minecraft.core.BlockPos.containing(source.getPosition());
        var snapshot = com.voidreclaimer.debug.WorldSnapshot.capture(source.getLevel(), centre, radius);
        try {
            com.voidreclaimer.debug.WorldSnapshot.write(source.getServer(), name, snapshot);
        } catch (java.io.IOException e) {
            VoidReclaimer.LOGGER.warn("Couldn't write snapshot {}", name, e);
            source.sendFailure(Component.literal("Couldn't write snapshot " + name + ": " + e.getMessage()));
            return 0;
        }
        int side = 2 * radius + 1;
        source.sendSuccess(() -> Component.literal("Saved snapshot " + name + ": the " + side + "-block cube round " + centre.toShortString()
                + " in " + source.getLevel().dimension().location() + ", " + snapshot.vessels().size() + " vessels and " + snapshot.bodies().size()
                + " players, to void_reclaimer/snapshots/" + name + ".nbt in the world's folder. Other entities are not saved"), true);
        return 1;
    }

    /**
     * {@code debug experiment NAME}: runs {@code void_reclaimer/experiments/NAME.json} ({@link com.voidreclaimer.debug.Experiment}) from its
     * snapshot and reports what moved and whether each expectation holds, also to {@code NAME.result.txt}.
     */
    private static int experiment(CommandSourceStack source, String name) {
        String refused = com.voidreclaimer.debug.WorldSnapshot.refusal(name, 1);
        if (refused != null) {
            source.sendFailure(Component.literal("An experiment starts from a snapshot, so its rules hold: " + refused));
            return 0;
        }
        try {
            com.voidreclaimer.debug.Experiment experiment = com.voidreclaimer.debug.ExperimentRun.read(source.getServer(), name);
            if (experiment == null) {
                source.sendFailure(Component.literal("No experiment named " + name + " in void_reclaimer/experiments in the world's folder: "
                        + com.voidreclaimer.debug.ExperimentRun.names(source.getServer())));
                return 0;
            }
            String cannot = com.voidreclaimer.debug.ExperimentRun.run(source.getServer(), name, experiment,
                    lines -> lines.forEach(line -> source.sendSuccess(() -> Component.literal(line), false)));
            if (cannot != null) {
                source.sendFailure(Component.literal(cannot));
                return 0;
            }
        } catch (IllegalArgumentException e) {
            source.sendFailure(Component.literal("Experiment " + name + " can't be read: " + e.getMessage()));
            return 0;
        } catch (java.io.IOException e) {
            VoidReclaimer.LOGGER.warn("Couldn't run experiment {}", name, e);
            source.sendFailure(Component.literal("Couldn't run experiment " + name + ": " + e.getMessage()));
            return 0;
        }
        source.sendSuccess(() -> Component.literal("Experiment " + name + " started: its snapshot goes back, then the watch"), true);
        return 1;
    }

    /**
     * {@code debug experiment new NAME SNAPSHOT}: writes {@code void_reclaimer/experiments/NAME.json} naming the snapshot's vessels (each with
     * a zero push) and players, each with an open expectation ({@link com.voidreclaimer.debug.ExperimentTemplate}); never over a file.
     */
    private static int experimentNew(CommandSourceStack source, String name, String snapshot) {
        for (String one : java.util.List.of(name, snapshot)) {
            String refused = com.voidreclaimer.debug.WorldSnapshot.refusal(one, 1);
            if (refused != null) {
                source.sendFailure(Component.literal("An experiment starts from a snapshot, so its rules hold: " + refused));
                return 0;
            }
        }
        com.voidreclaimer.debug.ExperimentTemplate.Written written;
        try {
            written = com.voidreclaimer.debug.ExperimentTemplate.write(source.getServer(), name, snapshot);
        } catch (java.io.IOException e) {
            VoidReclaimer.LOGGER.warn("Couldn't write experiment {}", name, e);
            source.sendFailure(Component.literal("Couldn't write experiment " + name + ": " + e.getMessage()));
            return 0;
        }
        if (written.refused() != null) {
            source.sendFailure(Component.literal(written.refused()));
            return 0;
        }
        String unnamed = written.unnamed() == 0 ? "" : "; " + written.unnamed() + " saved vessels or players have no name to write";
        source.sendSuccess(() -> Component.literal("Wrote experiment " + name + " from snapshot " + snapshot + " to void_reclaimer/experiments/" + name
                + ".json: vessels " + written.vessels() + " (each pushed at 0), players " + written.players() + ", each expected to move 0 to "
                + (int) com.voidreclaimer.debug.ExperimentTemplate.OPEN_MOST + " blocks" + unnamed + ". Edit it, then debug experiment " + name), true);
        return 1;
    }

    /** {@code debug snapshot restore NAME}: puts the snapshot back, in its own dimension. */
    private static int snapshotRestore(CommandSourceStack source, String name) {
        String refused = com.voidreclaimer.debug.WorldSnapshot.refusal(name, 1);
        if (refused != null) {
            source.sendFailure(Component.literal(refused));
            return 0;
        }
        com.voidreclaimer.debug.WorldSnapshot.Snapshot snapshot;
        try {
            snapshot = com.voidreclaimer.debug.WorldSnapshot.read(source.getServer(), name);
        } catch (java.io.IOException | RuntimeException e) {
            VoidReclaimer.LOGGER.warn("Couldn't read snapshot {}", name, e);
            source.sendFailure(Component.literal("Couldn't read snapshot " + name + ": " + e.getMessage()));
            return 0;
        }
        if (snapshot == null) {
            source.sendFailure(Component.literal("No snapshot named " + name + ": " + com.voidreclaimer.debug.WorldSnapshot.names(source.getServer())));
            return 0;
        }
        net.minecraft.server.level.ServerLevel level = source.getServer().getLevel(snapshot.dimension());
        if (level == null) {
            source.sendFailure(Component.literal("Snapshot " + name + " is of " + snapshot.dimension().location() + ", which this world has not"));
            return 0;
        }
        com.voidreclaimer.debug.WorldSnapshot.restore(level, snapshot, done -> {
            source.sendSuccess(() -> Component.literal("Restored snapshot " + name + " round " + snapshot.centre().toShortString() + ": " + done.blocks()
                    + " blocks set, " + done.removed() + " vessels taken away, " + done.vessels() + " of " + snapshot.vessels().size()
                    + " vessels put back (" + done.kept() + " kept their ids, the rest new), " + done.bodies() + " of " + snapshot.bodies().size() + " players moved back"), true);
            done.skipped().forEach(line -> source.sendFailure(Component.literal(line)));
        });
        return 1;
    }

    private static void register(CommandDispatcher<CommandSourceStack> dispatcher, net.minecraft.commands.CommandBuildContext context) {
        dispatcher.register(Commands.literal(VoidReclaimer.MOD_ID)
                .requires(source -> source.hasPermission(Commands.LEVEL_GAMEMASTERS))
                .then(Commands.literal("wear")
                        .then(Commands.argument("player", EntityArgument.player())
                                .then(Commands.argument("condition", FloatArgumentType.floatArg(0f, 1f))
                                        .executes(ctx -> wear(ctx.getSource(), EntityArgument.getPlayer(ctx, "player"), FloatArgumentType.getFloat(ctx, "condition"), true, true))
                                        .then(Commands.literal("sections")
                                                .executes(ctx -> wear(ctx.getSource(), EntityArgument.getPlayer(ctx, "player"), FloatArgumentType.getFloat(ctx, "condition"), true, false)))
                                        .then(Commands.literal("modules")
                                                .executes(ctx -> wear(ctx.getSource(), EntityArgument.getPlayer(ctx, "player"), FloatArgumentType.getFloat(ctx, "condition"), false, true))))))
                .then(Commands.literal("debug")
                        .then(RelicCommand.signalWordsNode())
                        .then(DiscoveryCommand.node())
                        .then(com.voidreclaimer.debug.PaceWatch.node())
                        .then(com.voidreclaimer.debug.DensityReadout.node())
                        .then(Commands.literal("listeners")
                                .then(Commands.argument("pos", net.minecraft.commands.arguments.coordinates.BlockPosArgument.blockPos())
                                        .executes(ctx -> listeners(ctx.getSource(),
                                                net.minecraft.commands.arguments.coordinates.BlockPosArgument.getBlockPos(ctx, "pos")))))
                        .then(Commands.literal("helm")
                                .executes(ctx -> helm(ctx.getSource(), ctx.getSource().getPlayerOrException()))
                                .then(Commands.literal("at")
                                        .then(Commands.argument("pos", net.minecraft.commands.arguments.coordinates.BlockPosArgument.blockPos())
                                                .executes(ctx -> helmAt(ctx.getSource(),
                                                        net.minecraft.commands.arguments.coordinates.BlockPosArgument.getLoadedBlockPos(ctx, "pos")))))
                                .then(Commands.literal("script")
                                        .then(Commands.argument("pos", net.minecraft.commands.arguments.coordinates.BlockPosArgument.blockPos())
                                                .then(Commands.literal("axes").then(scriptAxes(0)))
                                                .then(scriptOnOff("dampener", com.voidreclaimer.debug.HelmStandIn::dampener))
                                                .then(scriptOnOff("rcslock", com.voidreclaimer.debug.HelmStandIn::rcsLock))
                                                .then(Commands.literal("loss")
                                                        .then(Commands.literal("hold").executes(ctx -> helmScript(ctx, helm -> {
                                                            com.voidreclaimer.debug.HelmStandIn.onLoss(helm, false);
                                                            return "A lost script now makes the Helm hold the vessel.";
                                                        })))
                                                        .then(Commands.literal("coast").executes(ctx -> helmScript(ctx, helm -> {
                                                            com.voidreclaimer.debug.HelmStandIn.onLoss(helm, true);
                                                            return "A lost script now makes the Helm let the vessel coast.";
                                                        }))))
                                                .then(Commands.literal("command")
                                                        .then(Commands.literal("face")
                                                                .then(Commands.argument("x", DoubleArgumentType.doubleArg())
                                                                        .then(Commands.argument("y", DoubleArgumentType.doubleArg())
                                                                                .then(Commands.argument("z", DoubleArgumentType.doubleArg())
                                                                                        .executes(ctx -> helmScript(ctx, helm -> scriptCommand("faceDirection",
                                                                                                () -> com.voidreclaimer.debug.HelmStandIn.faceDirection(helm,
                                                                                                        DoubleArgumentType.getDouble(ctx, "x"), DoubleArgumentType.getDouble(ctx, "y"),
                                                                                                        DoubleArgumentType.getDouble(ctx, "z")))))))))
                                                        .then(Commands.literal("facevelocity").executes(ctx -> helmScript(ctx, helm -> scriptCommand("faceVelocity",
                                                                () -> com.voidreclaimer.debug.HelmStandIn.faceVelocity(helm)))))
                                                        .then(Commands.literal("hold")
                                                                .executes(ctx -> helmScript(ctx, helm -> scriptCommand("holdPosition",
                                                                        () -> com.voidreclaimer.debug.HelmStandIn.holdPosition(helm, null))))
                                                                .then(Commands.argument("x", DoubleArgumentType.doubleArg())
                                                                        .then(Commands.argument("y", DoubleArgumentType.doubleArg())
                                                                                .then(Commands.argument("z", DoubleArgumentType.doubleArg())
                                                                                        .executes(ctx -> helmScript(ctx, helm -> scriptCommand("holdPosition",
                                                                                                () -> com.voidreclaimer.debug.HelmStandIn.holdPosition(helm, new net.minecraft.world.phys.Vec3(
                                                                                                        DoubleArgumentType.getDouble(ctx, "x"), DoubleArgumentType.getDouble(ctx, "y"),
                                                                                                        DoubleArgumentType.getDouble(ctx, "z"))))))))))
                                                        .then(Commands.literal("match").executes(ctx -> helmScript(ctx, helm -> scriptCommand("matchVelocity",
                                                                () -> com.voidreclaimer.debug.HelmStandIn.matchVelocity(helm)))))
                                                        .then(Commands.literal("dock").executes(ctx -> helmScript(ctx, helm -> scriptCommand("approachDock",
                                                                () -> com.voidreclaimer.debug.HelmStandIn.approachDock(helm)))))
                                                        .then(Commands.literal("clear").executes(ctx -> helmScript(ctx, helm -> com.voidreclaimer.debug.HelmStandIn.clearCommand(helm)
                                                                ? "The stand-in's command ended; it keeps the Helm, its axes and its holds."
                                                                : "The stand-in has no command to end."))))
                                                .then(Commands.literal("lose").executes(ctx -> helmScript(ctx, helm -> com.voidreclaimer.debug.HelmStandIn.lose(helm)
                                                        ? "The stand-in is cut off: the Helm finds it gone within a second and drops its input (read it with debug helm at)."
                                                        : "The stand-in is not this Helm's script, so there is nothing to lose.")))
                                                .then(Commands.literal("clear").executes(ctx -> helmScript(ctx, helm -> com.voidreclaimer.debug.HelmStandIn.clear(helm)
                                                        ? "The stand-in let go of the Helm."
                                                        : "The stand-in is not this Helm's script, so it has nothing to let go of.")))))
                                .then(Commands.argument("player", EntityArgument.player())
                                        .executes(ctx -> helm(ctx.getSource(), EntityArgument.getPlayer(ctx, "player")))))
                        .then(Commands.literal("propulsion")
                                .executes(ctx -> propulsion(ctx.getSource(), null, null))
                                .then(Commands.literal("forget")
                                        .executes(ctx -> propulsion(ctx.getSource(), null, -1))
                                        .then(Commands.argument("index", IntegerArgumentType.integer(0))
                                                .executes(ctx -> propulsion(ctx.getSource(), null, IntegerArgumentType.getInteger(ctx, "index")))))
                                .then(Commands.literal("at")
                                        .then(Commands.argument("pos", net.minecraft.commands.arguments.coordinates.BlockPosArgument.blockPos())
                                                .executes(ctx -> propulsion(ctx.getSource(),
                                                        net.minecraft.commands.arguments.coordinates.BlockPosArgument.getLoadedBlockPos(ctx, "pos"), null))
                                                .then(Commands.literal("forget")
                                                        .executes(ctx -> propulsion(ctx.getSource(),
                                                                net.minecraft.commands.arguments.coordinates.BlockPosArgument.getLoadedBlockPos(ctx, "pos"), -1))
                                                        .then(Commands.argument("index", IntegerArgumentType.integer(0))
                                                                .executes(ctx -> propulsion(ctx.getSource(),
                                                                        net.minecraft.commands.arguments.coordinates.BlockPosArgument.getLoadedBlockPos(ctx, "pos"),
                                                                        IntegerArgumentType.getInteger(ctx, "index"))))))))
                        .then(Commands.literal("landing")
                                .executes(ctx -> landing(ctx.getSource(), ctx.getSource().getPlayerOrException()))
                                .then(Commands.argument("player", EntityArgument.player())
                                        .executes(ctx -> landing(ctx.getSource(), EntityArgument.getPlayer(ctx, "player")))))
                        .then(Commands.literal("anchor")
                                .executes(ctx -> anchorLooked(ctx.getSource()))
                                .then(Commands.argument("pos", net.minecraft.commands.arguments.coordinates.BlockPosArgument.blockPos())
                                        .executes(ctx -> anchorAt(ctx.getSource(),
                                                net.minecraft.commands.arguments.coordinates.BlockPosArgument.getLoadedBlockPos(ctx, "pos")))))
                        .then(Commands.literal("tug")
                                .executes(ctx -> tugLooked(ctx.getSource()))
                                .then(Commands.argument("pos", net.minecraft.commands.arguments.coordinates.BlockPosArgument.blockPos())
                                        .executes(ctx -> tugAt(ctx.getSource(),
                                                net.minecraft.commands.arguments.coordinates.BlockPosArgument.getLoadedBlockPos(ctx, "pos")))))
                        .then(Commands.literal("tether")
                                .executes(ctx -> tetherReadout(ctx.getSource(), ctx.getSource().getPlayerOrException()))
                                .then(Commands.argument("player", EntityArgument.player())
                                        .executes(ctx -> tetherReadout(ctx.getSource(), EntityArgument.getPlayer(ctx, "player")))))
                        .then(Commands.literal("issued")
                                .executes(ctx -> issued(ctx.getSource(), ctx.getSource().getPlayerOrException()))
                                .then(Commands.argument("player", EntityArgument.player())
                                        .executes(ctx -> issued(ctx.getSource(), EntityArgument.getPlayer(ctx, "player")))))
                        .then(Commands.literal("flight")
                                .executes(ctx -> flightReport(ctx.getSource(), ctx.getSource().getPlayerOrException()))
                                .then(Commands.argument("player", EntityArgument.player())
                                        .executes(ctx -> flightReport(ctx.getSource(), EntityArgument.getPlayer(ctx, "player")))))
                        .then(Commands.literal("frame")
                                .executes(ctx -> frameReport(ctx.getSource(), ctx.getSource().getPlayerOrException()))
                                .then(Commands.argument("player", EntityArgument.player())
                                        .executes(ctx -> frameReport(ctx.getSource(), EntityArgument.getPlayer(ctx, "player")))))
                        .then(Commands.literal("speedcheck")
                                .executes(ctx -> speedCheck(ctx.getSource(), ctx.getSource().getPlayerOrException()))
                                .then(Commands.argument("player", EntityArgument.player())
                                        .executes(ctx -> speedCheck(ctx.getSource(), EntityArgument.getPlayer(ctx, "player")))))
                        .then(com.voidreclaimer.debug.PlaytestRecorder.node())
                        .then(com.voidreclaimer.debug.VesselReadout.node())
                        .then(com.voidreclaimer.debug.RedstoneLinksReadout.node())
                        .then(com.voidreclaimer.debug.LookAt.node())
                        .then(com.voidreclaimer.debug.ShipRemoveAsEdge.node())
                        .then(Commands.literal("gforce")
                                .executes(ctx -> gforce(ctx.getSource(), ctx.getSource().getEntityOrException()))
                                .then(Commands.literal("ship")
                                        .executes(ctx -> shipG(ctx.getSource())))
                                .then(Commands.argument("entity", EntityArgument.entity())
                                        .executes(ctx -> gforce(ctx.getSource(), EntityArgument.getEntity(ctx, "entity")))))
                        .then(Commands.literal("shield")
                                .executes(ctx -> shield(ctx.getSource(), null))
                                .then(Commands.literal("up").executes(ctx -> shield(ctx.getSource(), true)))
                                .then(Commands.literal("down").executes(ctx -> shield(ctx.getSource(), false))))
                        .then(Commands.literal("pylon").executes(ctx -> pylon(ctx.getSource())))
                        .then(Commands.literal("crates")
                                .executes(ctx -> crates(ctx.getSource()))
                                .then(Commands.literal("make")
                                        .executes(ctx -> makeCrate(ctx.getSource(), new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.IRON_INGOT), 1, null))
                                        .then(Commands.argument("item", net.minecraft.commands.arguments.item.ItemArgument.item(context))
                                                .executes(ctx -> makeCrate(ctx.getSource(), net.minecraft.commands.arguments.item.ItemArgument.getItem(ctx, "item").createItemStack(1, false), 1, null))
                                                .then(Commands.argument("stacks", IntegerArgumentType.integer(1, com.voidreclaimer.railgun.RailgunEnd.SLOTS))
                                                        .executes(ctx -> makeCrate(ctx.getSource(), net.minecraft.commands.arguments.item.ItemArgument.getItem(ctx, "item").createItemStack(1, false),
                                                                IntegerArgumentType.getInteger(ctx, "stacks"), null))
                                                        .then(Commands.argument("pos", net.minecraft.commands.arguments.coordinates.BlockPosArgument.blockPos())
                                                                .executes(ctx -> makeCrate(ctx.getSource(), net.minecraft.commands.arguments.item.ItemArgument.getItem(ctx, "item").createItemStack(1, false),
                                                                        IntegerArgumentType.getInteger(ctx, "stacks"), net.minecraft.commands.arguments.coordinates.BlockPosArgument.getLoadedBlockPos(ctx, "pos"))))))))
                        .then(Commands.literal("railguns")
                                .executes(ctx -> railguns(ctx.getSource()))
                                .then(Commands.literal("hurry").executes(ctx -> {
                                    com.voidreclaimer.railgun.RailgunFlights.hurry(ctx.getSource().getLevel());
                                    return railguns(ctx.getSource());
                                })))
                        .then(Commands.literal("probes")
                                .executes(ctx -> probes(ctx.getSource()))
                                .then(Commands.literal("hurry").executes(ctx -> {
                                    com.voidreclaimer.probe.ProbeFlights.hurry(ctx.getSource().getLevel());
                                    return probes(ctx.getSource());
                                })))
                        .then(Commands.literal("charge")
                                .executes(ctx -> charge(ctx.getSource(), com.voidreclaimer.debug.DebugCharge.RADIUS))
                                .then(Commands.argument("radius", IntegerArgumentType.integer(1, 64))
                                        .executes(ctx -> charge(ctx.getSource(), IntegerArgumentType.getInteger(ctx, "radius")))))
                        .then(Commands.literal("spires")
                                .executes(ctx -> {
                                    CommandSourceStack source = ctx.getSource();
                                    java.util.List<String> lines = com.voidreclaimer.debug.SpiresReadout.lines(
                                            com.voidreclaimer.terraform.Spires.of(source.getLevel()), source.getPosition());
                                    lines.forEach(line -> source.sendSuccess(() -> Component.literal(line), false));
                                    return com.voidreclaimer.terraform.Spires.of(source.getLevel()).spires().size();
                                })
                                .then(Commands.literal("claims").executes(ctx -> {
                                    CommandSourceStack source = ctx.getSource();
                                    com.voidreclaimer.terraform.SpireClaims claims = source.getLevel().getExistingDataOrNull(ModAttachments.SPIRE_CLAIMS);
                                    com.voidreclaimer.debug.SpiresReadout.claimLines(claims, com.voidreclaimer.terraform.Spires.of(source.getLevel()))
                                            .forEach(line -> source.sendSuccess(() -> Component.literal(line), false));
                                    return claims == null ? 0 : claims.claims().size();
                                })))
                        .then(Commands.literal("village")
                                .executes(ctx -> village(ctx.getSource(), "show"))
                                .then(Commands.literal("raise").executes(ctx -> village(ctx.getSource(), "raise")))
                                .then(Commands.literal("power").executes(ctx -> village(ctx.getSource(), "power")))
                                .then(Commands.literal("hurry").executes(ctx -> village(ctx.getSource(), "hurry")))
                                .then(Commands.literal("trust").then(Commands.argument("trust", IntegerArgumentType.integer(0, com.voidreclaimer.monolith.Trust.MOST))
                                        .executes(ctx -> village(ctx.getSource(), "trust " + IntegerArgumentType.getInteger(ctx, "trust"))))))
                        .then(Commands.literal("prospect")
                                .executes(ctx -> prospect(ctx.getSource(), ctx.getSource().getPlayerOrException()))
                                .then(Commands.argument("player", EntityArgument.player())
                                        .executes(ctx -> prospect(ctx.getSource(), EntityArgument.getPlayer(ctx, "player")))))
                        .then(Commands.literal("sit")
                                .executes(ctx -> sit(ctx.getSource(), ctx.getSource().getPlayerOrException()))
                                .then(Commands.literal("seat")
                                        .executes(ctx -> sitSeat(ctx.getSource(), ctx.getSource().getPlayerOrException())))
                                .then(Commands.literal("station")
                                        .executes(ctx -> sitStation(ctx.getSource(), ctx.getSource().getPlayerOrException()))
                                        .then(Commands.argument("player", EntityArgument.player())
                                                .executes(ctx -> sitStation(ctx.getSource(), EntityArgument.getPlayer(ctx, "player")))))
                                .then(Commands.argument("player", EntityArgument.player())
                                        .executes(ctx -> sit(ctx.getSource(), EntityArgument.getPlayer(ctx, "player")))))
                        .then(Commands.literal("controls")
                                .executes(ctx -> controls(ctx.getSource(), ctx.getSource().getPlayerOrException()))
                                .then(Commands.argument("player", EntityArgument.player())
                                        .executes(ctx -> controls(ctx.getSource(), EntityArgument.getPlayer(ctx, "player")))))
                        .then(Commands.literal("shipspeed")
                                .then(Commands.argument("x", DoubleArgumentType.doubleArg())
                                        .then(Commands.argument("y", DoubleArgumentType.doubleArg())
                                                .then(Commands.argument("z", DoubleArgumentType.doubleArg())
                                                        .executes(ctx -> shipSpeed(ctx.getSource(), new net.minecraft.world.phys.Vec3(DoubleArgumentType.getDouble(ctx, "x"),
                                                                DoubleArgumentType.getDouble(ctx, "y"), DoubleArgumentType.getDouble(ctx, "z"))))))))
                        .then(Commands.literal("artifact")
                                .then(Commands.argument("item", net.minecraft.commands.arguments.ResourceLocationArgument.id())
                                        .suggests((ctx, builder) -> SharedSuggestionProvider.suggestResource(com.voidreclaimer.relic.Artifacts.bases(Integer.MAX_VALUE).stream()
                                                .map(net.minecraft.core.registries.BuiltInRegistries.ITEM::getKey), builder))
                                        .then(Commands.argument("tier", IntegerArgumentType.integer(1, com.voidreclaimer.relic.ArtifactRolls.ANCIENT))
                                                .executes(ctx -> artifact(ctx.getSource(), net.minecraft.commands.arguments.ResourceLocationArgument.getId(ctx, "item"),
                                                        IntegerArgumentType.getInteger(ctx, "tier"), ""))
                                                .then(Commands.argument("traits", StringArgumentType.greedyString())
                                                        .suggests((ctx, builder) -> SharedSuggestionProvider.suggest(
                                                                com.voidreclaimer.relic.Artifacts.traits(ctx.getSource().registryAccess()).stream().map(entry -> entry.id().getPath()),
                                                                builder.createOffset(builder.getStart() + builder.getRemaining().lastIndexOf(' ') + 1)))
                                                        .executes(ctx -> artifact(ctx.getSource(), net.minecraft.commands.arguments.ResourceLocationArgument.getId(ctx, "item"),
                                                                IntegerArgumentType.getInteger(ctx, "tier"), StringArgumentType.getString(ctx, "traits")))))))
                        .then(Commands.literal("shiplevel")
                                .executes(ctx -> shipLevel(ctx.getSource())))
                        .then(Commands.literal("shipjump")
                                .then(Commands.literal("to")
                                        .then(Commands.argument("x", DoubleArgumentType.doubleArg())
                                                .then(Commands.argument("y", DoubleArgumentType.doubleArg())
                                                        .then(Commands.argument("z", DoubleArgumentType.doubleArg())
                                                                .executes(ctx -> shipJump(ctx.getSource(), new net.minecraft.world.phys.Vec3(DoubleArgumentType.getDouble(ctx, "x"),
                                                                        DoubleArgumentType.getDouble(ctx, "y"), DoubleArgumentType.getDouble(ctx, "z")), false))))))
                                .then(Commands.literal("by")
                                        .then(Commands.argument("x", DoubleArgumentType.doubleArg())
                                                .then(Commands.argument("y", DoubleArgumentType.doubleArg())
                                                        .then(Commands.argument("z", DoubleArgumentType.doubleArg())
                                                                .executes(ctx -> shipJump(ctx.getSource(), new net.minecraft.world.phys.Vec3(DoubleArgumentType.getDouble(ctx, "x"),
                                                                        DoubleArgumentType.getDouble(ctx, "y"), DoubleArgumentType.getDouble(ctx, "z")), true)))))))
                        .then(Commands.literal("jumpmark")
                                .then(Commands.argument("player", EntityArgument.player())
                                        .then(Commands.argument("name", StringArgumentType.greedyString())
                                                .executes(ctx -> jumpMark(ctx.getSource(), EntityArgument.getPlayer(ctx, "player"), StringArgumentType.getString(ctx, "name"))))))
                        .then(Commands.literal("jumpmarkat")
                                .then(Commands.argument("player", EntityArgument.player())
                                        .then(Commands.argument("pos", net.minecraft.commands.arguments.coordinates.Vec3Argument.vec3(false))
                                                .then(Commands.argument("name", StringArgumentType.greedyString())
                                                        .executes(ctx -> jumpMarkAt(ctx.getSource(), EntityArgument.getPlayer(ctx, "player"),
                                                                net.minecraft.commands.arguments.coordinates.Vec3Argument.getVec3(ctx, "pos"), null,
                                                                StringArgumentType.getString(ctx, "name")))))
                                        .then(Commands.literal("in")
                                                .then(Commands.argument("dimension", ResourceLocationArgument.id())
                                                        .then(Commands.argument("pos", net.minecraft.commands.arguments.coordinates.Vec3Argument.vec3(false))
                                                                .then(Commands.argument("name", StringArgumentType.greedyString())
                                                                        .executes(ctx -> jumpMarkAt(ctx.getSource(), EntityArgument.getPlayer(ctx, "player"),
                                                                                net.minecraft.commands.arguments.coordinates.Vec3Argument.getVec3(ctx, "pos"),
                                                                                ResourceLocationArgument.getId(ctx, "dimension"),
                                                                                StringArgumentType.getString(ctx, "name")))))))))
                        .then(Commands.literal("jumpunmark")
                                .then(Commands.argument("player", EntityArgument.player())
                                        .then(Commands.argument("name", StringArgumentType.greedyString())
                                                .executes(ctx -> jumpUnmark(ctx.getSource(), EntityArgument.getPlayer(ctx, "player"), StringArgumentType.getString(ctx, "name"))))))
                        .then(Commands.literal("jumpplaces")
                                .then(Commands.argument("player", EntityArgument.player())
                                        .executes(ctx -> jumpPlaces(ctx.getSource(), EntityArgument.getPlayer(ctx, "player")))
                                        .then(Commands.literal("clear")
                                                .executes(ctx -> jumpPlacesClear(ctx.getSource(), EntityArgument.getPlayer(ctx, "player"))))))
                        .then(Commands.literal("waypoints")
                                .executes(ctx -> com.voidreclaimer.debug.WaypointsReadout.command(ctx.getSource(), ctx.getSource().getPlayerOrException()))
                                .then(Commands.argument("player", EntityArgument.player())
                                        .executes(ctx -> com.voidreclaimer.debug.WaypointsReadout.command(ctx.getSource(), EntityArgument.getPlayer(ctx, "player")))
                                        .then(Commands.literal("add")
                                                .then(Commands.argument("name", StringArgumentType.greedyString())
                                                        .executes(ctx -> com.voidreclaimer.debug.WaypointsReadout.add(ctx.getSource(), EntityArgument.getPlayer(ctx, "player"),
                                                                StringArgumentType.getString(ctx, "name")))))
                                        .then(Commands.literal("remove")
                                                .then(Commands.argument("name", StringArgumentType.greedyString())
                                                        .executes(ctx -> com.voidreclaimer.debug.WaypointsReadout.remove(ctx.getSource(), EntityArgument.getPlayer(ctx, "player"),
                                                                StringArgumentType.getString(ctx, "name")))))))
                        .then(Commands.literal("jumpgo")
                                .then(Commands.argument("player", EntityArgument.player())
                                        .then(Commands.argument("place", StringArgumentType.greedyString())
                                                .executes(ctx -> jumpGo(ctx.getSource(), EntityArgument.getPlayer(ctx, "player"), StringArgumentType.getString(ctx, "place"))))))
                        .then(Commands.literal("jumpstop")
                                .then(Commands.argument("player", EntityArgument.player())
                                        .executes(ctx -> jumpStop(ctx.getSource(), EntityArgument.getPlayer(ctx, "player")))))
                        .then(Commands.literal("jumpcheck")
                                .then(Commands.argument("player", EntityArgument.player())
                                        .then(Commands.argument("place", StringArgumentType.greedyString())
                                                .executes(ctx -> jumpCheck(ctx.getSource(), EntityArgument.getPlayer(ctx, "player"), StringArgumentType.getString(ctx, "place"))))))
                        .then(Commands.literal("shipspin")
                                .then(Commands.argument("x", DoubleArgumentType.doubleArg())
                                        .then(Commands.argument("y", DoubleArgumentType.doubleArg())
                                                .then(Commands.argument("z", DoubleArgumentType.doubleArg())
                                                        .executes(ctx -> shipSpin(ctx.getSource(), new net.minecraft.world.phys.Vec3(DoubleArgumentType.getDouble(ctx, "x"),
                                                                DoubleArgumentType.getDouble(ctx, "y"), DoubleArgumentType.getDouble(ctx, "z"))))))))
                        .then(Commands.literal("hold")
                                .then(Commands.argument("targets", EntityArgument.entities())
                                        .executes(ctx -> hold(ctx.getSource(), EntityArgument.getEntities(ctx, "targets"), net.minecraft.core.Direction.UP, false))
                                        .then(Commands.literal("release")
                                                .executes(ctx -> hold(ctx.getSource(), EntityArgument.getEntities(ctx, "targets"), null, false)))
                                        .then(Commands.literal("park")
                                                .executes(ctx -> hold(ctx.getSource(), EntityArgument.getEntities(ctx, "targets"), net.minecraft.core.Direction.UP, true)))
                                        .then(Commands.argument("up", StringArgumentType.word())
                                                .suggests((ctx, builder) -> SharedSuggestionProvider.suggest(java.util.Arrays.stream(net.minecraft.core.Direction.values()).map(net.minecraft.core.Direction::getName), builder))
                                                .executes(ctx -> {
                                                    var up = net.minecraft.core.Direction.byName(StringArgumentType.getString(ctx, "up"));
                                                    if (up == null) {
                                                        ctx.getSource().sendFailure(Component.literal("Not a direction: up, down, north, south, east or west"));
                                                        return 0;
                                                    }
                                                    return hold(ctx.getSource(), EntityArgument.getEntities(ctx, "targets"), up, false);
                                                }))))
                        .then(Commands.literal("lifter")
                                .executes(ctx -> lifter(ctx.getSource(), ctx.getSource().getPlayerOrException()))
                                .then(Commands.argument("player", EntityArgument.player())
                                        .executes(ctx -> lifter(ctx.getSource(), EntityArgument.getPlayer(ctx, "player")))))
                        .then(Commands.literal("relief")
                                .executes(ctx -> relief(ctx.getSource(), ctx.getSource().getPlayerOrException()))
                                .then(Commands.argument("player", EntityArgument.player())
                                        .executes(ctx -> relief(ctx.getSource(), EntityArgument.getPlayer(ctx, "player")))))
                        .then(Commands.literal("portal")
                                .then(Commands.literal("why")
                                        .executes(ctx -> portalWhy(ctx.getSource(), ctx.getSource().getPlayerOrException()))
                                        .then(Commands.argument("player", EntityArgument.player())
                                                .executes(ctx -> portalWhy(ctx.getSource(), EntityArgument.getPlayer(ctx, "player")))))
                                .then(Commands.literal("crew")
                                        .executes(ctx -> portalCrew(ctx.getSource(), 1))
                                        .then(Commands.argument("count", IntegerArgumentType.integer(1, com.voidreclaimer.earth.PortalCrewRecord.KEPT))
                                                .executes(ctx -> portalCrew(ctx.getSource(), IntegerArgumentType.getInteger(ctx, "count")))))
                                .then(Commands.literal("landings").executes(ctx -> {
                                    var lines = com.voidreclaimer.earth.PortalLandings.lines(ctx.getSource().getServer());
                                    lines.forEach(line -> ctx.getSource().sendSuccess(() -> Component.literal(line), false));
                                    return lines.size();
                                }))
                                .then(Commands.literal("loads").executes(ctx -> {
                                    var entries = com.voidreclaimer.earth.PortalLoads.entries(ctx.getSource().getServer());
                                    com.voidreclaimer.debug.PortalLoadsReadout.lines(entries).forEach(line -> ctx.getSource().sendSuccess(() -> Component.literal(line), false));
                                    return entries.size();
                                }))
                                .then(Commands.literal("settlehold")
                                        .executes(ctx -> settleHold(ctx.getSource(), -1))
                                        .then(Commands.argument("ticks", IntegerArgumentType.integer(0, com.voidreclaimer.earth.SettleHold.MOST))
                                                .executes(ctx -> settleHold(ctx.getSource(), IntegerArgumentType.getInteger(ctx, "ticks"))))))
                        .then(Commands.literal("held")
                                .executes(ctx -> held(ctx.getSource(), java.util.List.of(ctx.getSource().getEntityOrException())))
                                .then(Commands.literal("letgo")
                                        .executes(ctx -> heldLetGo(ctx.getSource(), java.util.List.of(ctx.getSource().getEntityOrException())))
                                        .then(Commands.argument("targets", EntityArgument.entities())
                                                .executes(ctx -> heldLetGo(ctx.getSource(), EntityArgument.getEntities(ctx, "targets")))))
                                .then(Commands.literal("rests")
                                        .executes(ctx -> {
                                            java.util.List<String> lines = com.voidreclaimer.space.hold.HoldReadout.rests(ctx.getSource().getLevel());
                                            lines.forEach(line -> ctx.getSource().sendSuccess(() -> Component.literal(line), false));
                                            return lines.size() - 1;
                                        }))
                                .then(Commands.literal("waiting")
                                        .executes(ctx -> {
                                            com.voidreclaimer.space.hold.HoldReadout.waiting(ctx.getSource().getLevel())
                                                    .forEach(line -> ctx.getSource().sendSuccess(() -> Component.literal(line), false));
                                            return com.voidreclaimer.space.hold.Holds.waiting(ctx.getSource().getLevel()).size();
                                        }))
                                .then(Commands.literal("forget")
                                        .then(Commands.argument("targets", EntityArgument.entities())
                                                .executes(ctx -> {
                                                    int forgotten = 0;
                                                    for (var entity : EntityArgument.getEntities(ctx, "targets")) {
                                                        forgotten += com.voidreclaimer.space.hold.Holds.forgetWait(entity) ? 1 : 0;
                                                    }
                                                    int count = forgotten;
                                                    ctx.getSource().sendSuccess(() -> Component.literal(count + " waiting bodies let float free"), false);
                                                    return count;
                                                })))
                                .then(Commands.argument("targets", EntityArgument.entities())
                                        .executes(ctx -> held(ctx.getSource(), EntityArgument.getEntities(ctx, "targets")))))
                        .then(Commands.literal("rockwear")
                                .executes(ctx -> {
                                    var lines = com.voidreclaimer.space.NaturalFields.readout(ctx.getSource().getLevel(), ctx.getSource().getPosition());
                                    lines.forEach(line -> ctx.getSource().sendSuccess(() -> Component.literal(line), false));
                                    return lines.size() / 2;
                                }))
                        .then(Commands.literal("blockwear")
                                .executes(ctx -> com.voidreclaimer.debug.BlockWearDebug.looked(ctx.getSource())
                                        .map(pos -> com.voidreclaimer.debug.BlockWearDebug.show(ctx.getSource(), pos)).orElse(0))
                                .then(Commands.literal("set")
                                        .then(Commands.argument("stage", IntegerArgumentType.integer(0, 3))
                                                .executes(ctx -> com.voidreclaimer.debug.BlockWearDebug.looked(ctx.getSource())
                                                        .map(pos -> com.voidreclaimer.debug.BlockWearDebug.set(ctx.getSource(), pos,
                                                                IntegerArgumentType.getInteger(ctx, "stage"))).orElse(0))))
                                .then(Commands.literal("wear")
                                        .then(Commands.argument("stages", IntegerArgumentType.integer(1, 4))
                                                .executes(ctx -> com.voidreclaimer.debug.BlockWearDebug.looked(ctx.getSource())
                                                        .map(pos -> com.voidreclaimer.debug.BlockWearDebug.wear(ctx.getSource(), pos,
                                                                IntegerArgumentType.getInteger(ctx, "stages"))).orElse(0))))
                                .then(Commands.literal("hit")
                                        .then(Commands.argument("hardness", com.mojang.brigadier.arguments.DoubleArgumentType.doubleArg(0.0))
                                                .executes(ctx -> com.voidreclaimer.debug.BlockWearDebug.looked(ctx.getSource())
                                                        .map(pos -> com.voidreclaimer.debug.BlockWearDebug.hit(ctx.getSource(), pos,
                                                                com.mojang.brigadier.arguments.DoubleArgumentType.getDouble(ctx, "hardness"))).orElse(0))))
                                .then(Commands.literal("area")
                                        .then(Commands.argument("radius", IntegerArgumentType.integer(1, com.voidreclaimer.debug.BlockWearDebug.MOST_RADIUS))
                                                .then(Commands.argument("stage", IntegerArgumentType.integer(0, 3))
                                                        .executes(ctx -> com.voidreclaimer.debug.BlockWearDebug.looked(ctx.getSource())
                                                                .map(pos -> com.voidreclaimer.debug.BlockWearDebug.area(ctx.getSource(), pos,
                                                                        IntegerArgumentType.getInteger(ctx, "radius"), IntegerArgumentType.getInteger(ctx, "stage"),
                                                                        ctx.getSource().getLevel().getRandom())).orElse(0)))
                                                .then(Commands.literal("random")
                                                        .executes(ctx -> com.voidreclaimer.debug.BlockWearDebug.looked(ctx.getSource())
                                                                .map(pos -> com.voidreclaimer.debug.BlockWearDebug.area(ctx.getSource(), pos,
                                                                        IntegerArgumentType.getInteger(ctx, "radius"), com.voidreclaimer.debug.BlockWearDebug.RANDOM,
                                                                        ctx.getSource().getLevel().getRandom())).orElse(0)))))
                                .then(Commands.argument("pos", net.minecraft.commands.arguments.coordinates.BlockPosArgument.blockPos())
                                        .executes(ctx -> com.voidreclaimer.debug.BlockWearDebug.show(ctx.getSource(),
                                                net.minecraft.commands.arguments.coordinates.BlockPosArgument.getLoadedBlockPos(ctx, "pos")))
                                        .then(Commands.literal("set")
                                                .then(Commands.argument("stage", IntegerArgumentType.integer(0, 3))
                                                        .executes(ctx -> com.voidreclaimer.debug.BlockWearDebug.set(ctx.getSource(),
                                                                net.minecraft.commands.arguments.coordinates.BlockPosArgument.getLoadedBlockPos(ctx, "pos"),
                                                                IntegerArgumentType.getInteger(ctx, "stage")))))
                                        .then(Commands.literal("wear")
                                                .then(Commands.argument("stages", IntegerArgumentType.integer(1, 4))
                                                        .executes(ctx -> com.voidreclaimer.debug.BlockWearDebug.wear(ctx.getSource(),
                                                                net.minecraft.commands.arguments.coordinates.BlockPosArgument.getLoadedBlockPos(ctx, "pos"),
                                                                IntegerArgumentType.getInteger(ctx, "stages")))))
                                        .then(Commands.literal("hit")
                                                .then(Commands.argument("hardness", com.mojang.brigadier.arguments.DoubleArgumentType.doubleArg(0.0))
                                                        .executes(ctx -> com.voidreclaimer.debug.BlockWearDebug.hit(ctx.getSource(),
                                                                net.minecraft.commands.arguments.coordinates.BlockPosArgument.getLoadedBlockPos(ctx, "pos"),
                                                                com.mojang.brigadier.arguments.DoubleArgumentType.getDouble(ctx, "hardness")))))))
                        .then(Commands.literal("far")
                                .executes(ctx -> com.voidreclaimer.debug.FarScreenReadout.list(ctx.getSource()))
                                .then(Commands.literal("held").executes(ctx -> {
                                    CommandSourceStack source = ctx.getSource();
                                    java.util.List<com.voidreclaimer.debug.FarHeldReadout.Held> held = com.voidreclaimer.debug.FarHeldReadout.held(source.getLevel());
                                    com.voidreclaimer.debug.FarHeldReadout.lines(source.getLevel().dimension().location().toString(), held)
                                            .forEach(line -> source.sendSuccess(() -> Component.literal(line), false));
                                    return held.size();
                                }))
                                .then(Commands.argument("row", com.mojang.brigadier.arguments.IntegerArgumentType.integer(1))
                                        .executes(ctx -> com.voidreclaimer.debug.FarScreenReadout.open(ctx.getSource(),
                                                com.mojang.brigadier.arguments.IntegerArgumentType.getInteger(ctx, "row")))))
                        .then(Commands.literal("grid")
                                .executes(ctx -> gridReadout(ctx.getSource(), ctx.getSource().getPlayerOrException()))
                                .then(Commands.argument("player", EntityArgument.player())
                                        .executes(ctx -> gridReadout(ctx.getSource(), EntityArgument.getPlayer(ctx, "player")))))
                        .then(Commands.literal("ghosts")
                                .executes(ctx -> com.voidreclaimer.debug.BlockWearDebug.ghosts(ctx.getSource()))
                                .then(Commands.literal("clear")
                                        .executes(ctx -> com.voidreclaimer.debug.BlockWearDebug.clearGhosts(ctx.getSource()))))
                        .then(Commands.literal("spotfor")
                                .executes(ctx -> com.voidreclaimer.debug.BlockWearDebug.looked(ctx.getSource())
                                        .map(pos -> com.voidreclaimer.debug.SpotForReadout.show(ctx.getSource(), pos, java.util.Optional.empty())).orElse(0))
                                .then(Commands.argument("size", net.minecraft.commands.arguments.ResourceLocationArgument.id())
                                        .suggests((ctx, builder) -> net.minecraft.commands.SharedSuggestionProvider.suggestResource(ctx.getSource()
                                                .registryAccess().registryOrThrow(com.voidreclaimer.api.VoidReclaimerRegistries.SIZE_CLASS).keySet(), builder))
                                        .executes(ctx -> com.voidreclaimer.debug.BlockWearDebug.looked(ctx.getSource())
                                                .map(pos -> com.voidreclaimer.debug.SpotForReadout.show(ctx.getSource(), pos,
                                                        java.util.Optional.of(net.minecraft.commands.arguments.ResourceLocationArgument.getId(ctx, "size")))).orElse(0))
                                        .then(Commands.argument("pos", net.minecraft.commands.arguments.coordinates.BlockPosArgument.blockPos())
                                                .executes(ctx -> com.voidreclaimer.debug.SpotForReadout.show(ctx.getSource(),
                                                        net.minecraft.commands.arguments.coordinates.BlockPosArgument.getLoadedBlockPos(ctx, "pos"),
                                                        java.util.Optional.of(net.minecraft.commands.arguments.ResourceLocationArgument.getId(ctx, "size")))))))
                        .then(Commands.literal("blockid")
                                .executes(ctx -> com.voidreclaimer.debug.BlockWearDebug.looked(ctx.getSource())
                                        .map(pos -> com.voidreclaimer.debug.BlockIdReadout.show(ctx.getSource(), pos)).orElse(0))
                                .then(Commands.argument("pos", net.minecraft.commands.arguments.coordinates.BlockPosArgument.blockPos())
                                        .executes(ctx -> com.voidreclaimer.debug.BlockIdReadout.show(ctx.getSource(),
                                                net.minecraft.commands.arguments.coordinates.BlockPosArgument.getLoadedBlockPos(ctx, "pos")))))
                        .then(Commands.literal("drone")
                                .executes(ctx -> com.voidreclaimer.debug.DroneDebug.show(ctx.getSource())))
                        .then(Commands.literal("drones")
                                .executes(ctx -> com.voidreclaimer.debug.DronesReadout.show(ctx.getSource(), java.util.Optional.empty()))
                                .then(Commands.argument("player", EntityArgument.player())
                                        .executes(ctx -> com.voidreclaimer.debug.DronesReadout.show(ctx.getSource(),
                                                java.util.Optional.of(EntityArgument.getPlayer(ctx, "player"))))))
                        .then(Commands.literal("gravsync")
                                .executes(ctx -> gravsync(ctx.getSource(), ctx.getSource().getServer().getPlayerList().getPlayers()))
                                .then(Commands.argument("player", EntityArgument.player())
                                        .executes(ctx -> gravsync(ctx.getSource(), java.util.List.of(EntityArgument.getPlayer(ctx, "player"))))))
                        .then(Commands.literal("playercaches")
                                .executes(ctx -> playerCaches(ctx.getSource())))
                        .then(com.voidreclaimer.debug.LedgerDebug.node())
                        .then(com.voidreclaimer.debug.WalkReadout.node())
                        .then(Commands.literal("mass")
                                .executes(ctx -> {
                                    var lines = com.voidreclaimer.debug.MassReadout.lines(ctx.getSource().getLevel());
                                    lines.forEach(line -> ctx.getSource().sendSuccess(() -> Component.literal(line), false));
                                    return lines.size() - 1;
                                }))
                        .then(Commands.literal("spin")
                                .executes(ctx -> {
                                    var lines = com.voidreclaimer.debug.SpinReadout.lines(ctx.getSource().getLevel(), ctx.getSource().getPosition());
                                    lines.forEach(line -> ctx.getSource().sendSuccess(() -> Component.literal(line), false));
                                    return lines.size() - 1;
                                })
                                .then(Commands.argument("rate", DoubleArgumentType.doubleArg(-20, 20))
                                        .executes(ctx -> spin(ctx.getSource(), DoubleArgumentType.getDouble(ctx, "rate"), net.minecraft.core.Direction.Axis.Y))
                                        .then(Commands.literal("x").executes(ctx -> spin(ctx.getSource(), DoubleArgumentType.getDouble(ctx, "rate"), net.minecraft.core.Direction.Axis.X)))
                                        .then(Commands.literal("y").executes(ctx -> spin(ctx.getSource(), DoubleArgumentType.getDouble(ctx, "rate"), net.minecraft.core.Direction.Axis.Y)))
                                        .then(Commands.literal("z").executes(ctx -> spin(ctx.getSource(), DoubleArgumentType.getDouble(ctx, "rate"), net.minecraft.core.Direction.Axis.Z)))))
                        .then(Commands.literal("thrusters")
                                .then(Commands.literal("on").executes(ctx -> thrusters(ctx.getSource(), true)))
                                .then(Commands.literal("off").executes(ctx -> thrusters(ctx.getSource(), false))))
                        .then(Commands.literal("holdbodies")
                                .then(Commands.literal("on").executes(ctx -> holdBodies(ctx.getSource(), true)))
                                .then(Commands.literal("off").executes(ctx -> holdBodies(ctx.getSource(), false))))
                        .then(Commands.literal("still")
                                .executes(ctx -> com.voidreclaimer.debug.DebugStill.command(ctx.getSource(), ctx.getSource().getPlayerOrException(), null))
                                .then(Commands.literal("on").executes(ctx -> com.voidreclaimer.debug.DebugStill.command(ctx.getSource(), ctx.getSource().getPlayerOrException(), true)))
                                .then(Commands.literal("off").executes(ctx -> com.voidreclaimer.debug.DebugStill.command(ctx.getSource(), ctx.getSource().getPlayerOrException(), false))))
                        .then(Commands.literal("standin")
                                .then(Commands.literal("add").executes(ctx -> com.voidreclaimer.debug.StandIns.add(ctx.getSource(), ctx.getSource().getPlayerOrException())))
                                .then(Commands.literal("follow").executes(ctx -> com.voidreclaimer.debug.StandIns.follow(ctx.getSource(), ctx.getSource().getPlayerOrException(), true)))
                                .then(Commands.literal("stop").executes(ctx -> com.voidreclaimer.debug.StandIns.follow(ctx.getSource(), ctx.getSource().getPlayerOrException(), false)))
                                .then(Commands.literal("remove").executes(ctx -> com.voidreclaimer.debug.StandIns.remove(ctx.getSource(), ctx.getSource().getPlayerOrException()))))
                        .then(Commands.literal("lookups")
                                .executes(ctx -> com.voidreclaimer.debug.LookupTrap.command(ctx.getSource(), null))
                                .then(Commands.literal("on").executes(ctx -> com.voidreclaimer.debug.LookupTrap.command(ctx.getSource(), "on")))
                                .then(Commands.literal("off").executes(ctx -> com.voidreclaimer.debug.LookupTrap.command(ctx.getSource(), "off")))
                                .then(Commands.literal("clear").executes(ctx -> com.voidreclaimer.debug.LookupTrap.command(ctx.getSource(), "clear"))))
                        .then(Commands.literal("look")
                                .executes(ctx -> com.voidreclaimer.debug.DebugLook.report(ctx.getSource(), ctx.getSource().getPlayerOrException()))
                                .then(lookFaces(Commands.argument("pos", net.minecraft.commands.arguments.coordinates.Vec3Argument.vec3())
                                        .executes(ctx -> com.voidreclaimer.debug.DebugLook.command(ctx.getSource(), ctx.getSource().getPlayerOrException(),
                                                net.minecraft.commands.arguments.coordinates.Vec3Argument.getVec3(ctx, "pos"))))))
                        .then(Commands.literal("blocks")
                                .then(Commands.argument("from", net.minecraft.commands.arguments.coordinates.BlockPosArgument.blockPos())
                                        .then(Commands.argument("to", net.minecraft.commands.arguments.coordinates.BlockPosArgument.blockPos())
                                                .executes(ctx -> com.voidreclaimer.debug.BlocksReadout.command(ctx.getSource(),
                                                        net.minecraft.commands.arguments.coordinates.BlockPosArgument.getBlockPos(ctx, "from"),
                                                        net.minecraft.commands.arguments.coordinates.BlockPosArgument.getBlockPos(ctx, "to"))))))
                        .then(Commands.literal("datapack")
                                .executes(ctx -> datapack(ctx.getSource())))
                        .then(Commands.literal("randomtick")
                                .executes(ctx -> com.voidreclaimer.debug.RandomTickReadout.looked(ctx.getSource()))
                                .then(Commands.literal("watch")
                                        .executes(ctx -> com.voidreclaimer.debug.RandomTickWatch.looked(ctx.getSource(),
                                                com.voidreclaimer.debug.RandomTickWatch.DEFAULT_TICKS))
                                        .then(Commands.argument("ticks", IntegerArgumentType.integer(1, com.voidreclaimer.debug.RandomTickWatch.MAX_TICKS))
                                                .executes(ctx -> com.voidreclaimer.debug.RandomTickWatch.looked(ctx.getSource(),
                                                        IntegerArgumentType.getInteger(ctx, "ticks"))))
                                        .then(Commands.argument("pos", net.minecraft.commands.arguments.coordinates.BlockPosArgument.blockPos())
                                                .executes(ctx -> com.voidreclaimer.debug.RandomTickWatch.command(ctx.getSource(),
                                                        net.minecraft.commands.arguments.coordinates.BlockPosArgument.getBlockPos(ctx, "pos"),
                                                        com.voidreclaimer.debug.RandomTickWatch.DEFAULT_TICKS))
                                                .then(Commands.argument("ticks", IntegerArgumentType.integer(1, com.voidreclaimer.debug.RandomTickWatch.MAX_TICKS))
                                                        .executes(ctx -> com.voidreclaimer.debug.RandomTickWatch.command(ctx.getSource(),
                                                                net.minecraft.commands.arguments.coordinates.BlockPosArgument.getBlockPos(ctx, "pos"),
                                                                IntegerArgumentType.getInteger(ctx, "ticks"))))))
                                .then(Commands.argument("pos", net.minecraft.commands.arguments.coordinates.BlockPosArgument.blockPos())
                                        .executes(ctx -> com.voidreclaimer.debug.RandomTickReadout.command(ctx.getSource(),
                                                net.minecraft.commands.arguments.coordinates.BlockPosArgument.getBlockPos(ctx, "pos")))))
                        .then(Commands.literal("section")
                                .executes(ctx -> com.voidreclaimer.debug.SectionReadout.looked(ctx.getSource()))
                                .then(Commands.literal("watch")
                                        .executes(ctx -> com.voidreclaimer.debug.SectionWatch.looked(ctx.getSource(),
                                                com.voidreclaimer.debug.SectionWatch.DEFAULT_TICKS))
                                        .then(Commands.literal("stop")
                                                .executes(ctx -> com.voidreclaimer.debug.SectionWatch.stopCommand(ctx.getSource())))
                                        .then(Commands.argument("ticks", IntegerArgumentType.integer(1, com.voidreclaimer.debug.SectionWatch.MAX_TICKS))
                                                .executes(ctx -> com.voidreclaimer.debug.SectionWatch.looked(ctx.getSource(),
                                                        IntegerArgumentType.getInteger(ctx, "ticks"))))
                                        .then(Commands.argument("pos", net.minecraft.commands.arguments.coordinates.BlockPosArgument.blockPos())
                                                .executes(ctx -> com.voidreclaimer.debug.SectionWatch.command(ctx.getSource(),
                                                        net.minecraft.commands.arguments.coordinates.BlockPosArgument.getBlockPos(ctx, "pos"),
                                                        com.voidreclaimer.debug.SectionWatch.DEFAULT_TICKS))
                                                .then(Commands.argument("ticks", IntegerArgumentType.integer(1, com.voidreclaimer.debug.SectionWatch.MAX_TICKS))
                                                        .executes(ctx -> com.voidreclaimer.debug.SectionWatch.command(ctx.getSource(),
                                                                net.minecraft.commands.arguments.coordinates.BlockPosArgument.getBlockPos(ctx, "pos"),
                                                                IntegerArgumentType.getInteger(ctx, "ticks"))))))
                                .then(Commands.argument("pos", net.minecraft.commands.arguments.coordinates.BlockPosArgument.blockPos())
                                        .executes(ctx -> com.voidreclaimer.debug.SectionReadout.command(ctx.getSource(),
                                                net.minecraft.commands.arguments.coordinates.BlockPosArgument.getBlockPos(ctx, "pos")))))
                        .then(Commands.literal("readout")
                                .then(Commands.argument("pos", net.minecraft.commands.arguments.coordinates.BlockPosArgument.blockPos())
                                        .executes(ctx -> com.voidreclaimer.debug.ReadoutReadout.command(ctx.getSource(),
                                                net.minecraft.commands.arguments.coordinates.BlockPosArgument.getLoadedBlockPos(ctx, "pos")))))
                        .then(Commands.literal("pins")
                                .executes(ctx -> com.voidreclaimer.debug.PinsReadout.command(ctx.getSource(), ctx.getSource().getPlayerOrException()))
                                .then(Commands.argument("player", EntityArgument.player())
                                        .executes(ctx -> com.voidreclaimer.debug.PinsReadout.command(ctx.getSource(), EntityArgument.getPlayer(ctx, "player")))))
                        .then(Commands.literal("wallpins")
                                .executes(ctx -> com.voidreclaimer.debug.WallPinsReadout.command(ctx.getSource(), ctx.getSource().getPlayerOrException()))
                                .then(Commands.argument("player", EntityArgument.player())
                                        .executes(ctx -> com.voidreclaimer.debug.WallPinsReadout.command(ctx.getSource(), EntityArgument.getPlayer(ctx, "player")))))
                        .then(Commands.literal("control")
                                .executes(ctx -> com.voidreclaimer.debug.ControlReadout.looked(ctx.getSource()))
                                .then(Commands.argument("pos", net.minecraft.commands.arguments.coordinates.BlockPosArgument.blockPos())
                                        .executes(ctx -> com.voidreclaimer.debug.ControlReadout.command(ctx.getSource(),
                                                net.minecraft.commands.arguments.coordinates.BlockPosArgument.getBlockPos(ctx, "pos"))))
                                .then(Commands.literal("write")
                                        .then(Commands.argument("pos", net.minecraft.commands.arguments.coordinates.BlockPosArgument.blockPos())
                                                .then(Commands.argument("setting", net.minecraft.commands.arguments.ResourceLocationArgument.id())
                                                        .then(Commands.argument("value", com.mojang.brigadier.arguments.StringArgumentType.greedyString())
                                                                .executes(ctx -> com.voidreclaimer.debug.ControlWriteDebug.write(ctx.getSource(),
                                                                        ctx.getSource().getPlayerOrException(), net.minecraft.commands.arguments.coordinates.BlockPosArgument.getBlockPos(ctx, "pos"),
                                                                        net.minecraft.commands.arguments.ResourceLocationArgument.getId(ctx, "setting"), com.mojang.brigadier.arguments.StringArgumentType.getString(ctx, "value"))))))))
                        .then(Commands.literal("settings")
                                .then(Commands.literal("set")
                                        .then(Commands.argument("pos", net.minecraft.commands.arguments.coordinates.BlockPosArgument.blockPos())
                                                .then(Commands.argument("setting", net.minecraft.commands.arguments.ResourceLocationArgument.id())
                                                        .then(Commands.argument("value", com.mojang.brigadier.arguments.StringArgumentType.greedyString())
                                                                .executes(ctx -> com.voidreclaimer.debug.ControlWriteDebug.set(ctx.getSource(),
                                                                        net.minecraft.commands.arguments.coordinates.BlockPosArgument.getLoadedBlockPos(ctx, "pos"),
                                                                        net.minecraft.commands.arguments.ResourceLocationArgument.getId(ctx, "setting"), com.mojang.brigadier.arguments.StringArgumentType.getString(ctx, "value")))))))
                                .then(Commands.argument("pos", net.minecraft.commands.arguments.coordinates.BlockPosArgument.blockPos())
                                        .executes(ctx -> com.voidreclaimer.debug.SettingsReadout.command(ctx.getSource(),
                                                net.minecraft.commands.arguments.coordinates.BlockPosArgument.getLoadedBlockPos(ctx, "pos")))))
                        .then(Commands.literal("rockdust")
                                .then(Commands.literal("id")
                                        .then(Commands.argument("block", net.minecraft.commands.arguments.ResourceLocationArgument.id())
                                                .suggests((ctx, b) -> net.minecraft.commands.SharedSuggestionProvider.suggestResource(
                                                        net.minecraft.core.registries.BuiltInRegistries.BLOCK.keySet(), b))
                                                .executes(ctx -> com.voidreclaimer.debug.RockDustReadout.command(ctx.getSource(),
                                                        net.minecraft.commands.arguments.ResourceLocationArgument.getId(ctx, "block")))))
                                .then(Commands.argument("pos", net.minecraft.commands.arguments.coordinates.BlockPosArgument.blockPos())
                                        .executes(ctx -> com.voidreclaimer.debug.RockDustReadout.command(ctx.getSource(),
                                                net.minecraft.commands.arguments.coordinates.BlockPosArgument.getLoadedBlockPos(ctx, "pos")))))
                        .then(Commands.literal("air").executes(ctx -> com.voidreclaimer.debug.AirReadout.command(ctx.getSource())))
                        .then(Commands.literal("sunlight")
                                .then(Commands.argument("pos", net.minecraft.commands.arguments.coordinates.BlockPosArgument.blockPos())
                                        .executes(ctx -> com.voidreclaimer.debug.SunlightReadout.command(ctx.getSource(),
                                                net.minecraft.commands.arguments.coordinates.BlockPosArgument.getLoadedBlockPos(ctx, "pos")))))
                        .then(Commands.literal("name")
                                .then(Commands.argument("pos", net.minecraft.commands.arguments.coordinates.BlockPosArgument.blockPos())
                                        .executes(ctx -> com.voidreclaimer.debug.NameReadout.command(ctx.getSource(),
                                                net.minecraft.commands.arguments.coordinates.BlockPosArgument.getLoadedBlockPos(ctx, "pos")))))
                        .then(Commands.literal("unreadable")
                                .then(Commands.literal("hand")
                                        .executes(ctx -> com.voidreclaimer.debug.DebugUnreadable.hand(ctx.getSource(), ctx.getSource().getPlayerOrException())))
                                .then(Commands.literal("give")
                                        .then(Commands.literal("blueprint")
                                                .executes(ctx -> com.voidreclaimer.debug.UnreadableGive.blueprint(ctx.getSource(), ctx.getSource().getPlayerOrException())))
                                        .then(Commands.argument("block", ResourceLocationArgument.id())
                                                .suggests((ctx, builder) -> SharedSuggestionProvider.suggest(com.voidreclaimer.debug.UnreadableGive.keepingBlocks(), builder))
                                                .executes(ctx -> com.voidreclaimer.debug.UnreadableGive.block(ctx.getSource(), ctx.getSource().getPlayerOrException(),
                                                        ResourceLocationArgument.getId(ctx, "block"), null))
                                                .then(Commands.argument("key", StringArgumentType.word())
                                                        .suggests((ctx, builder) -> SharedSuggestionProvider.suggest(java.util.stream.Stream.concat(
                                                                net.minecraft.core.registries.BuiltInRegistries.BLOCK.getOptional(ResourceLocationArgument.getId(ctx, "block"))
                                                                        .map(com.voidreclaimer.debug.UnreadableGive::keysOf).orElse(java.util.List.of()).stream(),
                                                                java.util.stream.Stream.of(com.voidreclaimer.debug.UnreadableGive.OTHER_KEY)), builder))
                                                        .executes(ctx -> com.voidreclaimer.debug.UnreadableGive.block(ctx.getSource(), ctx.getSource().getPlayerOrException(),
                                                                ResourceLocationArgument.getId(ctx, "block"), StringArgumentType.getString(ctx, "key"))))))
                                .then(Commands.literal("plant")
                                        .then(Commands.argument("pos", net.minecraft.commands.arguments.coordinates.BlockPosArgument.blockPos())
                                                .executes(ctx -> plantUnreadable(ctx, false, null))
                                                .then(plantKind("id", false))
                                                .then(plantKind("component", true))))
                                .then(Commands.literal("effects")
                                        .then(Commands.argument("player", EntityArgument.player())
                                                .executes(ctx -> unreadEffects(ctx.getSource(), EntityArgument.getPlayer(ctx, "player")))))
                                .then(Commands.argument("pos", net.minecraft.commands.arguments.coordinates.BlockPosArgument.blockPos())
                                        .executes(ctx -> com.voidreclaimer.debug.DebugUnreadable.block(ctx.getSource(),
                                                net.minecraft.commands.arguments.coordinates.BlockPosArgument.getLoadedBlockPos(ctx, "pos")))))
                        .then(Commands.literal("ray")
                                .then(Commands.argument("pos", net.minecraft.commands.arguments.coordinates.BlockPosArgument.blockPos())
                                        .then(Commands.argument("dx", DoubleArgumentType.doubleArg())
                                                .then(Commands.argument("dy", DoubleArgumentType.doubleArg())
                                                        .then(Commands.argument("dz", DoubleArgumentType.doubleArg())
                                                                .executes(ctx -> com.voidreclaimer.debug.RayReadout.command(ctx.getSource(),
                                                                        net.minecraft.commands.arguments.coordinates.BlockPosArgument.getBlockPos(ctx, "pos"),
                                                                        DoubleArgumentType.getDouble(ctx, "dx"), DoubleArgumentType.getDouble(ctx, "dy"),
                                                                        DoubleArgumentType.getDouble(ctx, "dz"), null))
                                                                .then(Commands.argument("reach", DoubleArgumentType.doubleArg(0.001, 4096.0))
                                                                        .executes(ctx -> com.voidreclaimer.debug.RayReadout.command(ctx.getSource(),
                                                                                net.minecraft.commands.arguments.coordinates.BlockPosArgument.getBlockPos(ctx, "pos"),
                                                                                DoubleArgumentType.getDouble(ctx, "dx"), DoubleArgumentType.getDouble(ctx, "dy"),
                                                                                DoubleArgumentType.getDouble(ctx, "dz"), DoubleArgumentType.getDouble(ctx, "reach")))))))))
                        .then(Commands.literal("use")
                                .then(useFace(Commands.argument("pos", net.minecraft.commands.arguments.coordinates.BlockPosArgument.blockPos()), null)))
                        .then(Commands.literal("faces")
                                .then(Commands.argument("pos", net.minecraft.commands.arguments.coordinates.BlockPosArgument.blockPos())
                                        .executes(ctx -> com.voidreclaimer.debug.DebugUse.faces(ctx.getSource(), ctx.getSource().getPlayerOrException(),
                                                net.minecraft.commands.arguments.coordinates.BlockPosArgument.getLoadedBlockPos(ctx, "pos")))))
                        .then(Commands.literal("screen")
                                .executes(ctx -> com.voidreclaimer.debug.DebugMenus.command(ctx.getSource(), ctx.getSource().getPlayerOrException(), null, null))
                                .then(Commands.literal("clear")
                                        .executes(ctx -> com.voidreclaimer.debug.DebugMenus.clear(ctx.getSource(), ctx.getSource().getPlayerOrException())))
                                .then(Commands.argument("name", StringArgumentType.word())
                                        .suggests((ctx, builder) -> SharedSuggestionProvider.suggest(com.voidreclaimer.debug.DebugMenus.names(), builder))
                                        .executes(ctx -> com.voidreclaimer.debug.DebugMenus.command(ctx.getSource(), ctx.getSource().getPlayerOrException(),
                                                StringArgumentType.getString(ctx, "name"), null))
                                        .then(Commands.argument("pos", net.minecraft.commands.arguments.coordinates.BlockPosArgument.blockPos())
                                                .executes(ctx -> com.voidreclaimer.debug.DebugMenus.command(ctx.getSource(), ctx.getSource().getPlayerOrException(),
                                                        StringArgumentType.getString(ctx, "name"),
                                                        net.minecraft.commands.arguments.coordinates.BlockPosArgument.getLoadedBlockPos(ctx, "pos"))))))
                        .then(Commands.literal("shipcost")
                                .executes(ctx -> shipCost(ctx.getSource())))
                        .then(Commands.literal("slowticks")
                                .executes(ctx -> com.voidreclaimer.debug.SlowTicks.start(ctx.getSource(), com.voidreclaimer.debug.SlowTicks.DEFAULT_MS,
                                        com.voidreclaimer.debug.SlowTicks.DEFAULT_SECONDS))
                                .then(Commands.literal("stop")
                                        .executes(ctx -> com.voidreclaimer.debug.SlowTicks.stop(ctx.getSource())))
                                .then(Commands.argument("ms", IntegerArgumentType.integer(1, 10_000))
                                        .executes(ctx -> com.voidreclaimer.debug.SlowTicks.start(ctx.getSource(), IntegerArgumentType.getInteger(ctx, "ms"),
                                                com.voidreclaimer.debug.SlowTicks.DEFAULT_SECONDS))
                                        .then(Commands.argument("seconds", IntegerArgumentType.integer(1, com.voidreclaimer.debug.SlowTicks.MAX_SECONDS))
                                                .executes(ctx -> com.voidreclaimer.debug.SlowTicks.start(ctx.getSource(), IntegerArgumentType.getInteger(ctx, "ms"),
                                                        IntegerArgumentType.getInteger(ctx, "seconds"))))))
                        .then(Commands.literal("shipwrites")
                                .executes(ctx -> {
                                    com.voidreclaimer.link.ShipWrites.lines(ctx.getSource().getServer()).forEach(line -> ctx.getSource().sendSuccess(() -> Component.literal(line), false));
                                    return 1;
                                }))
                        .then(Commands.literal("tickcost")
                                .executes(ctx -> tickCost(ctx.getSource(), com.voidreclaimer.debug.TickCost.DEFAULT_TICKS))
                                .then(Commands.argument("ticks", IntegerArgumentType.integer(1, com.voidreclaimer.debug.TickCost.MAX_TICKS))
                                        .executes(ctx -> tickCost(ctx.getSource(), IntegerArgumentType.getInteger(ctx, "ticks")))))
                        .then(Commands.literal("syncs")
                                .executes(ctx -> syncCount(ctx.getSource(), com.voidreclaimer.debug.SyncCount.DEFAULT_SECONDS))
                                .then(Commands.argument("seconds", IntegerArgumentType.integer(1, com.voidreclaimer.debug.SyncCount.MAX_SECONDS))
                                        .executes(ctx -> syncCount(ctx.getSource(), IntegerArgumentType.getInteger(ctx, "seconds")))))
                        .then(Commands.literal("drift")
                                .executes(ctx -> com.voidreclaimer.debug.DriftDebug.list(ctx.getSource()))
                                .then(Commands.literal("why")
                                        .executes(ctx -> com.voidreclaimer.debug.DriftDebug.why(ctx.getSource())))
                                .then(Commands.literal("lift")
                                        .executes(ctx -> com.voidreclaimer.debug.DriftDebug.lift(ctx.getSource(), 1))
                                        .then(Commands.argument("count", com.mojang.brigadier.arguments.IntegerArgumentType.integer(1, 64))
                                                .executes(ctx -> com.voidreclaimer.debug.DriftDebug.lift(ctx.getSource(),
                                                        com.mojang.brigadier.arguments.IntegerArgumentType.getInteger(ctx, "count"))))))
                        .then(Commands.literal("blackhole")
                                .executes(ctx -> com.voidreclaimer.debug.BlackHoleDebug.show(ctx.getSource()))
                                .then(Commands.literal("list")
                                        .then(Commands.argument("range", com.mojang.brigadier.arguments.IntegerArgumentType.integer(1, 1_000_000))
                                                .executes(ctx -> com.voidreclaimer.debug.BlackHoleDebug.list(ctx.getSource(),
                                                        com.mojang.brigadier.arguments.IntegerArgumentType.getInteger(ctx, "range")))))
                                .then(Commands.literal("goto")
                                        .executes(ctx -> com.voidreclaimer.debug.BlackHoleDebug.go(ctx.getSource(), ctx.getSource().getPlayerOrException())))
                                .then(Commands.literal("find").executes(ctx -> com.voidreclaimer.debug.BlackHoleDebug.find(ctx.getSource())))
                                .then(Commands.literal("forget").executes(ctx -> com.voidreclaimer.debug.BlackHoleDebug.forget(ctx.getSource())))
                                .then(Commands.literal("mass")
                                        .then(Commands.argument("mass", DoubleArgumentType.doubleArg(0.1, 10.0))
                                                .executes(ctx -> com.voidreclaimer.debug.BlackHoleDebug.mass(ctx.getSource(), DoubleArgumentType.getDouble(ctx, "mass"))))))
                        .then(Commands.literal("attractor")
                                .executes(ctx -> com.voidreclaimer.debug.DebugAttractor.show(ctx.getSource()))
                                .then(Commands.literal("here")
                                        .then(Commands.argument("edge", DoubleArgumentType.doubleArg(1, 64))
                                                .executes(ctx -> com.voidreclaimer.debug.DebugAttractor.here(ctx.getSource(), DoubleArgumentType.getDouble(ctx, "edge")))))
                                .then(Commands.literal("clear").executes(ctx -> com.voidreclaimer.debug.DebugAttractor.clear(ctx.getSource()))))
                        // Every vessel in the register, read only (ship/identity).
                        .then(Commands.literal("vessels").executes(ctx -> {
                            com.voidreclaimer.debug.VesselsReadout.lines(ctx.getSource().getServer())
                                    .forEach(line -> ctx.getSource().sendSuccess(() -> Component.literal(line), false));
                            return 1;
                        }))
                        .then(Commands.literal("stations").executes(ctx -> {
                            com.voidreclaimer.debug.StationsReadout.lines(ctx.getSource().getLevel(), ctx.getSource().getPosition())
                                    .forEach(line -> ctx.getSource().sendSuccess(() -> Component.literal(line), false));
                            return 1;
                        }))
                        // What this mod keeps loaded here and who still owns each hold, read only (n1221f-idea-debug-tickets).
                        .then(Commands.literal("tickets").executes(ctx -> {
                            com.voidreclaimer.debug.TicketsReadout.lines(ctx.getSource().getLevel())
                                    .forEach(line -> ctx.getSource().sendSuccess(() -> Component.literal(line), false));
                            return 1;
                        }))
                        // Every Repair Bay loaded in this level, nearest first, read only (crash plan PR 7): its box, formed or the gap, the vessels inside, held or not.
                        .then(Commands.literal("bay").executes(ctx -> {
                            com.voidreclaimer.debug.BaysReadout.lines(ctx.getSource().getLevel(), ctx.getSource().getPosition())
                                    .forEach(line -> ctx.getSource().sendSuccess(() -> Component.literal(line), false));
                            return 1;
                        })
                                // A bay's box built round the nearest vessel, so a hold is checked in one command (n1218k-idea-bay-test-box; builds blocks).
                                .then(Commands.literal("hold")
                                        .executes(ctx -> bayHold(ctx.getSource(), com.voidreclaimer.debug.BayTestBox.MARGIN))
                                        .then(Commands.argument("margin", IntegerArgumentType.integer(1, 32))
                                                .executes(ctx -> bayHold(ctx.getSource(), IntegerArgumentType.getInteger(ctx, "margin")))))
                                // What a bay's hold would make of a vessel's saved copy now (n1218k-idea-bay-diff; read only).
                                .then(Commands.literal("diff")
                                        .executes(ctx -> bayDiff(ctx.getSource(), null))
                                        .then(Commands.argument("ship", StringArgumentType.greedyString())
                                                .suggests((ctx, builder) -> SharedSuggestionProvider.suggest(
                                                        sweepShips(ctx.getSource().getLevel()).map(com.voidreclaimer.ship.motion.ShipSweeper::name), builder))
                                                .executes(ctx -> bayDiff(ctx.getSource(), StringArgumentType.getString(ctx, "ship")))))
                                // Which block data a vessel's copy keeps and whether each would load (the copy-saved review's idea; read only).
                                .then(Commands.literal("datacheck")
                                        .executes(ctx -> bayDataCheck(ctx.getSource(), null))
                                        .then(Commands.argument("ship", StringArgumentType.greedyString())
                                                .suggests((ctx, builder) -> SharedSuggestionProvider.suggest(
                                                        sweepShips(ctx.getSource().getLevel()).map(com.voidreclaimer.ship.motion.ShipSweeper::name), builder))
                                                .executes(ctx -> bayDataCheck(ctx.getSource(), StringArgumentType.getString(ctx, "ship")))))
                                // Everything the rest of the nearest holding bay's work wants against what is to hand (standing yes; read only).
                                .then(Commands.literal("bill").executes(ctx -> bayBill(ctx.getSource()))))
                        .then(Commands.literal("clamp").executes(ctx -> {
                            com.voidreclaimer.debug.ClampsReadout.lines(ctx.getSource().getLevel(), ctx.getSource().getPosition())
                                    .forEach(line -> ctx.getSource().sendSuccess(() -> Component.literal(line), false));
                            return 1;
                        }))
                        // Every Matter Extractor loaded in this level, nearest first, read only (black holes Phase 6): power, reading, output, dust.
                        .then(Commands.literal("extractor").executes(ctx -> {
                            com.voidreclaimer.debug.ExtractorsReadout.lines(ctx.getSource().getLevel(), ctx.getSource().getPosition(), 20)
                                    .forEach(line -> ctx.getSource().sendSuccess(() -> Component.literal(line), false));
                            return 1;
                        }))
                        .then(Commands.literal("dock")
                                .executes(ctx -> com.voidreclaimer.debug.DockDebug.approach(ctx.getSource(), ctx.getSource().getPlayerOrException()))
                                .then(Commands.literal("on").executes(ctx -> com.voidreclaimer.debug.DockDebug.take(ctx.getSource(), true)))
                                .then(Commands.literal("off").executes(ctx -> com.voidreclaimer.debug.DockDebug.take(ctx.getSource(), false))))
                        // The launch scene's capped burn into orbit, armed on any vessel (the owner's Build it, n1210u-idea-debug-burn).
                        .then(Commands.literal("burn")
                                .executes(ctx -> com.voidreclaimer.debug.DebugBurn.start(ctx.getSource(), null))
                                .then(Commands.literal("off").executes(ctx -> com.voidreclaimer.debug.DebugBurn.off(ctx.getSource())))
                                .then(Commands.argument("ship", com.mojang.brigadier.arguments.StringArgumentType.greedyString())
                                        .executes(ctx -> com.voidreclaimer.debug.DebugBurn.start(ctx.getSource(),
                                                com.mojang.brigadier.arguments.StringArgumentType.getString(ctx, "ship")))))
                        .then(Commands.literal("orbit").executes(ctx -> {
                            com.voidreclaimer.debug.OrbitReadout.lines(ctx.getSource().getLevel(), ctx.getSource().getPosition()).forEach(line -> ctx.getSource().sendSuccess(() -> Component.literal(line), false));
                            return 1;
                        })
                                .then(Commands.literal("catchup").then(Commands.argument("seconds", com.mojang.brigadier.arguments.DoubleArgumentType.doubleArg(0, 86_400))
                                        .executes(ctx -> {
                                            com.voidreclaimer.debug.OrbitReadout.catchUp(ctx.getSource().getLevel(), ctx.getSource().getPosition(),
                                                    com.mojang.brigadier.arguments.DoubleArgumentType.getDouble(ctx, "seconds"))
                                                    .forEach(line -> ctx.getSource().sendSuccess(() -> Component.literal(line), false));
                                            return 1;
                                        })))
                                // Every orbit watch of the level, read only (n1129i-debug-orbit-watches).
                                .then(Commands.literal("watches").executes(ctx -> {
                                    com.voidreclaimer.debug.OrbitReadout.watches(ctx.getSource().getLevel(), 40)
                                            .forEach(line -> ctx.getSource().sendSuccess(() -> Component.literal(line), false));
                                    return 1;
                                })))
                        // Every remembered row of speeds in this level, read only (n1129k-debug-speeds): evictable, pinned or kept for good.
                        .then(Commands.literal("speeds").executes(ctx -> {
                            com.voidreclaimer.ship.motion.ShipResume.speedsReadout(ctx.getSource().getLevel(), 40)
                                    .forEach(line -> ctx.getSource().sendSuccess(() -> Component.literal(line), false));
                            return 1;
                        }))
                        .then(Commands.literal("sweep")
                                .executes(ctx -> sweep(ctx.getSource(), null))
                                // At most this many passes a step, 0 for the usual: fewer forces the hold when they run out, to see it work.
                                .then(Commands.literal("passes")
                                        .then(Commands.argument("count", com.mojang.brigadier.arguments.IntegerArgumentType.integer(0, 32))
                                                .executes(ctx -> {
                                                    com.voidreclaimer.ship.motion.ShipSweeper.setPasses(com.mojang.brigadier.arguments.IntegerArgumentType.getInteger(ctx, "count"));
                                                    int now = com.voidreclaimer.ship.motion.ShipSweeper.passes();
                                                    ctx.getSource().sendSuccess(() -> Component.literal("The sweep of fast ships makes at most " + now
                                                            + " passes a step" + (now == 8 ? " (the usual)" : ": past that, the ships still changing are held where they are for the step")), true);
                                                    return now;
                                                })))
                                .then(Commands.argument("ship", StringArgumentType.greedyString())
                                        .suggests((ctx, builder) -> SharedSuggestionProvider.suggest(
                                                sweepShips(ctx.getSource().getLevel()).map(com.voidreclaimer.ship.motion.ShipSweeper::name), builder))
                                        .executes(ctx -> sweep(ctx.getSource(), StringArgumentType.getString(ctx, "ship")))))
                        // Errors the crash code threw and the trip-wire caught (n1218k-idea-crash-tripwire; read only, but "clear" forgets them).
                        .then(Commands.literal("crasherrors")
                                .executes(ctx -> {
                                    com.voidreclaimer.ship.CrashTripwire.lines().forEach(line -> ctx.getSource().sendSuccess(() -> Component.literal(line), false));
                                    return com.voidreclaimer.ship.CrashTripwire.trips().size();
                                })
                                .then(Commands.literal("clear")
                                        .executes(ctx -> {
                                            int had = com.voidreclaimer.ship.CrashTripwire.trips().size();
                                            com.voidreclaimer.ship.CrashTripwire.clear();
                                            ctx.getSource().sendSuccess(() -> Component.literal("Forgot the crash code's errors at " + had + " place" + (had == 1 ? "" : "s")
                                                    + "; the next one is told to the operators again."), false);
                                            return had;
                                        })))
                        // The crash check's last ticks: what changed, what the hull blocks met, what broke.
                        .then(Commands.literal("crash")
                                .executes(ctx -> crash(ctx.getSource(), null))
                                .then(Commands.argument("ship", StringArgumentType.greedyString())
                                        .suggests((ctx, builder) -> SharedSuggestionProvider.suggest(
                                                sweepShips(ctx.getSource().getLevel()).map(com.voidreclaimer.ship.motion.ShipSweeper::name), builder))
                                        .executes(ctx -> crash(ctx.getSource(), StringArgumentType.getString(ctx, "ship")))))
                        // A power block's neighbour energy cache: built or not, its next rebuild, each side's handle (row n1202a-energy-cache-readout; read only).
                        .then(Commands.literal("energycache")
                                .then(Commands.argument("pos", net.minecraft.commands.arguments.coordinates.BlockPosArgument.blockPos())
                                        .executes(ctx -> {
                                            java.util.List<String> lines = com.voidreclaimer.debug.EnergyCacheReadout.lines(ctx.getSource().getLevel(),
                                                    net.minecraft.commands.arguments.coordinates.BlockPosArgument.getBlockPos(ctx, "pos"));
                                            lines.forEach(line -> ctx.getSource().sendSuccess(() -> Component.literal(line), false));
                                            return lines.size();
                                        })))
                        // The loose items loaded here by where each stands in its sleep (item sleep's census; read only).
                        .then(Commands.literal("itemsleep")
                                .executes(ctx -> {
                                    java.util.List<String> lines = com.voidreclaimer.debug.ItemSleepReadout.lines(ctx.getSource().getLevel());
                                    for (String line : lines) {
                                        ctx.getSource().sendSuccess(() -> Component.literal(line), false);
                                    }
                                    return lines.size();
                                }))
                        // Every entity standing in a vessel's plot, which no box search reaches (row n1128o-debug-plot-entities; read only).
                        .then(Commands.literal("plot")
                                .then(Commands.literal("entities")
                                        .executes(ctx -> plotEntities(ctx.getSource(), null))
                                        .then(Commands.argument("ship", StringArgumentType.greedyString())
                                                .suggests((ctx, builder) -> SharedSuggestionProvider.suggest(
                                                        sweepShips(ctx.getSource().getLevel()).map(com.voidreclaimer.ship.motion.ShipSweeper::name), builder))
                                                .executes(ctx -> plotEntities(ctx.getSource(), StringArgumentType.getString(ctx, "ship")))))
                                // Each chunk of the vessel's block box: a Sable holder or none, loaded or not (n1218k-idea-plot-chunks; read only).
                                .then(Commands.literal("chunks")
                                        .executes(ctx -> plotChunks(ctx.getSource(), null))
                                        .then(Commands.argument("ship", StringArgumentType.greedyString())
                                                .suggests((ctx, builder) -> SharedSuggestionProvider.suggest(
                                                        sweepShips(ctx.getSource().getLevel()).map(com.voidreclaimer.ship.motion.ShipSweeper::name), builder))
                                                .executes(ctx -> plotChunks(ctx.getSource(), StringArgumentType.getString(ctx, "ship"))))))
                        // A test spot's blocks, vessels and players saved to the world's folder and put back (plan n1207a-physics-tools; dev runs only).
                        .then(Commands.literal("snapshot")
                                .then(Commands.literal("save")
                                        .then(Commands.argument("name", StringArgumentType.word())
                                                .executes(ctx -> snapshotSave(ctx.getSource(), StringArgumentType.getString(ctx, "name"), com.voidreclaimer.debug.WorldSnapshot.DEFAULT_RADIUS))
                                                .then(Commands.argument("radius", com.mojang.brigadier.arguments.IntegerArgumentType.integer(1, com.voidreclaimer.debug.WorldSnapshot.MOST_RADIUS))
                                                        .executes(ctx -> snapshotSave(ctx.getSource(), StringArgumentType.getString(ctx, "name"),
                                                                com.mojang.brigadier.arguments.IntegerArgumentType.getInteger(ctx, "radius"))))))
                                .then(Commands.literal("restore")
                                        .then(Commands.argument("name", StringArgumentType.word())
                                                .suggests((ctx, builder) -> SharedSuggestionProvider.suggest(com.voidreclaimer.debug.WorldSnapshot.names(ctx.getSource().getServer()), builder))
                                                .executes(ctx -> snapshotRestore(ctx.getSource(), StringArgumentType.getString(ctx, "name"))))))
                        // A named hypothesis run from a snapshot, watched and reported in numbers (plan n1207a-physics-tools; dev runs only).
                        .then(Commands.literal("experiment")
                                // A starter file naming the snapshot's vessels and players (n1209m-idea-experiment-template).
                                .then(Commands.literal("new")
                                        .then(Commands.argument("name", StringArgumentType.word())
                                                .then(Commands.argument("snapshot", StringArgumentType.word())
                                                        .suggests((ctx, builder) -> SharedSuggestionProvider.suggest(com.voidreclaimer.debug.WorldSnapshot.names(ctx.getSource().getServer()), builder))
                                                        .executes(ctx -> experimentNew(ctx.getSource(), StringArgumentType.getString(ctx, "name"),
                                                                StringArgumentType.getString(ctx, "snapshot"))))))
                                .then(Commands.argument("name", StringArgumentType.word())
                                        .suggests((ctx, builder) -> SharedSuggestionProvider.suggest(com.voidreclaimer.debug.ExperimentRun.names(ctx.getSource().getServer()), builder))
                                        .executes(ctx -> experiment(ctx.getSource(), StringArgumentType.getString(ctx, "name")))))
                        .then(Commands.literal("chunks")
                                .executes(ctx -> chunks(ctx.getSource(), new net.minecraft.world.level.ChunkPos(net.minecraft.core.BlockPos.containing(ctx.getSource().getPosition()))))
                                .then(Commands.argument("where", net.minecraft.commands.arguments.coordinates.ColumnPosArgument.columnPos())
                                        .executes(ctx -> chunks(ctx.getSource(), net.minecraft.commands.arguments.coordinates.ColumnPosArgument.getColumnPos(ctx, "where").toChunkPos())))))
                .then(Commands.literal("tether")
                        .then(Commands.literal("who")
                                .then(Commands.argument("pos", net.minecraft.commands.arguments.coordinates.BlockPosArgument.blockPos())
                                        .executes(ctx -> tetherWho(ctx.getSource(),
                                                net.minecraft.commands.arguments.coordinates.BlockPosArgument.getBlockPos(ctx, "pos"))))))
                .then(Commands.literal("link")
                        .then(Commands.literal("census")
                                .then(Commands.argument("player", EntityArgument.player())
                                        .executes(ctx -> census(ctx.getSource(), EntityArgument.getPlayer(ctx, "player")))))
                        .then(Commands.literal("outboxes")
                                .then(Commands.argument("player", EntityArgument.player())
                                        .executes(ctx -> outboxes(ctx.getSource(), EntityArgument.getPlayer(ctx, "player")))))
                        .then(Commands.literal("docks")
                                .then(Commands.argument("player", EntityArgument.player())
                                        .executes(ctx -> linkDocks(ctx.getSource(), EntityArgument.getPlayer(ctx, "player")))))
                        .then(Commands.literal("dockgate")
                                .then(Commands.argument("player", EntityArgument.player())
                                        .executes(ctx -> linkDockGate(ctx.getSource(), EntityArgument.getPlayer(ctx, "player")))))
                        .then(Commands.literal("drone")
                                .then(Commands.argument("player", EntityArgument.player())
                                        .executes(ctx -> linkDrone(ctx.getSource(), EntityArgument.getPlayer(ctx, "player")))))
                        .then(Commands.literal("spawn")
                                .then(Commands.argument("body", com.mojang.brigadier.arguments.StringArgumentType.word())
                                        .suggests((ctx, builder) -> net.minecraft.commands.SharedSuggestionProvider.suggest(
                                                com.voidreclaimer.debug.BodyNames.all().keySet(), builder))
                                        .executes(ctx -> spawnShell(ctx.getSource(), com.mojang.brigadier.arguments.StringArgumentType.getString(ctx, "body"), false))
                                        .then(Commands.literal("full")
                                                .executes(ctx -> spawnShell(ctx.getSource(), com.mojang.brigadier.arguments.StringArgumentType.getString(ctx, "body"), true)))))
                        .then(Commands.literal("status")
                                .then(Commands.argument("player", EntityArgument.player())
                                        .executes(ctx -> linkStatus(ctx.getSource(), EntityArgument.getPlayer(ctx, "player")))))
                        .then(Commands.literal("shells")
                                .then(Commands.argument("player", EntityArgument.player())
                                        .executes(ctx -> linkShells(ctx.getSource(), EntityArgument.getPlayer(ctx, "player")))))
                        .then(Commands.literal("reach")
                                .then(Commands.argument("player", EntityArgument.player())
                                        .then(Commands.argument("shell", net.minecraft.commands.arguments.UuidArgument.uuid())
                                                .executes(ctx -> linkReach(ctx.getSource(), EntityArgument.getPlayer(ctx, "player"),
                                                        net.minecraft.commands.arguments.UuidArgument.getUuid(ctx, "shell"))))))
                        .then(Commands.literal("hop")
                                .then(Commands.argument("player", EntityArgument.player())
                                        .then(Commands.argument("shell", net.minecraft.commands.arguments.UuidArgument.uuid())
                                                .executes(ctx -> linkHop(ctx.getSource(), EntityArgument.getPlayer(ctx, "player"),
                                                        net.minecraft.commands.arguments.UuidArgument.getUuid(ctx, "shell"))))))
                        .then(Commands.literal("force")
                                .then(Commands.argument("player", EntityArgument.player())
                                        .then(Commands.argument("shell", EntityArgument.entity())
                                                .executes(ctx -> linkForce(ctx.getSource(), EntityArgument.getPlayer(ctx, "player"), EntityArgument.getEntity(ctx, "shell"))))))
                        .then(Commands.literal("climb")
                                .then(Commands.argument("player", EntityArgument.player())
                                        .executes(ctx -> linkClimb(ctx.getSource(), EntityArgument.getPlayer(ctx, "player"), null))
                                        .then(Commands.argument("shell", EntityArgument.entity())
                                                .executes(ctx -> linkClimb(ctx.getSource(), EntityArgument.getPlayer(ctx, "player"), EntityArgument.getEntity(ctx, "shell"))))))
                        .then(Commands.literal("break-home")
                                .then(Commands.argument("player", EntityArgument.player())
                                        .executes(ctx -> com.voidreclaimer.debug.HomeBreak.breakHome(ctx.getSource(), EntityArgument.getPlayer(ctx, "player")))))
                        .then(Commands.literal("mend-home")
                                .then(Commands.argument("player", EntityArgument.player())
                                        .executes(ctx -> com.voidreclaimer.debug.HomeBreak.mendHome(ctx.getSource(), EntityArgument.getPlayer(ctx, "player")))))
                        .then(Commands.literal("wake")
                                .then(Commands.argument("player", EntityArgument.player())
                                        .executes(ctx -> linkWake(ctx.getSource(), EntityArgument.getPlayer(ctx, "player"))))))
                .then(Commands.literal("weather")
                        .then(Commands.literal("status").executes(ctx -> weatherStatus(ctx.getSource())))
                        .then(Commands.literal("lightning").executes(ctx -> com.voidreclaimer.debug.LightningDebug.strike(ctx.getSource())))
                        .then(Commands.literal("stop").executes(ctx -> {
                            com.voidreclaimer.weather.SpaceWeatherTicker.stop(ctx.getSource().getLevel());
                            return 1;
                        }))
                        .then(Commands.literal("start")
                                .then(Commands.argument("id", net.minecraft.commands.arguments.ResourceLocationArgument.id())
                                        .suggests((ctx, builder) -> net.minecraft.commands.SharedSuggestionProvider.suggestResource(
                                                com.voidreclaimer.weather.SpaceWeatherTicker.registry(ctx.getSource().getLevel()).keySet(), builder))
                                        .executes(ctx -> weatherStart(ctx.getSource(), net.minecraft.commands.arguments.ResourceLocationArgument.getId(ctx, "id"))))))
                .then(Commands.literal("scene")
                        .then(Commands.argument("name", com.mojang.brigadier.arguments.StringArgumentType.word())
                                .suggests((ctx, builder) -> net.minecraft.commands.SharedSuggestionProvider.suggest(
                                        java.util.Arrays.stream(com.voidreclaimer.debug.TestScenes.Scene.values()).map(com.voidreclaimer.debug.TestScenes.Scene::id), builder))
                                .executes(ctx -> scene(ctx.getSource(), com.mojang.brigadier.arguments.StringArgumentType.getString(ctx, "name"), false))
                                .then(Commands.literal("box")
                                        .executes(ctx -> scene(ctx.getSource(), com.mojang.brigadier.arguments.StringArgumentType.getString(ctx, "name"), true)))
                                .then(sceneRide("aboard", false))
                                .then(sceneRide("shell", true))
                                .then(Commands.literal("hole")
                                        .executes(ctx -> sceneHole(ctx.getSource(), com.mojang.brigadier.arguments.StringArgumentType.getString(ctx, "name"), null))
                                        .then(sceneHoleRide("aboard", false))
                                        .then(sceneHoleRide("shell", true)))
                                // A deck with a lit Artificial Mass by a big rock, you at its Helm (the owner's Build it, n1211w-idea-scene-orbit-rock-aboard).
                                .then(Commands.literal("rock")
                                        .then(Commands.literal("aboard")
                                                .executes(ctx -> sceneRock(ctx.getSource(), com.mojang.brigadier.arguments.StringArgumentType.getString(ctx, "name")))))
                                .then(Commands.literal("launch")
                                        .executes(ctx -> sceneHole(ctx.getSource(), com.mojang.brigadier.arguments.StringArgumentType.getString(ctx, "name"), null, true))
                                        // You stood on the launch deck through its burn (the owner's Build it, n1210u-idea-launch-aboard).
                                        .then(Commands.literal("aboard")
                                                .executes(ctx -> sceneHole(ctx.getSource(), com.mojang.brigadier.arguments.StringArgumentType.getString(ctx, "name"),
                                                        new com.voidreclaimer.debug.OrbitScene.Ride(false, 0), true))))
                                .then(Commands.literal("tilted")
                                        .executes(ctx -> scene(ctx.getSource(), com.mojang.brigadier.arguments.StringArgumentType.getString(ctx, "name"), false, null,
                                                com.voidreclaimer.debug.RingScene.DEFAULT_TILT))
                                        .then(Commands.argument("degrees", com.mojang.brigadier.arguments.DoubleArgumentType.doubleArg(-180.0, 180.0))
                                                .executes(ctx -> scene(ctx.getSource(), com.mojang.brigadier.arguments.StringArgumentType.getString(ctx, "name"), false, null,
                                                        com.mojang.brigadier.arguments.DoubleArgumentType.getDouble(ctx, "degrees")))))
                                .then(Commands.literal("inverted")
                                        .executes(ctx -> scene(ctx.getSource(), com.mojang.brigadier.arguments.StringArgumentType.getString(ctx, "name"), false, null,
                                                com.voidreclaimer.debug.RingScene.INVERTED)))))
                .then(Commands.literal("energy")
                        .then(Commands.literal("get")
                                .then(Commands.argument("player", EntityArgument.player())
                                        .executes(ctx -> getEnergy(ctx.getSource(), EntityArgument.getPlayer(ctx, "player")))))
                        .then(Commands.literal("set")
                                .then(Commands.argument("player", EntityArgument.player())
                                        .then(Commands.argument("amount", FloatArgumentType.floatArg(0f))
                                                .executes(ctx -> setEnergy(ctx.getSource(),
                                                        EntityArgument.getPlayer(ctx, "player"),
                                                        FloatArgumentType.getFloat(ctx, "amount")))))))
                .then(Commands.literal("dust")
                        .then(Commands.literal("get")
                                .then(Commands.argument("player", EntityArgument.player())
                                        .executes(ctx -> getDust(ctx.getSource(), EntityArgument.getPlayer(ctx, "player")))))
                        .then(Commands.literal("set")
                                .then(Commands.argument("player", EntityArgument.player())
                                        .then(Commands.argument("kind", ResourceLocationArgument.id())
                                                .suggests((ctx, builder) -> SharedSuggestionProvider.suggestResource(
                                                        DustKinds.all(ctx.getSource().registryAccess()).stream().map(DustKinds.Entry::id), builder))
                                                .then(Commands.argument("amount", FloatArgumentType.floatArg(0f))
                                                        .executes(ctx -> setDust(ctx.getSource(),
                                                                EntityArgument.getPlayer(ctx, "player"),
                                                                ResourceLocationArgument.getId(ctx, "kind"),
                                                                FloatArgumentType.getFloat(ctx, "amount")))))))
                        .then(Commands.literal("locate")
                                .executes(ctx -> locate(ctx.getSource(), DEFAULT_LOCATE_RANGE, null))
                                .then(Commands.argument("range", IntegerArgumentType.integer(1, 100_000))
                                        .executes(ctx -> locate(ctx.getSource(), IntegerArgumentType.getInteger(ctx, "range"), null)))
                                // The nearest cloud of one kind, which the registry names: a number goes to the range above, a name here.
                                .then(Commands.argument("kind", ResourceLocationArgument.id())
                                        .suggests((ctx, builder) -> SharedSuggestionProvider.suggestResource(
                                                DustKinds.all(ctx.getSource().registryAccess()).stream().map(DustKinds.Entry::id), builder))
                                        .executes(ctx -> locate(ctx.getSource(), DEFAULT_LOCATE_RANGE, ResourceLocationArgument.getId(ctx, "kind")))
                                        .then(Commands.argument("range", IntegerArgumentType.integer(1, 100_000))
                                                .executes(ctx -> locate(ctx.getSource(), IntegerArgumentType.getInteger(ctx, "range"),
                                                        ResourceLocationArgument.getId(ctx, "kind")))))))
                .then(Commands.literal("asteroid")
                        .then(Commands.literal("locate")
                                .executes(ctx -> locateAsteroid(ctx.getSource(), null))
                                .then(Commands.literal("hollow").executes(ctx -> locateHollow(ctx.getSource(), null)))
                                .then(Commands.literal("ice_cave").executes(ctx -> locateHollow(ctx.getSource(), true)))
                                .then(Commands.literal("geode").executes(ctx -> locateHollow(ctx.getSource(), false)))
                                .then(Commands.argument("size", StringArgumentType.word())
                                        .suggests((ctx, builder) -> SharedSuggestionProvider.suggest(
                                                Arrays.stream(AsteroidBody.Size.values()).map(s -> s.name().toLowerCase(Locale.ROOT)), builder))
                                        .executes(ctx -> locateAsteroid(ctx.getSource(),
                                                StringArgumentType.getString(ctx, "size").toUpperCase(Locale.ROOT))))))
                .then(HoloCommand.node())
                .then(ShowcaseCommand.node())
                .then(RelicCommand.node())
                .then(Commands.literal("dyson")
                        .then(Commands.literal("get").executes(ctx -> getDyson(ctx.getSource())))
                        .then(Commands.literal("wear")
                                .then(Commands.argument("count", LongArgumentType.longArg(1))
                                        .executes(ctx -> wearDyson(ctx.getSource(), LongArgumentType.getLong(ctx, "count")))))
                        .then(Commands.literal("set")
                                .then(Commands.literal("satellites")
                                        .then(Commands.argument("count", LongArgumentType.longArg(0))
                                                .executes(ctx -> setDyson(ctx.getSource(), true, LongArgumentType.getLong(ctx, "count")))))
                                .then(Commands.literal("trusses")
                                        .then(Commands.argument("count", LongArgumentType.longArg(0))
                                                .executes(ctx -> setDyson(ctx.getSource(), false, LongArgumentType.getLong(ctx, "count")))))
                                .then(Commands.literal("mapping")
                                        .then(Commands.argument("share", com.mojang.brigadier.arguments.DoubleArgumentType.doubleArg(0.0, 1.0))
                                                .executes(ctx -> {
                                                    var sphere = com.voidreclaimer.dyson.Dyson.setMappingShare(ctx.getSource().getServer(),
                                                            com.mojang.brigadier.arguments.DoubleArgumentType.getDouble(ctx, "share"));
                                                    ctx.getSource().sendSuccess(() -> Component.literal("Mapping share " + sphere.mappingShare() + ": "
                                                            + sphere.mappingSatellites() + " satellites map, reach " + com.voidreclaimer.dyson.SwarmMapping.reach(ctx.getSource().getServer()) + " blocks"), true);
                                                    return 1;
                                                })))
                                .then(Commands.literal("reached")
                                        .then(Commands.argument("tier", IntegerArgumentType.integer(0, com.voidreclaimer.dyson.DysonTiers.MAX_TIER))
                                                .executes(ctx -> setDysonReached(ctx.getSource(), IntegerArgumentType.getInteger(ctx, "tier")))))))
                .then(Commands.literal("sky")
                        .then(Commands.literal("era")
                                .then(Commands.literal("get").executes(ctx -> getSkyEra(ctx.getSource())))
                                .then(Commands.literal("set")
                                        .then(Commands.argument("era", StringArgumentType.word())
                                                .suggests((ctx, builder) -> SharedSuggestionProvider.suggest(
                                                        Arrays.stream(com.voidreclaimer.earth.SkyEra.values()).map(com.voidreclaimer.earth.SkyEra::getSerializedName), builder))
                                                .executes(ctx -> setSkyEra(ctx.getSource(), StringArgumentType.getString(ctx, "era"))))))
                        .then(Commands.literal("sectors")
                                .executes(ctx -> getSectors(ctx.getSource()))
                                .then(Commands.argument("count", IntegerArgumentType.integer(0, com.voidreclaimer.earth.Sectors.COUNT))
                                        .executes(ctx -> setSectors(ctx.getSource(), IntegerArgumentType.getInteger(ctx, "count"))))))
                .then(Commands.literal("milestone")
                        .then(milestoneAction("grant", true))
                        .then(milestoneAction("revoke", false))
                        .then(Commands.literal("why")
                                .then(Commands.argument("player", EntityArgument.player())
                                        .then(Commands.argument("milestone", ResourceLocationArgument.id())
                                                .suggests((ctx, builder) -> SharedSuggestionProvider.suggestResource(
                                                        Milestones.all(ctx.getSource().registryAccess()).stream().map(e -> e.key().location()), builder))
                                                .executes(ctx -> whyMilestone(ctx.getSource(), EntityArgument.getPlayer(ctx, "player"),
                                                        ResourceLocationArgument.getId(ctx, "milestone")))))))
                .then(Commands.literal("hint")
                        .then(Commands.literal("list")
                                .then(Commands.argument("player", EntityArgument.player())
                                        .executes(ctx -> listHints(ctx.getSource(), EntityArgument.getPlayer(ctx, "player")))))
                        .then(Commands.literal("show")
                                .then(Commands.argument("player", EntityArgument.player())
                                        .then(Commands.argument("hint", ResourceLocationArgument.id())
                                                .suggests((ctx, builder) -> SharedSuggestionProvider.suggestResource(hintIds(ctx.getSource()), builder))
                                                .executes(ctx -> showHint(ctx.getSource(), EntityArgument.getPlayer(ctx, "player"),
                                                        ResourceLocationArgument.getId(ctx, "hint"))))))
                        .then(Commands.literal("reset")
                                .then(Commands.argument("player", EntityArgument.player())
                                        .executes(ctx -> resetHints(ctx.getSource(), EntityArgument.getPlayer(ctx, "player"), null))
                                        .then(Commands.argument("hint", ResourceLocationArgument.id())
                                                .suggests((ctx, builder) -> SharedSuggestionProvider.suggestResource(hintIds(ctx.getSource()), builder))
                                                .executes(ctx -> resetHints(ctx.getSource(), EntityArgument.getPlayer(ctx, "player"),
                                                        ResourceLocationArgument.getId(ctx, "hint")))))))
                .then(Commands.literal("codex")
                        .then(Commands.literal("list")
                                .then(Commands.argument("player", EntityArgument.player())
                                        .executes(ctx -> listCodex(ctx.getSource(), EntityArgument.getPlayer(ctx, "player"))))))
                .then(Commands.literal("designs")
                        .then(Commands.literal("new")
                                .then(Commands.argument("player", EntityArgument.player())
                                        .executes(ctx -> listNewDesigns(ctx.getSource(), EntityArgument.getPlayer(ctx, "player")))))
                        .then(Commands.literal("seen")
                                .then(Commands.argument("player", EntityArgument.player())
                                        .executes(ctx -> seeAllDesigns(ctx.getSource(), EntityArgument.getPlayer(ctx, "player"))))))
                .then(Commands.literal("body")
                        .then(Commands.literal("reset")
                                .then(Commands.argument("player", EntityArgument.player())
                                        .executes(ctx -> resetBody(ctx.getSource(), EntityArgument.getPlayer(ctx, "player")))))
                        .then(Commands.literal("preset")
                                .then(presets()))
                        .then(Commands.literal("separate")
                                .then(Commands.argument("player", EntityArgument.player())
                                        .executes(ctx -> {
                                            var result = com.voidreclaimer.network.SeparateBodyPayload.apply(EntityArgument.getPlayer(ctx, "player"));
                                            ctx.getSource().sendSuccess(() -> Component.literal("Dock key: " + result.map(Enum::toString).orElse("nothing to dock into")), false);
                                            return 1;
                                        })))
                        .then(Commands.literal("fitted")
                                .then(Commands.argument("player", EntityArgument.player())
                                        .executes(ctx -> {
                                            var lines = com.voidreclaimer.debug.FittedReadout.lines(EntityArgument.getPlayer(ctx, "player"));
                                            lines.forEach(line -> ctx.getSource().sendSuccess(() -> Component.literal(line), false));
                                            return lines.size();
                                        })))
                        .then(Commands.literal("fit")
                                .then(Commands.argument("player", EntityArgument.player())
                                        .then(fitPicks("unmodelled", com.voidreclaimer.debug.UnmodelledFit.Picks::unmodelled))
                                        .then(fitPicks("modules", com.voidreclaimer.debug.UnmodelledFit.Picks::every))
                                        .then(Commands.argument("module", net.minecraft.commands.arguments.item.ItemArgument.item(context))
                                                .suggests((ctx, builder) -> net.minecraft.commands.SharedSuggestionProvider.suggestResource(moduleItems(), builder))
                                                .executes(ctx -> fitModule(ctx.getSource(), EntityArgument.getPlayer(ctx, "player"),
                                                        net.minecraft.commands.arguments.item.ItemArgument.getItem(ctx, "module").createItemStack(1, false), null, -1))
                                                .then(Commands.argument("socket", com.mojang.brigadier.arguments.StringArgumentType.word())
                                                        .suggests((ctx, builder) -> net.minecraft.commands.SharedSuggestionProvider.suggest(
                                                                Bodies.view(EntityArgument.getPlayer(ctx, "player")).mounts().stream()
                                                                        .map(com.voidreclaimer.body.BodyData.Mount::socket).distinct().toList(), builder))
                                                        .then(Commands.argument("index", IntegerArgumentType.integer(0))
                                                                .executes(ctx -> fitModule(ctx.getSource(), EntityArgument.getPlayer(ctx, "player"),
                                                                        net.minecraft.commands.arguments.item.ItemArgument.getItem(ctx, "module").createItemStack(1, false),
                                                                        com.mojang.brigadier.arguments.StringArgumentType.getString(ctx, "socket"),
                                                                        IntegerArgumentType.getInteger(ctx, "index"))))))))
                        .then(Commands.literal("remove")
                                .then(Commands.argument("player", EntityArgument.player())
                                        .then(Commands.argument("socket", com.mojang.brigadier.arguments.StringArgumentType.word())
                                                .suggests((ctx, builder) -> net.minecraft.commands.SharedSuggestionProvider.suggest(
                                                        Bodies.data(EntityArgument.getPlayer(ctx, "player")).sections().keySet(), builder))
                                                .executes(ctx -> removeSection(ctx.getSource(), EntityArgument.getPlayer(ctx, "player"),
                                                        com.mojang.brigadier.arguments.StringArgumentType.getString(ctx, "socket")))
                                                .then(Commands.argument("kind", com.mojang.brigadier.arguments.StringArgumentType.word())
                                                        .suggests((ctx, builder) -> net.minecraft.commands.SharedSuggestionProvider.suggest(
                                                                modulesOn(EntityArgument.getPlayer(ctx, "player"), com.mojang.brigadier.arguments.StringArgumentType.getString(ctx, "socket")), builder))
                                                        .then(Commands.argument("index", com.mojang.brigadier.arguments.IntegerArgumentType.integer(0))
                                                                .executes(ctx -> removeModule(ctx.getSource(), EntityArgument.getPlayer(ctx, "player"),
                                                                        com.mojang.brigadier.arguments.StringArgumentType.getString(ctx, "socket"),
                                                                        com.mojang.brigadier.arguments.StringArgumentType.getString(ctx, "kind"),
                                                                        com.mojang.brigadier.arguments.IntegerArgumentType.getInteger(ctx, "index"))))))))
                        .then(Commands.literal("hudlink")
                                .then(Commands.argument("player", EntityArgument.player())
                                        .then(Commands.literal("fit")
                                                .executes(ctx -> fitHudLink(ctx.getSource(), EntityArgument.getPlayer(ctx, "player"),
                                                        new net.minecraft.world.item.ItemStack(com.voidreclaimer.registry.ModItems.HUD_LINK.get())))
                                                .then(Commands.argument("link", net.minecraft.commands.arguments.item.ItemArgument.item(context))
                                                        .executes(ctx -> fitHudLink(ctx.getSource(), EntityArgument.getPlayer(ctx, "player"),
                                                                net.minecraft.commands.arguments.item.ItemArgument.getItem(ctx, "link").createItemStack(1, false)))))
                                        .then(Commands.literal("remove")
                                                .executes(ctx -> removeHudLink(ctx.getSource(), EntityArgument.getPlayer(ctx, "player"))))
                                        .then(Commands.literal("status")
                                                .executes(ctx -> hudLinkStatus(ctx.getSource(), EntityArgument.getPlayer(ctx, "player"))))))
                        .then(Commands.literal("get")
                                .then(Commands.argument("player", EntityArgument.player())
                                        .executes(ctx -> getBody(ctx.getSource(), EntityArgument.getPlayer(ctx, "player"))))))
                .then(Commands.literal("replicator")
                        .then(Commands.literal("unreadable")
                                .then(Commands.argument("player", EntityArgument.player())
                                        .executes(ctx -> queueUnreadable(ctx.getSource(), EntityArgument.getPlayer(ctx, "player")))))
                        .then(Commands.literal("unread")
                                .then(Commands.argument("player", EntityArgument.player())
                                        .executes(ctx -> replicatorUnread(ctx.getSource(), EntityArgument.getPlayer(ctx, "player"))))))
                .then(Commands.literal("fabricator")
                        .then(Commands.literal("info")
                                .then(Commands.argument("pos", net.minecraft.commands.arguments.coordinates.BlockPosArgument.blockPos())
                                        .executes(ctx -> fabricatorInfo(ctx.getSource(),
                                                net.minecraft.commands.arguments.coordinates.BlockPosArgument.getLoadedBlockPos(ctx, "pos")))))
                        .then(Commands.literal("sort")
                                .then(Commands.argument("pos", net.minecraft.commands.arguments.coordinates.BlockPosArgument.blockPos())
                                        .then(Commands.argument("item", net.minecraft.commands.arguments.item.ItemArgument.item(context))
                                                .executes(ctx -> fabricatorSort(ctx.getSource(),
                                                        net.minecraft.commands.arguments.coordinates.BlockPosArgument.getLoadedBlockPos(ctx, "pos"),
                                                        net.minecraft.commands.arguments.item.ItemArgument.getItem(ctx, "item").createItemStack(1, false))))))
                        .then(Commands.literal("unreadable")
                                .then(Commands.argument("pos", net.minecraft.commands.arguments.coordinates.BlockPosArgument.blockPos())
                                        .executes(ctx -> fabricatorUnreadable(ctx.getSource(),
                                                net.minecraft.commands.arguments.coordinates.BlockPosArgument.getLoadedBlockPos(ctx, "pos"), false))
                                        .then(Commands.literal("id")
                                                .executes(ctx -> fabricatorUnreadable(ctx.getSource(),
                                                        net.minecraft.commands.arguments.coordinates.BlockPosArgument.getLoadedBlockPos(ctx, "pos"), false)))
                                        .then(Commands.literal("component")
                                                .executes(ctx -> fabricatorUnreadable(ctx.getSource(),
                                                        net.minecraft.commands.arguments.coordinates.BlockPosArgument.getLoadedBlockPos(ctx, "pos"), true))))))
                .then(Commands.literal("systems")
                        .then(Commands.literal("list")
                                .then(Commands.argument("player", EntityArgument.player())
                                        .executes(ctx -> listSystems(ctx.getSource(), EntityArgument.getPlayer(ctx, "player")))))
                        .then(Commands.literal("forget")
                                .then(Commands.argument("player", EntityArgument.player())
                                        .then(Commands.argument("id", ResourceLocationArgument.id())
                                                .suggests((ctx, builder) -> SharedSuggestionProvider.suggestResource(
                                                        com.voidreclaimer.body.SystemsLog.data(EntityArgument.getPlayer(ctx, "player")).online().stream()
                                                                .map(com.voidreclaimer.body.OnlineSystems.Entry::id), builder))
                                                .executes(ctx -> forgetSystem(ctx.getSource(), EntityArgument.getPlayer(ctx, "player"),
                                                        ResourceLocationArgument.getId(ctx, "id"))))))
                        .then(Commands.literal("clear")
                                .then(Commands.argument("player", EntityArgument.player())
                                        .executes(ctx -> clearSystems(ctx.getSource(), EntityArgument.getPlayer(ctx, "player"))))))
                .then(Commands.literal("core")
                        .then(Commands.literal("list")
                                .then(Commands.argument("player", EntityArgument.player())
                                        .executes(ctx -> listCores(ctx.getSource(), EntityArgument.getPlayer(ctx, "player")))))
                        .then(Commands.literal("charge")
                                .then(Commands.argument("player", EntityArgument.player())
                                        .executes(ctx -> chargeCores(ctx.getSource(), EntityArgument.getPlayer(ctx, "player")))))));
    }

    private static com.mojang.brigadier.builder.LiteralArgumentBuilder<CommandSourceStack> milestoneAction(String name, boolean grant) {
        return Commands.literal(name)
                .then(Commands.argument("player", EntityArgument.player())
                        .then(Commands.argument("milestone", ResourceLocationArgument.id())
                                .suggests((ctx, builder) -> SharedSuggestionProvider.suggestResource(
                                        Milestones.all(ctx.getSource().registryAccess()).stream().map(e -> e.key().location()), builder))
                                .executes(ctx -> setMilestone(ctx.getSource(), EntityArgument.getPlayer(ctx, "player"),
                                        ResourceLocationArgument.getId(ctx, "milestone"), grant))));
    }

    /** Cells searched around the command position, in rings, so the nearest cell wins: 6 rings is about 6000 blocks. */
    private static final int ASTEROID_SEARCH_CELLS = 6;

    private static int locateAsteroid(CommandSourceStack source, String sizeName) {
        if (!com.voidreclaimer.space.ModDimensions.isDeepSpace(source.getLevel())) {
            source.sendFailure(Component.translatable("commands.void_reclaimer.asteroid.no_field"));
            return 0;
        }
        AsteroidBody.Size size = null;
        if (sizeName != null) {
            try {
                size = AsteroidBody.Size.valueOf(sizeName);
            } catch (IllegalArgumentException e) {
                source.sendFailure(Component.translatable("commands.void_reclaimer.asteroid.unknown_size", sizeName.toLowerCase(Locale.ROOT)));
                return 0;
            }
        }
        net.minecraft.world.phys.Vec3 spawn = new Vec3(com.voidreclaimer.Config.SPAWN_X.get() + 0.5, com.voidreclaimer.Config.SPAWN_Y.get(),
                com.voidreclaimer.Config.SPAWN_Z.get() + 0.5);
        AsteroidField field = new AsteroidField(source.getLevel().getSeed(), spawn, AsteroidChunkGenerator.SPAWN_CLEARANCE);
        Vec3 pos = source.getPosition();
        int cx0 = Mth.floor(pos.x / AsteroidField.CELL);
        int cy0 = Mth.floor(pos.y / AsteroidField.CELL);
        int cz0 = Mth.floor(pos.z / AsteroidField.CELL);
        AsteroidBody best = null;
        for (int dx = -ASTEROID_SEARCH_CELLS; dx <= ASTEROID_SEARCH_CELLS; dx++) {
            for (int dy = -ASTEROID_SEARCH_CELLS; dy <= ASTEROID_SEARCH_CELLS; dy++) {
                for (int dz = -ASTEROID_SEARCH_CELLS; dz <= ASTEROID_SEARCH_CELLS; dz++) {
                    for (AsteroidBody body : field.bodiesIn(cx0 + dx, cy0 + dy, cz0 + dz)) {
                        // The field runs on past the top and bottom of the world, and those bodies are never built.
                        if ((size == null || body.size() == size) && !source.getLevel().isOutsideBuildHeight(Mth.floor(body.center().y))
                                && (best == null || body.center().distanceToSqr(pos) < best.center().distanceToSqr(pos))) {
                            best = body;
                        }
                    }
                }
            }
        }
        if (best == null) {
            source.sendFailure(Component.translatable("commands.void_reclaimer.asteroid.locate.none", ASTEROID_SEARCH_CELLS * AsteroidField.CELL));
            return 0;
        }
        AsteroidBody found = best;
        int distance = Mth.floor(found.center().distanceTo(pos));
        source.sendSuccess(() -> Component.translatable("commands.void_reclaimer.asteroid.locate",
                found.size().name().toLowerCase(Locale.ROOT), DustKinds.name(source.registryAccess(), found.kind()),
                Mth.floor(found.center().x), Mth.floor(found.center().y), Mth.floor(found.center().z),
                Mth.floor(2 * Math.max(found.rx(), Math.max(found.ry(), found.rz()))), distance), false);
        return distance;
    }

    /**
     * {@code asteroid locate hollow|ice_cave|geode} (locate-hollow): the nearest hollow giant of that kind, by its cavern's middle, with the
     * crack's mouth and its cache's cell, read from the field at the config's shares. Read-only. Returns the distance to the cavern.
     */
    private static int locateHollow(CommandSourceStack source, @javax.annotation.Nullable Boolean iceCave) {
        if (!com.voidreclaimer.space.ModDimensions.isDeepSpace(source.getLevel())) {
            source.sendFailure(Component.translatable("commands.void_reclaimer.asteroid.no_field"));
            return 0;
        }
        Vec3 spawn = new Vec3(com.voidreclaimer.Config.SPAWN_X.get() + 0.5, com.voidreclaimer.Config.SPAWN_Y.get(),
                com.voidreclaimer.Config.SPAWN_Z.get() + 0.5);
        AsteroidField field = new AsteroidField(source.getLevel().getSeed(), spawn, AsteroidChunkGenerator.SPAWN_CLEARANCE);
        Vec3 pos = source.getPosition();
        com.voidreclaimer.asteroid.HollowLocator.Found found = com.voidreclaimer.asteroid.HollowLocator.nearest(field, pos,
                com.voidreclaimer.asteroid.HollowLocator.RINGS, com.voidreclaimer.Config.HOLLOW_SHARE.get(), com.voidreclaimer.Config.ICE_CACHE_SHARE.get(),
                iceCave, source.getLevel().getMinBuildHeight(), source.getLevel().getMaxBuildHeight() - 1);
        String what = iceCave == null ? "hollow" : iceCave ? "ice_cave" : "geode";
        if (found == null) {
            source.sendFailure(Component.translatable("commands.void_reclaimer.asteroid.locate." + what + ".none",
                    com.voidreclaimer.asteroid.HollowLocator.RINGS * AsteroidField.CELL));
            return 0;
        }
        BlockPos cavern = BlockPos.containing(found.cavern());
        BlockPos mouth = BlockPos.containing(found.mouth());
        Component cache = found.cache() == null
                ? Component.translatable("commands.void_reclaimer.asteroid.locate.hollow.no_cache")
                : Component.translatable("commands.void_reclaimer.asteroid.locate.hollow.cache", found.cache().at().getX(), found.cache().at().getY(),
                        found.cache().at().getZ(), found.cache().open().getName());
        Component teleport = net.minecraft.network.chat.ComponentUtils.wrapInSquareBrackets(
                Component.translatable("chat.coordinates", cavern.getX(), cavern.getY(), cavern.getZ())).withStyle(style -> style
                .withColor(net.minecraft.ChatFormatting.GREEN)
                .withClickEvent(new net.minecraft.network.chat.ClickEvent(net.minecraft.network.chat.ClickEvent.Action.SUGGEST_COMMAND,
                        "/tp @s " + cavern.getX() + " " + cavern.getY() + " " + cavern.getZ())));
        int distance = Mth.floor(found.cavern().distanceTo(pos));
        source.sendSuccess(() -> Component.translatable("commands.void_reclaimer.asteroid.locate.hollow.found",
                Component.translatable("commands.void_reclaimer.asteroid.locate.hollow." + (found.hollow().iceCave() ? "ice_cave" : "geode")),
                DustKinds.name(source.registryAccess(), found.body().kind()),
                Mth.floor(found.body().center().x), Mth.floor(found.body().center().y), Mth.floor(found.body().center().z),
                teleport, mouth.getX(), mouth.getY(), mouth.getZ(), cache, distance), false);
        return Math.max(1, distance);
    }

    private static int getDyson(CommandSourceStack source) {
        DysonSphereData data = DysonSphereData.of(source.getServer());
        source.sendSuccess(() -> Component.translatable("commands.void_reclaimer.dyson.get", data.satellites(), data.trusses(),
                data.shellTotal(), data.tier(), data.countsTier()), false);
        return data.tier();
    }

    /** Sets the tier reached, lower too, for tests; it never goes below what the counts give, and the reply says where it ended. */
    private static int setDysonReached(CommandSourceStack source, int tier) {
        DysonSphereData updated = Dyson.set(source.getServer(), DysonSphereData.of(source.getServer()).withTierReached(tier));
        source.sendSuccess(() -> Component.translatable("commands.void_reclaimer.dyson.set", updated.satellites(), updated.trusses(),
                updated.tier()), true);
        return updated.tier();
    }

    private static int setDyson(CommandSourceStack source, boolean satellites, long count) {
        DysonSphereData data = DysonSphereData.of(source.getServer());
        DysonSphereData updated = Dyson.set(source.getServer(), satellites ? data.withSatellites(count) : data.withTrusses(count));
        source.sendSuccess(() -> Component.translatable("commands.void_reclaimer.dyson.set", updated.satellites(), updated.trusses(),
                updated.tier()), true);
        return updated.tier();
    }

    /**
     * Wears out {@code count} of the oldest live satellites now, as if their life had run out: the live count falls, the worn count
     * rises and the tier reached stays, so a client sees them tumble out of the swarm. No {@code SatellitesWornEvent}: a debug step.
     */
    private static int wearDyson(CommandSourceStack source, long count) {
        DysonSphereData data = DysonSphereData.of(source.getServer());
        long gone = Math.min(count, data.satellites());
        DysonSphereData fewer = data.withTierRaised().withSatellites(data.satellites() - gone);
        DysonSphereData updated = Dyson.set(source.getServer(), new DysonSphereData(fewer.launches(), data.worn() + gone, fewer.trusses(),
                fewer.latticeStart(), fewer.shellTotal(), fewer.tierReached()));
        source.sendSuccess(() -> Component.translatable("commands.void_reclaimer.dyson.set", updated.satellites(), updated.trusses(),
                updated.tier()), true);
        return (int) gone;
    }

    private static int getSkyEra(CommandSourceStack source) {
        com.voidreclaimer.earth.SkyEra era = com.voidreclaimer.earth.EarthSky.get(source.getServer());
        source.sendSuccess(() -> Component.translatable("commands.void_reclaimer.sky.era.get", era.getSerializedName()), false);
        return era.ordinal();
    }

    private static int getSectors(CommandSourceStack source) {
        int count = com.voidreclaimer.earth.EarthRestoration.map(source.getServer()).count();
        source.sendSuccess(() -> Component.translatable("commands.void_reclaimer.sky.sectors", count), false);
        return count;
    }

    /** Marks the first {@code count} sectors restored and no others; the ground does not change. */
    private static int setSectors(CommandSourceStack source, int count) {
        net.minecraft.server.level.ServerLevel earth = source.getServer().getLevel(com.voidreclaimer.earth.RuinedEarth.DIMENSION);
        if (earth == null) {
            source.sendFailure(Component.translatable("commands.void_reclaimer.sky.era.no_dimension"));
            return 0;
        }
        com.voidreclaimer.earth.EarthRestoration.set(earth, new com.voidreclaimer.earth.SectorMap((1 << count) - 1));
        source.sendSuccess(() -> Component.translatable("commands.void_reclaimer.sky.sectors", count), true);
        return count + 1;
    }

    private static int setSkyEra(CommandSourceStack source, String name) {
        com.voidreclaimer.earth.SkyEra era = Arrays.stream(com.voidreclaimer.earth.SkyEra.values())
                .filter(candidate -> candidate.getSerializedName().equals(name)).findFirst().orElse(null);
        if (era == null) {
            source.sendFailure(Component.translatable("commands.void_reclaimer.sky.era.unknown", name));
            return 0;
        }
        if (!com.voidreclaimer.earth.EarthSky.set(source.getServer(), era)) {
            source.sendFailure(Component.translatable("commands.void_reclaimer.sky.era.no_dimension"));
            return 0;
        }
        source.sendSuccess(() -> Component.translatable("commands.void_reclaimer.sky.era.set", era.getSerializedName()), true);
        return era.ordinal() + 1;
    }

    /** Each part of a milestone and how far {@code player} has come on it (MilestoneWhy), as the next check would see it. */
    private static int whyMilestone(CommandSourceStack source, ServerPlayer player, ResourceLocation id) {
        ResourceKey<Milestone> key = ResourceKey.create(VoidReclaimerRegistries.MILESTONE, id);
        if (Milestones.get(source.registryAccess(), key) == null && id.getNamespace().equals("minecraft")) {
            key = ResourceKey.create(VoidReclaimerRegistries.MILESTONE, VoidReclaimer.id(id.getPath()));
        }
        Milestone milestone = Milestones.get(source.registryAccess(), key);
        if (milestone == null) {
            source.sendFailure(Component.literal("No milestone " + id));
            return 0;
        }
        com.voidreclaimer.replicator.ReplicatorData data = com.voidreclaimer.replicator.Replicator.data(player);
        String header = player.getScoreboardName() + ", " + Milestones.title(source.registryAccess(), key).getString()
                + " (" + (data.isUnlocked(key) ? "reached" : "not reached") + "):";
        source.sendSuccess(() -> Component.literal(header), false);
        for (String line : com.voidreclaimer.replicator.MilestoneWhy.explain(milestone.criterion(), com.voidreclaimer.replicator.Replicator.context(player, data))) {
            source.sendSuccess(() -> Component.literal(line), false);
        }
        com.voidreclaimer.replicator.MilestoneRewards.state(player, key).ifPresent(line -> source.sendSuccess(() -> Component.literal(line), false));
        return 1;
    }

    private static java.util.stream.Stream<ResourceLocation> hintIds(CommandSourceStack source) {
        return source.registryAccess().registryOrThrow(VoidReclaimerRegistries.HINT).keySet().stream();
    }

    /** A hint by id; "flight" parses as minecraft:flight, so a bare name falls back to ours. Null for none. */
    @javax.annotation.Nullable
    private static ResourceLocation hintId(CommandSourceStack source, ResourceLocation id) {
        net.minecraft.core.Registry<com.voidreclaimer.api.hint.Hint> hints = source.registryAccess().registryOrThrow(VoidReclaimerRegistries.HINT);
        if (hints.containsKey(id)) {
            return id;
        }
        ResourceLocation ours = VoidReclaimer.id(id.getPath());
        return id.getNamespace().equals("minecraft") && hints.containsKey(ours) ? ours : null;
    }

    private static int listNewDesigns(CommandSourceStack source, ServerPlayer player) {
        var recipes = com.voidreclaimer.replicator.NewDesigns.of(player).recipes();
        source.sendSuccess(() -> Component.literal(player.getScoreboardName() + ": " + recipes.size() + " new designs"
                + (recipes.isEmpty() ? "" : ": " + String.join(", ", recipes.stream().map(ResourceLocation::toString).toList()))), false);
        return recipes.size();
    }

    private static int seeAllDesigns(CommandSourceStack source, ServerPlayer player) {
        int count = com.voidreclaimer.replicator.NewDesigns.of(player).recipes().size();
        com.voidreclaimer.replicator.NewDesigns.store(player, com.voidreclaimer.replicator.NewDesigns.EMPTY);
        source.sendSuccess(() -> Component.literal(player.getScoreboardName() + ": " + count + " designs marked seen"), true);
        return count;
    }

    private static int listHints(CommandSourceStack source, ServerPlayer player) {
        com.voidreclaimer.hint.HintData data = com.voidreclaimer.hint.Hints.data(player);
        com.voidreclaimer.hint.Hints.Showing showing = com.voidreclaimer.hint.Hints.showing(player);
        long left = Math.max(0L, showing.endsAt() - player.server.getTickCount());
        source.sendSuccess(() -> Component.literal(player.getScoreboardName() + ", on show: "
                + (showing.id() == null ? "none" : showing.id() + " (" + left / 20 + " s left)")
                + (showing.folded().isEmpty() ? "" : "; folded under the objective: " + showing.folded().stream().map(ResourceLocation::toString)
                        .collect(java.util.stream.Collectors.joining(", ")))), false);
        net.minecraft.core.Registry<com.voidreclaimer.api.hint.Hint> hints = source.registryAccess().registryOrThrow(VoidReclaimerRegistries.HINT);
        for (var entry : com.voidreclaimer.hint.Hints.ordered(hints)) {
            ResourceLocation id = entry.getKey().location();
            com.voidreclaimer.api.hint.Hint hint = entry.getValue();
            String line = (data.has(id) ? "seen  " : "unseen  ") + id + (data.time(id) > 0 ? ", at game time " + data.time(id) : "") + ", order " + hint.order() + ", when " + hint.when()
                    + hint.until().map(until -> ", until " + until).orElse("")
                    + hint.after().map(after -> ", after " + after.location()).orElse("");
            source.sendSuccess(() -> Component.literal(line), false);
        }
        for (ResourceLocation id : data.seen()) {
            if (!hints.containsKey(id)) {
                source.sendSuccess(() -> Component.literal("seen  " + id + " (no such hint now; kept)"), false);
            }
        }
        return data.seen().size();
    }

    private static int listCodex(CommandSourceStack source, ServerPlayer player) {
        com.voidreclaimer.replicator.ReplicatorData data = player.getData(ModAttachments.REPLICATOR);
        int open = 0;
        var pages = com.voidreclaimer.codex.Codex.ordered(source.registryAccess());
        // Under the headings the Systems list shows; a page naming a category no pack has says so, under "Other".
        for (var section : com.voidreclaimer.codex.Codex.sections(source.registryAccess(), pages)) {
            // The title as a component, so it reads in the player's own language rather than the server's.
            Component heading = Component.literal("[").append(section.title()).append("]")
                    .append(section.category().map(key -> " " + key.location()).orElse(""));
            source.sendSuccess(() -> heading, false);
            for (var entry : section.pages()) {
                com.voidreclaimer.api.codex.CodexEntry page = entry.getValue();
                boolean has = com.voidreclaimer.codex.Codex.open(page, data::isUnlocked);
                open += has ? 1 : 0;
                String line = (has ? "  open  " : "  locked  ") + entry.getKey().location() + ", order " + page.order()
                        + page.after().map(after -> ", after " + after.location()).orElse("")
                        + (section.category().isEmpty() ? page.category().map(category -> ", category " + category.location() + " (none such)").orElse("") : "")
                        + page.icon().map(icon -> ", icon " + icon).orElse("")
                        + page.sprite().map(sprite -> ", sprite " + sprite).orElse("")
                        + (page.keys().isEmpty() ? "" : ", keys " + String.join(" ", page.keys()))
                        + page.ponder().map(ponder -> ", ponder " + ponder).orElse("")
                        + page.recipes().map(recipes -> ", recipes " + recipes).orElse("")
                        + page.uses().map(uses -> ", uses " + uses).orElse("");
                source.sendSuccess(() -> Component.literal(line), false);
            }
        }
        int count = open;
        source.sendSuccess(() -> Component.literal(player.getScoreboardName() + " has " + count + " Codex pages"), false);
        return open;
    }

    private static int showHint(CommandSourceStack source, ServerPlayer player, ResourceLocation id) {
        ResourceLocation hint = hintId(source, id);
        if (hint == null || !com.voidreclaimer.hint.Hints.force(player, hint)) {
            source.sendFailure(Component.literal("No hint " + id));
            return 0;
        }
        source.sendSuccess(() -> Component.literal("Showing " + hint + " to " + player.getScoreboardName()), true);
        return 1;
    }

    private static int resetHints(CommandSourceStack source, ServerPlayer player, @javax.annotation.Nullable ResourceLocation id) {
        // An id no hint has any more can still be forgotten, so it isn't looked up when it isn't found.
        ResourceLocation hint = id == null ? null : java.util.Objects.requireNonNullElse(hintId(source, id), id);
        com.voidreclaimer.hint.Hints.reset(player, hint);
        source.sendSuccess(() -> Component.literal((hint == null ? "Forgot every hint" : "Forgot " + hint) + " for "
                + player.getScoreboardName() + "; due hints come again at the next check"), true);
        return 1;
    }

    private static int setMilestone(CommandSourceStack source, ServerPlayer player, ResourceLocation id, boolean grant) {
        // "awakening" parses as minecraft:awakening; fall back to ours.
        ResourceKey<Milestone> key = ResourceKey.create(VoidReclaimerRegistries.MILESTONE, id);
        if (Milestones.get(source.registryAccess(), key) == null && id.getNamespace().equals("minecraft")) {
            key = ResourceKey.create(VoidReclaimerRegistries.MILESTONE, VoidReclaimer.id(id.getPath()));
        }
        ResourceKey<Milestone> milestone = key;
        if (Milestones.get(source.registryAccess(), milestone) == null) {
            source.sendFailure(Component.translatable("commands.void_reclaimer.milestone.unknown", id.toString()));
            return 0;
        }
        ReplicatorData data = Replicator.data(player);
        Replicator.store(player, grant ? data.withUnlocked(milestone) : data.withoutUnlocked(milestone));
        // Its mirror advancements follow a grant; a revoke leaves them (advancement revoke does that).
        com.voidreclaimer.replicator.MilestoneAdvancements.catchUp(player);
        if (grant) {
            // Its reward too, once a player: a pack author sees here what the milestone gives.
            com.voidreclaimer.replicator.MilestoneRewards.give(player, milestone);
        }
        source.sendSuccess(() -> Component.translatable(grant ? "commands.void_reclaimer.milestone.granted"
                : "commands.void_reclaimer.milestone.revoked", Milestones.title(source.registryAccess(), milestone), player.getDisplayName()), true);
        return 1;
    }

    /** Back to the starter drone, issued as a new one as a death would. Installed parts are discarded (it's a debug command). */
    private static int resetBody(CommandSourceStack source, ServerPlayer player) {
        // Linked, the body here is a shell's, and a new starter number would leave the main body's own parts unable to go back on.
        if (com.voidreclaimer.body.IssuedParts.inShell(player)) {
            source.sendFailure(Component.translatable("commands.void_reclaimer.body.reset_linked", player.getDisplayName()));
            return 0;
        }
        com.voidreclaimer.body.IssuedParts.issueStarter(player);
        source.sendSuccess(() -> Component.translatable("commands.void_reclaimer.body.reset", player.getDisplayName()), true);
        return 1;
    }

    /** {@code body preset}'s player, and after it every body a debug command can name, each with {@code full}. */
    private static com.mojang.brigadier.builder.ArgumentBuilder<CommandSourceStack, ?> presets() {
        var player = Commands.argument("player", EntityArgument.player());
        com.voidreclaimer.debug.BodyNames.all().forEach((name, chassis) -> player.then(Commands.literal(name)
                .executes(ctx -> presetBody(ctx.getSource(), EntityArgument.getPlayer(ctx, "player"), chassis, false))
                .then(Commands.literal("full").executes(ctx -> presetBody(ctx.getSource(), EntityArgument.getPlayer(ctx, "player"), chassis, true)))));
        return player;
    }

    private static int presetBody(CommandSourceStack source, ServerPlayer player, net.minecraft.resources.ResourceKey<com.voidreclaimer.api.body.Chassis> chassis, boolean full) {
        Bodies.store(player, Bodies.preset(chassis, full));
        source.sendSuccess(() -> Component.translatable("commands.void_reclaimer.body.preset", player.getDisplayName(), chassis.location().getPath()), true);
        return 1;
    }

    /** Takes a section off a socket (its mounted modules and child sections go with it), to try the body without it. */
    private static int removeSection(CommandSourceStack source, ServerPlayer player, String socket) {
        com.voidreclaimer.body.BodyRules.Check check = Bodies.removeSection(player, socket);
        source.sendSuccess(() -> Component.literal(socket + ": " + check), true);
        return check == com.voidreclaimer.body.BodyRules.Check.OK ? 1 : 0;
    }

    /** Takes one module off, to try the body without it: {@code kind} and {@code index} as in the mount's own name. */
    private static int removeModule(CommandSourceStack source, ServerPlayer player, String socket, String kind, int index) {
        var found = java.util.Arrays.stream(com.voidreclaimer.api.body.ModuleKind.values()).filter(k -> k.getSerializedName().equals(kind)).findFirst();
        if (found.isEmpty()) {
            source.sendFailure(Component.literal("no module kind " + kind));
            return 0;
        }
        com.voidreclaimer.body.BodyRules.Check check = Bodies.removeModule(player, new com.voidreclaimer.body.BodyData.Mount(socket, found.get(), index));
        source.sendSuccess(() -> Component.literal(socket + " " + kind + " " + index + ": " + check), true);
        return check == com.voidreclaimer.body.BodyRules.Check.OK ? 1 : 0;
    }

    /** Every module item, for the command's suggestions. */
    private static java.util.List<net.minecraft.resources.ResourceLocation> moduleItems() {
        return net.minecraft.core.registries.BuiltInRegistries.ITEM.keySet().stream()
                .filter(id -> com.voidreclaimer.body.Parts.module(new net.minecraft.world.item.ItemStack(net.minecraft.core.registries.BuiltInRegistries.ITEM.get(id))) != null).toList();
    }

    /** Gives the player an artifact of {@code tier}, with the traits in {@code names}, or rolled ones when that is blank. A bare id is ours. */
    private static int artifact(CommandSourceStack source, net.minecraft.resources.ResourceLocation id, int tier, String names) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        ServerPlayer player = source.getPlayerOrException();
        var items = net.minecraft.core.registries.BuiltInRegistries.ITEM;
        var base = new net.minecraft.world.item.ItemStack(items.get(items.containsKey(id) ? id : VoidReclaimer.id(id.getPath())));
        if (com.voidreclaimer.body.Parts.module(base) == null && com.voidreclaimer.body.Parts.section(base) == null) {
            source.sendFailure(Component.literal(id + " is not a part"));
            return 0;
        }
        var traits = com.voidreclaimer.relic.Artifacts.traits(source.registryAccess());
        net.minecraft.world.item.ItemStack stack;
        if (names.isBlank()) {
            stack = com.voidreclaimer.relic.Artifacts.roll(base, tier, traits, player.getRandom());
        } else {
            var good = new java.util.ArrayList<com.voidreclaimer.relic.Artifacts.Entry>();
            var bad = new java.util.ArrayList<com.voidreclaimer.relic.Artifacts.Entry>();
            for (String name : names.trim().split("\\s+")) {
                var wanted = name.contains(":") ? net.minecraft.resources.ResourceLocation.tryParse(name) : VoidReclaimer.id(name);
                var trait = traits.stream().filter(entry -> entry.id().equals(wanted)).findFirst();
                if (trait.isEmpty()) {
                    source.sendFailure(Component.literal("no trait " + name));
                    return 0;
                }
                (trait.get().trait().good() ? good : bad).add(trait.get());
            }
            stack = com.voidreclaimer.relic.Artifacts.make(base, tier, good, bad);
        }
        var artifact = com.voidreclaimer.relic.Artifact.of(stack);
        net.neoforged.neoforge.items.ItemHandlerHelper.giveItemToPlayer(player, stack.copy());
        source.sendSuccess(() -> Component.empty().append(stack.getHoverName()).append(artifact == null ? ": nothing fitted it"
                : ": " + artifact.good() + ", " + artifact.bad() + ", " + artifact.multipliers()), false);
        return 1;
    }

    /** Fits a module from nothing in the first mount that takes it, by the same rules as the Body tab. */
    /**
     * {@code body fit <player> <module> [<socket> <index>]}: fits the module from nothing in the first mount of its kind that takes it, or,
     * with a socket and index, in that mount only (its kind is the module's), replacing what is there either way.
     */
    /** Fits {@code stack} (an item id, or one with components such as {@code gravimeter[void_reclaimer:orbital_computer={}]}) from nothing. */
    private static int fitModule(CommandSourceStack source, ServerPlayer player, net.minecraft.world.item.ItemStack stack,
                                 @javax.annotation.Nullable String socket, int index) {
        var id = net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(stack.getItem());
        var module = com.voidreclaimer.body.Parts.module(stack);
        if (module == null) {
            source.sendFailure(Component.literal(id + " is not a module"));
            return 0;
        }
        var view = Bodies.view(player);
        com.voidreclaimer.body.BodyRules.Check last = com.voidreclaimer.body.BodyRules.Check.OK;
        boolean named = false;
        for (com.voidreclaimer.body.BodyData.Mount mount : view.mounts()) {
            if (mount.kind() == module.kind() && (socket == null || mount.socket().equals(socket) && mount.index() == index)) {
                named = true;
                last = com.voidreclaimer.body.BodyRules.canInstallModule(view, mount, stack);
                if (last == com.voidreclaimer.body.BodyRules.Check.OK) {
                    // A core fitted over one carrying a HUD Link takes the Link on, as a swap on the Body tab does.
                    Bodies.store(player, com.voidreclaimer.body.HudLinks.keepOnSwap(view.data(), new com.voidreclaimer.body.BodyRules.Change(
                            view.data().withModule(mount, stack), java.util.List.of(view.data().module(mount))), mount).body());
                    source.sendSuccess(() -> Component.literal(id + " fitted: " + mount), true);
                    return 1;
                }
            }
        }
        var refused = last;
        String none = socket == null ? "no " + module.kind().getSerializedName() + " mount"
                : "no " + module.kind().getSerializedName() + " mount " + index + " on " + socket;
        source.sendFailure(Component.literal(id + " did not fit: " + (!named || refused == com.voidreclaimer.body.BodyRules.Check.OK ? none : refused)));
        return 0;
    }

    /** {@code list|next|all} under {@code body fit <player> WORD}, going through {@code picks}. */
    private static com.mojang.brigadier.builder.LiteralArgumentBuilder<CommandSourceStack> fitPicks(String word,
            java.util.function.Supplier<com.voidreclaimer.debug.UnmodelledFit.Picks> picks) {
        return Commands.literal(word)
                .then(Commands.literal("list").executes(ctx -> unmodelled(ctx.getSource(),
                        com.voidreclaimer.debug.UnmodelledFit.list(EntityArgument.getPlayer(ctx, "player"), picks.get()))))
                .then(Commands.literal("next").executes(ctx -> unmodelled(ctx.getSource(),
                        com.voidreclaimer.debug.UnmodelledFit.next(EntityArgument.getPlayer(ctx, "player"), picks.get()))))
                .then(Commands.literal("all").executes(ctx -> unmodelled(ctx.getSource(),
                        com.voidreclaimer.debug.UnmodelledFit.all(EntityArgument.getPlayer(ctx, "player"), picks.get()))));
    }

    /** {@code body fit <player> unmodelled|modules list|next|all} ({@code debug.UnmodelledFit}): sends its lines. */
    private static int unmodelled(CommandSourceStack source, java.util.List<String> lines) {
        for (String line : lines) {
            source.sendSuccess(() -> Component.literal(line), false);
        }
        return lines.size();
    }

    /** {@code body hudlink <player> fit [link]}: fits a HUD Link made from nothing in the player's core, by {@code body.HudLinks}'s rules. */
    private static int fitHudLink(CommandSourceStack source, ServerPlayer player, net.minecraft.world.item.ItemStack link) {
        var id = net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(link.getItem());
        boolean swap = com.voidreclaimer.body.HudLinks.upgrades(com.voidreclaimer.body.Bodies.data(player), link);
        var fit = com.voidreclaimer.body.HudLinks.fit(player, link);
        if (fit != com.voidreclaimer.body.HudLinks.Fit.OK) {
            source.sendFailure(Component.literal(id + " not fitted: " + fit));
            return 0;
        }
        source.sendSuccess(() -> Component.literal(id + " fitted in " + player.getScoreboardName() + "'s core"
                + (swap ? ", in place of the Link there, which went into the inventory" : "")), true);
        return 1;
    }

    /** {@code body hudlink <player> remove}: takes the HUD Link off the player's core into the inventory. */
    private static int removeHudLink(CommandSourceStack source, ServerPlayer player) {
        var removed = com.voidreclaimer.body.HudLinks.remove(player);
        if (removed.isEmpty()) {
            source.sendFailure(Component.literal("No core of " + player.getScoreboardName() + "'s carries a HUD Link"));
            return 0;
        }
        source.sendSuccess(() -> Component.literal(net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(removed.getItem())
                + " taken off " + player.getScoreboardName() + "'s core into the inventory"), true);
        return 1;
    }

    /** {@code body hudlink <player> status}: the old-world gift's state ({@code body.HudLinkGifts}), each core mount and whether its core carries a HUD Link, then whether the HUD counts one. */
    private static int hudLinkStatus(CommandSourceStack source, ServerPlayer player) {
        var gift = com.voidreclaimer.body.HudLinkGifts.of(player);
        source.sendSuccess(() -> Component.literal("Old-world Link: looked at " + (gift.looked() ? "yes" : "no") + ", owed " + (gift.owed() ? "yes" : "no")), false);
        for (String line : com.voidreclaimer.body.HudLinks.statusLines(Bodies.data(player))) {
            source.sendSuccess(() -> Component.literal(line), false);
        }
        return com.voidreclaimer.body.HudLinks.fitted(player) ? 1 : 0;
    }

    /** The module kinds fitted on a socket, for the command's suggestions. */
    private static java.util.List<String> modulesOn(ServerPlayer player, String socket) {
        return Bodies.data(player).modules().keySet().stream().filter(mount -> mount.socket().equals(socket))
                .map(mount -> mount.kind().getSerializedName()).distinct().toList();
    }

    /** {@code body get}'s first line: the player's size class, mass of its budget, inventory slots and top speed. */
    public static Component bodyLine(ServerPlayer player) {
        BodyStats stats = Bodies.stats(player);
        return Component.translatable("commands.void_reclaimer.body.get", player.getDisplayName(),
                Component.translatable("body." + stats.size().location().getNamespace() + ".size." + stats.size().location().getPath()),
                format(stats.mass()), format(stats.massBudget()), stats.inventorySlots(),
                format((float) (stats.flight().maxSpeed() * 20)));
    }

    private static int getBody(CommandSourceStack source, ServerPlayer player) {
        Component line = bodyLine(player);
        source.sendSuccess(() -> line, false);
        String unread = com.voidreclaimer.debug.UnreadReadout.body(Bodies.data(player).unread());
        source.sendSuccess(() -> Component.literal(unread), false);
        java.util.List<com.voidreclaimer.body.BodyData> bodies = Bodies.data(player).bodies();
        for (int depth = 1; depth < bodies.size(); depth++) {
            String docked = com.voidreclaimer.debug.UnreadReadout.docked(depth, bodies.get(depth));
            source.sendSuccess(() -> Component.literal(docked), false);
        }
        return Bodies.stats(player).inventorySlots();
    }

    /** The player's Backup Core list as the server keeps it: listed cores, the waiting line and any admit pending. Returns the listed count. */
    private static int listCores(CommandSourceStack source, ServerPlayer player) {
        com.voidreclaimer.core.BackupCoreList list = BackupCores.list(player);
        source.sendSuccess(() -> Component.translatable("commands.void_reclaimer.core.list", player.getDisplayName(),
                list.cores().size(), com.voidreclaimer.core.BackupCoreList.MAX_CORES, list.waiting().size()), false);
        int index = 0;
        for (com.voidreclaimer.core.BackupCoreList.Entry entry : list.cores()) {
            int number = ++index;
            boolean selected = list.selected().filter(entry.pos()::equals).isPresent();
            source.sendSuccess(() -> Component.translatable(selected ? "commands.void_reclaimer.core.list.selected"
                    : "commands.void_reclaimer.core.list.entry", number, coreLine(entry)), false);
            really(source, player, entry);
        }
        index = 0;
        for (com.voidreclaimer.core.BackupCoreList.Entry entry : list.waiting()) {
            int place = ++index;
            source.sendSuccess(() -> Component.translatable("commands.void_reclaimer.core.list.waiting", place, coreLine(entry)), false);
            really(source, player, entry);
        }
        int ticks = BackupCores.ticksToAdmit(player);
        if (ticks >= 0) {
            source.sendSuccess(() -> Component.translatable("commands.void_reclaimer.core.list.admit", ticks), false);
        }
        return list.cores().size();
    }

    /** Under a row of {@code core list}: what is really at its place (idea i111). Plain words, as the other debug readouts are. */
    private static void really(CommandSourceStack source, ServerPlayer player, com.voidreclaimer.core.BackupCoreList.Entry entry) {
        String line = "     " + com.voidreclaimer.debug.CoreRows.really(source.getServer(), player.getUUID(), entry);
        source.sendSuccess(() -> Component.literal(line), false);
        String spot = com.voidreclaimer.debug.CoreRows.spot(source.getServer(), entry);
        if (spot != null) {
            source.sendSuccess(() -> Component.literal("     " + spot), false);
        }
    }

    private static Component coreLine(com.voidreclaimer.core.BackupCoreList.Entry entry) {
        net.minecraft.core.BlockPos pos = entry.pos().pos();
        return Component.translatable("commands.void_reclaimer.core.list.core", entry.name(),
                pos.getX() + " " + pos.getY() + " " + pos.getZ(), entry.pos().dimension().location().toString(), entry.charges(),
                entry.core().map(java.util.UUID::toString).orElse("-"));
    }

    /**
     * Queues a job whose result can't be read back (a gone mod's item, kept as saved), which took nothing, behind what is queued: to see the
     * queue's mark and the job waiting behind the others for its mod (i146). A cancel takes it away.
     */
    private static int queueUnreadable(CommandSourceStack source, ServerPlayer player) {
        ReplicatorData data = Replicator.data(player);
        if (data.jobs().size() >= ReplicatorData.MAX_JOBS) {
            source.sendFailure(Component.literal("The Replicator's queue is full"));
            return 0;
        }
        java.util.List<com.voidreclaimer.replicator.ReplicatorJob> jobs = new java.util.ArrayList<>(data.jobs());
        jobs.add(new com.voidreclaimer.replicator.ReplicatorJob(VoidReclaimer.id("replicator/unreadable"), java.util.List.of(),
                com.voidreclaimer.replicator.DustCost.NONE, java.util.List.of(), Optional.empty(), 0, 200,
                java.util.List.of(com.voidreclaimer.debug.UnreadReadout.unreadableItem(false)), java.util.List.of())
                .withId(com.voidreclaimer.replicator.ReplicatorLogic.freshId(data.jobs(), player.getRandom().nextInt())));
        Replicator.store(player, data.withJobs(jobs));
        source.sendSuccess(() -> Component.literal("Queued a job that can't be read back for " + player.getScoreboardName()), true);
        return 1;
    }

    /**
     * Gives the Fabricator at {@code pos} an item it can't read (an id that names nothing, or a component that does), kept with
     * its output as a gone mod's would be: to see its unread count, the break warning and the save. Returns what it now holds unread.
     */
    /** {@code fabricator info <pos>}: one Fabricator's modes, last push, orders, dust sources and jobs ({@code fabricator/FabricatorInfo}). */
    private static int fabricatorInfo(CommandSourceStack source, net.minecraft.core.BlockPos pos) {
        if (!(source.getLevel().getBlockEntity(pos) instanceof com.voidreclaimer.fabricator.FabricatorBlockEntity fabricator)) {
            source.sendFailure(Component.literal("No Fabricator at " + pos.toShortString()));
            return 0;
        }
        com.voidreclaimer.fabricator.FabricatorInfo.lines(source.getLevel(), fabricator).forEach(line -> source.sendSuccess(() -> Component.literal(line), false));
        return fabricator.jobs().size();
    }

    /** {@code fabricator sort <pos> <item>}: which container of its storage the item would go into, and why ({@code fabricator/FabricatorSort}). */
    private static int fabricatorSort(CommandSourceStack source, net.minecraft.core.BlockPos pos, net.minecraft.world.item.ItemStack stack) {
        if (!(source.getLevel().getBlockEntity(pos) instanceof com.voidreclaimer.fabricator.FabricatorBlockEntity fabricator)) {
            source.sendFailure(Component.literal("No Fabricator at " + pos.toShortString()));
            return 0;
        }
        java.util.List<String> lines = com.voidreclaimer.fabricator.FabricatorSort.lines(source.getLevel(), fabricator, stack);
        lines.forEach(line -> source.sendSuccess(() -> Component.literal(line), false));
        return lines.size();
    }

    /** {@code debug unreadable plant <pos> <id|component> [key]}: the kind, then a key among the lists of the block at {@code pos}. */
    private static com.mojang.brigadier.builder.LiteralArgumentBuilder<CommandSourceStack> plantKind(String name, boolean component) {
        return Commands.literal(name)
                .executes(ctx -> plantUnreadable(ctx, component, null))
                .then(Commands.argument("key", StringArgumentType.word())
                        .suggests((ctx, builder) -> SharedSuggestionProvider.suggest(
                                ctx.getSource().getLevel().getBlockEntity(net.minecraft.commands.arguments.coordinates.BlockPosArgument.getBlockPos(ctx, "pos"))
                                        instanceof com.voidreclaimer.registry.KeepsUnread keeps
                                        ? keeps.keptLists().stream().map(com.voidreclaimer.registry.KeepsUnread.KeptList::key).toList() : java.util.List.of(), builder))
                        .executes(ctx -> plantUnreadable(ctx, component, StringArgumentType.getString(ctx, "key"))));
    }

    private static int plantUnreadable(com.mojang.brigadier.context.CommandContext<CommandSourceStack> ctx, boolean component, @javax.annotation.Nullable String key)
            throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        return com.voidreclaimer.debug.UnreadablePlant.plant(ctx.getSource(),
                net.minecraft.commands.arguments.coordinates.BlockPosArgument.getLoadedBlockPos(ctx, "pos"), component, key);
    }

    private static int fabricatorUnreadable(CommandSourceStack source, net.minecraft.core.BlockPos pos, boolean component) {
        if (!(source.getLevel().getBlockEntity(pos) instanceof com.voidreclaimer.fabricator.FabricatorBlockEntity fabricator)) {
            source.sendFailure(Component.literal("No Fabricator at " + pos.toShortString()));
            return 0;
        }
        fabricator.keepUnread(java.util.List.of(com.voidreclaimer.debug.UnreadReadout.unreadableItem(component)));
        int held = fabricator.unreadHeld();
        source.sendSuccess(() -> Component.literal("The Fabricator at " + pos.toShortString() + " keeps an item with "
                + (component ? "a component" : "an id") + " that can't be read; it holds " + held + " unread"), true);
        return held;
    }

    /** How many queued jobs and output items the player's Replicator keeps that can't be read. Returns their count. */
    private static int replicatorUnread(CommandSourceStack source, ServerPlayer player) {
        ReplicatorData data = Replicator.data(player);
        String line = com.voidreclaimer.debug.UnreadReadout.replicator(data.unreadJobs(), data.unreadItems());
        source.sendSuccess(() -> Component.literal(line), false);
        return data.unreadJobs().size() + data.unreadItems().size();
    }

    /** The player's log of systems that came online, oldest first (debug/SystemsReadout). Returns how many it holds. */
    private static int listSystems(CommandSourceStack source, ServerPlayer player) {
        com.voidreclaimer.body.OnlineSystems log = com.voidreclaimer.body.SystemsLog.data(player);
        for (String line : com.voidreclaimer.debug.SystemsReadout.lines(log)) {
            source.sendSuccess(() -> Component.literal(line), false);
        }
        return log.online().size();
    }

    /**
     * Takes every entry with {@code id} out of the player's log of systems online and sends the log to the player. The server's next look
     * (about once a second) logs it again if the body still has it, with its event, as the first time. Returns how many entries went.
     */
    private static int forgetSystem(CommandSourceStack source, ServerPlayer player, ResourceLocation id) {
        com.voidreclaimer.body.OnlineSystems log = com.voidreclaimer.body.SystemsLog.data(player);
        com.voidreclaimer.body.OnlineSystems after = log.without(id);
        int gone = log.online().size() - after.online().size();
        if (gone == 0) {
            source.sendFailure(Component.literal(player.getScoreboardName() + "'s log of systems online has no " + id));
            return 0;
        }
        storeSystems(player, after);
        source.sendSuccess(() -> Component.literal("Forgot " + id + " in " + player.getScoreboardName()
                + "'s log of systems online; the next look logs it again if the body has it"), true);
        return gone;
    }

    /** Empties the player's log of systems online; the server's next look logs the body's frame and sensors again. Returns how many went. */
    private static int clearSystems(CommandSourceStack source, ServerPlayer player) {
        int gone = com.voidreclaimer.body.SystemsLog.data(player).online().size();
        storeSystems(player, com.voidreclaimer.body.OnlineSystems.EMPTY);
        source.sendSuccess(() -> Component.literal("Cleared " + gone + (gone == 1 ? " system" : " systems") + " from " + player.getScoreboardName()
                + "'s log of systems online; the next look logs the body's frame and sensors again"), true);
        return gone;
    }

    private static void storeSystems(ServerPlayer player, com.voidreclaimer.body.OnlineSystems log) {
        player.setData(ModAttachments.ONLINE_SYSTEMS, log);
    }

    private static int chargeCores(CommandSourceStack source, ServerPlayer player) {
        int count = BackupCores.fillAll(player);
        source.sendSuccess(() -> Component.translatable("commands.void_reclaimer.core.charged", count, player.getDisplayName()), true);
        return count;
    }

    private static final int DEFAULT_LOCATE_RANGE = 4096;

    private static int getDust(CommandSourceStack source, ServerPlayer player) {
        DustData dust = player.getData(ModAttachments.DUST);
        MutableComponent list = Component.empty();
        for (DustKinds.Entry entry : DustKinds.all(source.registryAccess())) {
            if (!list.getSiblings().isEmpty()) {
                list.append(", ");
            }
            list.append(Component.translatable("commands.void_reclaimer.dust.amount",
                    entry.kind().displayName(entry.id()), format(dust.get(entry.id()))));
        }
        source.sendSuccess(() -> Component.translatable("commands.void_reclaimer.dust.get", player.getDisplayName(), list), false);
        return Mth.floor(dust.total());
    }

    private static int setDust(CommandSourceStack source, ServerPlayer player, ResourceLocation kindId, float amount) {
        ResourceLocation kind = dustKind(source, kindId);
        if (kind == null) {
            source.sendFailure(Component.translatable("commands.void_reclaimer.dust.unknown_kind", kindId.toString()));
            return 0;
        }
        float clamped = Math.min(amount, DustData.capacity(player));
        player.setData(ModAttachments.DUST, player.getData(ModAttachments.DUST).with(kind, clamped));
        // A setup command stands in for having gathered it, so milestones still unlock in test worlds.
        com.voidreclaimer.dust.DustLedger.raiseTo(player, kind, clamped);
        source.sendSuccess(() -> Component.translatable("commands.void_reclaimer.dust.set", player.getDisplayName(),
                DustKinds.name(source.registryAccess(), kind), format(clamped)), true);
        return Mth.floor(clamped);
    }

    /** A dust kind from what was typed: a bare name (no namespace) is ours, as {@code dust set} reads it; null when no such kind is registered. */
    @javax.annotation.Nullable
    private static ResourceLocation dustKind(CommandSourceStack source, ResourceLocation typed) {
        ResourceLocation kind = typed.getNamespace().equals("minecraft") && DustKinds.get(source.registryAccess(), typed) == null
                ? VoidReclaimer.id(typed.getPath()) : typed;
        return DustKinds.get(source.registryAccess(), kind) == null ? null : kind;
    }

    /** {@code dust locate [kind] [range]}: the nearest cloud of any kind, or of the one kind {@code typedKind} names (null for any). */
    private static int locate(CommandSourceStack source, int range, @javax.annotation.Nullable ResourceLocation typedKind) {
        DustField field = DustField.of(source.getLevel());
        if (field == null) {
            source.sendFailure(Component.translatable("commands.void_reclaimer.dust.no_field"));
            return 0;
        }
        ResourceLocation kind = null;
        if (typedKind != null) {
            kind = dustKind(source, typedKind);
            if (kind == null) {
                source.sendFailure(Component.translatable("commands.void_reclaimer.dust.unknown_kind", typedKind.toString()));
                return 0;
            }
        }
        // As the dust is seen: near a black hole the field's own centre and distance are off by up to about three times.
        ResourceLocation wanted = kind;
        Optional<DustField.Sighting> cloud = wanted == null
                ? field.sight(source.getPosition(), range, false)
                : field.sight(source.getPosition(), range, false, one -> one.kind().equals(wanted));
        if (cloud.isEmpty()) {
            source.sendFailure(wanted == null
                    ? Component.translatable("commands.void_reclaimer.dust.locate.none", range)
                    : Component.translatable("commands.void_reclaimer.dust.locate.none_kind", DustKinds.name(source.registryAccess(), wanted), range));
            return 0;
        }
        DustField.Sighting seen = cloud.get();
        Vec3 center = seen.centre();
        String centerText = String.format(Locale.ROOT, "%d %d %d", Mth.floor(center.x), Mth.floor(center.y), Mth.floor(center.z));
        int distance = Mth.floor(seen.distance());
        source.sendSuccess(() -> Component.translatable("commands.void_reclaimer.dust.locate", DustKinds.name(source.registryAccess(), seen.cloud().kind()),
                centerText, Mth.floor(seen.cloud().radius()), distance), false);
        return distance;
    }

    private static int getEnergy(CommandSourceStack source, ServerPlayer player) {
        EnergyData data = player.getData(ModAttachments.ENERGY);
        source.sendSuccess(() -> Component.translatable("commands.void_reclaimer.energy.get",
                player.getDisplayName(), format(data.energy()), format(data.capacity()),
                Component.translatable(data.lowPower() ? "commands.void_reclaimer.energy.low_power" : "commands.void_reclaimer.energy.online")), false);
        return Mth.floor(data.energy());
    }

    private static int setEnergy(CommandSourceStack source, ServerPlayer player, float amount) {
        EnergyData old = player.getData(ModAttachments.ENERGY);
        float energy = Math.min(amount, old.capacity());
        Energy.update(player, new EnergyData(energy, old.capacity(), energy <= 0f || old.lowPower()), true);
        source.sendSuccess(() -> Component.translatable("commands.void_reclaimer.energy.set",
                player.getDisplayName(), format(energy)), true);
        return Mth.floor(energy);
    }

    private static String format(float value) {
        return String.format(Locale.ROOT, "%.1f", value);
    }

    /**
     * {@code debug use <pos> [face] [sneak]} (aim-face, 2026-12-20): {@code node} uses {@code face}, or the open face nearest the eyes
     * when it is null, and takes {@code sneak}; the node at the position also takes each face's name.
     */
    private static com.mojang.brigadier.builder.ArgumentBuilder<CommandSourceStack, ?> useFace(
            com.mojang.brigadier.builder.ArgumentBuilder<CommandSourceStack, ?> node, @javax.annotation.Nullable net.minecraft.core.Direction face) {
        node.executes(ctx -> com.voidreclaimer.debug.DebugUse.command(ctx.getSource(), ctx.getSource().getPlayerOrException(),
                        net.minecraft.commands.arguments.coordinates.BlockPosArgument.getLoadedBlockPos(ctx, "pos"), face, false))
                .then(Commands.literal("sneak")
                        .executes(ctx -> com.voidreclaimer.debug.DebugUse.command(ctx.getSource(), ctx.getSource().getPlayerOrException(),
                                net.minecraft.commands.arguments.coordinates.BlockPosArgument.getLoadedBlockPos(ctx, "pos"), face, true)));
        if (face == null) {
            for (net.minecraft.core.Direction each : net.minecraft.core.Direction.values()) {
                node.then(useFace(Commands.literal(each.getName()), each));
            }
        }
        return node;
    }

    /** {@code debug look <pos> <face>} (aim-face, 2026-12-20): adds one literal per face to {@code node}, aiming at that face of the block the point is in. */
    private static com.mojang.brigadier.builder.ArgumentBuilder<CommandSourceStack, ?> lookFaces(
            com.mojang.brigadier.builder.ArgumentBuilder<CommandSourceStack, ?> node) {
        for (net.minecraft.core.Direction face : net.minecraft.core.Direction.values()) {
            node.then(Commands.literal(face.getName()).executes(ctx -> com.voidreclaimer.debug.DebugLook.face(ctx.getSource(), ctx.getSource().getPlayerOrException(),
                    BlockPos.containing(net.minecraft.commands.arguments.coordinates.Vec3Argument.getVec3(ctx, "pos")), face)));
        }
        return node;
    }
}
