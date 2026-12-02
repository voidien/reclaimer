package com.voidreclaimer.dust;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;

import com.mojang.serialization.Lifecycle;
import com.voidreclaimer.api.VoidReclaimerRegistries;
import com.voidreclaimer.api.dust.DustKind;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import net.minecraft.core.MappedRegistry;
import net.minecraft.core.Registry;
import net.minecraft.core.RegistryAccess;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

/** {@link DustKinds#all} sorts a registry once and hands out that list again, until it is asked of another registry or this one grew. */
class DustKindsAllTest {
    @Test
    void aRegistryIsSortedOnceAndAgainOnlyWhenItChanged() {
        List<Map.Entry<ResourceLocation, DustKind>> builtin = new ArrayList<>(DustKinds.BUILTIN.entrySet());
        // Registered backwards, so the list is sorted, not in the order it came; each leaves out another kind, so the two are the same size.
        List<Map.Entry<ResourceLocation, DustKind>> backwards = builtin.reversed();
        MappedRegistry<DustKind> first = registry(backwards.subList(1, backwards.size()));
        RegistryAccess one = new RegistryAccess.ImmutableRegistryAccess(List.of(first));
        List<DustKinds.Entry> sorted = DustKinds.all(one);
        assertEquals(DustKinds.sorted(first), sorted);
        assertEquals(builtin.size() - 1, sorted.size());
        assertSame(sorted, DustKinds.all(one), "the same registry was sorted again");
        List<Map.Entry<ResourceLocation, DustKind>> another = new ArrayList<>(backwards);
        another.remove(1);
        MappedRegistry<DustKind> second = registry(another);
        RegistryAccess two = new RegistryAccess.ImmutableRegistryAccess(List.of(second));
        List<DustKinds.Entry> other = DustKinds.all(two);
        assertEquals(DustKinds.sorted(second), other, "another registry of the same size was handed the first one's list");
        // Both sides of a game ask in turn: each keeps its own list.
        assertSame(sorted, DustKinds.all(one));
        assertSame(other, DustKinds.all(two));
        // A registry still being filled is sorted again once it has grown.
        Registry.register(first, backwards.get(0).getKey(), backwards.get(0).getValue());
        assertEquals(DustKinds.sorted(first), DustKinds.all(one), "a registry that grew kept its old list");
        assertEquals(builtin.size(), DustKinds.all(one).size());
    }

    private static MappedRegistry<DustKind> registry(List<Map.Entry<ResourceLocation, DustKind>> kinds) {
        MappedRegistry<DustKind> registry = new MappedRegistry<>(VoidReclaimerRegistries.DUST_KIND, Lifecycle.stable());
        kinds.forEach(kind -> Registry.register(registry, kind.getKey(), kind.getValue()));
        return registry;
    }
}
