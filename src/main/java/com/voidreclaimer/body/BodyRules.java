package com.voidreclaimer.body;

import com.voidreclaimer.api.body.Chassis;
import com.voidreclaimer.api.body.ModuleKind;
import com.voidreclaimer.api.body.ModuleStats;
import com.voidreclaimer.api.body.SectionStats;
import com.voidreclaimer.api.body.SizeClass;
import com.voidreclaimer.api.body.Socket;
import com.voidreclaimer.registry.ModTags;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Predicate;
import javax.annotation.Nullable;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

/**
 * Pure install rules for the body. Moving items to and from the inventory is the caller's job ({@link Bodies}).
 *
 * <p>Tier gate: sections and modules must not exceed the core module's tier. Only the core section (and the core
 * module on it) is required; other sections may be missing, taking their mounts and stats with them.
 */
public final class BodyRules {
    private BodyRules() {}

    public enum Check {
        OK, NOT_A_SECTION, NOT_A_MODULE, NO_SUCH_SOCKET, WRONG_SOCKET, NO_SECTION, NO_SUCH_MOUNT, WRONG_MOUNT,
        TIER_TOO_HIGH, TOO_SMALL, CORE_TOO_LOW, REQUIRED, EMPTY, UNKNOWN_CHASSIS, REPEATED, NO_TRIM,
        /** The socket hangs off one with no section in it (its {@code parent}): that one is fitted first. */
        NO_PARENT,
        /** A part issued with an earlier starter body: it fits only the body it came with ({@code IssuedParts}). Checked with the player. */
        OLD_ISSUE,
        /** A part issued with a starter body, offered to a shell: it fits only the main body ({@code IssuedParts}). Checked with the player. */
        NOT_MAIN_BODY,
        /**
         * The core section or core module of a frame with a body docked in it: the frame's own core waits for the undock, and a core section
         * of another chassis would leave the docked body on a frame that may not take it. Undock first.
         */
        DOCKED,
        /** The module's {@code min_size} names a size class that is not loaded (a gone pack or addon): how big it needs cannot be told, so it fits no body. */
        UNKNOWN_SIZE
    }

    /** The body after a change, and the items that left it. */
    public record Change(BodyData body, List<ItemStack> returned) {}

    // ---- sections -----------------------------------------------------------------------------------------

    /**
     * Whether {@code stack} may go into {@code socketId}, replacing what is there. The core socket takes any core
     * section: a different chassis changes the layout ({@link #installSection}).
     */
    public static Check canInstallSection(BodyView view, String socketId, ItemStack stack) {
        SectionStats section = Parts.section(stack);
        if (section == null) {
            return Check.NOT_A_SECTION;
        }
        Socket socket = view.chassis().socket(socketId);
        if (socket == null) {
            return Check.NO_SUCH_SOCKET;
        }
        if (IssuedParts.droneBody(view.data().section(socketId))) {
            // A flown drone body's own part never leaves it, so nothing takes its place.
            return Check.REQUIRED;
        }
        if (section.mounts(ModuleKind.TOOL) > 0 && droneBody(view.data())) {
            // A drone body carries no tools (drone takeover PR 3, the owner's ar1116-drone-body): no section that holds one.
            return Check.WRONG_SOCKET;
        }
        boolean coreSocket = socketId.equals(view.chassis().coreSocket());
        if (coreSocket && view.data().docked() != null) {
            return Check.DOCKED;
        }
        boolean half = view.chassis().halfOf().isPresent();
        if (half ? !socket.accepts(section.socketType()) : coreSocket != section.isCore() || !coreSocket && !socket.accepts(section.socketType())) {
            return Check.WRONG_SOCKET;
        }
        if (coreSocket && !half && view.layouts().apply(section.chassis().get()) == null) {
            return Check.UNKNOWN_CHASSIS;
        }
        if (!coreSocket && !hangsOn(view.chassis(), socket, view.data().sections())) {
            return Check.NO_PARENT;
        }
        if (section.tier() > installTier(view)) {
            return Check.TIER_TOO_HIGH;
        }
        return Check.OK;
    }

    public static Check canRemoveSection(BodyView view, String socketId) {
        if (socketId.equals(view.chassis().coreSocket()) || IssuedParts.droneBody(view.data().section(socketId))) {
            return Check.REQUIRED;
        }
        return view.data().section(socketId).isEmpty() ? Check.EMPTY : Check.OK;
    }

