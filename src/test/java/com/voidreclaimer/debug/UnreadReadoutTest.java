package com.voidreclaimer.debug;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.voidreclaimer.body.BodyData;
import java.util.List;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import org.junit.jupiter.api.Test;

class UnreadReadoutTest {
    private static final Tag ENTRY = StringTag.valueOf("as saved");

    @Test
    void aBodyWithNothingUnreadSaysNone() {
        assertEquals("Unread parts kept: none", UnreadReadout.body(BodyData.Unread.NONE));
    }

    @Test
    void aBodysLineCountsEachKindOfUnreadEntry() {
        BodyData.Unread unread = new BodyData.Unread(List.of(ENTRY), List.of(ENTRY, ENTRY), List.of());
        assertEquals("Unread parts kept: 3 (1 section, 2 modules, 0 items to hand back); a missing addon?", UnreadReadout.body(unread));
        BodyData.Unread docked = new BodyData.Unread(List.of(), List.of(), List.of(ENTRY), List.of(ENTRY));
        assertEquals("Unread parts kept: 2 (0 sections, 0 modules, 1 item to hand back, 1 docked body); a missing addon?", UnreadReadout.body(docked));
    }

    @Test
    void aReplicatorsLineCountsJobsAndOutputItems() {
        assertEquals("Unread Replicator data kept: none", UnreadReadout.replicator(List.of(), List.of()));
        assertEquals("Unread Replicator data kept: 2 jobs, 1 output item; a missing addon?",
                UnreadReadout.replicator(List.of(ENTRY, ENTRY), List.of(ENTRY)));
    }
}
