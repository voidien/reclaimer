package com.voidreclaimer.compat.jade;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import com.voidreclaimer.api.blockwear.BlockWearStage;
import net.minecraft.ChatFormatting;
import org.junit.jupiter.api.Test;

class WearConditionTest {
    @Test
    void jadeSaysEachStageOfWearAndNothingOnAWholeBlock() {
        assertNull(WearCondition.key(BlockWearStage.WHOLE), "a whole block says nothing");
        assertEquals("jade.void_reclaimer.wear.worn", WearCondition.key(BlockWearStage.WORN));
        assertEquals("jade.void_reclaimer.wear.damaged", WearCondition.key(BlockWearStage.DAMAGED));
        assertEquals("jade.void_reclaimer.wear.failing", WearCondition.key(BlockWearStage.FAILING));
        assertEquals(ChatFormatting.YELLOW, WearCondition.colour(BlockWearStage.WORN));
        assertEquals(ChatFormatting.GOLD, WearCondition.colour(BlockWearStage.DAMAGED));
        assertEquals(ChatFormatting.RED, WearCondition.colour(BlockWearStage.FAILING));
    }
}
