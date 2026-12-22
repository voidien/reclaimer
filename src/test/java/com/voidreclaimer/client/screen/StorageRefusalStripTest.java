package com.voidreclaimer.client.screen;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertSame;

import com.voidreclaimer.fabricator.StorageRefusal;
import net.minecraft.SharedConstants;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/** Which of two things a Fabricator's storage would not take the screen's strip says. Item stacks need the game, so this is off the {@code fastTest} list. */
class StorageRefusalStripTest {
    @BeforeAll
    static void bootstrap() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
    }

    /** The player's own put is what the strip says while it is fresh; then what waits in the output; and neither when there is nothing to say. */
    @Test
    void theStripSaysThePlayersPutBeforeTheOutput() {
        StorageRefusal.Left put = new StorageRefusal.Left(StorageRefusal.FULL, new ItemStack(Items.DIRT, 12));
        StorageRefusal.Left output = new StorageRefusal.Left(StorageRefusal.NO_PLACE, new ItemStack(Items.STICK));
        assertSame(put, FabricatorScreen.leftOver(put, output));
        assertSame(output, FabricatorScreen.leftOver(StorageRefusal.Left.NOTHING, output));
        assertFalse(FabricatorScreen.leftOver(StorageRefusal.Left.NOTHING, StorageRefusal.Left.NOTHING).says());
        assertEquals(1, put.stack().getCount(), "one of the item is kept, not the stack");
        assertFalse(new StorageRefusal.Left(StorageRefusal.FULL, ItemStack.EMPTY).says(), "no item, nothing to say");
        assertNotEquals(put.line().getString(), output.line().getString());
    }
}
