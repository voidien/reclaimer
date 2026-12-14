package com.voidreclaimer.body;

import com.voidreclaimer.api.body.HudLink;
import com.voidreclaimer.api.body.ModuleKind;
import com.voidreclaimer.registry.ModDataComponents;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import javax.annotation.Nullable;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;

/**
 * The HUD Link in the body's core (docs/design/ui.md, "HUD Link"): fitting it, taking it off, and keeping it when the core it rides on is
 * swapped. The Link is a data component on the core module's stack ({@link HudLink}), so it goes wherever that core goes: into the inventory
 * with a core taken out, into a wreck, back with the core, and into a new frame with the core module that rides there. Swapping the core
 * module for another moves it to the new core, unless that one brings its own. Server side; {@link #fitted} reads the synced body on both sides.
 */
public final class HudLinks {
    /** What {@link #fit} did. */
    public enum Fit {
        OK,
        /** The stack is not in {@code #void_reclaimer:hud_links}. */
        NOT_A_LINK,
        /** The body has no core to carry it. */
        NO_CORE,
        /** A working core already carries one. */
        ALREADY,
        /** The core that runs the body is a flown drone body's own, which goes home without the player's things. */
        DRONE_BODY
    }

    private HudLinks() {}

    /** Whether a working core of {@code entity}'s body carries a HUD Link: either core of a Titan; with a body docked, the docked body's. */
    public static boolean fitted(LivingEntity entity) {
        return HudLink.fitted(Bodies.data(entity));
    }

    /** Fits one of {@code link} in {@code player}'s core and takes it from the stack, or says why not and leaves the stack alone. */
    public static Fit fit(ServerPlayer player, ItemStack link) {
        BodyData body = Bodies.data(player);
        Fit check = canFit(body, link);
        if (check != Fit.OK) {
            return check;
        }
        Bodies.store(player, withLink(body, link));
        link.shrink(1);
        return Fit.OK;
    }

    /**
     * Takes the HUD Link off {@code player}'s core into the inventory (dropped when it is full) and gives back what came off, or empty when
     * no core carries one. A working core's first; else a frame's idle core's.
     */
    public static ItemStack remove(ServerPlayer player) {
        BodyData body = Bodies.data(player);
        Optional<BodyData> without = removed(body);
        if (without.isEmpty()) {
            return ItemStack.EMPTY;
        }
        ItemStack link = carried(body).map(HudLink::stack).orElse(ItemStack.EMPTY);
        Bodies.store(player, without.get());
        ItemStack given = link.copy();
        Bodies.giveBack(player, -1, link);
        return given;
    }

    // ---- the Body tab's socket ------------------------------------------------------------------------------

    /**
     * The Body tab's socket: fits one HUD Link from the player's inventory slot {@code slot} in the core, or tells the player why not in the
     * action bar and changes nothing. A spectator, a slot out of the inventory's range or an empty slot changes nothing either. Gives back
     * whether it went in.
     */
    public static boolean fitFromInventory(ServerPlayer player, int slot) {
        if (player.isSpectator()) {
            tell(player, SPECTATOR);
            return false;
        }
        var items = player.getInventory().items;
        if (slot < 0 || slot >= items.size() || items.get(slot).isEmpty()) {
            return false;
        }
        Fit fit = fit(player, items.get(slot));
        if (fit != Fit.OK) {
            tell(player, messageKey(fit));
            return false;
        }
        return true;
    }

    /**
     * The Body tab's [Remove]: takes the HUD Link off the core into the inventory, or refuses when no slot can take it (it is never dropped,
     * so a full inventory loses nothing and makes nothing). A spectator changes nothing. Gives back whether it came off.
     */
    public static boolean removeToInventory(ServerPlayer player) {
        if (player.isSpectator()) {
            tell(player, SPECTATOR);
            return false;
        }
        Optional<HudLink> link = carried(Bodies.data(player));
        if (link.isEmpty()) {
            return false;
        }
        var inventory = player.getInventory();
        if (inventory.getSlotWithRemainingSpace(link.get().stack()) < 0 && inventory.getFreeSlot() < 0) {
            tell(player, NO_ROOM);
            return false;
        }
        return !remove(player).isEmpty();
    }

