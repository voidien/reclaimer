package com.voidreclaimer.client.screen;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.voidreclaimer.api.VoidReclaimerRegistries;
import com.voidreclaimer.api.milestone.Milestone;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.KeybindContents;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

/** The milestone toast says what to do next, with the bound Replicator key (docs/design/ui.md, step 1.2). */
class MilestoneToastTextTest {
    private static final Pattern PLACEHOLDER = Pattern.compile("%(?:(\\d+)\\$)?s");

    @Test
    void aMilestoneWithNoDesignsSendsThePlayerToItsLog() {
        TranslatableContents text = contents(MilestoneToast.body(0));
        assertEquals("toast.void_reclaimer.read", text.getKey());
        assertReplicatorKey(text.getArgs()[0]);
    }

    @Test
    void oneDesignIsOneDesign() {
        TranslatableContents text = contents(MilestoneToast.body(1));
        assertEquals("toast.void_reclaimer.design", text.getKey());
        assertReplicatorKey(text.getArgs()[0]);
    }

    @Test
    void severalDesignsAreCounted() {
        TranslatableContents text = contents(MilestoneToast.body(4));
        assertEquals("toast.void_reclaimer.designs", text.getKey());
        assertEquals(4, text.getArgs()[0]);
        assertReplicatorKey(text.getArgs()[1]);
    }

    @Test
    void everyToastLineFillsItsPlaceholdersWithTheArgumentsItGets() throws Exception {
        JsonObject lang = lang();
        for (int designs : new int[] {0, 1, 4}) {
            TranslatableContents text = contents(MilestoneToast.body(designs));
            assertTrue(lang.has(text.getKey()), text.getKey() + " has no English line");
            assertEquals(text.getArgs().length, placeholders(lang.get(text.getKey()).getAsString()), text.getKey());
        }
        // The count comes first and the key second in the line, as the arguments are given.
        String designs = lang.get("toast.void_reclaimer.designs").getAsString();
        assertTrue(designs.indexOf("%1$s") < designs.indexOf("%2$s"), designs);
    }

    @Test
    void aFloodOfMilestonesSharesOneToast() throws Exception {
        assertTrue(!MilestoneToast.batched(3), "three keep a toast each");
        assertTrue(MilestoneToast.batched(4), "four share one");
        TranslatableContents title = contents(MilestoneToast.batchTitle(20));
        assertEquals("toast.void_reclaimer.logs", title.getKey());
        assertEquals(20, title.getArgs()[0]);
        // With designs it says what a single toast says; with none it sends the player to the logs, which are many.
        assertEquals("toast.void_reclaimer.designs", contents(MilestoneToast.batchBody(7)).getKey());
        TranslatableContents read = contents(MilestoneToast.batchBody(0));
        assertEquals("toast.void_reclaimer.read_all", read.getKey());
        assertReplicatorKey(read.getArgs()[0]);
        JsonObject lang = lang();
        for (TranslatableContents text : List.of(title, read)) {
            assertTrue(lang.has(text.getKey()), text.getKey() + " has no English line");
            assertEquals(text.getArgs().length, placeholders(lang.get(text.getKey()).getAsString()), text.getKey());
        }
    }

    @Test
    void designsAreCountedForTheirOwnMilestone() {
        // Each design's milestone: the toast reads them from the client's Replicator recipes.
        List<ResourceKey<Milestone>> unlockedBy = List.of(milestone("awakening"), milestone("awakening"), milestone("starship"));
        assertEquals(2, MilestoneToast.designs(unlockedBy, milestone("awakening")));
        assertEquals(1, MilestoneToast.designs(unlockedBy, milestone("starship")));
        assertEquals(0, MilestoneToast.designs(unlockedBy, milestone("shield_thanks")));
    }

    @Test
    void theCardGrowsWithItsText() {
        assertEquals(32, MilestoneToast.height(1, 1), "a one-line body fits the vanilla slot");
        assertTrue(MilestoneToast.height(1, 2) > 32, "a second line needs room");
        assertTrue(MilestoneToast.height(2, 2) > MilestoneToast.height(1, 2), "a long title wraps too");
    }

    private static TranslatableContents contents(Component component) {
        return assertInstanceOf(TranslatableContents.class, component.getContents());
    }

    private static void assertReplicatorKey(Object arg) {
        Component key = assertInstanceOf(Component.class, arg);
        assertEquals("key.void_reclaimer.replicator", assertInstanceOf(KeybindContents.class, key.getContents()).getName());
    }

    /** A milestone's key, made here: fastTest runs without the game's registries, so no recipe can be built. */
    private static ResourceKey<Milestone> milestone(String name) {
        return ResourceKey.create(VoidReclaimerRegistries.MILESTONE, ResourceLocation.fromNamespaceAndPath("void_reclaimer", name));
    }

    /** How many arguments a line uses: the highest numbered placeholder, or the count of plain ones. */
    private static int placeholders(String line) {
        Matcher m = PLACEHOLDER.matcher(line);
        int plain = 0;
        int highest = 0;
        while (m.find()) {
            if (m.group(1) == null) {
                plain++;
            } else {
                highest = Math.max(highest, Integer.parseInt(m.group(1)));
            }
        }
        return Math.max(plain, highest);
    }

    private static JsonObject lang() throws Exception {
        try (Reader in = new InputStreamReader(MilestoneToastTextTest.class.getResourceAsStream("/assets/void_reclaimer/lang/en_us.json"),
                StandardCharsets.UTF_8)) {
            return JsonParser.parseReader(in).getAsJsonObject();
        }
    }
}