    /**
     * Installs a section (already checked with {@link #canInstallSection}). The replaced section leaves; modules stay
     * on mounts the new section also has. A core section of another chassis switches the layout: sections and
     * modules that don't fit the new one leave.
     */
    public static Change installSection(BodyView view, String socketId, ItemStack stack) {
        BodyData data = view.data();
        List<ItemStack> returned = new ArrayList<>();
        ItemStack old = data.section(socketId);
        if (!old.isEmpty()) {
            returned.add(old);
        }
        Chassis layout = view.chassis();
        BodyData result;
        if (socketId.equals(layout.coreSocket())) {
            Chassis next = view.layouts().apply(Parts.section(stack).chassis().get());
            String nextCore = next.coreSocket();
            // Move the core and its modules to the new layout's core socket; everything else is re-checked below.
            Map<String, ItemStack> sections = new LinkedHashMap<>(data.sections());
            sections.remove(socketId);
            ItemStack displaced = sections.remove(nextCore);
            if (displaced != null && !nextCore.equals(socketId)) {
                returned.add(displaced);
            }
            sections.put(nextCore, stack);
            Map<BodyData.Mount, ItemStack> modules = new LinkedHashMap<>();
            data.modules().forEach((mount, module) -> modules.put(mount.socket().equals(socketId)
                    ? new BodyData.Mount(nextCore, mount.kind(), mount.index()) : mount, module));
            result = new BodyData(nextCore, sections, modules, data.activeTool(), data.cosmetics(), data.pending(), data.unread(), data.docked());
            layout = next;
        } else {
            result = data.withSection(socketId, stack);
        }
        Change normalized = normalize(result, layout);
        returned.addAll(normalized.returned());
        return new Change(normalized.body(), returned);
    }

    /**
     * What a core swap leaves of the old body {@code old} (on {@code oldLayout}) once the new body {@code next} is made: every part of it
     * the new body did not keep, each in the place it had, as a body of its own; the old core section always leaves, and a module on it stays
     * on the new core when that has its mount. The change's returned are the parts the old body can't hold without the ones that left
     * ({@link #normalize}). The old Drone at the Mech step stays as a shell made of this (IDEA-008, row n1207a-drone-after).
     */
    public static Change leftBehind(BodyData old, Chassis oldLayout, BodyData next) {
        return normalize(leftParts(old, next), oldLayout);
    }

    /**
     * The parts of {@code old} that {@code next} did not keep, each where it was, before they are fitted to a layout ({@link #leftBehind}).
     * Pure on the stacks alone (no part data is read), so every part of {@code old} is in exactly one of {@code next} and this.
     */
    static BodyData leftParts(BodyData old, BodyData next) {
        String oldCore = old.coreSocket();
        Map<String, ItemStack> sections = new LinkedHashMap<>();
        old.sections().forEach((socket, stack) -> {
            if (socket.equals(oldCore) || !ItemStack.matches(stack, next.section(socket))) {
                sections.put(socket, stack.copy());
            }
        });
        Map<BodyData.Mount, ItemStack> modules = new LinkedHashMap<>();
        old.modules().forEach((mount, stack) -> {
            BodyData.Mount there = mount.socket().equals(oldCore) ? new BodyData.Mount(next.coreSocket(), mount.kind(), mount.index()) : mount;
            boolean sectionLeft = !mount.socket().equals(oldCore) && sections.containsKey(mount.socket());
            if (sectionLeft || !ItemStack.matches(stack, next.module(there))) {
                modules.put(mount, stack.copy());
            }
        });
        return new BodyData(oldCore, sections, modules, old.activeTool(), old.cosmetics(), List.of());
    }

    /** Takes a section and every module on it off the body, and the sections that hang off it, with theirs ({@link #normalize}). */
    public static Change removeSection(BodyView view, String socketId) {
        BodyData data = view.data();
        List<ItemStack> returned = new ArrayList<>();
        returned.add(data.section(socketId));
        Map<String, ItemStack> sections = new LinkedHashMap<>(data.sections());
        sections.remove(socketId);
        Map<BodyData.Mount, ItemStack> modules = new LinkedHashMap<>();
        data.modules().forEach((mount, module) -> {
            if (mount.socket().equals(socketId)) {
                returned.add(module.copy());
            } else {
                modules.put(mount, module);
            }
        });
        Change normalized = normalize(new BodyData(data.coreSocket(), sections, modules, data.activeTool(), data.cosmetics(),
                data.pending(), data.unread(), data.docked()), view.chassis());
        returned.addAll(normalized.returned());
        return new Change(normalized.body(), returned);
    }

    // ---- modules ------------------------------------------------------------------------------------------

