package com.voidreclaimer.body;

import com.voidreclaimer.Config;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.api.body.ModuleKind;
import com.voidreclaimer.api.body.ModuleStats;
import com.voidreclaimer.api.body.SectionStats;
import com.voidreclaimer.registry.ModDataComponents;
import com.voidreclaimer.replicator.DustCost;
import com.voidreclaimer.salvage.Salvage;
import net.minecraft.world.item.crafting.RecipeManager;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;

/**
 * Light, repairable wear on body sections and the modules in them. Thrust wears the sections carrying thrusters; using a tool module
 * wears the section holding it; G-force's harm wears the frame, then the other sections and the modules ({@link GForceBodyHarm}). Below
 * {@link #FULL_EFFECT} condition a section (and the modules on it) or a module of its own loses effectiveness smoothly, at most
 * {@link #MAX_LOSS}, and one worn right out gives nothing at all until it is repaired. Parts never break, creative bodies don't wear, and
 * wear can be switched off in the config. Repair is in the Body tab ({@link Bodies#repair}): a section's repair mends the modules on it
 * too (the owner's answer of 2026-11-13, Running page row {@code n1113v-gforce-frame-parts}).
 *
 * <p>A module's condition is the same item component as a section's ({@code void_reclaimer:condition}), so it is saved with the body as
 * the module's item is, and a body saved before modules wore loads with every module new.
 *
 * <p>Wear is gathered per player and written to the part's item in 1% steps, so the body isn't re-synced every tick.
 */
@EventBusSubscriber(modid = VoidReclaimer.MOD_ID)
public final class Wear {
    /** Condition below which effectiveness starts to drop. */
    public static final float FULL_EFFECT = 0.5f;
    /** Effectiveness lost at condition 0. */
    public static final float MAX_LOSS = 0.25f;
    static final float STEP = 0.01f;
    /** Flying and working never wear a section right out: a Drone can't be stranded by its own thruster. */
    public static final float FLOOR_FROM_USE = 0.01f;

    /**
     * Wear gathered since the last 1% step, per player and socket (server side; lost on restart, which is harmless), forgotten as the player
     * leaves and as the server stops, so it never carries into another world of the same game.
     */
    private static final Map<UUID, Map<String, Float>> GATHERED = new java.util.concurrent.ConcurrentHashMap<>();
    /** The same for each module, by where it is mounted. */
    private static final Map<UUID, Map<BodyData.Mount, Float>> GATHERED_MODULES = new java.util.concurrent.ConcurrentHashMap<>();

    private Wear() {}

    /** Condition of a section item: 1 when new. */
    public static float condition(ItemStack section) {
        Float value = section.get(ModDataComponents.CONDITION.get());
        return value == null ? 1f : value;
    }

    /** Effectiveness multiplier for a condition: 1 down to {@link #FULL_EFFECT}, then falling towards {@code 1 - MAX_LOSS}, and 0 at 0. */
    public static float efficiency(float condition) {
        if (condition >= FULL_EFFECT) {
            return 1f;
        }
        if (condition <= 0f) {
            return 0f;
        }
        return 1f - MAX_LOSS * (FULL_EFFECT - Math.max(0f, condition)) / FULL_EFFECT;
    }

    /**
     * How much of its effect the module on {@code mount} still gives: its section's {@link #efficiency} times its own, so 0 when either is
     * worn right out. 1 for a mount with nothing in it, whose effect is nothing anyway.
     */
    public static float effect(BodyData body, BodyData.Mount mount) {
        ItemStack module = body.modules().getOrDefault(mount, ItemStack.EMPTY);
        return efficiency(condition(body.sections().getOrDefault(mount.socket(), ItemStack.EMPTY))) * efficiency(condition(module));
    }

    /** The lowest condition of the section in {@code socket} and the modules on it: 1 when none of them is worn. */
    public static float lowest(BodyData body, String socket) {
        float lowest = condition(body.sections().getOrDefault(socket, ItemStack.EMPTY));
        for (Map.Entry<BodyData.Mount, ItemStack> module : body.modules().entrySet()) {
            if (module.getKey().socket().equals(socket)) {
                lowest = Math.min(lowest, condition(module.getValue()));
            }
        }
        return lowest;
    }

