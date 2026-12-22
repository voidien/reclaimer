package com.voidreclaimer.blockwear;

import com.voidreclaimer.Config;
import com.voidreclaimer.api.blockwear.BlockWearStage;
import com.voidreclaimer.dust.DustData;
import com.voidreclaimer.dust.DustKinds;
import com.voidreclaimer.energy.Energy;
import com.voidreclaimer.registry.ModAttachments;
import com.voidreclaimer.registry.ModSounds;
import com.voidreclaimer.replicator.DustCost;
import com.voidreclaimer.replicator.DustWorth;
import com.voidreclaimer.replicator.WhyNot;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentUtils;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.block.state.BlockState;

/**
 * The Nanite Swarm mends a worn block (block wear PR 5c, the owner's answers of 2026-11-18): one stage a use, for a share
 * ({@code blockWear.repairShare}, a fifth) of what one of the block is worth in dust alone ({@link DustWorth}), paid from the body's
 * dust, and the Swarm's energy for a block. No plate: a plate a stage would cost about four times a new hull plating block, which holds a
 * quarter of one. It goes through {@link BlockWearStage#mend}, so an addon can refuse it, and nothing is paid then. A block no recipe
 * here makes is worth nothing in dust, and costs the energy alone.
 */
public final class SwarmMend {
    private SwarmMend() {}

    public enum Result { MENDED, NOT_WORN, NO_POWER, NO_DUST, REFUSED }

    /** What one stage of {@code state}'s block costs to mend. */
    public static DustCost cost(ServerLevel level, BlockState state) {
        return DustWorth.of(level.getRecipeManager(), level.registryAccess(), state.getBlock().asItem())
                .scale(Config.BLOCK_WEAR_REPAIR_SHARE.get().floatValue());
    }

    /** Whether {@code state} is a block the Swarm would mend: one that wears, and is worn. */
    public static boolean worn(BlockState state) {
        return BlockWearStage.wears(state) && BlockWearStage.of(state) > BlockWearStage.WHOLE;
    }

    /**
     * Mends the block at {@code pos} one stage for {@code player}, who pays. {@link Result#NOT_WORN} when it is no worn block, and the
     * player is told nothing; any other refusal is told on the action bar.
     */
    public static Result mend(ServerPlayer player, BlockPos pos) {
        return mend(player, pos, BlockWearStage.SWARM, Config.NANITE_ENERGY.get().floatValue());
    }

    /**
     * The same for a tool of its own, the mend's {@code cause} as {@link com.voidreclaimer.api.event.BlockMendEvent} says it, which spends
     * {@code energy} of the body's for it: the Repair Arm (i045) mends a block as the Swarm does, at the same price in dust.
     */
    public static Result mend(ServerPlayer player, BlockPos pos, ResourceLocation cause, float energy) {
        ServerLevel level = player.serverLevel();
        BlockState state = level.getBlockState(pos);
        if (!worn(state)) {
            return Result.NOT_WORN;
        }
        if (!Energy.canPowerSystems(player)) {
            return tell(player, Result.NO_POWER, "message.void_reclaimer.nanite.no_power");
        }
        DustCost cost = cost(level, state);
        DustData dust = player.getData(ModAttachments.DUST);
        if (!cost.canAfford(dust)) {
            return tell(player, Result.NO_DUST, Component.translatable("message.void_reclaimer.nanite.mend_dust", missing(player, cost, dust)));
        }
        if (BlockWearStage.mend(level, pos, 1, cause) == BlockWearStage.NOT_WORN) {
            return tell(player, Result.REFUSED, "message.void_reclaimer.nanite.mend_refused");
        }
        // Paid once it is mended: an addon that refused it, or took the block over, costs the player nothing.
        player.setData(ModAttachments.DUST, cost.takeFrom(dust));
        com.voidreclaimer.body.Modules.spend(player, energy);
        level.playSound(null, pos, ModSounds.NANITE_BUILD.get(), SoundSource.PLAYERS, 0.6f, 1.5f);
        return Result.MENDED;
    }

    /** The names of every kind of dust {@code cost} asks more of than {@code dust} holds: "Metallic, Silicate". */
    private static Component missing(ServerPlayer player, DustCost cost, DustData dust) {
        List<ResourceLocation> kinds = DustKinds.ordered(player.registryAccess(), cost.amounts().keySet());
        return ComponentUtils.formatList(WhyNot.shortOf(cost, kinds, dust).stream().map(kind -> DustKinds.name(player.registryAccess(), kind.kind())).toList(),
                Component.literal(", "));
    }

    private static Result tell(ServerPlayer player, Result result, String key) {
        return tell(player, result, Component.translatable(key));
    }

    private static Result tell(ServerPlayer player, Result result, MutableComponent line) {
        player.displayClientMessage(line.withStyle(ChatFormatting.GRAY), true);
        return result;
    }
}
