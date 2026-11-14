package com.voidreclaimer.registry;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.IntTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import org.junit.jupiter.api.Test;

/**
 * {@link ModCodecs#listOf}: what a block keeps unread may be of any kind, and writing it beside the entries it could read must not throw
 * (a plain list's {@code add} does, and the block's chunk then stops saving). Reading the list the way the codecs do gives every entry back.
 */
class ModCodecsListOfTest {
    private static CompoundTag order(String recipe) {
        CompoundTag tag = new CompoundTag();
        tag.putString("recipe", recipe);
        tag.putInt("keep", 4);
        return tag;
    }

    /** The entries as every codec reads them, in this mod's {@code keepingUnread} and in vanilla's {@code listOf}. */
    private static List<Tag> readBack(Tag list) {
        return NbtOps.INSTANCE.getStream(list).getOrThrow().toList();
    }

    @Test
    void aStringBesideCompoundsDoesNotStopTheSaveAndComesBackAsItWas() {
        List<Tag> entries = List.of(order("minecraft:stick"), StringTag.valueOf("minecraft:stick"), order("minecraft:bucket"));
        Tag saved = assertDoesNotThrow(() -> ModCodecs.listOf(entries));
        assertEquals(entries, readBack(saved));
    }

    @Test
    void theKeptEntryOfAnotherKindWrittenAfterTheRestComesBackLast() {
        List<Tag> entries = List.of(order("minecraft:stick"), order("minecraft:bucket"), StringTag.valueOf("gone"), IntTag.valueOf(7));
        assertEquals(entries, readBack(ModCodecs.listOf(entries)));
    }

    @Test
    void aListOfCompoundsIsAnOrdinaryListOfThem() {
        List<Tag> entries = List.of(order("minecraft:stick"), order("minecraft:bucket"));
        Tag saved = ModCodecs.listOf(entries);
        // The shape a save has always had: nothing wrapped, so an old reader and `getList(name, 10)` see the compounds themselves.
        ListTag list = assertInstanceOf(ListTag.class, saved);
        assertEquals(Tag.TAG_COMPOUND, list.getElementType());
        assertEquals(entries, List.copyOf(list));
    }

    @Test
    void aCompoundThatLooksLikeTheWrapperSurvivesToo() {
        CompoundTag lookalike = new CompoundTag();
        lookalike.putInt("", 5);
        List<Tag> entries = List.of(order("minecraft:stick"), lookalike, StringTag.valueOf("gone"));
        assertEquals(entries, readBack(ModCodecs.listOf(entries)));
        assertEquals(List.of(lookalike), readBack(ModCodecs.listOf(List.of(lookalike))));
    }

    @Test
    void entriesAllOfOneOtherKindAndNoEntriesAtAllWriteToo() {
        List<Tag> strings = List.of(StringTag.valueOf("a"), StringTag.valueOf("b"));
        assertEquals(strings, readBack(ModCodecs.listOf(strings)));
        List<Tag> numbers = List.of(IntTag.valueOf(1), IntTag.valueOf(2));
        assertEquals(numbers, readBack(ModCodecs.listOf(numbers)));
        Tag none = ModCodecs.listOf(List.of());
        assertTrue(readBack(none).isEmpty(), "an empty list read back as " + readBack(none));
        // A block puts it into its save as it is: a list, never the End tag, which a compound can't hold under a name.
        assertInstanceOf(ListTag.class, none);
    }

    @Test
    void entriesOfGivesBackWhatListOfWasGiven() {
        CompoundTag lookalike = new CompoundTag();
        lookalike.putInt("", 5);
        List<Tag> mixed = List.of(order("minecraft:stick"), StringTag.valueOf("gone"), lookalike, IntTag.valueOf(7));
        assertEquals(mixed, ModCodecs.entriesOf(ModCodecs.listOf(mixed)));
        List<Tag> strings = List.of(StringTag.valueOf("a"), StringTag.valueOf("b"));
        assertEquals(strings, ModCodecs.entriesOf(ModCodecs.listOf(strings)));
        List<Tag> numbers = List.of(IntTag.valueOf(1), IntTag.valueOf(2));
        assertEquals(numbers, ModCodecs.entriesOf(ModCodecs.listOf(numbers)));
        assertTrue(ModCodecs.entriesOf(ModCodecs.listOf(List.of())).isEmpty());
    }

    @Test
    void aListSavedBeforeIsReadAsItWas() {
        // What the block wrote when it only ever held compounds: nothing wrapped, and nothing taken off.
        ListTag old = new ListTag();
        old.add(order("minecraft:stick"));
        old.add(order("minecraft:bucket"));
        assertEquals(List.copyOf(old), ModCodecs.entriesOf(old));
    }

    @Test
    void noTagIsNoEntriesAndAValueThatIsNoListIsOneEntryKeptWhole() {
        assertTrue(ModCodecs.entriesOf(null).isEmpty());
        assertEquals(List.of(StringTag.valueOf("not a list")), ModCodecs.entriesOf(StringTag.valueOf("not a list")));
        assertEquals(List.of(order("minecraft:stick")), ModCodecs.entriesOf(order("minecraft:stick")));
    }

    @Test
    void whatEntriesOfGivesIsACopy() {
        CompoundTag source = order("minecraft:stick");
        ListTag list = new ListTag();
        list.add(source);
        ((CompoundTag) ModCodecs.entriesOf(list).get(0)).putInt("keep", 99);
        assertEquals(4, source.getInt("keep"), "changing an entry changed the saved tag");
    }
}
