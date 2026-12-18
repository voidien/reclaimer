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
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

/** {@code debug unreadable give}'s carried data and chat lines (n1130y-debug-unreadable-give, n1201d-blueprint-gone-test-item). */
class UnreadableGiveTest {
    @Test
    void theItemCarriesOneGoneStackInSlotZeroUnderTheKey() {
        CompoundTag carried = UnreadableGive.carried("Items");
        assertEquals(Set.of("Items"), carried.getAllKeys());
        assertEquals(1, carried.getList("Items", Tag.TAG_COMPOUND).size());
        CompoundTag entry = carried.getList("Items", Tag.TAG_COMPOUND).getCompound(0);
        assertEquals("gone_mod:item", entry.getString("id"));
        assertEquals(1, entry.getInt("count"));
        assertEquals(true, entry.contains("Slot", Tag.TAG_BYTE), "the entry names its slot as a handler saves it");
        assertEquals(0, entry.getByte("Slot"));
        // Read as the readout reads it: a gone item, whatever is registered.
        assertEquals("item unknown", DebugUnreadable.why(entry, id -> !id.getNamespace().equals("gone_mod"), id -> true));
    }

    @Test
    void theBlockLineSaysWhetherItsListsNameTheKey() {
        assertEquals("Gave Dev void_reclaimer:relic_locker carrying 1 gone_mod:item it can't read, under Items (one of its lists: set down, it keeps it)",
                UnreadableGive.blockLine("Dev", "void_reclaimer:relic_locker", "Items", List.of("Items")));
        assertEquals("Gave Dev void_reclaimer:relic_locker carrying 1 gone_mod:item it can't read, under kept_by_a_later_version"
                        + " (a key no list of it names: set down, it leaves it untaken)",
                UnreadableGive.blockLine("Dev", "void_reclaimer:relic_locker", UnreadableGive.OTHER_KEY, List.of("Items")));
    }

    @Test
    void theBlueprintLineNamesOnlyTheGoneParts() {
        Map<String, ResourceLocation> sections = new LinkedHashMap<>();
        sections.put("torso", ResourceLocation.parse("void_reclaimer:mech_frame"));
        sections.put("left_arm", UnreadableGive.GONE_SECTION);
        Map<BodyData.Mount, ResourceLocation> modules = new LinkedHashMap<>();
        modules.put(new BodyData.Mount("torso", ModuleKind.SENSOR, 0), UnreadableGive.GONE_SENSOR);
        Blueprint design = new Blueprint("torso", sections, modules, Cosmetics.DEFAULT);
        assertEquals("2 part(s) no loaded mod registers: socket left_arm gone_mod:claw_arm, sensor 0 on torso gone_mod:lidar",
                UnreadableGive.goneNames(design));
    }
}
