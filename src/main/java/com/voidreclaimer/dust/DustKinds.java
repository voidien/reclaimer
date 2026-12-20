package com.voidreclaimer.dust;

import com.mojang.serialization.Codec;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.api.VoidReclaimerRegistries;
import com.voidreclaimer.api.dust.DustKind;
import java.lang.ref.WeakReference;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import javax.annotation.Nullable;
import net.minecraft.core.Registry;
import net.minecraft.core.RegistryAccess;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

/** Looks up registered {@link DustKind}s. Kinds are referred to by id everywhere else (saves, costs, clouds). */
public final class DustKinds {
    public static final ResourceLocation METALLIC = VoidReclaimer.id("metallic");
    public static final ResourceLocation SILICATE = VoidReclaimer.id("silicate");
    public static final ResourceLocation ICE = VoidReclaimer.id("ice");
    public static final ResourceLocation CARBON = VoidReclaimer.id("carbon");
    /** Comet Dust: only a comet's tail carries it, so it has no weight in generated clouds (docs/design/world-and-dust.md, "Exploration"). */
    public static final ResourceLocation COMET = VoidReclaimer.id("comet");

    /** The built-in kinds, exactly as datagen writes them; also used by unit tests. */
    public static final Map<ResourceLocation, DustKind> BUILTIN = builtin();

    /** A kind id; a bare name like {@code "metallic"} means {@code void_reclaimer:metallic} (older saves and recipes). */
    public static final Codec<ResourceLocation> ID_CODEC = com.voidreclaimer.registry.ModCodecs.ID;

    private static final int UNKNOWN_COLOR = 0x808080;

    private DustKinds() {}

    /** A registered kind with its id. */
    public record Entry(ResourceLocation id, DustKind kind) {}

    /** Sort order shared by client and server: {@link DustKind#order()}, then id. */
    public static final Comparator<Entry> ORDER =
            Comparator.comparingInt((Entry e) -> e.kind().order()).thenComparing(Entry::id);

    /**
     * A registry {@link #all} sorted, held weakly, with its size then. A dust kind registry is filled once, as a world loads or a client
     * logs in, and never changes after: a new one is a new object, and the size guards one still being filled.
     */
    private record Sorted(WeakReference<Registry<DustKind>> registry, int size, List<Entry> entries) {
        boolean of(Registry<DustKind> other) {
            return registry.get() == other && size == other.size();
        }
    }

    /** The last two registries sorted: in a game of one's own the server's and the client's, so neither sorts again on every ask. */
    private static volatile Sorted last, before;

    /** All registered kinds in {@link #ORDER}: the same list for a registry each time, as a ship's dust drag asks every physics step. */
    public static List<Entry> all(RegistryAccess access) {
        Registry<DustKind> registry = access.registry(VoidReclaimerRegistries.DUST_KIND).orElse(null);
        if (registry == null) {
            return List.of();
        }
        Sorted now = last;
        if (now != null && now.of(registry)) {
            return now.entries();
        }
        Sorted other = before;
        if (other != null && other.of(registry)) {
            return other.entries();
        }
        List<Entry> entries = sorted(registry);
        before = now;
        last = new Sorted(new WeakReference<>(registry), registry.size(), entries);
        return entries;
    }

    /** {@code registry}'s kinds in {@link #ORDER}, sorted now. */
    static List<Entry> sorted(Registry<DustKind> registry) {
        return registry.entrySet().stream()
                .map(e -> new Entry(e.getKey().location(), e.getValue()))
                .sorted(ORDER)
                .toList();
    }

    /** {@code ids} in display order: registered kinds in {@link #ORDER}, then unknown ids by name. */
    public static List<ResourceLocation> ordered(RegistryAccess access, java.util.Collection<ResourceLocation> ids) {
        List<ResourceLocation> result = new java.util.ArrayList<>();
        for (Entry entry : all(access)) {
            if (ids.contains(entry.id())) {
                result.add(entry.id());
            }
        }
        ids.stream().filter(id -> !result.contains(id)).sorted().forEach(result::add);
        return result;
    }

