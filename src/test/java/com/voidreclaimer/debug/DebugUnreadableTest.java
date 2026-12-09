package com.voidreclaimer.debug;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.voidreclaimer.api.body.ModuleKind;
import com.voidreclaimer.body.BodyData;
import com.voidreclaimer.body.Blueprint;
import com.voidreclaimer.body.Cosmetics;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

/** {@code debug unreadable}'s lines and its reason for each stack (the owner's answer n1128q-debug-unreadable-block). */
class DebugUnreadableTest {
    private static final Set<ResourceLocation> ITEMS = Set.of(ResourceLocation.parse("minecraft:iron_pickaxe"));
    private static final Set<ResourceLocation> COMPONENTS = Set.of(ResourceLocation.parse("minecraft:damage"));

    private static CompoundTag stack(String id, String... components) {
        CompoundTag tag = new CompoundTag();
        tag.putString("id", id);
        tag.putInt("count", 1);
        CompoundTag parts = new CompoundTag();
        for (String component : components) {
            parts.putInt(component, 1);
        }
        if (components.length > 0) {
            tag.put("components", parts);
        }
        return tag;
    }

    private static String why(CompoundTag stack) {
        return DebugUnreadable.why(stack, ITEMS::contains, COMPONENTS::contains);
    }

    @Test
    void anUnknownItemIsNamedSoBeforeItsComponents() {
        assertEquals("item unknown", why(stack("gone_mod:part", "gone_mod:affix")));
        assertEquals("item unknown", why(stack("not an id")));
    }

    @Test
    void aKnownItemNamesEachComponentNoModRegistersAndRemovedOnesToo() {
        assertEquals("components !gone_mod:curse, gone_mod:affix", why(stack("minecraft:iron_pickaxe", "minecraft:damage", "gone_mod:affix", "!gone_mod:curse")));
        assertEquals("a part that does not read", why(stack("minecraft:iron_pickaxe", "minecraft:damage")));
    }

    @Test
    void theLinesCountEachListAndSayWhyEachStackCantBeRead() {
        List<DebugUnreadable.Read> lists = List.of(
                new DebugUnreadable.Read("Items", List.of(new DebugUnreadable.Entry("gone_mod:part", 3, 1, "item unknown"),
                        new DebugUnreadable.Entry("minecraft:diamond", 1, 0, null))),
                new DebugUnreadable.Read("more_items", List.of()));
        assertEquals(List.of("void_reclaimer:relic_locker at 1, 2, 3: keeps 2 as saved, 1 it can't read now, in 1 list(s)",
                "  Items: 2, 1 can't be read",
                "    gone_mod:part x3 in slot 1: item unknown",
                "    minecraft:diamond x1 in slot 0: reads now (it waits for room)"),
                DebugUnreadable.lines("void_reclaimer:relic_locker at 1, 2, 3", lists, false));
    }

    @Test
    void anItemOrBlockWithNothingSaysSoInOneLine() {
        assertEquals(List.of("The held minecraft:stone: carries nothing its block could not read"),
                DebugUnreadable.lines("The held minecraft:stone", List.of(), true));
        assertEquals(List.of("x: keeps nothing as saved"), DebugUnreadable.lines("x", List.of(new DebugUnreadable.Read("Items", List.of())), false));
    }

    @Test
    void aCarriedStackHasNoReadCount() {
        List<DebugUnreadable.Read> lists = List.of(new DebugUnreadable.Read("ion_shields", List.of(new DebugUnreadable.Entry("gone_mod:shield", 1, -1, "item unknown"))));
        assertEquals(List.of("The held void_reclaimer:relay: carries 1 its block could not read, in 1 list(s)", "  ion_shields: 1",
                "    gone_mod:shield x1: item unknown"), DebugUnreadable.lines("The held void_reclaimer:relay", lists, true));
    }

    @Test
    void aBlueprintNamesEachGonePartBySocketOrMountAndNothingWhenAllRead() {
        ResourceLocation frame = ResourceLocation.parse("void_reclaimer:mech_frame");
        Map<String, ResourceLocation> sections = new LinkedHashMap<>();
        sections.put("torso", frame);
        sections.put("left_arm", ResourceLocation.parse("gone_mod:claw_arm"));
        Map<BodyData.Mount, ResourceLocation> modules = new LinkedHashMap<>();
        modules.put(new BodyData.Mount("torso", ModuleKind.THRUSTER, 0), ResourceLocation.parse("void_reclaimer:ion_thruster"));
        modules.put(new BodyData.Mount("torso", ModuleKind.SENSOR, 1), ResourceLocation.parse("gone_mod:lidar"));
        Blueprint blueprint = new Blueprint("torso", sections, modules, Cosmetics.DEFAULT);
        Set<ResourceLocation> known = Set.of(frame, ResourceLocation.parse("void_reclaimer:ion_thruster"));
        assertEquals(List.of(
                "  Its Body Blueprint keeps 2 part(s) no loaded mod registers; building passes over them:",
                "    socket left_arm: gone_mod:claw_arm: item unknown",
                "    sensor 1 on torso: gone_mod:lidar: item unknown"), DebugUnreadable.goneLines(blueprint, known::contains));
        assertEquals(List.of(), DebugUnreadable.goneLines(blueprint, id -> true), "a Blueprint whose parts all read adds no line");
    }
}
