package com.voidreclaimer.client.debug;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

import net.minecraft.SharedConstants;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/**
 * The anvil twin's menu never reports a changed name, which is the only thing that makes vanilla's anvil screen send a rename: the
 * empty name of opening (a real menu's name goes from none to empty, and that was a rename packet on every twin with a sword in it), a
 * dressed name put back by a resize, and typing.
 */
class TwinAnvilMenuTest {
    @BeforeAll
    static void bootstrap() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
    }

    private static TwinAnvilMenu menu(boolean nameIsPicture) {
        TwinAnvilMenu menu = new TwinAnvilMenu(DebugScreens.FAKE_ID, new Inventory(null), nameIsPicture);
        ItemStack sword = new ItemStack(Items.DIAMOND_SWORD);
        sword.setDamageValue(sword.getMaxDamage() / 2);  // worn, so two diamonds repair it and the anvil has a result
        menu.getSlot(0).set(sword);
        return menu;
    }

    @Test
    void noNameIsEverReportedAsChanged() {
        for (boolean picture : new boolean[] {false, true}) {
            TwinAnvilMenu menu = menu(picture);
            for (String name : new String[] {"", "Diamond Sword", "Dressed name", "", "Typed"}) {
                assertFalse(menu.setItemName(name), "the twin reported \"" + name + "\" as a change (picture " + picture + "): a rename would be sent");
            }
            assertEquals(5, menu.kept(), "every name is counted as kept");
        }
    }

    @Test
    void aTypedNameStillRenamesTheResultLocally() {
        TwinAnvilMenu menu = menu(false);
        menu.getSlot(1).set(new ItemStack(Items.DIAMOND, 2));
        menu.setItemName("Typed");
        assertEquals("Typed", menu.getSlot(2).getItem().getHoverName().getString(), "typing in an undressed twin shows the renamed result");
    }

    @Test
    void aPictureNameLeavesTheResultAlone() {
        TwinAnvilMenu menu = menu(true);
        menu.getSlot(1).set(new ItemStack(Items.DIAMOND, 2));
        menu.setItemName("Dressed name");
        assertEquals("Diamond Sword", menu.getSlot(2).getItem().getHoverName().getString(), "the dressed name is only a picture in the box");
    }
}
