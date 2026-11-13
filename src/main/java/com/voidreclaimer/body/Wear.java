package com.voidreclaimer.body;

import com.voidreclaimer.Config;
import com.voidreclaimer.api.body.ModuleKind;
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
import net.minecraft.world.item.ItemStack;

/**
 * Light, repairable wear on body sections. Thrust wears the sections carrying thrusters; using a tool module wears the
 * section holding it. Below {@link #FULL_EFFECT} condition a section (and the thrusters on it) lose effectiveness
 * smoothly, at most {@link #MAX_LOSS}, and a section worn right out gives nothing at all until it is repaired. Sections never
 * break, creative bodies don't wear, and wear can be switched off in the config. Repair is in the Body tab ({@link Bodies#repair}).
 *
 * <p>Wear is gathered per player and written to the section item in 1% steps, so the body isn't re-synced every tick.
 */
public final class Wear {
    /** Condition below which effectiveness starts to drop. */
    public static final float FULL_EFFECT = 0.5f;
    /** Effectiveness lost at condition 0. */
    public static final float MAX_LOSS = 0.25f;
    static final float STEP = 0.01f;
    /** Flying and working never wear a section right out: a Drone can't be stranded by its own thruster. */
    public static final float FLOOR_FROM_USE = 0.01f;

    /** Wear gathered since the last 1% step, per player and socket (server side; lost on restart, which is harmless). */
    private static final Map<UUID, Map<String, Float>> GATHERED = new java.util.concurrent.ConcurrentHashMap<>();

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

    /** A copy of {@code section} at {@code condition} (1 removes the component). */
    /** A colour for how worn a section is: white when new, through amber at half, to red when spent. */
    public static int tint(float condition) {
        float c = Math.max(0f, Math.min(1f, condition));
        float green = c >= FULL_EFFECT ? 0.72f + (1f - 0.72f) * (c - FULL_EFFECT) / (1f - FULL_EFFECT) : 0.72f * c / FULL_EFFECT;
        float blue = c >= FULL_EFFECT ? 0.25f + 0.75f * (c - FULL_EFFECT) / (1f - FULL_EFFECT) : 0.25f * c / FULL_EFFECT;
        return 0xFF000000 | 0xFF0000 | Math.round(green * 255f) << 8 | Math.round(blue * 255f);
    }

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

    /** What an amount of wear down to {@code floor} comes to for a section at {@code condition} that takes {@code rate} of each amount. */
    public static float room(float condition, float rate, float floor) {
        if (!(rate > 0f) || !(condition > floor)) {
            return 0f;
        }
        return Math.min(Float.MAX_VALUE, (condition - floor) / rate);
    }

    /**
     * Wears each section of {@code amounts} by its amount, scaled by its wear resistance as {@link #add(ServerPlayer, String, float)} does,
     * but never below {@link #FULL_EFFECT}, and stores the body once (G-force, step 3: harm spread over many sections in one tick).
     */
    public static void addAll(ServerPlayer player, Map<String, Float> amounts) {
        if (!Config.WEAR_ENABLED.get() || player.isCreative() || player.isSpectator() || amounts.isEmpty()) {
            return;
        }
        BodyData body = Bodies.data(player);
        BodyData worn = body;
        Map<String, Float> gathered = GATHERED.computeIfAbsent(player.getUUID(), id -> new HashMap<>());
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
        if (worn != body) {
            Bodies.store(player, worn);
        }
    }

    /** The share of each amount of wear that {@code section} takes: less its wear resistance, times its relic's wear multiplier. */
    private static float rate(ItemStack section, SectionStats stats) {
        // The relic is asked here and not rolled into the resistance: most sections have none, and a share of nothing can't get worse.
        return (1f - stats.wearResistance()) * com.voidreclaimer.relic.Artifact.multiplier(section, com.voidreclaimer.api.relic.ArtifactStat.WEAR);
    }

    /** Whether {@code socket} carries a thruster and no other section with one has any life left. */
    private static boolean lastThrust(ServerPlayer player, String socket) {
        BodyData body = Bodies.data(player);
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
}