    /** {@code body} with the section in {@code socket} and every module on it back at full condition. */
    public static BodyData mended(BodyData body, String socket) {
        BodyData mended = body;
        ItemStack section = body.sections().getOrDefault(socket, ItemStack.EMPTY);
        if (!section.isEmpty() && condition(section) < 1f) {
            mended = mended.withSection(socket, withCondition(section, 1f));
        }
        for (Map.Entry<BodyData.Mount, ItemStack> module : body.modules().entrySet()) {
            if (module.getKey().socket().equals(socket) && !module.getValue().isEmpty() && condition(module.getValue()) < 1f) {
                mended = mended.withModule(module.getKey(), withCondition(module.getValue(), 1f));
            }
        }
        return mended;
    }

    /** A colour for how worn a section is: white when new, through amber at half, to red when spent. */
    public static int tint(float condition) {
        float c = Math.max(0f, Math.min(1f, condition));
        float green = c >= FULL_EFFECT ? 0.72f + (1f - 0.72f) * (c - FULL_EFFECT) / (1f - FULL_EFFECT) : 0.72f * c / FULL_EFFECT;
        float blue = c >= FULL_EFFECT ? 0.25f + 0.75f * (c - FULL_EFFECT) / (1f - FULL_EFFECT) : 0.25f * c / FULL_EFFECT;
        return 0xFF000000 | 0xFF0000 | Math.round(green * 255f) << 8 | Math.round(blue * 255f);
    }

    /** A copy of {@code section} (or a module) at {@code condition} (1 removes the component). */
    public static ItemStack withCondition(ItemStack section, float condition) {
        ItemStack copy = section.copy();
        if (condition >= 1f) {
            copy.remove(ModDataComponents.CONDITION.get());
        } else {
            copy.set(ModDataComponents.CONDITION.get(), Math.max(0f, condition));
        }
        return copy;
    }

    /**
     * Dust to bring {@code section} back to full condition: {@link Config#REPAIR_COST_FRACTION} of the cheapest
     * Replicator recipe for it at condition 0, less when less worn. Free when it isn't worn or has no recipe.
     */
    public static DustCost repairCost(RecipeManager recipes, ItemStack section) {
        float worn = 1f - condition(section);
        if (worn <= 0f) {
            return DustCost.NONE;
        }
        return Salvage.refundFor(recipes, section.getItem(), Config.REPAIR_COST_FRACTION.get().floatValue() * worn);
    }

    /** Dust to bring the section in {@code socket} and every module on it back to full condition ({@link #repairCost(RecipeManager, ItemStack)} each). */
    public static DustCost repairCost(RecipeManager recipes, BodyData body, String socket) {
        DustCost.Builder total = DustCost.builder();
        java.util.List<ItemStack> parts = new java.util.ArrayList<>();
        parts.add(body.sections().getOrDefault(socket, ItemStack.EMPTY));
        body.modules().forEach((mount, module) -> {
            if (mount.socket().equals(socket)) {
                parts.add(module);
            }
        });
        for (ItemStack part : parts) {
            if (!part.isEmpty()) {
                repairCost(recipes, part).amounts().forEach(total::add);
            }
        }
        return total.build();
    }

    /** One tick of thrust: wears every section carrying a thruster. */
    public static void onThrustTick(ServerPlayer player) {
        float amount = (float) (Config.WEAR_PER_THRUST_MINUTE.get() / 1200.0);
        Set<String> sockets = new HashSet<>();
        Bodies.data(player).modules().forEach((mount, module) -> {
            if (mount.kind() == ModuleKind.THRUSTER) {
                sockets.add(mount.socket());
            }
        });
        for (String socket : sockets) {
            add(player, socket, amount, FLOOR_FROM_USE);
        }
    }

    /** A tool module was used: wears the section holding the active tool. */
    public static void onToolUse(ServerPlayer player) {
        BodyData.Mount mount = Bodies.view(player).activeToolMount();
        if (mount != null) {
            ItemStack tool = Bodies.activeTool(player);
            var type = Parts.toolType(tool);
            add(player, mount.socket(), Config.WEAR_PER_TOOL_USE.get().floatValue() * (type == null ? 1f : type.wear())
                    * com.voidreclaimer.relic.Artifact.multiplier(tool, com.voidreclaimer.api.relic.ArtifactStat.WEAR), FLOOR_FROM_USE);
        }
    }

