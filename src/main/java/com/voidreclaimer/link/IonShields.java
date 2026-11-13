package com.voidreclaimer.link;

import com.voidreclaimer.api.body.ModuleStats;
import com.voidreclaimer.body.Bodies;
import com.voidreclaimer.body.BodyData;
import com.voidreclaimer.body.Parts;
import com.voidreclaimer.body.Wear;
import com.voidreclaimer.registry.ModTags;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;

/** Ion Shielding: the module on a body, which keeps an ion storm off the link to that body, and the upgrade on a Seat or a Relay. */
public final class IonShields {
    private IonShields() {}

    /** How much of a storm's signal loss {@code player}'s body stops, 0 to 1: the best module on a section that still works. */
    public static double of(Player player) {
        BodyData body = Bodies.data(player);
        double best = 0.0;
        for (Map.Entry<BodyData.Mount, ItemStack> entry : body.modules().entrySet()) {
            ModuleStats module = Parts.module(entry.getValue());
            if (module != null && module.ionShield().isPresent() && Wear.efficiency(Wear.condition(body.section(entry.getKey().socket()))) > 0f) {
                best = Math.max(best, module.ionShield().get().share());
            }
        }
        return best;
    }

    /** Whether {@code held} is an Ion Shield Upgrade. */
    public static boolean isUpgrade(ItemStack held) {
        return held.is(ModTags.ION_SHIELD_UPGRADES);
    }

    /** Fits one of {@code held} to {@code block}, which keeps it, or says why not. Server only. */
    public static void fit(Player player, ItemStack held, IonShieldable block) {
        if (block.shielded()) {
            player.displayClientMessage(Component.translatable("message.void_reclaimer.ion_shield.already"), true);
            return;
        }
        block.setIonShield(held.copyWithCount(1));
        held.consume(1, player);
        player.displayClientMessage(Component.translatable("message.void_reclaimer.ion_shield.fitted"), true);
    }

    /** {@code drops} and the upgrade the block held. It goes with the drops rather than when the block goes, because a ship taking a block aboard is not the block breaking. */
    public static List<ItemStack> withUpgrade(List<ItemStack> drops, LootParams.Builder params) {
        if (!(params.getOptionalParameter(LootContextParams.BLOCK_ENTITY) instanceof IonShieldable block)
                || !block.shielded() && block.keptIonShields().isEmpty()) {
            return drops;
        }
        List<ItemStack> all = new ArrayList<>(drops);
        if (block.shielded()) {
            all.add(block.ionShield());
        }
        if (!block.keptIonShields().isEmpty() && block instanceof net.minecraft.world.level.block.entity.BlockEntity be) {
            all.addAll(com.voidreclaimer.registry.SavedStacks.keptToDrop(block.keptIonShields(), entry -> entry, params.getLevel().registryAccess(),
                    "A block's ion shield", be.getBlockPos()));
        }
        return all;
    }
}