    /** The built-in kinds as entries, in {@link #ORDER}. */
    public static List<Entry> builtinEntries() {
        return BUILTIN.entrySet().stream()
                .map(e -> new Entry(e.getKey(), e.getValue()))
                .sorted(ORDER)
                .toList();
    }

    /** Picks a kind from a uniform value in [0, 1) by cloud weight; null if no kind can appear in clouds. */
    @Nullable
    public static ResourceLocation pick(List<Entry> kinds, double roll) {
        double total = 0;
        for (Entry entry : kinds) {
            total += entry.kind().cloudWeight();
        }
        if (total <= 0) {
            return null;
        }
        double target = roll * total;
        ResourceLocation last = null;
        for (Entry entry : kinds) {
            if (entry.kind().cloudWeight() <= 0) {
                continue;
            }
            last = entry.id();
            target -= entry.kind().cloudWeight();
            if (target < 0) {
                return entry.id();
            }
        }
        return last;
    }

    /**
     * About one cloud in how many is of kind {@code id}, by cloud weight, as {@link #pick} chooses them: 0 when it is in no cloud, 1 when
     * more than two clouds in three are (JEI's cost tooltip says where a dust is found).
     */
    public static int oneCloudIn(List<Entry> kinds, ResourceLocation id) {
        double total = 0;
        double weight = 0;
        for (Entry entry : kinds) {
            double cloudWeight = Math.max(0, entry.kind().cloudWeight());
            total += cloudWeight;
            if (entry.id().equals(id)) {
                weight = cloudWeight;
            }
        }
        return weight <= 0 ? 0 : (int) Math.max(1, Math.round(total / weight));
    }

    /**
     * The kinds the dust meter shows a row for, in their order: every kind found in generated clouds, and a kind in none of them (Comet Dust,
     * a datapack's weight-0 kind) only while some is held, so the meter does not name a dust before the player has met it. The same list
     * when nothing is left out.
     */
    public static List<Entry> shown(List<Entry> kinds, DustData held) {
        boolean all = true;
        for (Entry entry : kinds) {
            if (!meterRow(entry, held)) {
                all = false;
                break;
            }
        }
        return all ? kinds : kinds.stream().filter(entry -> meterRow(entry, held)).toList();
    }

    private static boolean meterRow(Entry entry, DustData held) {
        return entry.kind().cloudWeight() > 0 || held.get(entry.id()) > 0f;
    }

    @Nullable
    public static DustKind get(RegistryAccess access, ResourceLocation id) {
        return access.registry(VoidReclaimerRegistries.DUST_KIND).map(registry -> registry.get(id)).orElse(null);
    }

    /** HUD color of a kind; grey for ids that are no longer registered. */
    public static int color(RegistryAccess access, ResourceLocation id) {
        DustKind kind = get(access, id);
        return kind == null ? UNKNOWN_COLOR : kind.color();
    }

    public static Component name(RegistryAccess access, ResourceLocation id) {
        DustKind kind = get(access, id);
        return kind == null ? Component.literal(id.toString()) : kind.displayName(id);
    }

    /** The built-in kinds' HUD sprite: {@code textures/gui/sprites/hud/dust_<kind>.png}. */
    private static ResourceLocation icon(ResourceLocation kind) {
        return VoidReclaimer.id("hud/dust_" + kind.getPath());
    }

    private static Map<ResourceLocation, DustKind> builtin() {
        Map<ResourceLocation, DustKind> map = new LinkedHashMap<>();
        // Order and weights match the Phase 3 enum, so existing worlds keep their cloud kinds.
        map.put(METALLIC, new DustKind(0xB8C2CC, 0.30, 0, icon(METALLIC)));
        map.put(SILICATE, new DustKind(0xD9B38C, 0.35, 1, icon(SILICATE)));
        map.put(ICE, new DustKind(0x9FE3FF, 0.20, 2, icon(ICE)));
        map.put(CARBON, new DustKind(0x6E6A80, 0.15, 3, icon(CARBON)));
        map.put(COMET, new DustKind(0xE6B8FF, 0.0, 4, icon(COMET)));
        return Map.copyOf(map);
    }
}