    /** What a player is told when a HUD Link can't be fitted for {@code fit}; null for {@link Fit#OK}. */
    @Nullable
    public static String messageKey(Fit fit) {
        return fit == Fit.OK ? null : "message.void_reclaimer.hud_link." + fit.name().toLowerCase(java.util.Locale.ROOT);
    }

    /** Said to a spectator who tries the socket. */
    public static final String SPECTATOR = "message.void_reclaimer.hud_link.spectator";
    /** Said when the inventory has no slot for a Link taken out. */
    public static final String NO_ROOM = "message.void_reclaimer.hud_link.no_room";

    private static void tell(ServerPlayer player, String key) {
        player.displayClientMessage(net.minecraft.network.chat.Component.translatable(key).withStyle(net.minecraft.ChatFormatting.GRAY), true);
    }

    /**
     * The core mount the Body tab shows the HUD Link socket on: the body's own core that carries the Link, else the core one would go on
     * ({@link #withLink}). Null with no core, or with a body docked in the frame (the tab shows the frame, and the Link goes on the docked
     * body's core).
     */
    @Nullable
    public static BodyData.Mount socket(BodyData body) {
        if (body.docked() != null) {
            return null;
        }
        List<BodyData.Mount> cores = cores(body);
        for (BodyData.Mount mount : cores) {
            if (HudLink.carries(body.module(mount))) {
                return mount;
            }
        }
        return cores.isEmpty() ? null : cores.getFirst();
    }

    // ---- pure, on the body ----------------------------------------------------------------------------------

    /** Whether {@code link} could be fitted in {@code body} now. */
    public static Fit canFit(BodyData body, ItemStack link) {
        if (!HudLink.isLink(link)) {
            return Fit.NOT_A_LINK;
        }
        if (HudLink.fitted(body)) {
            return Fit.ALREADY;
        }
        BodyData running = Docking.innermost(body);
        if (cores(running).isEmpty()) {
            return Fit.NO_CORE;
        }
        return BodyRules.droneBody(running) ? Fit.DRONE_BODY : Fit.OK;
    }

    /** {@code body} with one of {@code link} on the first core of the body that runs it (the innermost docked); checked with {@link #canFit}. */
    static BodyData withLink(BodyData body, ItemStack link) {
        if (body.docked() != null) {
            return body.withDocked(withLink(body.docked(), link));
        }
        BodyData.Mount mount = cores(body).getFirst();
        return body.withModule(mount, carrying(body.module(mount), HudLink.of(link)));
    }

    /** The HUD Link a core of {@code body} carries, innermost body first, if any. */
    static Optional<HudLink> carried(BodyData body) {
        List<BodyData> bodies = new ArrayList<>(body.bodies());
        java.util.Collections.reverse(bodies);
        for (BodyData at : bodies) {
            for (BodyData.Mount mount : cores(at)) {
                HudLink link = at.module(mount).get(ModDataComponents.HUD_LINK.get());
                if (link != null) {
                    return Optional.of(link);
                }
            }
        }
        return Optional.empty();
    }

    /** {@code body} with the HUD Link {@link #carried} taken off its core, or empty when none carries one. */
    static Optional<BodyData> removed(BodyData body) {
        if (body.docked() != null) {
            Optional<BodyData> inner = removed(body.docked());
            if (inner.isPresent()) {
                return Optional.of(body.withDocked(inner.get()));
            }
        }
        for (BodyData.Mount mount : cores(body)) {
            ItemStack core = body.module(mount);
            if (HudLink.carries(core)) {
                return Optional.of(body.withModule(mount, without(core)));
            }
        }
        return Optional.empty();
    }

