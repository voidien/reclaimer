package com.voidreclaimer.body.lifter;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import java.util.UUID;
import net.minecraft.SharedConstants;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.TagParser;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.state.BlockState;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class LifterStateTest {
    private static final UUID ID = new UUID(7, 11);

    @BeforeAll
    static void start() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
    }

    private static CompoundTag tag(String text) throws Exception {
        return TagParser.parseTag(text);
    }

    private static LifterLoad chest() throws Exception {
        return LifterLoad.of(Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, Direction.WEST),
                tag("{id:\"minecraft:chest\",Items:[{Slot:3b,id:\"minecraft:diamond\",count:64}]}"), ID);
    }

    /** A client is sent what it draws and no more: never what is in the chest. */
    @Test
    void aClientIsNotSentWhatIsInIt() throws Exception {
        ByteBuf buffer = Unpooled.buffer();
        LifterLoad.STREAM_CODEC.encode(buffer, chest().withAt(GlobalPos.of(Level.OVERWORLD, BlockPos.ZERO)));
        LifterLoad sent = LifterLoad.STREAM_CODEC.decode(buffer);
        assertEquals(chest().state(), sent.state());
        assertTrue(sent.block().isEmpty() && sent.at().isEmpty(), "sent " + sent);
    }

    /** A state this world can't read is not read as another: air, or the same block turned back to its default. */
    @Test
    void aStateThatCantBeReadIsNone() throws Exception {
        BlockState west = Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, Direction.WEST);
        assertEquals(west, chest().state());
        assertNull(new LifterLoad(tag("{state:{Name:\"gone:crate\"}}")).state());
        assertNull(new LifterLoad(tag("{state:{Name:\"minecraft:chest\",Properties:{facing:\"sideways\"}}}")).state());
        assertNull(new LifterLoad(tag("{state:{Name:\"minecraft:chest\",Properties:{lid:\"open\"}}}")).state());
        assertNull(new LifterLoad(new CompoundTag()).state());
        assertEquals(Blocks.CHEST.defaultBlockState(), new LifterLoad(tag("{state:{Name:\"minecraft:chest\"}}")).state());
    }
}