    /**
     * Whether {@code body} is a flown drone's: its core section is one of a drone body's own parts ({@link IssuedParts#droneBody}). Read from the
     * synced body, so both sides agree (the slot lock, and the top speed in {@code flight.Handling}).
     */
    public static boolean droneBody(BodyData body) {
        return IssuedParts.droneBody(body.section(body.coreSocket()));
    }

    /** Whether {@code stack} may go on {@code mount}, replacing what is there. */
    public static Check canInstallModule(BodyView view, BodyData.Mount mount, ItemStack stack) {
        ModuleStats module = Parts.module(stack);
        if (module == null) {
            return Check.NOT_A_MODULE;
        }
        if (module.kind() != mount.kind()) {
            return Check.WRONG_MOUNT;
        }
        if (mount.kind() == ModuleKind.CORE && view.data().docked() != null) {
            return Check.DOCKED;
        }
        if (IssuedParts.droneBody(view.data().module(mount))) {
            return Check.REQUIRED;
        }
        if (module.kind() == ModuleKind.TOOL && droneBody(view.data())) {
            return Check.WRONG_MOUNT;
        }
        SectionStats section = view.section(mount.socket());
        if (section == null) {
            return Check.NO_SECTION;
        }
        if (mount.index() < 0 || mount.index() >= section.mounts(mount.kind())) {
            return Check.NO_SUCH_MOUNT;
        }
        // A body that wore one before this rule keeps it until a section changes.
        if (mount.kind() == ModuleKind.COSMETIC && stack.is(ModTags.TRIM_MODULES) && !view.chassis().trim()) {
            return Check.NO_TRIM;
        }
        if (mount.kind() == ModuleKind.CORE) {
            // A weaker core must still carry everything installed.
            if (highestTierExceptCore(view.data()) > module.tier()) {
                return Check.CORE_TOO_LOW;
            }
        } else if (module.tier() > installTier(view)) {
            return Check.TIER_TOO_HIGH;
        }
        if (module.minSize().isPresent()) {
            Check size = fitsSize(view.sizes().apply(module.minSize().get()), view.stats().sizeRank());
            if (size != Check.OK) {
                return size;
            }
        }
        // Each sensor is a different job, so a second of the same one has nothing to do. Bodies built before this rule keep theirs.
        if (mount.kind() == ModuleKind.SENSOR && view.data().modules().entrySet().stream()
                .anyMatch(entry -> entry.getKey().kind() == ModuleKind.SENSOR && !entry.getKey().equals(mount) && ItemStack.isSameItem(entry.getValue(), stack))) {
            return Check.REPEATED;
        }
        return Check.OK;
    }

    /**
     * Whether a body of {@code rank} may carry a module that asks for {@code needed} or bigger: null, a size class nothing loaded has, fits
     * nobody. It fitted every body once, so a class taken out of the game would have let a Drone carry what only the biggest could.
     */
    static Check fitsSize(@javax.annotation.Nullable SizeClass needed, int rank) {
        if (needed == null) {
            return Check.UNKNOWN_SIZE;
        }
        return needed.rank() > rank ? Check.TOO_SMALL : Check.OK;
    }

    /** The core module can only be replaced, never left empty. */
    public static Check canRemoveModule(BodyView view, BodyData.Mount mount) {
        if (mount.kind() == ModuleKind.CORE || IssuedParts.droneBody(view.data().module(mount))) {
            return Check.REQUIRED;
        }
        return view.data().module(mount).isEmpty() ? Check.EMPTY : Check.OK;
    }

    // ---- consistency --------------------------------------------------------------------------------------

