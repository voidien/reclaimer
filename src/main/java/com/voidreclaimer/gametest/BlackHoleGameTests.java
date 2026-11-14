package com.voidreclaimer.gametest;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.api.VoidReclaimerRegistries;
import com.voidreclaimer.api.blackhole.BlackHoleKind;
import com.voidreclaimer.blackhole.BuiltinBlackHoles;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Black holes (`docs/design/plans.md`, "Black holes and the Matter Extractor"), Phase 1: their kinds, from data. */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class BlackHoleGameTests {
    private BlackHoleGameTests() {}

    /** The shipped kinds load from the mod's data, and a pack's kind loads beside them with every field it set. */
    @GameTest(template = "empty")
    public static void blackHoleKindsLoadFromData(GameTestHelper helper) {
        var kinds = helper.getLevel().registryAccess().registryOrThrow(VoidReclaimerRegistries.BLACK_HOLE_KIND);
        BuiltinBlackHoles.ALL.forEach((key, kind) -> {
            BlackHoleKind loaded = kinds.get(key);
            helper.assertTrue(kind.equals(loaded), "the shipped kind " + key.location() + " loaded as " + loaded + ", not " + kind);
        });
        BlackHoleKind test = kinds.get(ResourceLocation.fromNamespaceAndPath("void_reclaimer_test", "test_hole"));
        helper.assertTrue(new BlackHoleKind(4.0, 0, 0.5, 1.5, 6.0, 12.0).equals(test), "the test pack's kind loaded as " + test);
        helper.succeed();
    }
}
