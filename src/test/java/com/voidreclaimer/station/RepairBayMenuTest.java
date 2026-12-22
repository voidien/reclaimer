package com.voidreclaimer.station;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import net.minecraft.core.BlockPos;
import org.junit.jupiter.api.Test;

/**
 * The Repair Bay's screen numbers (crash plan PR 11, bay-look): what the menu sends reads back the same on the client, though the wire
 * cuts each number to 16 bits, a gap millions of blocks out and below 0 included.
 */
class RepairBayMenuTest {
    /** As the wire carries a menu's number: 16 bits, signed. */
    private static RepairBayView sent(int[] numbers, String vessel) {
        return RepairBayMenu.view(index -> (short) numbers[index], vessel);
    }

    @Test
    void aFormedBayReadsBackItsStatusSizeAndCrowd() {
        BayShape.Box box = new BayShape.Box(new BlockPos(-300, -60, 20_000), new BlockPos(-45, 195, 20_031));
        RepairBayView view = sent(RepairBayMenu.numbers(RepairBayBlockEntity.Status.CROWDED, box, null, 3, 256), "");
        assertEquals(RepairBayBlockEntity.Status.CROWDED, view.status());
        assertEquals(256, view.sizeX());
        assertEquals(256, view.sizeY());
        assertEquals(32, view.sizeZ());
        assertEquals(3, view.inside());
        assertEquals(256, view.maxSide());
        assertNull(view.at());
        assertTrue(view.formed());
    }

    @Test
    void aGapFarOutReadsBackWhole() {
        for (BlockPos gap : new BlockPos[] {new BlockPos(20_008, 207, 20_000), new BlockPos(-29_999_999, -2_032, 29_999_999), new BlockPos(65_535, -1, -65_536)}) {
            RepairBayView view = sent(RepairBayMenu.numbers(RepairBayBlockEntity.Status.OPEN, null, gap, 0, 200), "");
            assertEquals(gap, view.at(), "the gap's place through 16-bit numbers");
            assertEquals(0, view.sizeX());
            assertTrue(!view.formed());
        }
    }

    @Test
    void everyStatusReadsBackAndANameComesWithIt() {
        for (RepairBayBlockEntity.Status status : RepairBayBlockEntity.Status.values()) {
            assertEquals(status, sent(RepairBayMenu.numbers(status, null, null, 0, 256), "").status());
        }
        assertEquals("Kestrel", sent(RepairBayMenu.numbers(RepairBayBlockEntity.Status.HOLDING, null, null, 1, 256), "Kestrel").vessel());
        int[] numbers = RepairBayMenu.numbers(RepairBayBlockEntity.Status.HOLDING, null, null, 1, 256);
        assertTrue(!sent(numbers, "").helmless());
        numbers[RepairBayMenu.HELMLESS] = 1;
        assertTrue(sent(numbers, "").helmless() && sent(numbers, "").withWork(RepairBayView.Work.NONE).helmless(), "a vessel with no Helm reads back as one");
    }

    @Test
    void theWorkItsPowerAndTheCopyReadBackWholePastSixteenBits() {
        com.voidreclaimer.helper.RepairWork.Lack lack = new com.voidreclaimer.helper.RepairWork.Lack(true, net.minecraft.resources.ResourceLocation.parse("void_reclaimer:metallic"));
        RepairBayView.Work work = new RepairBayView.Work(70_001, 33_000, 99_999_999, 100_000_000, 1_000_000, 65_536, 50_000, null);
        RepairBayView view = RepairBayMenu.view(index -> (short) RepairBayMenu.numbers(RepairBayBlockEntity.Status.SHORT, null, null, 1, 256, work)[index], "Tug", lack);
        assertEquals(work.withLack(lack), view.work(), "the work through 16-bit numbers, its lack from the block's copy");
        // No copy kept reads back as none, not as 65,535 blocks.
        RepairBayView.Work none = RepairBayView.Work.NONE;
        assertEquals(-1, sent(RepairBayMenu.numbers(RepairBayBlockEntity.Status.HOLDING, null, null, 1, 256, none), "").work().copy());
        assertEquals(none, sent(RepairBayMenu.numbers(RepairBayBlockEntity.Status.FORMED, null, null, 0, 256), "").work());
    }
}