    /**
     * Fits a body to a layout: sections in sockets that don't exist or don't accept them leave, and so do modules on
     * mounts the installed sections don't offer. The active tool index is kept in range.
     */
    public static Change normalize(BodyData data, Chassis chassis) {
        List<ItemStack> returned = new ArrayList<>();
        Map<String, ItemStack> sections = new LinkedHashMap<>();
        data.sections().forEach((socketId, stack) -> {
            Socket socket = chassis.socket(socketId);
            SectionStats section = Parts.section(stack);
            boolean core = socketId.equals(chassis.coreSocket());
            boolean fits = socket != null && section != null
                    && (chassis.halfOf().isPresent() ? socket.accepts(section.socketType())
                            : core ? section.isCore() : !section.isCore() && socket.accepts(section.socketType()));
            if (fits) {
                sections.put(socketId, stack);
            } else {
                returned.add(stack.copy());
            }
        });
        // A section hanging off an empty socket leaves too, and so on down the joint tree: a Mech's hand goes with its forearm.
        boolean pruned = true;
        while (pruned) {
            pruned = false;
            for (var it = sections.entrySet().iterator(); it.hasNext();) {
                var entry = it.next();
                Socket socket = chassis.socket(entry.getKey());
                if (!entry.getKey().equals(chassis.coreSocket()) && !hangsOn(chassis, socket, sections)) {
                    returned.add(entry.getValue().copy());
                    it.remove();
                    pruned = true;
                }
            }
        }
        Map<BodyData.Mount, ItemStack> modules = new LinkedHashMap<>();
        data.modules().forEach((mount, stack) -> {
            SectionStats section = Parts.section(sections.getOrDefault(mount.socket(), ItemStack.EMPTY));
            ModuleStats module = Parts.module(stack);
            boolean fits = section != null && module != null && module.kind() == mount.kind()
                    && mount.index() >= 0 && mount.index() < section.mounts(mount.kind())
                    && (chassis.trim() || mount.kind() != ModuleKind.COSMETIC || !stack.is(ModTags.TRIM_MODULES));
            if (fits) {
                modules.put(mount, stack);
            } else {
                returned.add(stack.copy());
            }
        });
        BodyData result = new BodyData(chassis.coreSocket(), sections, modules, data.activeTool(), data.cosmetics(), data.pending(),
                data.unread(), data.docked());
        int tools = 0;
        for (Socket socket : chassis.sockets()) {
            SectionStats section = Parts.section(sections.getOrDefault(socket.id(), ItemStack.EMPTY));
            tools += section == null ? 0 : section.mounts(ModuleKind.TOOL);
        }
        if (result.activeTool() >= tools) {
            result = result.withActiveTool(0);
        }
        return new Change(result, returned);
    }

    /**
     * Whether {@code socket}'s parent has a section in {@code sections}: a socket with no parent, or one hanging off the core socket
     * (never empty), or off a socket this layout doesn't have (a split half's joint to its other half), always does.
     */
    /**
     * The socket to fit before {@code socketId} can take a section ({@link Check#NO_PARENT}): of the empty sockets it hangs from, one
     * above another, the one nearest the core, whose own parent is there. Empty when its parent holds a section, is the core socket or
     * is one the layout doesn't have. Pure: {@code filled} says whether a socket holds a section. A loop of parents in a broken datapack
     * stops after as many steps as there are sockets.
     */
    public static Optional<String> firstEmptyParent(Chassis chassis, String socketId, Predicate<String> filled) {
        Socket socket = chassis.socket(socketId);
        String found = null;
        int steps = 0;
        while (socket != null && socket.parent().isPresent() && steps++ < chassis.sockets().size()) {
            String parent = socket.parent().get();
            if (parent.equals(chassis.coreSocket()) || chassis.socket(parent) == null || filled.test(parent)) {
                break;
            }
            found = parent;
            socket = chassis.socket(parent);
        }
        return Optional.ofNullable(found);
    }

    private static boolean hangsOn(Chassis chassis, Socket socket, Map<String, ItemStack> sections) {
        String parent = socket.parent().orElse(null);
        if (parent == null || parent.equals(chassis.coreSocket()) || chassis.socket(parent) == null) {
            return true;
        }
        ItemStack held = sections.get(parent);
        return held != null && !held.isEmpty();
    }

    /**
     * How deep {@code socketId} hangs in {@code chassis}'s joint tree: 0 for the root and for a socket the layout doesn't have, one more
     * for each parent above it. Sections fitted in this order always find their parents fitted ({@code Blueprints.build}). A loop of
     * parents in a broken datapack stops after as many steps as there are sockets.
     */
    public static int depth(Chassis chassis, String socketId) {
        int depth = 0;
        Socket socket = chassis.socket(socketId);
        while (socket != null && socket.parent().isPresent() && depth < chassis.sockets().size()) {
            socket = chassis.socket(socket.parent().get());
            depth++;
        }
        return depth;
    }

    /**
     * Whether a core of {@code tier} runs every part of {@code body} but its cores, as a docked body's core must run its frame's (the Modular
     * Body page, row {@code n1119k-body-tier}), and as a new core must run the body it goes on ({@link Check#CORE_TOO_LOW}).
     */
    public static boolean coreRuns(int tier, BodyData body) {
        return highestTierExceptCore(body) <= tier;
    }

