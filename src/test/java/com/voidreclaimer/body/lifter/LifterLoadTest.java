package com.voidreclaimer.body.lifter;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.TagParser;
import net.minecraft.world.level.Level;
import org.junit.jupiter.api.Test;

class LifterLoadTest {
    private static final UUID ID = new UUID(7, 11);

    private static CompoundTag tag(String text) throws Exception {
        return TagParser.parseTag(text);
    }

    private static LifterLoad chest() throws Exception {
        CompoundTag saved = tag("{state:{Name:\"minecraft:chest\",Properties:{facing:\"west\"}},block:{id:\"minecraft:chest\",Items:[{Slot:3b,id:\"minecraft:diamond\",count:64}]}}");
        saved.putUUID("id", ID);
        return new LifterLoad(saved);
    }

    /** What is saved comes back as it was, whatever is in it: a field nobody knows is kept. */
    @Test
    void aLoadIsKeptWholeThroughASave() throws Exception {
        CompoundTag saved = chest().withAt(GlobalPos.of(Level.OVERWORLD, new BlockPos(1, 2, 3))).saved().copy();
        saved.putString("later", "kept");
        LifterLoad load = new LifterLoad(saved);
        LifterLoad back = LifterLoad.CODEC.parse(NbtOps.INSTANCE, LifterLoad.CODEC.encodeStart(NbtOps.INSTANCE, load).getOrThrow()).getOrThrow();
        assertEquals(load, back);
        assertEquals("kept", back.saved().getString("later"));
        assertEquals(new BlockPos(1, 2, 3), back.at().orElseThrow().pos());
        assertEquals(ID, back.id().orElseThrow());
        assertEquals(64, back.block().orElseThrow().getList("Items", 10).getCompound(0).getInt("count"));
    }

    /** Marking where it may stand changes that alone, and never the load it was made from. */
    @Test
    void itsPlaceIsMarkedAndForgotten() throws Exception {
        LifterLoad load = chest();
        LifterLoad marked = load.withAt(GlobalPos.of(Level.OVERWORLD, BlockPos.ZERO));
        assertTrue(marked.at().isPresent());
        assertTrue(load.at().isEmpty());
        assertEquals(load, marked.withAt(null));
    }

    @Test
    void stacksAreCountedAtAnyDepth() throws Exception {
        assertEquals(0, LifterLoad.stacks(tag("{id:\"minecraft:chest\",Items:[]}")));
        assertEquals(1, LifterLoad.stacks(tag("{Tank:{id:\"minecraft:water\",amount:5}}")));
        assertEquals(3, LifterLoad.stacks(tag("{Items:[{id:\"a:b\",count:1,components:{\"minecraft:container\":[{slot:0,item:{id:\"c:d\",count:2}}]}},{id:\"e:f\",Count:1b}]}")));
        assertEquals(0, LifterLoad.stacks(null));
    }

    @Test
    void theNearestCellsComeFirst() {
        List<BlockPos> cells = LiftRules.around(BlockPos.ZERO, 2);
        assertEquals(125, cells.size());
        assertEquals(BlockPos.ZERO, cells.getFirst());
        for (int i = 1; i < cells.size(); i++) {
            assertFalse(cells.get(i).distSqr(BlockPos.ZERO) < cells.get(i - 1).distSqr(BlockPos.ZERO), "cell " + i);
        }
    }
}
