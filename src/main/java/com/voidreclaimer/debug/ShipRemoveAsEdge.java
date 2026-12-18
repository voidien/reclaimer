package com.voidreclaimer.debug;

import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.api.event.BlackHoleCrossedEvent;
import com.voidreclaimer.api.event.BodyHoldEvent;
import com.voidreclaimer.api.event.MainBodyGoneEvent;
import com.voidreclaimer.api.event.ShipCrossedBlackHoleEvent;
import com.voidreclaimer.blackhole.BlackHolePull;
import com.voidreclaimer.blackhole.BlackHoleShips;
import com.voidreclaimer.blackhole.BlackHoles;
import com.voidreclaimer.ship.Ships;
import dev.ryanhcode.sable.api.sublevel.ServerSubLevelContainer;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.api.sublevel.SubLevelObserver;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import dev.ryanhcode.sable.sublevel.SubLevel;
import dev.ryanhcode.sable.sublevel.storage.SubLevelRemovalReason;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.WeakHashMap;
import javax.annotation.Nullable;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;

/**
 * {@code debug ship remove-as-edge [ship]} (backlog item n1201d-debug-sable-remove): takes the vessel under the crosshair, or the one named
 * by its id, its first eight characters or its name, as a black hole's edge takes one, through the edge's own entry
 * ({@link BlackHoleShips#takeNow}), by the black hole nearest it: addons are asked ({@link ShipCrossedBlackHoleEvent}), and one taken is
 * removed as {@code REMOVED} with every block, its crew and all else aboard going with it. Destructive: a body aboard is taken too. The
 * chat says what went and which events were heard while it went, so a check of what addons and the HUD hear needs no flight into a hole.
 */
@EventBusSubscriber(modid = VoidReclaimer.MOD_ID)
public final class ShipRemoveAsEdge {
    /** What was heard during the take running now, by event, in order; null when none runs. Server thread only. */
    @Nullable
    private static Map<String, Integer> heard;
    /** The containers this tool watches for removals; an observer stays on its container, idle unless a take runs. */
    private static final Set<ServerSubLevelContainer> WATCHED = Collections.newSetFromMap(new WeakHashMap<>());

    private ShipRemoveAsEdge() {}

    /** What one take did: whether the vessel went, and what was heard, each event with its count, in the order first heard. */
    public record Result(String vessel, boolean taken, Map<String, Integer> heard) {}

    public static LiteralArgumentBuilder<CommandSourceStack> node() {
        return Commands.literal("ship").then(Commands.literal("remove-as-edge")
                .executes(ctx -> run(ctx.getSource(), null))
                .then(Commands.argument("ship", StringArgumentType.greedyString())
                        .suggests((ctx, builder) -> SharedSuggestionProvider.suggest(names(ctx.getSource().getLevel()), builder))
                        .executes(ctx -> run(ctx.getSource(), StringArgumentType.getString(ctx, "ship")))));
    }

    private static int run(CommandSourceStack source, @Nullable String name) throws CommandSyntaxException {
        ServerLevel level = source.getLevel();
        ServerSubLevel ship;
        if (name == null) {
            ServerPlayer player = source.getPlayerOrException();
            DebugReadout.Target target = DebugReadout.target(level, player.getEyePosition(), player.getLookAngle());
            ship = target.pos() == null ? null : Ships.shipAt(level, target.pos());
            if (ship == null || ship.isRemoved()) {
                source.sendFailure(Component.literal("Look at a vessel's block (within " + (int) DebugReadout.REACH + " blocks), or name one: no vessel taken"));
                return 0;
            }
        } else {
            ship = find(level, name.trim());
            if (ship == null) {
                source.sendFailure(Component.literal("No loaded vessel here with the id or name " + name + ": no vessel taken"));
                return 0;
            }
        }
        var at = ship.logicalPose().position();
        BlackHoles.Hole hole = BlackHolePull.nearest(level, at.x(), at.z());
        String label = ShipSpeed.vessel(ship.getName(), ship.getUniqueId());
        if (hole == null) {
            source.sendFailure(Component.literal(label + " has no black hole near it in this level (vessels are taken only in deep space): no vessel taken"));
            return 0;
        }
        Result result = take(ship, hole);
        String where = String.format(Locale.ROOT, "the %s at %.0f %.0f %.0f (edge %.1f)", hole.kindId(), hole.centre().x, hole.centre().y,
                hole.centre().z, hole.edge());
        String events = heardLine(result.heard());
        if (result.taken()) {
            source.sendSuccess(() -> Component.literal("Took " + label + " (" + ship.getUniqueId() + ") as " + where + "'s edge does, blocks, crew and all aboard"), true);
        } else {
            source.sendFailure(Component.literal("An addon spared " + label + " from " + where + ": nothing removed"));
        }
        source.sendSuccess(() -> Component.literal("Heard: " + events), false);
        return result.taken() ? 1 : 0;
    }