    /**
     * A swap of the core ({@code before} to {@code change}): when the body's own cores carried a HUD Link before and carry none after, and a
     * core that left carries it, the Link moves off that core onto a new core, {@code preferred}'s if it holds one, else the first. Nothing is
     * made or lost: a new core that brings its own Link keeps it, and the old core then keeps its own. A body with no core left keeps it on
     * the core that left.
     */
    public static BodyRules.Change keepOnSwap(BodyData before, BodyRules.Change change, @Nullable BodyData.Mount preferred) {
        BodyData after = change.body();
        if (!ownCoresCarry(before) || ownCoresCarry(after)) {
            return change;
        }
        List<BodyData.Mount> cores = cores(after);
        if (cores.isEmpty()) {
            return change;
        }
        List<ItemStack> returned = new ArrayList<>(change.returned());
        for (int i = 0; i < returned.size(); i++) {
            ItemStack left = returned.get(i);
            HudLink link = left.get(ModDataComponents.HUD_LINK.get());
            if (link != null && Parts.module(left) != null && Parts.module(left).kind() == ModuleKind.CORE) {
                BodyData.Mount to = preferred != null && cores.contains(preferred) ? preferred : cores.getFirst();
                returned.set(i, without(left));
                return new BodyRules.Change(after.withModule(to, carrying(after.module(to), link)), returned);
            }
        }
        return change;
    }

    /**
     * What {@code body hudlink status} says: one line for each core mount of each body (a docked one after its frame's, marked so), with the
     * Link it carries or "no Link", then whether the HUD counts one ({@link HudLink#fitted}).
     */
    public static List<String> statusLines(BodyData body) {
        List<String> lines = new ArrayList<>();
        int depth = 0;
        for (BodyData at : body.bodies()) {
            String docked = depth++ == 0 ? "" : "docked: ";
            for (BodyData.Mount mount : cores(at)) {
                ItemStack core = at.module(mount);
                HudLink link = core.get(ModDataComponents.HUD_LINK.get());
                lines.add(docked + mount.socket() + " core " + mount.index() + " ("
                        + net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(core.getItem()) + "): "
                        + (link == null ? "no Link" : net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(link.stack().getItem())));
            }
        }
        if (lines.isEmpty()) {
            lines.add("No core fitted");
        }
        lines.add("HUD Link counted: " + (HudLink.fitted(body) ? "yes" : "no"));
        return lines;
    }

    /** {@code core} with the HUD Link it carries taken off, and the Link, or empty when it carries none. */
    public static ItemStack takeOff(ItemStack core) {
        HudLink link = core.remove(ModDataComponents.HUD_LINK.get());
        return link == null ? ItemStack.EMPTY : link.stack();
    }

    /** The mounts of {@code body}'s own cores that hold one (not a docked body's), the core section's first, then by socket and index. */
    static List<BodyData.Mount> cores(BodyData body) {
        String coreSocket = body.coreSocket();
        return body.modules().entrySet().stream()
                .filter(entry -> entry.getKey().kind() == ModuleKind.CORE && !entry.getValue().isEmpty())
                .map(java.util.Map.Entry::getKey)
                .sorted(Comparator.<BodyData.Mount, Boolean>comparing(mount -> !mount.socket().equals(coreSocket))
                        .thenComparing(BodyData.Mount::socket).thenComparingInt(BodyData.Mount::index))
                .toList();
    }

    private static boolean ownCoresCarry(BodyData body) {
        return cores(body).stream().anyMatch(mount -> HudLink.carries(body.module(mount)));
    }

    private static ItemStack carrying(ItemStack core, HudLink link) {
        ItemStack copy = core.copy();
        copy.set(ModDataComponents.HUD_LINK.get(), link);
        return copy;
    }

    private static ItemStack without(ItemStack core) {
        ItemStack copy = core.copy();
        copy.remove(ModDataComponents.HUD_LINK.get());
        return copy;
    }
}