    /**
     * Gathers wear on {@code socket}'s section, scaled by its wear resistance, and applies it in 1% steps. Anything that isn't the body's own
     * use can wear a section right out, except the last that can still move the body: with no thrust in deep space there is no way home.
     */
    public static void add(ServerPlayer player, String socket, float amount) {
        add(player, socket, amount, lastThrust(player, socket) ? FLOOR_FROM_USE : 0f);
    }

    /**
     * A blow to {@code socket}'s section from outside the body (a lightning strike): {@code amount} of its condition, scaled by its wear
     * resistance, but never below {@code floor}. A section already at or under the floor keeps what it has.
     */
    public static void hit(ServerPlayer player, String socket, float amount, float floor) {
        add(player, socket, amount, floor);
    }

    /**
     * How much G-force harm the section on {@code socket} can still spare the body (G-force, step 3), as an amount for {@link #addAll}: what
     * takes it down to {@link #FULL_EFFECT}, where it would start to lose effect and the body health, scaled up by how little of an amount
     * it takes ({@link #rate}). 0 when wear is off, for a creative or spectating body, for a socket with no section, and for a section that
     * takes no wear: one that never wears can spare nothing.
     */
    public static float room(ServerPlayer player, String socket) {
        if (!Config.WEAR_ENABLED.get() || player.isCreative() || player.isSpectator()) {
            return 0f;
        }
        ItemStack section = Bodies.data(player).section(socket);
        SectionStats stats = Parts.section(section);
        return stats == null ? 0f : room(condition(section), rate(section, stats), FULL_EFFECT);
    }

    /**
     * How much G-force harm the module on {@code mount} can still spare the body, as {@link #room(ServerPlayer, String)} says for a section:
     * what takes it down to {@link #FULL_EFFECT}, weighted by its mass against its section's ({@link #moduleWeight}), so a cheap light module
     * does not soak up harm like armour. 0 when wear is off, for a creative or spectating body, and for a mount with no module.
     */
    public static float room(ServerPlayer player, BodyData.Mount mount) {
        if (!Config.WEAR_ENABLED.get() || player.isCreative() || player.isSpectator()) {
            return 0f;
        }
        BodyData body = Bodies.data(player);
        ItemStack module = body.modules().getOrDefault(mount, ItemStack.EMPTY);
        return Parts.module(module) == null ? 0f : room(condition(module), gForceModuleRate(body, mount, module), FULL_EFFECT);
    }

    /**
     * How much of a section's G-force room a module has, by its mass against its section's (the owner's answer of 2026-11-14, Running page
     * row {@code n1114b-module-room}): a module as heavy as its section or heavier has all of it, a lighter one that share of it, but never
     * less than {@code floor}. A section of no mass (a pack's) leaves the module all of it. Between {@code floor} and 1.
     */
    public static float moduleWeight(float moduleMass, float sectionMass, float floor) {
        float least = Mth.clamp(Float.isNaN(floor) ? 0f : floor, Float.MIN_NORMAL, 1f);
        if (!(sectionMass > 0f)) {
            return 1f;
        }
        float ratio = moduleMass / sectionMass;
        return ratio >= least ? Math.min(1f, ratio) : least;
    }

    /**
     * The share of each amount of G-force wear that the module on {@code mount} takes: its own rate over its weight ({@link #moduleWeight}),
     * so a light module wears faster for the harm it spares and runs out of room sooner. Room and wear both go by it, so a module the harm
     * fills comes to {@link #FULL_EFFECT} exactly. Black holes' tides do not ({@link #tide}).
     */
    private static float gForceModuleRate(BodyData body, BodyData.Mount mount, ItemStack module) {
        ModuleStats stats = Parts.module(module);
        SectionStats section = Parts.section(body.section(mount.socket()));
        float weight = stats == null || section == null ? 1f
                : moduleWeight(stats.mass(), section.mass(), Config.GFORCE_MODULE_ROOM_FLOOR.get().floatValue());
        return moduleRate(module) / weight;
    }