    /**
     * Takes {@code ship} into {@code hole} through the edge's own entry ({@link BlackHoleShips#takeNow}), recording what is heard while it
     * does. Server thread, outside any physics step, as the edge's entry asks.
     */
    public static Result take(ServerSubLevel ship, BlackHoles.Hole hole) {
        String label = ShipSpeed.vessel(ship.getName(), ship.getUniqueId());
        if (ship.getLevel() instanceof ServerLevel level) {
            watch(SubLevelContainer.getContainer(level));
        }
        Map<String, Integer> now = new LinkedHashMap<>();
        heard = now;
        boolean taken;
        try {
            taken = BlackHoleShips.takeNow(ship, hole);
        } finally {
            heard = null;
        }
        return new Result(label, taken, now);
    }

    /** "ShipCrossedBlackHoleEvent, Sable removal REMOVED, BlackHoleCrossedEvent x2" or "nothing". */
    static String heardLine(Map<String, Integer> heard) {
        if (heard.isEmpty()) {
            return "nothing";
        }
        List<String> parts = new ArrayList<>();
        heard.forEach((what, count) -> parts.add(count == 1 ? what : what + " x" + count));
        return String.join(", ", parts);
    }

    private static void hear(String what) {
        if (heard != null) {
            heard.merge(what, 1, Integer::sum);
        }
    }

    private static void watch(@Nullable ServerSubLevelContainer container) {
        if (container == null || !WATCHED.add(container)) {
            return;
        }
        container.addObserver(new SubLevelObserver() {
            @Override
            public void onSubLevelAdded(SubLevel ship) {}

            @Override
            public void onSubLevelRemoved(SubLevel ship, SubLevelRemovalReason reason) {
                hear("Sable removal " + reason);
            }
        });
    }

    @SubscribeEvent(priority = EventPriority.LOWEST, receiveCanceled = true)
    static void onShipCrossed(ShipCrossedBlackHoleEvent event) {
        hear("ShipCrossedBlackHoleEvent" + (event.isCanceled() ? " (cancelled)" : ""));
    }

    @SubscribeEvent(priority = EventPriority.LOWEST, receiveCanceled = true)
    static void onCrossed(BlackHoleCrossedEvent event) {
        hear("BlackHoleCrossedEvent" + (event.isCanceled() ? " (cancelled)" : ""));
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    static void onLetGo(BodyHoldEvent.Leave event) {
        hear("BodyHoldEvent.Leave");
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    static void onGone(MainBodyGoneEvent event) {
        hear("MainBodyGoneEvent");
    }

    @Nullable
    private static ServerSubLevel find(ServerLevel level, String name) {
        ServerSubLevelContainer container = SubLevelContainer.getContainer(level);
        if (container == null) {
            return null;
        }
        for (var sub : container.getAllSubLevels()) {
            if (sub instanceof ServerSubLevel ship && !ship.isRemoved()) {
                UUID id = ship.getUniqueId();
                if (id.toString().equals(name) || id.toString().startsWith(name) && name.length() >= 8 || name.equals(ship.getName())) {
                    return ship;
                }
            }
        }
        return null;
    }

    private static List<String> names(ServerLevel level) {
        List<String> names = new ArrayList<>();
        ServerSubLevelContainer container = SubLevelContainer.getContainer(level);
        if (container != null) {
            for (var sub : container.getAllSubLevels()) {
                if (sub instanceof ServerSubLevel ship && !ship.isRemoved()) {
                    names.add(ship.getName() == null || ship.getName().isBlank() ? ship.getUniqueId().toString() : ship.getName());
                }
            }
        }
        return names;
    }
}
