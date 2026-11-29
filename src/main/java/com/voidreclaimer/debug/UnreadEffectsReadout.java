package com.voidreclaimer.debug;

import com.voidreclaimer.link.LinkState;
import com.voidreclaimer.registry.ModAttachments;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import org.jetbrains.annotations.Nullable;

/**
 * {@code /void_reclaimer debug unreadable effects <player>}: read-only, the effects no mod can read now (a gone mod's) that a player's
 * bodies keep as saved: those waiting on the player for the worn body's next snapshot ({@link ModAttachments#UNREAD_EFFECTS}), and those
 * in the saved copies the link holds (the main body's tag while linked, {@link LinkState.Link#home}, and each outbox's body). Built from
 * the review of {@code snapshot-unread-effects} (the owner's answer n1128p-snapshot-unread-effects): before it, a waiting effect could be
 * seen only in a test or the player file. It reads with {@code getExistingDataOrNull}, so it stores no default.
 */
public final class UnreadEffectsReadout {
    private UnreadEffectsReadout() {
    }

    /** A saved body's effects, named as the readout shows it. */
    public record Saved(String who, ListTag effects) {
    }

    /**
     * The lines for {@code debug unreadable effects}: {@code waiting} is the player's list (null when there is none), {@code saved} the
     * saved copies' effects; {@code knownEffect} says which effect ids are registered.
     */
    public static List<String> lines(String player, @Nullable List<CompoundTag> waiting, List<Saved> saved, Predicate<ResourceLocation> knownEffect) {
        List<String> lines = new ArrayList<>();
        if (waiting == null || waiting.isEmpty()) {
            lines.add(player + "'s body has no effect waiting that no mod can read");
        } else {
            lines.add(player + "'s body has " + count(waiting.size()) + " no mod can read, waiting as saved for its next snapshot: "
                    + String.join("; ", waiting.stream().map(effect -> DocksReadout.effect(effect, knownEffect)).toList()));
        }
        for (Saved copy : saved) {
            List<String> unread = new ArrayList<>();
            for (int i = 0; i < copy.effects().size(); i++) {
                CompoundTag effect = copy.effects().getCompound(i);
                ResourceLocation id = ResourceLocation.tryParse(effect.getString("id"));
                if (id == null || !knownEffect.test(id)) {
                    unread.add(DocksReadout.effect(effect, knownEffect));
                }
            }
            lines.add("  " + copy.who() + ": " + count(copy.effects().size()) + (unread.isEmpty() ? ", all readable"
                    : ", " + unread.size() + " no mod can read: " + String.join("; ", unread)));
        }
        return lines;
    }

    /** The lines for {@code player}, from what the server holds now. */
    public static List<String> lines(ServerPlayer player) {
        String name = player.getGameProfile().getName();
        List<Saved> saved = new ArrayList<>();
        LinkState state = player.getExistingDataOrNull(ModAttachments.LINK);
        if (state != null) {
            state.link().ifPresent(link -> saved.add(new Saved("the main body, saved while linked", link.home().getList("effects", Tag.TAG_COMPOUND))));
            for (LinkState.Outbox outbox : state.outboxes()) {
                saved.add(new Saved("the outbox copy of shell " + outbox.shell().toString().substring(0, 8), outbox.body().getList("effects", Tag.TAG_COMPOUND)));
            }
        }
        return lines(name, player.getExistingDataOrNull(ModAttachments.UNREAD_EFFECTS), saved, BuiltInRegistries.MOB_EFFECT::containsKey);
    }

    private static String count(int effects) {
        return effects + (effects == 1 ? " effect" : " effects");
    }
}