    /** What an amount of wear down to {@code floor} comes to for a section at {@code condition} that takes {@code rate} of each amount. */
    public static float room(float condition, float rate, float floor) {
        if (!(rate > 0f) || !(condition > floor)) {
            return 0f;
        }
        return Math.min(Float.MAX_VALUE, (condition - floor) / rate);
    }

    /**
     * Wears each section of {@code amounts} by its amount, scaled by its wear resistance as {@link #add(ServerPlayer, String, float)} does,
     * and each module of {@code modules} by its own over its weight ({@link #moduleWeight}), but none below {@link #FULL_EFFECT}, and stores the body once (G-force, step 3: harm
     * spread over many parts in one tick).
     */
    public static void addAll(ServerPlayer player, Map<String, Float> amounts, Map<BodyData.Mount, Float> modules) {
        if (!Config.WEAR_ENABLED.get() || player.isCreative() || player.isSpectator() || amounts.isEmpty() && modules.isEmpty()) {
            return;
        }
        BodyData body = Bodies.data(player);
        BodyData worn = body;
        Map<String, Float> gathered = GATHERED.computeIfAbsent(player.getUUID(), id -> new HashMap<>());
        Map<BodyData.Mount, Float> gatheredModules = GATHERED_MODULES.computeIfAbsent(player.getUUID(), id -> new HashMap<>());
        for (Map.Entry<String, Float> entry : amounts.entrySet()) {
            ItemStack section = body.section(entry.getKey());
            SectionStats stats = Parts.section(section);
            if (stats == null || !(entry.getValue() > 0f)) {
                continue;
            }
            float total = gathered.getOrDefault(entry.getKey(), 0f) + entry.getValue() * rate(section, stats);
            if (total < STEP) {
                gathered.put(entry.getKey(), total);
                continue;
            }
            gathered.remove(entry.getKey());
            float condition = condition(section);
            if (condition > FULL_EFFECT) {
                worn = worn.withSection(entry.getKey(), withCondition(section, Math.max(FULL_EFFECT, condition - total)));
            }
        }
        for (Map.Entry<BodyData.Mount, Float> entry : modules.entrySet()) {
            ItemStack module = body.modules().getOrDefault(entry.getKey(), ItemStack.EMPTY);
            if (Parts.module(module) == null || !(entry.getValue() > 0f)) {
                continue;
            }
            float total = gatheredModules.getOrDefault(entry.getKey(), 0f) + entry.getValue() * gForceModuleRate(body, entry.getKey(), module);
            if (total < STEP) {
                gatheredModules.put(entry.getKey(), total);
                continue;
            }
            gatheredModules.remove(entry.getKey());
            float condition = condition(module);
            if (condition > FULL_EFFECT) {
                worn = worn.withModule(entry.getKey(), withCondition(module, Math.max(FULL_EFFECT, condition - total)));
            }
        }
        if (worn != body) {
            Bodies.store(player, worn);
        }
    }

    /**
     * {@code amount} of a black hole's tidal wear ({@code blackhole/BlackHoleBodyTides}) on every section and every module of the body, each
     * scaled by its own rate as {@link #add(ServerPlayer, String, float)} and {@link #addAll} scale it, gathered in 1% steps, and stored
     * once. It can wear a part right out, as a crash can, except a thruster module and the last section that can still move the body,
     * which keep {@link #FLOOR_FROM_USE}: a body that climbs out of the band can still fly home.
     */
    public static void tide(ServerPlayer player, float amount) {
        if (!Config.WEAR_ENABLED.get() || player.isCreative() || player.isSpectator() || !(amount > 0f)) {
            return;
        }
        BodyData body = Bodies.data(player);
        BodyData worn = body;
        Map<String, Float> gathered = GATHERED.computeIfAbsent(player.getUUID(), id -> new HashMap<>());
        Map<BodyData.Mount, Float> gatheredModules = GATHERED_MODULES.computeIfAbsent(player.getUUID(), id -> new HashMap<>());
        for (String socket : body.sections().keySet()) {
            ItemStack section = body.section(socket);
            SectionStats stats = Parts.section(section);
            if (stats == null) {
                continue;
            }
            float total = gathered.getOrDefault(socket, 0f) + amount * rate(section, stats);
            if (total < STEP) {
                gathered.put(socket, total);
                continue;
            }
            gathered.remove(socket);
            // Against what this pass has worn already, so two thruster sections cannot both go to nothing in one pass.
            float floor = lastThrust(worn, socket) ? FLOOR_FROM_USE : 0f;
            float condition = condition(section);
            if (condition > floor) {
                worn = worn.withSection(socket, withCondition(section, Math.max(floor, condition - total)));
            }
        }
        for (Map.Entry<BodyData.Mount, ItemStack> entry : body.modules().entrySet()) {
            ItemStack module = entry.getValue();
            if (Parts.module(module) == null) {
                continue;
            }
            float total = gatheredModules.getOrDefault(entry.getKey(), 0f) + amount * moduleRate(module);
            if (total < STEP) {
                gatheredModules.put(entry.getKey(), total);
                continue;
            }
            gatheredModules.remove(entry.getKey());
            float floor = entry.getKey().kind() == ModuleKind.THRUSTER ? FLOOR_FROM_USE : 0f;
            float condition = condition(module);
            if (condition > floor) {
                worn = worn.withModule(entry.getKey(), withCondition(module, Math.max(floor, condition - total)));
            }
        }
        if (worn != body) {
            Bodies.store(player, worn);
        }
    }

