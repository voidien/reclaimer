package com.voidreclaimer.component;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.api.VoidReclaimerRegistries;
import com.voidreclaimer.api.component.ComponentKind;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import javax.annotation.Nullable;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/**
 * Looks up registered {@link ComponentKind}s. A kind is referred to by id everywhere else, and what counts as one is the item tag
 * {@link #tag}, so a datapack widens a kind without touching code.
 */
public final class ComponentKinds {
    public static final ResourceLocation PLATE = VoidReclaimer.id("plate");
    public static final ResourceLocation MOTOR = VoidReclaimer.id("motor");
    public static final ResourceLocation CIRCUIT = VoidReclaimer.id("circuit");
    public static final ResourceLocation POWER_CELL = VoidReclaimer.id("power_cell");
    public static final ResourceLocation SUPERCONDUCTOR = VoidReclaimer.id("superconductor");

    /** The built-in kinds, exactly as datagen writes them; also used by unit tests. */
    public static final Map<ResourceLocation, ComponentKind> BUILTIN = builtin();

    private ComponentKinds() {}

    /** A registered kind with its id. */
    public record Entry(ResourceLocation id, ComponentKind kind) {}

    /** Sort order shared by client and server: {@link ComponentKind#order()}, then id. */
    public static final Comparator<Entry> ORDER =
            Comparator.comparingInt((Entry e) -> e.kind().order()).thenComparing(Entry::id);

    /** The item tag of everything that counts as kind {@code id}: {@code <namespace>:components/<name>}. */
    public static TagKey<Item> tag(ResourceLocation id) {
        return TagKey.create(Registries.ITEM, id.withPrefix("components/"));
    }

    /** All registered kinds in {@link #ORDER}. */
    public static List<Entry> all(RegistryAccess access) {
        return access.registry(VoidReclaimerRegistries.COMPONENT_KIND)
                .map(registry -> registry.entrySet().stream()
                        .map(e -> new Entry(e.getKey().location(), e.getValue()))
                        .sorted(ORDER)
                        .toList())
                .orElse(List.of());
    }

    @Nullable
    public static ComponentKind get(RegistryAccess access, ResourceLocation id) {
        return access.registry(VoidReclaimerRegistries.COMPONENT_KIND).map(registry -> registry.get(id)).orElse(null);
    }

    /** The name of a kind; the id itself for one that is no longer registered. */
    public static Component name(RegistryAccess access, ResourceLocation id) {
        ComponentKind kind = get(access, id);
        return kind == null ? Component.literal(id.toString()) : kind.displayName(id);
    }

    /** Whether {@code stack} counts as a component of kind {@code id}. */
    public static boolean counts(ItemStack stack, ResourceLocation id) {
        return !stack.isEmpty() && stack.is(tag(id));
    }

    /** The registered kinds {@code stack} counts as, in {@link #ORDER}: an iron sheet is a plate, and may be more than one kind. */
    public static List<ResourceLocation> kindsOf(RegistryAccess access, ItemStack stack) {
        if (stack.isEmpty()) {
            return List.of();
        }
        return all(access).stream().map(Entry::id).filter(id -> stack.is(tag(id))).toList();
    }

    private static Map<ResourceLocation, ComponentKind> builtin() {
        Map<ResourceLocation, ComponentKind> map = new LinkedHashMap<>();
        // Tier 1: open from the start (Fabricator at Awakening). A power cell is tier 2 and a superconductor tier 3: later machines and parts
        // ask for them, and wrecks hold them deeper in. Each recipe keeps its own milestone, whatever its kind's tier.
        map.put(PLATE, new ComponentKind(VoidReclaimer.id("plate"), 1, 0));
        map.put(MOTOR, new ComponentKind(VoidReclaimer.id("motor"), 1, 1));
        map.put(CIRCUIT, new ComponentKind(VoidReclaimer.id("circuit"), 1, 2));
        map.put(POWER_CELL, new ComponentKind(VoidReclaimer.id("power_cell"), 2, 3));
        map.put(SUPERCONDUCTOR, new ComponentKind(VoidReclaimer.id("superconductor"), 3, 4));
        return Collections.unmodifiableMap(map);
    }
}
