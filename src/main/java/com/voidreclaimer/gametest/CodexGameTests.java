package com.voidreclaimer.gametest;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.api.VoidReclaimerRegistries;
import com.voidreclaimer.api.codex.CodexEntry;
import com.voidreclaimer.codex.BuiltinCodex;
import com.voidreclaimer.codex.Codex;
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
 * The Codex's pages (docs/design/ui.md, "The Codex"; {@code codex/Codex}), with the GameTest pack's own page {@code test_entry}: open from
 * the start (no {@code after}), first by its order, with an icon no mod has.
 */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class CodexGameTests {
    private static final ResourceLocation TEST_ENTRY = ResourceLocation.fromNamespaceAndPath(GameTestPack.NAMESPACE, "test_entry");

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
            for (ResourceLocation item : List.of(page.icon(), page.ponder(), page.recipes()).stream().flatMap(java.util.Optional::stream).toList()) {
                if (!BuiltInRegistries.ITEM.containsKey(item)) {
                    problems.add(key.location() + ": no item " + item);
                }
            }
        }
        CodexEntry pack = pages.get(TEST_ENTRY);
        helper.assertTrue(pack != null, "the pack's page didn't load");
        helper.assertTrue(pack.icon().map(icon -> icon.getPath().equals("no_such_item")).orElse(false), "the unknown icon wasn't kept: " + pack.icon());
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

    private static List<ResourceLocation> ids(ServerPlayer player) {
        return Codex.visible(player.registryAccess(), Replicator.data(player)::isUnlocked).stream()
                .map(Map.Entry::getKey).map(ResourceKey::location).toList();
    }
}
