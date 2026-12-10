package com.voidreclaimer.gametest.debug;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.gametest.TestAreas;
import com.voidreclaimer.gametest.TestPlayers;
import com.voidreclaimer.mixin.ChunkMapAccessor;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ChunkHolder;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.SignBlockEntity;
import net.minecraft.world.level.block.entity.SignText;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** {@link TestPlayers#blockEntityUpdates} (test-sent-updates): the block-entity updates a test player is really sent. */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class SentUpdatesGameTests {
    private SentUpdatesGameTests() {}

    /** Whether {@code chunk} is loaded and ticking in {@code level}: its holder has its ticking chunk. */
    private static boolean ticking(ServerLevel level, ChunkPos chunk) {
        for (ChunkHolder holder : ((ChunkMapAccessor) level.getChunkSource().chunkMap).void_reclaimer$chunks()) {
            if (holder.getPos().equals(chunk)) {
                return holder.getTickingChunk() != null;
            }
        }
        return false;
    }

    /**
     * A sign placed, then whose text changes, sends its update to a test player near it each time: one update, holding the new text, and
     * nothing more while it is left alone, and so does one placed in a chunk loaded after the player came; a sign only marked changed (for the save) sends nothing; and a player too far off is refused, not silently sent nothing.
     */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aTestPlayerIsSentABlocksUpdateWhenItChanges(GameTestHelper helper) {
        BlockPos at = new BlockPos(681_000, 80, 0);
        ServerLevel space = TestPlayers.deepSpace(helper);
        TestAreas.inLoadedArea(helper, at, 4, () -> {
            space.setBlock(at, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
            space.setBlock(at, Blocks.OAK_SIGN.defaultBlockState(), Block.UPDATE_ALL);
            ServerPlayer near = TestPlayers.survivalInDeepSpace(helper, at.getX() + 2.5, at.getY(), at.getZ() + 2.5);
            ServerPlayer far = TestPlayers.survivalInDeepSpace(helper, at.getX() + 400.5, at.getY(), at.getZ() + 2.5);
            try {
                TestPlayers.blockEntityUpdates(far, at);
                helper.fail("a player 25 chunks off was not refused");
            } catch (IllegalStateException expected) {
                // As it should: it would never be sent the chunk's updates.
            }
            List<CompoundTag> sent = TestPlayers.blockEntityUpdates(near, at);
            SignBlockEntity sign = (SignBlockEntity) space.getBlockEntity(at);
            // Two chunks east: in the player's view, but loaded only once the player has been sent its first chunks.
            BlockPos later = at.offset(32, 0, 0);
            AtomicReference<List<CompoundTag>> laterSent = new AtomicReference<>();
            helper.startSequence()
                    .thenIdle(3)
                    .thenExecute(() -> {
                        // The sign just placed has been sent by now, as a placed block is: from here on only changes count.
                        helper.assertTrue(sent.size() == 1, "the sign's placing sent " + sent);
                        sent.clear();
                        // Marked changed for the save alone, the level not told: no update goes out.
                        sign.setChanged();
                    })
                    .thenIdle(3)
                    .thenExecute(() -> helper.assertTrue(sent.isEmpty(), "a sign only marked changed sent " + sent))
                    .thenExecute(() -> {
                        sent.clear();
                        sign.setText(new SignText().setMessage(0, Component.literal("loud")), true);
                    })
                    .thenIdle(3)
                    .thenExecute(() -> helper.assertTrue(sent.size() == 1 && sent.get(0).toString().contains("loud"),
                            "the second change sent " + sent))
                    .thenIdle(5)
                    .thenExecute(() -> helper.assertTrue(sent.size() == 1, "a sign left alone sent more: " + sent))
                    // A chunk loaded after the player's first batch of chunks went: a test player never acknowledges one, so without the
                    // helper taking it off the waiting list, the chunk would never count as sent and its changes would go to no one.
                    .thenExecute(() -> space.setChunkForced(later.getX() >> 4, later.getZ() >> 4, true))
                    // Ticking, not only loaded: a chunk's changes go out only once it ticks, and only then is it put on the player's
                    // waiting list for the helper to take it off. Placed while the chunk was loaded but not ticking, the sign was sent
                    // nothing (GitHub run 48579318908).
                    .thenWaitUntil(() -> helper.assertTrue(ticking(space, new ChunkPos(later)), "the later chunk is not ticking yet"))
                    .thenIdle(3)
                    .thenExecute(() -> {
                        laterSent.set(TestPlayers.blockEntityUpdates(near, later));
                        space.setBlock(later, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
                        space.setBlock(later, Blocks.OAK_SIGN.defaultBlockState(), Block.UPDATE_ALL);
                    })
                    .thenIdle(3)
                    .thenExecute(() -> helper.assertTrue(laterSent.get().size() == 1,
                            "a sign placed in a chunk loaded after the player came was sent " + laterSent.get()))
                    .thenExecute(() -> {
                        TestPlayers.remove(near);
                        TestPlayers.remove(far);
                    })
                    .thenSucceed();
        });
    }
}