    /** The share of each amount of wear that {@code section} takes: less its wear resistance, times its relic's wear multiplier. */
    private static float rate(ItemStack section, SectionStats stats) {
        // The relic is asked here and not rolled into the resistance: most sections have none, and a share of nothing can't get worse.
        return (1f - stats.wearResistance()) * com.voidreclaimer.relic.Artifact.multiplier(section, com.voidreclaimer.api.relic.ArtifactStat.WEAR);
    }

    /** The share of each amount of wear that {@code module} takes: all of it, times its relic's wear multiplier; modules have no resistance of their own. */
    private static float moduleRate(ItemStack module) {
        return com.voidreclaimer.relic.Artifact.multiplier(module, com.voidreclaimer.api.relic.ArtifactStat.WEAR);
    }

    /** Whether {@code socket} carries a thruster and no other section with one has any life left. */
    private static boolean lastThrust(ServerPlayer player, String socket) {
        return lastThrust(Bodies.data(player), socket);
    }

    private static boolean lastThrust(BodyData body, String socket) {
        Set<String> sockets = new HashSet<>();
        body.modules().forEach((mount, module) -> {
            if (mount.kind() == ModuleKind.THRUSTER) {
                sockets.add(mount.socket());
            }
        });
        return sockets.contains(socket) && sockets.stream().noneMatch(other -> !other.equals(socket) && condition(body.section(other)) > 0f);
    }

    private static void add(ServerPlayer player, String socket, float amount, float floor) {
        if (!Config.WEAR_ENABLED.get() || player.isCreative() || player.isSpectator() || amount <= 0f) {
            return;
        }
        BodyData body = Bodies.data(player);
        ItemStack section = body.section(socket);
        SectionStats stats = Parts.section(section);
        if (stats == null) {
            return;
        }
        Map<String, Float> gathered = GATHERED.computeIfAbsent(player.getUUID(), id -> new HashMap<>());
        float total = gathered.getOrDefault(socket, 0f) + amount * rate(section, stats);
        if (total < STEP) {
            gathered.put(socket, total);
            return;
        }
        gathered.remove(socket);
        float condition = condition(section);
        if (condition > floor) {
            Bodies.store(player, body.withSection(socket, withCondition(section, Math.max(floor, condition - total))));
        }
    }

    /** The wear gathered on {@code socket}'s section toward its next 1% step, for tests and readouts: 0 when none is kept. */
    public static float gathered(UUID player, String socket) {
        Map<String, Float> kept = GATHERED.get(player);
        return kept == null ? 0f : kept.getOrDefault(socket, 0f);
    }

    /** A player who leaves takes nothing gathered along: under a step it is too little to keep (a known issue of module wear, 2026-11-13). */
    @SubscribeEvent
    static void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        GATHERED.remove(event.getEntity().getUUID());
        GATHERED_MODULES.remove(event.getEntity().getUUID());
    }

    @SubscribeEvent
    static void onServerStopped(ServerStoppedEvent event) {
        GATHERED.clear();
        GATHERED_MODULES.clear();
    }
}