    /**
     * The highest tier a part may have to go on {@code view}'s body: its core's. A frame with a body docked in it runs on the docked core, but
     * on its own once the body undocks, so what goes on it meanwhile stays within its own core as well, or one strong core would upgrade every
     * frame it docks into (the reviewer, dock-server; the Running page row {@code n1120e-dock-tier-cap}). A frame with no core it can read
     * goes by the docked core alone.
     */
    private static int installTier(BodyView view) {
        int tier = view.stats().coreTier();
        if (view.data().docked() == null) {
            return tier;
        }
        int own = -1;
        for (Map.Entry<BodyData.Mount, ItemStack> entry : view.data().modules().entrySet()) {
            ModuleStats module = Parts.module(entry.getValue());
            if (module != null && entry.getKey().kind() == ModuleKind.CORE) {
                own = Math.max(own, module.tier());
            }
        }
        return own < 0 ? tier : Math.min(tier, own);
    }

    private static int highestTierExceptCore(BodyData data) {
        int tier = 0;
        for (ItemStack stack : data.sections().values()) {
            SectionStats section = Parts.section(stack);
            if (section != null) {
                tier = Math.max(tier, section.tier());
            }
        }
        for (Map.Entry<BodyData.Mount, ItemStack> entry : data.modules().entrySet()) {
            ModuleStats module = Parts.module(entry.getValue());
            if (module != null && entry.getKey().kind() != ModuleKind.CORE) {
                tier = Math.max(tier, module.tier());
            }
        }
        return tier;
    }

    /** Short reason text key for a failed check, or null when OK. */
    @Nullable
    public static String messageKey(Check check) {
        return check == Check.OK ? null : "message.void_reclaimer.body." + check.name().toLowerCase(java.util.Locale.ROOT);
    }

    /** The modules among the items a change sent back: what came off with the sections a new one replaced, in the order returned. */
    public static List<ItemStack> modulesAmong(List<ItemStack> returned) {
        return returned.stream().filter(stack -> Parts.module(stack) != null).toList();
    }

    /**
     * The line for a section swap that sent {@code modules} modules back to the inventory, or null when none came off. A new frame takes
     * every old section off, and a module rides in its section, so the body is for a moment without its thruster, sensor and tools
     * (the replay of 2026-11-24). The line names them (the owner's answer of 2026-11-24, n1124c-swap-returns-modules): one, two and three
     * names each have their line, and the line for more names three and counts the rest ({@link #MODULES_NAMED}).
     */
    @Nullable
    public static String modulesReturnedKey(int modules) {
        String key = "message.void_reclaimer.body.";
        return modules <= 0 ? null : modules == 1 ? key + "module_returned" : modules <= MODULES_NAMED ? key + "modules_returned_" + modules
                : key + "modules_returned_more";
    }

    /**
     * The line for the Mech step that left the old Drone as a Remote Shell holding {@code modules} modules ({@link #leftBehind}). The swap is
     * made in the Replicator, whose screen hides the shell as it appears, so without a word the Drone's sensor and tools seemed lost (the
     * playthrough of 2026-12-20). With none on it the line only says the shell is there; with some it names them as
     * {@link #modulesReturnedKey} does and says how to get them back: scrap the shell, then salvage its wreck.
     */
    public static String droneShellLeftKey(int modules) {
        String key = "message.void_reclaimer.body.drone_shell_left";
        return modules <= 0 ? key : modules <= MODULES_NAMED ? key + "_" + modules : key + "_more";
    }

    /**
     * The names for a swap's line with repeats joined, "4 Thruster Mk I", in the order first seen: a full Drone's shell read "Dust Sensor,
     * Thruster Mk I, Thruster Mk I and 4 more" (the client look of 2026-12-20). A line's key and its count go by the size of this list.
     */
    public static List<Component> namesGrouped(List<Component> names) {
        Map<String, Component> first = new LinkedHashMap<>();
        Map<String, Integer> counts = new LinkedHashMap<>();
        for (Component name : names) {
            first.putIfAbsent(name.getString(), name);
            counts.merge(name.getString(), 1, Integer::sum);
        }
        List<Component> grouped = new ArrayList<>();
        first.forEach((text, name) -> grouped.add(counts.get(text) == 1 ? name
                : Component.translatable("message.void_reclaimer.body.named_count", counts.get(text), name)));
        return grouped;
    }

    /** A swap line's arguments: the first {@link #MODULES_NAMED} names, then how many more there are when there are more. */
    public static Object[] namedLineArgs(List<Component> names) {
        List<Object> words = new ArrayList<>(names.subList(0, Math.min(names.size(), MODULES_NAMED)));
        if (names.size() > MODULES_NAMED) {
            words.add(names.size() - MODULES_NAMED);
        }
        return words.toArray();
    }

    /** How many returned modules a swap's line names before it counts the rest. */
    public static final int MODULES_NAMED = 3;
}
