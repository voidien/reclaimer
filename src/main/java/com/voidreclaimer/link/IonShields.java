package com.voidreclaimer.link;

import com.voidreclaimer.api.body.ModuleStats;
import com.voidreclaimer.body.Bodies;
import com.voidreclaimer.body.BodyData;
import com.voidreclaimer.body.Parts;
import com.voidreclaimer.registry.ModTags;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/** Ion Shielding: the module on a body, which keeps an ion storm off the link to that body, and the upgrade on a Seat or a Relay. */
public final class IonShields {
    private IonShields() {}

    /** How much of a storm's signal loss {@code player}'s body stops, 0 to 1: the best module on a section that still works. */
    public static double of(Player player) {
        BodyData body = Bodies.data(player);
        double best = 0.0;
        for (com.voidreclaimer.body.Docking.Fitted entry : com.voidreclaimer.body.Docking.working(body)) {
            ModuleStats module = Parts.module(entry.stack());
            if (module != null && module.ionShield().isPresent() && entry.effect() > 0f) {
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

    /**
     * As {@code block} goes ({@code onRemove}, a state of another block taking its place): drops the upgrade it holds and the saved ones it
     * kept that can be read now, and lets go of them; those it can't read stay for its own item, whole (its loot copies {@code kept_unread},
     * L134). Every removal drops them, a creative break and another mod's {@code removeBlock} too, as a container drops its contents; a ship
     * taking the block aboard empties it first ({@link net.minecraft.world.Clearable}), so nothing drops and the copy keeps them
     * (salvage-keeps-kept). In zero-G they lie at rest where the block stood, as its loot did ({@code Salvage.putDown}, the owner's row
     * n1125d: the game's toss carries a drop out of the Tractor Beam's reach). A placement undone (a protection mod's veto puts the old block
     * back) drops nothing: the item goes back to the player carrying them. Server only.
     */
    public static void dropAsItGoes(net.minecraft.world.level.Level level, net.minecraft.core.BlockPos pos, IonShieldable block, String what) {
        if (!(level instanceof net.minecraft.server.level.ServerLevel server) || level.restoringBlockSnapshots) {
            return;
        }
        if (block.shielded()) {
            com.voidreclaimer.salvage.Salvage.putDown(server, pos, block.ionShield());
            block.setIonShield(ItemStack.EMPTY);
        }
        if (!block.keptIonShields().isEmpty()) {
            java.util.List<net.minecraft.nbt.CompoundTag> unread = new java.util.ArrayList<>();
            for (net.minecraft.nbt.CompoundTag entry : block.keptIonShields()) {
                java.util.Optional<ItemStack> stack = com.voidreclaimer.registry.SavedStacks.readWhole(level.registryAccess(), entry);
                if (stack.isPresent()) {
                    com.voidreclaimer.salvage.Salvage.putDown(server, pos, stack.get());
                } else {
                    unread.add(entry.copy());
                }
            }
            if (!unread.isEmpty()) {
                com.voidreclaimer.VoidReclaimer.LOGGER.warn("{} at {} went keeping {} ion shield(s) it can't read (a missing mod?): its own item carries them if it drops; if nothing drops (a creative break), they are lost",
                        what, pos.toShortString(), unread.size());
            }
            block.setKeptIonShields(unread);
        }
    }
}
