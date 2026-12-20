package com.voidreclaimer.gametest.world;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.api.VoidReclaimerRegistries;
import com.voidreclaimer.api.codex.CodexEntry;
import com.voidreclaimer.codex.BuiltinCodex;
import com.voidreclaimer.codex.Codex;
import com.voidreclaimer.gametest.GameTestPack;
import com.voidreclaimer.gametest.TestPlayers;
import com.voidreclaimer.replicator.Milestones;
import com.voidreclaimer.replicator.Replicator;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * The Codex's pages (docs/design/ui.md, "The Codex"; {@code codex/Codex}), with the GameTest pack's own pages: {@code test_entry}, open
 * from the start (no {@code after}), first by its order, with an icon no mod has and a category no pack has; and
 * {@code test_category_page}, last by its order, under the pack's own {@code test_category} (order 5, between Basics and Making).
 */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class CodexGameTests {
    private static final ResourceLocation TEST_ENTRY = ResourceLocation.fromNamespaceAndPath(GameTestPack.NAMESPACE, "test_entry");
    private static final ResourceLocation TEST_CATEGORY_PAGE = ResourceLocation.fromNamespaceAndPath(GameTestPack.NAMESPACE, "test_category_page");

    private CodexGameTests() {}

    /** Every built-in page and a pack's page load; each built-in icon, Ponder and recipe link names an item that exists. */
    @GameTest(template = "empty")
    public static void theBuiltInPagesAndAPacksPageLoad(GameTestHelper helper) {
        Registry<CodexEntry> pages = helper.getLevel().registryAccess().registryOrThrow(VoidReclaimerRegistries.CODEX);
        List<String> problems = new ArrayList<>();
        for (ResourceKey<CodexEntry> key : BuiltinCodex.ALL.keySet()) {
            CodexEntry page = pages.get(key);
            if (page == null) {
                problems.add("not loaded: " + key.location());
                continue;
            }
            for (ResourceLocation item : List.of(page.icon(), page.ponder(), page.recipes(), page.uses()).stream().flatMap(java.util.Optional::stream).toList()) {
                if (!BuiltInRegistries.ITEM.containsKey(item)) {
                    problems.add(key.location() + ": no item " + item);
                }
            }
        }
        CodexEntry pack = pages.get(TEST_ENTRY);
        helper.assertTrue(pack != null, "the pack's page didn't load");
        helper.assertTrue(pack.icon().map(icon -> icon.getPath().equals("no_such_item")).orElse(false), "the unknown icon wasn't kept: " + pack.icon());
        helper.assertTrue(pack.sprite().map(sprite -> sprite.getPath().equals("no_such_sprite")).orElse(false),
                "the pack's sprite wasn't kept: " + pack.sprite());
        helper.assertTrue(pack.usesItem().map(uses -> uses.getPath().equals("no_such_uses_item")).orElse(false),
                "the pack's uses item wasn't kept: " + pack.uses());
        CodexEntry dust = pages.get(BuiltinCodex.DUST);
        helper.assertTrue(dust != null && dust.recipes().isEmpty() && dust.usesItem().isPresent(),
                "the Dust page has no uses item of its own: " + (dust == null ? null : dust.uses()));
        CodexEntry replicator = pages.get(BuiltinCodex.REPLICATOR);
        helper.assertTrue(replicator != null && replicator.sprite().map(sprite -> sprite.equals(BuiltinCodex.AI_CORE)).orElse(false),
                "the Replicator's page has no AI core glyph: " + (replicator == null ? null : replicator.sprite()));
        helper.assertTrue(problems.isEmpty(), String.join("; ", problems));
        helper.succeed();
    }

    /** A page waits for its milestone: before the boot a player has only pages with none, after it the boot's pages too, in order. */
    @GameTest(template = "empty")
    public static void aPageWaitsForItsMilestone(GameTestHelper helper) {
        ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, 402_000.5, 80, 0.5);
        TestPlayers.notYetAwake(player);
        Replicator.store(player, Replicator.data(player).withoutUnlocked(Milestones.FIRST_DUST));
        List<ResourceLocation> before = ids(player);
        helper.assertTrue(before.contains(TEST_ENTRY), "a page with no milestone is missing: " + before);
        helper.assertTrue(!before.contains(BuiltinCodex.FLIGHT.location()), "a boot page before the boot: " + before);

        Replicator.grant(player, Milestones.AWAKENING);
        List<ResourceLocation> after = ids(player);
        helper.assertTrue(after.indexOf(TEST_ENTRY) == 0 && after.indexOf(BuiltinCodex.FLIGHT.location()) == 1,
                "not in order after the boot: " + after);
        helper.assertTrue(after.contains(BuiltinCodex.REPLICATOR.location()), "the Replicator's page didn't open: " + after);
        helper.assertTrue(!after.contains(BuiltinCodex.TOOLS.location()), "a First Dust page at the boot: " + after);
        helper.succeed();
    }

    /**
     * The pages group under their categories, by the categories' order, with "Other" last: a pack's category sits by its order among
     * the built-in ones, and a page naming a category no pack has keeps that id and shows under "Other".
     */
    @GameTest(template = "empty")
    public static void pagesGroupUnderTheirCategories(GameTestHelper helper) {
        var access = helper.getLevel().registryAccess();
        List<Codex.Section> sections = Codex.sections(access, Codex.ordered(access));
        List<String> headings = sections.stream().map(section -> section.category().map(key -> key.location().toString()).orElse("other")).toList();
        helper.assertTrue(headings.equals(List.of("void_reclaimer:basics", "void_reclaimer_test:test_category", "void_reclaimer:making",
                "void_reclaimer:self", "void_reclaimer:vessels", "void_reclaimer:restoration", "void_reclaimer:discoveries", "other")),
                "headings: " + headings);
        helper.assertTrue(pages(sections.get(0)).indexOf(BuiltinCodex.FLIGHT.location()) == 0, "Flight doesn't open Basics: " + pages(sections.get(0)));
        helper.assertTrue(pages(sections.get(1)).equals(List.of(TEST_CATEGORY_PAGE)), "the pack's category: " + pages(sections.get(1)));
        helper.assertTrue(sections.get(1).title().getString().equals("A pack's category"), "the pack's heading: " + sections.get(1).title().getString());
        helper.assertTrue(pages(sections.getLast()).equals(List.of(TEST_ENTRY)), "under Other: " + pages(sections.getLast()));
        CodexEntry entry = access.registryOrThrow(VoidReclaimerRegistries.CODEX).get(TEST_ENTRY);
        helper.assertTrue(entry != null && entry.category().map(key -> key.location().getPath().equals("no_such_category")).orElse(false),
                "the unknown category wasn't kept: " + (entry == null ? null : entry.category()));
        helper.succeed();
    }

    private static List<ResourceLocation> pages(Codex.Section section) {
        return section.pages().stream().map(Map.Entry::getKey).map(ResourceKey::location).toList();
    }

    private static List<ResourceLocation> ids(ServerPlayer player) {
        return Codex.visible(player.registryAccess(), Replicator.data(player)::isUnlocked).stream()
                .map(Map.Entry::getKey).map(ResourceKey::location).toList();
    }
}
