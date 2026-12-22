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
 * with a core taken out, into a wreck, and back with the core. A new core section leaves it on the core module that stays. Swapping the core
 * module for another moves it to the new core, unless that one brings its own. One Link a core: a Link that draws AR (the HUD Link Mk II,
 * {@code #void_reclaimer:ar_links}) fitted where one that does not is goes on in its place and gives that one back (docs/design/ui.md, "HUD
 * Link Mk II and AR"). Server side; {@link #fitted} and {@link #drawsAr} read the synced body on both sides.
 */
public final class HudLinks {
    /** What {@link #fit} did. */
    public enum Fit {
        OK,
        /** The stack is not in {@code #void_reclaimer:hud_links}. */
        NOT_A_LINK,
        /** The body has no core to carry it. */
        NO_CORE,
        /** A working core already carries one, and this one is no upgrade on it (a Link that draws AR over one that does not). */
        ALREADY,
        /** The core that runs the body is a flown drone body's own, which goes home without the player's things. */
        DRONE_BODY,
        /** In place of a Link ({@link #upgrades}), with no inventory slot for the one that would come off: it is never dropped. */
        NO_ROOM
    }

    private HudLinks() {}

    /** Whether a working core of {@code entity}'s body carries a HUD Link: any core of a body with more than one; with a body docked, the docked body's. */
    public static boolean fitted(LivingEntity entity) {
        return HudLink.fitted(Bodies.data(entity));
    }

    /** Whether a working core of {@code entity}'s body carries a HUD Link that draws AR ({@link HudLink#drawsAr}), as {@link #fitted} counts one. */
    public static boolean drawsAr(LivingEntity entity) {
        return HudLink.drawsAr(Bodies.data(entity));
    }

    /**
     * Fits one of {@code link} in {@code player}'s core and takes it from the stack, or says why not and leaves the stack alone. Fitted in
     * place of a Link ({@link #upgrades}), the Link that comes off goes into the inventory, and with no slot for it the fit is refused
     * ({@link Fit#NO_ROOM}): it is never dropped, as {@link #removeToInventory} never drops one.
     */
    public static Fit fit(ServerPlayer player, ItemStack link) {
        return fit(player, link, -1);
    }

    /** {@link #fit}, a Link that comes off going into {@code slot} first when the fit empties it (and it is not locked). */
    private static Fit fit(ServerPlayer player, ItemStack link, int slot) {
        BodyData body = Bodies.data(player);
        Fit check = canFit(body, link);
        if (check != Fit.OK) {
            return check;
        }
        if (HudLink.fitted(body)) {
            Optional<Swapped> swap = swapped(body, link);
            if (swap.isEmpty()) {
                return Fit.ALREADY;
            }
            if (!roomFor(player, swap.get().old(), link, slot)) {
                return Fit.NO_ROOM;
            }
            Bodies.store(player, swap.get().body());
            link.shrink(1);
            Bodies.giveBack(player, slot, swap.get().old());
            return Fit.OK;
        }
        Bodies.store(player, withLink(body, link));
        link.shrink(1);
        return Fit.OK;
    }

    /**
     * Whether {@code old}, coming off the core as one of {@code link} from inventory slot {@code slot} (-1 for none) goes on, has a place in
     * the inventory: that slot, when the fit empties it and it is not locked, or a slot as {@link #removeToInventory} asks for one.
     */
    private static boolean roomFor(ServerPlayer player, ItemStack old, ItemStack link, int slot) {
        var inventory = player.getInventory();
        if (slot >= 0 && slot < inventory.items.size() && inventory.items.get(slot) == link && link.getCount() == 1
                && !InventoryLock.isLocked(player, slot)) {
            return true;
        }
        return inventory.getSlotWithRemainingSpace(old) >= 0 || inventory.getFreeSlot() >= 0;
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
        Fit fit = fit(player, items.get(slot), slot);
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
    /** Said when the inventory has no slot for a Link taken out, or for one a Link fitted in its place would take off ({@link Fit#NO_ROOM}). */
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

    /** Whether {@code link} could be fitted in {@code body} now: in an empty socket, or in place of the Link there ({@link #upgrades}). */
    public static Fit canFit(BodyData body, ItemStack link) {
        if (!HudLink.isLink(link)) {
            return Fit.NOT_A_LINK;
        }
        if (HudLink.fitted(body) && !upgrades(body, link)) {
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

    /** Whether {@code link} goes on in place of the Link {@code body} counts: it draws AR, and the fitted one does not. */
    public static boolean upgrades(BodyData body, ItemStack link) {
        return HudLink.isArLink(link) && HudLink.fitted(body) && !HudLink.drawsAr(body);
    }

    /** A body with a Link swapped on its core, and the Link that came off. */
    record Swapped(BodyData body, ItemStack old) {}

    /**
     * {@code body} with one of {@code link} on the core of the body that runs it (the innermost docked) in place of the Link that core carries,
     * and that Link; empty when none of that body's cores carries one.
     */
    static Optional<Swapped> swapped(BodyData body, ItemStack link) {
        if (body.docked() != null) {
            return swapped(body.docked(), link).map(inner -> new Swapped(body.withDocked(inner.body()), inner.old()));
        }
        for (BodyData.Mount mount : cores(body)) {
            HudLink old = body.module(mount).get(ModDataComponents.HUD_LINK.get());
            if (old != null) {
                return Optional.of(new Swapped(body.withModule(mount, carrying(body.module(mount), HudLink.of(link))), old.stack()));
            }
        }
        return Optional.empty();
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
        lines.add("AR drawn (#void_reclaimer:ar_links): " + (HudLink.drawsAr(body) ? "yes" : "no"));
        lines.add("HUD Link counted: " + (HudLink.fitted(body) ? "yes" : "no"));
        return lines;
    }

    // ---- the Replicator's take (n1215l-idea-mk2-recipe-core) ----------------------------------------------------

    /**
     * Where a fitted HUD Link sits: the core at {@code mount} of the body {@code depth} deep in {@link BodyData#bodies} (0 the body itself, 1
     * a body docked in it, and so on). Saved with a Replicator job that took the Link from there, so the job can fit what it makes there.
     */
    public record Place(int depth, BodyData.Mount mount) {
        public static final com.mojang.serialization.Codec<Place> CODEC = com.mojang.serialization.codecs.RecordCodecBuilder.create(instance -> instance.group(
                com.mojang.serialization.Codec.INT.optionalFieldOf("depth", 0).forGetter(Place::depth),
                BodyData.Mount.CODEC.fieldOf("mount").forGetter(Place::mount)
        ).apply(instance, Place::new));
        public static final net.minecraft.network.codec.StreamCodec<io.netty.buffer.ByteBuf, Place> STREAM_CODEC =
                net.minecraft.network.codec.StreamCodec.composite(
                        net.minecraft.network.codec.ByteBufCodecs.VAR_INT, Place::depth,
                        BodyData.Mount.STREAM_CODEC, Place::mount,
                        Place::new);
    }

    /** A HUD Link fitted in a working core ({@link #working}), and where. */
    public record Working(Place place, ItemStack link) {}

    /**
     * The HUD Link a working core of {@code body} carries, as {@link HudLink#fitted} counts one (the cores of the innermost docked body, any
     * of its cores), with its place; empty when none does. Pure: the Replicator's screen reads the synced body with it.
     */
    public static Optional<Working> working(BodyData body) {
        List<BodyData> bodies = body.bodies();
        int depth = bodies.size() - 1;
        BodyData running = bodies.get(depth);
        for (BodyData.Mount mount : cores(running)) {
            HudLink link = running.module(mount).get(ModDataComponents.HUD_LINK.get());
            if (link != null) {
                return Optional.of(new Working(new Place(depth, mount), link.stack()));
            }
        }
        return Optional.empty();
    }

    /** Whether {@code place} is a working core of {@code body}: a core module at that mount of the innermost body, at that depth. */
    static boolean isWorking(BodyData body, Place place) {
        List<BodyData> bodies = body.bodies();
        return place.depth() == bodies.size() - 1 && place.mount().kind() == ModuleKind.CORE && cores(bodies.get(place.depth())).contains(place.mount());
    }

    /** {@code body} with the body {@code depth} deep in it changed by {@code edit}. */
    private static BodyData atDepth(BodyData body, int depth, java.util.function.UnaryOperator<BodyData> edit) {
        return depth == 0 ? edit.apply(body) : body.withDocked(atDepth(body.docked(), depth - 1, edit));
    }

    /** {@code body} with the Link at {@code place} taken off, or empty when that is not a working core that carries one. */
    static Optional<BodyData> takenAt(BodyData body, Place place) {
        if (!isWorking(body, place)) {
            return Optional.empty();
        }
        ItemStack core = body.bodies().get(place.depth()).module(place.mount());
        return HudLink.carries(core) ? Optional.of(atDepth(body, place.depth(), at -> at.withModule(place.mount(), without(core)))) : Optional.empty();
    }

    /**
     * {@code body} with one of {@code link} on the core at {@code place}, or empty: only when {@link #canFit} says {@link Fit#OK}, no working
     * core carries a Link already (never a swap) and {@code place} is still a working core.
     */
    static Optional<BodyData> fittedAt(BodyData body, ItemStack link, Place place) {
        if (canFit(body, link) != Fit.OK || HudLink.fitted(body) || !isWorking(body, place)) {
            return Optional.empty();
        }
        ItemStack core = body.bodies().get(place.depth()).module(place.mount());
        return Optional.of(atDepth(body, place.depth(), at -> at.withModule(place.mount(), carrying(core, HudLink.of(link)))));
    }

    /**
     * Takes the HUD Link off the working core at {@code place} and gives it back, or empty when that core carries none; the HUD gate and AR
     * follow, as {@link #remove} does. The Replicator takes it so, for a recipe the inventory can't pay without it.
     */
    public static ItemStack takeFrom(ServerPlayer player, Place place) {
        BodyData body = Bodies.data(player);
        Optional<BodyData> without = takenAt(body, place);
        if (without.isEmpty()) {
            return ItemStack.EMPTY;
        }
        ItemStack link = body.bodies().get(place.depth()).module(place.mount()).get(ModDataComponents.HUD_LINK.get()).stack();
        Bodies.store(player, without.get());
        return link;
    }

    /**
     * Fits one of {@code link} on the core at {@code place} and takes it from the stack, when that core is still there, working, and the body
     * carries no Link ({@link #fittedAt}, every rule of {@link #canFit}); else changes nothing. Gives back whether it went in.
     */
    public static boolean fitAt(ServerPlayer player, ItemStack link, Place place) {
        Optional<BodyData> with = fittedAt(Bodies.data(player), link, place);
        if (with.isEmpty()) {
            return false;
        }
        Bodies.store(player, with.get());
        link.shrink(1);
        return true;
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
