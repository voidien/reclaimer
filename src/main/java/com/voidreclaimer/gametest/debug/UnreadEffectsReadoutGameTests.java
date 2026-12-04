package com.voidreclaimer.gametest.debug;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.debug.UnreadEffectsReadout;
import com.voidreclaimer.gametest.TestAreas;
import com.voidreclaimer.gametest.TestPlayers;
import com.voidreclaimer.link.LinkState;
import com.voidreclaimer.registry.ModAttachments;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** {@code debug unreadable effects <player>} (debug/UnreadEffectsReadout): what a player's bodies keep that no mod can read, and nothing stored by the look. */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class UnreadEffectsReadoutGameTests {
    private UnreadEffectsReadoutGameTests() {}

    @GameTest(template = "empty", timeoutTicks = 60)
    public static void unreadEffectsReadsWhatWaitsAndTheSavedCopiesAndStoresNothing(GameTestHelper helper) {
        BlockPos at = new BlockPos(478_000, 80, 0);
        TestAreas.inLoadedArea(helper, at, 2, () -> {
            ServerLevel space = TestPlayers.deepSpace(helper);
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, at.getX() + 0.5, at.getY() + 1, at.getZ() + 2.5);
            ServerPlayer bystander = TestPlayers.survivalInDeepSpace(helper, at.getX() + 0.5, at.getY() + 1, at.getZ() - 2.5);
            try {
                player.setData(ModAttachments.UNREAD_EFFECTS, List.of(gone("gone_mod:waiting")));
                CompoundTag speed = (CompoundTag) new MobEffectInstance(MobEffects.MOVEMENT_SPEED, 200).save();
                ListTag home = new ListTag();
                home.add(speed.copy());
                home.add(gone("gone_mod:at_home"));
                ListTag boxed = new ListTag();
                boxed.add(speed.copy());
                CompoundTag homeBody = new CompoundTag();
                homeBody.put("effects", home);
                CompoundTag boxBody = new CompoundTag();
                boxBody.put("effects", boxed);
                UUID box = UUID.randomUUID();
                LinkState.Place place = new LinkState.Place(space.dimension(), Vec3.atCenterOf(at), 0f, 0f);
                player.setData(ModAttachments.LINK, LinkState.NONE
                        .withLink(new LinkState.Link(UUID.randomUUID(), 4L, homeBody, place, Optional.empty(), 0L, false, 0L, Optional.empty(), Optional.empty()))
                        .withOutbox(new LinkState.Outbox(box, 3L, boxBody, place, false)));
                // A player with neither attachment yet (a login may have made them): the look must leave it so.
                bystander.removeData(ModAttachments.UNREAD_EFFECTS);
                bystander.removeData(ModAttachments.LINK);

                List<String> lines = UnreadEffectsReadout.lines(player);
                String all = String.join("\n", lines);
                String name = player.getGameProfile().getName();
                helper.assertTrue(lines.size() == 3 && lines.get(0).startsWith(name + "'s body has 1 effect no mod can read, waiting as saved")
                        && lines.get(0).contains("gone_mod:waiting (can't be read"), "the waiting effect is not read first: " + all);
                helper.assertTrue(lines.get(1).equals("  the main body, saved while linked: 2 effects, 1 no mod can read: gone_mod:at_home (can't be read: kept as saved)"),
                        "the main body's saved effects read wrong: " + all);
                helper.assertTrue(lines.get(2).equals("  the outbox copy of shell " + box.toString().substring(0, 8) + ": 1 effect, all readable"),
                        "the outbox copy reads wrong: " + all);
                List<String> none = UnreadEffectsReadout.lines(bystander);
                helper.assertTrue(none.equals(List.of(bystander.getGameProfile().getName() + "'s body has no effect waiting that no mod can read")),
                        "a player with nothing reads " + none);
                helper.assertFalse(bystander.hasData(ModAttachments.UNREAD_EFFECTS) || bystander.hasData(ModAttachments.LINK),
                        "the look stored a default on a player who had none");
                helper.succeed();
            } finally {
                player.removeData(ModAttachments.UNREAD_EFFECTS);
                player.setData(ModAttachments.LINK, LinkState.NONE);
                TestPlayers.remove(player);
                TestPlayers.remove(bystander);
            }
        });
    }

    /** A saved effect of a mod that has gone. */
    private static CompoundTag gone(String id) {
        CompoundTag tag = new CompoundTag();
        tag.putString("id", id);
        tag.putByte("amplifier", (byte) 0);
        tag.putInt("duration", 400);
        return tag;
    }
}
