package com.voidreclaimer.gametest.control;

import com.voidreclaimer.control.Controls;
import java.util.Objects;
import java.util.function.Function;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.level.block.entity.BlockEntity;

/**
 * Checks shared by the Control Panel setting tests (idea n1208d-cp-setting-matches-button, the owner's Build it of 2026-12-08): a setting
 * that stands for a button of its block's own screen writes what that button would, so each new setting's test is one call and a fault
 * check, not forty lines copied from the last one.
 */
final class ControlSettingChecks {
    private ControlSettingChecks() {}

    /**
     * Twin blocks, {@code written} and {@code clicked}, in the same state: the screen's {@code button} is clicked on {@code clicked} (through
     * the menu {@code menu} opens on it, as {@code player}), then what it left there is written to {@code written} through the setting
     * {@code setting} ({@link Controls#apply}). The write is applied, its value is what the button set, and the two blocks agree. Returns that
     * value. Fails the test, naming {@code what}, when the button is refused or the setting writes anything else.
     */
    static <B extends BlockEntity, V> V matchesButton(GameTestHelper helper, String what, ServerPlayer player, ResourceLocation setting, B written, B clicked,
            Function<B, AbstractContainerMenu> menu, int button, Function<B, V> read) {
        helper.assertTrue(menu.apply(clicked).clickMenuButton(player, button), what + ": the screen's button " + button + " was refused");
        V set = read.apply(clicked);
        Controls.Result result = Controls.apply(written, setting, set, player);
        helper.assertTrue(result.applied() && Objects.equals(set, result.value()) && Objects.equals(set, read.apply(written)),
                what + ": a write of the button's " + set + " gave " + result + ", the block " + read.apply(written));
        return set;
    }
}
