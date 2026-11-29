package com.voidreclaimer.registry;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.world.item.component.CustomData;
import org.junit.jupiter.api.Test;

/**
 * {@link KeepsUnread} and {@link SavedStacks#keepCarried} (the owner's answer of 2026-11-28, {@code n1128q-kept-unread-helper}): one
 * set-down for every block that keeps stacks it can't read, and no block with a hand-written copy of its own.
 */
class KeepsUnreadTest {
    private static CompoundTag entry(String id, int slot) {
        CompoundTag tag = new CompoundTag();
        tag.putString("id", id);
        tag.putByte("Slot", (byte) slot);
        return tag;
    }

    /** A block with two lists, as the Station Core has: the plain slots' and the further slots'. */
    private static final class TwoLists implements KeepsUnread {
        List<CompoundTag> plain = List.of();
        List<CompoundTag> more = List.of();

        @Override
        public List<KeptList> keptLists() {
            return List.of(new KeptList("Items", entry -> entry, () -> plain, list -> plain = list),
                    new KeptList("more_items", entry -> entry.getCompound("item"), () -> more, list -> more = list));
        }
    }

    private static ListTag list(CompoundTag... entries) {
        ListTag list = new ListTag();
        for (CompoundTag entry : entries) {
            list.add(entry.copy());
        }
        return list;
    }

    @Test
    void eachListKeepsWhatTheItemCarriedUnderItsOwnKeyAfterWhatItKept() {
        TwoLists block = new TwoLists();
        CompoundTag kept = entry("gone_mod:kept", 1);
        CompoundTag part = entry("gone_mod:part", 3);
        CompoundTag far = entry("gone_mod:far", 40);
        block.plain = List.of(kept);
        CompoundTag carried = new CompoundTag();
        carried.put("Items", list(kept, part));
        carried.put("more_items", list(far));
        SavedStacks.keepCarried(CustomData.of(carried), block);
        assertEquals(List.of(kept, part), block.plain, "the plain list: what it kept, then the carried one it did not keep");
        assertEquals(List.of(far), block.more, "the further list: what the item carried under its own key");
    }

    @Test
    void anItemThatCarriesNothingLeavesEveryListAsItWas() {
        TwoLists block = new TwoLists();
        CompoundTag kept = entry("gone_mod:kept", 1);
        block.plain = List.of(kept);
        SavedStacks.keepCarried(null, block);
        assertEquals(List.of(kept), block.plain);
        assertEquals(List.of(), block.more);
    }

    /**
     * Every block that keeps what it can't read, by the interface or by naming the component, both carries and sets down through the
     * helper: a block that implements {@link KeepsUnread} but never sets down what its item carried, or carries by hand, fails here.
     */
    @Test
    void everyBlockThatCarriesWhatItCantReadUsesTheHelper() throws IOException {
        Path root = Path.of("").toAbsolutePath();
        while (!Files.exists(root.resolve("CLAUDE.md"))) {
            root = root.getParent();
        }
        Pattern keeps = Pattern.compile("\\bclass\\s+\\w+[^{]*\\bimplements\\b[^{]*\\bKeepsUnread\\b");
        Path registry = root.resolve("src/main/java/com/voidreclaimer/registry");
        List<String> handWritten = new ArrayList<>();
        int blocks = 0;
        try (Stream<Path> files = Files.walk(root.resolve("src/main/java"))) {
            for (Path file : files.filter(path -> path.toString().endsWith(".java")).toList()) {
                if (file.equals(registry.resolve("KeepsUnread.java")) || file.equals(registry.resolve("SavedStacks.java"))) {
                    continue;
                }
                String source = Files.readString(file);
                boolean implementsIt = keeps.matcher(source).find();
                boolean namesIt = file.getFileName().toString().endsWith("BlockEntity.java") && source.contains("KEPT_UNREAD");
                if (!implementsIt && !namesIt) {
                    continue;
                }
                blocks++;
                boolean helper = implementsIt && source.contains("SavedStacks.keepCarried(")
                        && source.contains("SavedStacks.carryUnread(components, this, components(),");
                if (!helper || source.contains("SavedStacks.takeUnread(")) {
                    handWritten.add(file.getFileName().toString());
                }
            }
        }
        assertTrue(blocks >= 5, "the five blocks that keep what they can't read were not found: " + blocks);
        assertEquals(List.of(), handWritten, "block entities that keep what they can't read but do not both carry it by"
                + " SavedStacks.carryUnread and set it down by keepCarried, or do either by hand");
    }
}
