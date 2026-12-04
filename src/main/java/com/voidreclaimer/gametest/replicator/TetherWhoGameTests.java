package com.voidreclaimer.gametest.replicator;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.body.Bodies;
import com.voidreclaimer.body.BuiltinBodies;
import com.voidreclaimer.debug.TetherReadout;
import com.voidreclaimer.debug.TetherWho;
import com.voidreclaimer.gametest.TestAreas;
import com.voidreclaimer.gametest.TestPlayers;
import com.voidreclaimer.link.BodyHost;
import com.voidreclaimer.link.HostRole;
import com.voidreclaimer.link.LinkState;
import com.voidreclaimer.registry.ModAttachments;
import com.voidreclaimer.registry.ModBlocks;
import com.voidreclaimer.tether.TetherData;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** {@code tether who <pos>} (debug/TetherWho): everything seen that keeps one anchor, and nothing stored by the look. */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class TetherWhoGameTests {
    private TetherWhoGameTests() {}

    @GameTest(template = "empty", timeoutTicks = 60)
    public static void tetherWhoListsEveryBodyAndSavedCopyKeepingAnAnchorAndStoresNothing(GameTestHelper helper) {
        BlockPos anchor = new BlockPos(477_000, 80, 0);
        BlockPos other = anchor.east(6);
        TestAreas.inLoadedArea(helper, anchor, 2, () -> {
            ServerLevel space = TestPlayers.deepSpace(helper);
            space.setBlock(anchor, ModBlocks.TETHER_ANCHOR.get().defaultBlockState(), 3);
            space.setBlock(other, ModBlocks.TETHER_ANCHOR.get().defaultBlockState(), 3);
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, anchor.getX() + 0.5, anchor.getY() + 1, anchor.getZ() + 2.5);
            ServerPlayer bystander = TestPlayers.survivalInDeepSpace(helper, anchor.getX() + 0.5, anchor.getY() + 1, anchor.getZ() - 2.5);
            BodyHost shell = null;
            BodyHost kept = null;
            try {
                GlobalPos here = GlobalPos.of(space.dimension(), anchor);
                TetherData clipped = TetherData.NONE.withClip(here);
                TetherData unclipped = clipped.withClipped(false);
                TetherData elsewhere = TetherData.NONE.withClip(GlobalPos.of(space.dimension(), other));
                player.setData(ModAttachments.TETHER, clipped);
                shell = BodyHost.spawn(space, Vec3.atCenterOf(anchor.south(4)), HostRole.SHELL, Bodies.preset(BuiltinBodies.DRONE), player.getUUID());
                kept = BodyHost.spawn(space, Vec3.atCenterOf(other.south(4)), HostRole.SHELL, Bodies.preset(BuiltinBodies.DRONE), player.getUUID());
                shell.setData(ModAttachments.TETHER, unclipped);
                kept.setData(ModAttachments.TETHER, elsewhere);
                UUID linked = UUID.randomUUID();
                UUID boxed = UUID.randomUUID();
                LinkState.Dock inner = new LinkState.Dock(UUID.randomUUID(), 2L, 10f, 4f, clipped, List.of());
                LinkState.Dock outer = new LinkState.Dock(UUID.randomUUID(), 1L, 8f, 3f, elsewhere, List.of());
                LinkState.Place place = new LinkState.Place(space.dimension(), Vec3.atCenterOf(anchor), 0f, 0f);
                player.setData(ModAttachments.LINK, LinkState.NONE
                        .withLink(new LinkState.Link(linked, 4L, body(clipped), place, Optional.empty(), 0L, false, 0L, Optional.empty(), Optional.empty()))
                        .withOutbox(new LinkState.Outbox(boxed, 3L, body(unclipped), place, false))
                        .withOutbox(new LinkState.Outbox(UUID.randomUUID(), 5L, body(elsewhere), place, false))
                        .withDock(outer).withDock(inner));

                // A player with neither attachment yet (a login may have made them): the look must leave it so.
                bystander.removeData(ModAttachments.TETHER);
                bystander.removeData(ModAttachments.LINK);

                List<String> lines = TetherWho.lines(space.getServer(), here);
                String all = String.join("\n", lines);
                String name = player.getGameProfile().getName();
                helper.assertTrue(lines.get(0).equals("At " + anchor.getX() + " 80 0 in " + space.dimension().location() + ": the block there is void_reclaimer:tether_anchor"),
                        "the first line names the place and its block: " + all);
                helper.assertTrue(lines.contains("5 seen keep it as a recall point, 3 of them clipped:"), "not the five keeping it, three clipped: " + all);
                helper.assertTrue(all.contains(name + " (the body worn now): anchored at") && all.contains(name + "'s main body, saved while linked: anchored at")
                                && all.contains(name + "'s outbox copy of shell " + boxed.toString().substring(0, 8) + ": anchored at")
                                && all.contains(name + "'s docked frame " + inner.frame().toString().substring(0, 8) + " (kept for its undock): anchored at")
                                && all.contains("shell " + shell.getUUID().toString().substring(0, 8) + " at "),
                        "a holder keeping it is missing: " + all);
                helper.assertFalse(all.contains(kept.getUUID().toString().substring(0, 8)) || all.contains(outer.frame().toString().substring(0, 8)),
                        "a body clipped elsewhere is listed: " + all);
                // debug tether (idea n1130a-debug-tether): the same clip from the player's side, then a clip where no anchor stands,
                // and a player with no tether at all, read before the check below that nothing was stored on them
                List<String> own = TetherReadout.lines(player);
                helper.assertTrue(own.size() == 3
                                && own.get(0).startsWith(name + "'s tether: anchored at " + anchor.getX() + " 80 0 in " + space.dimension().location() + ", clipped")
                                && own.get(1).equals("The clip's place: the block there is void_reclaimer:tether_anchor, a Tether Anchor")
                                && own.get(2).equals("Recall key: not held"),
                        "debug tether does not say the player's clip: " + own);
                player.setData(ModAttachments.TETHER, TetherData.NONE.withClip(GlobalPos.of(space.dimension(), anchor.west(3))));
                List<String> bare = TetherReadout.lines(player);
                helper.assertTrue(bare.size() == 3 && bare.get(1).equals("The clip's place: the block there is minecraft:air, no Tether Anchor"),
                        "debug tether does not say no anchor stands at the clip's place: " + bare);
                List<String> none = TetherReadout.lines(bystander);
                helper.assertTrue(none.equals(List.of(bystander.getGameProfile().getName() + "'s tether: none", "Recall key: not held")),
                        "debug tether does not say a player with no tether has none: " + none);
                helper.assertFalse(bystander.hasData(ModAttachments.TETHER) || bystander.hasData(ModAttachments.LINK),
                        "the look stored a default on a player who had none");
                helper.succeed();
            } finally {
                if (shell != null) {
                    shell.discard();
                }
                if (kept != null) {
                    kept.discard();
                }
                space.setBlock(anchor, Blocks.AIR.defaultBlockState(), 3);
                space.setBlock(other, Blocks.AIR.defaultBlockState(), 3);
                player.setData(ModAttachments.LINK, LinkState.NONE);
                player.setData(ModAttachments.TETHER, TetherData.NONE);
                TestPlayers.remove(player);
                TestPlayers.remove(bystander);
            }
        });
    }

    /** A saved body's tag as far as its tether goes, the key {@code BodySnapshot.save} writes. */
    private static CompoundTag body(TetherData tether) {
        CompoundTag tag = new CompoundTag();
        tag.put("tether", TetherData.CODEC.encodeStart(NbtOps.INSTANCE, tether).getOrThrow());
        return tag;
    }
}
