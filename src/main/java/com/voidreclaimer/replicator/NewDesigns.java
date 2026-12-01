package com.voidreclaimer.replicator;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.voidreclaimer.api.milestone.Milestone;
import com.voidreclaimer.registry.ModAttachments;
import com.voidreclaimer.registry.ModRecipeTypes;
import com.voidreclaimer.registry.ModCodecs;
import io.netty.buffer.ByteBuf;
import java.util.Collection;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;

/**
 * The Replicator designs a player has unlocked but not yet seen in its list, by recipe id (docs/design/ui.md, "New designs"): the screen
 * marks them with a dot. Filled when a milestone unlocks, emptied as the screen shows the rows. Saved, kept on death and synced to the
 * owner. A save from before this starts empty, so an old world shows no dots. An id no recipe has any more is kept (CLAUDE.md,
 * "Extensibility", rule 9) and simply never shows.
 */
public record NewDesigns(Set<ResourceLocation> recipes) {
    public static final NewDesigns EMPTY = new NewDesigns(Set.of());
    /** The most ids one {@code DesignsSeenPayload} carries: more than any screen shows at once. */
    public static final int MAX_SEEN = 256;

    public static final Codec<NewDesigns> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            ModCodecs.eachOnItsOwn(ModCodecs.ID, "A new design's id").optionalFieldOf("recipes", List.of()).forGetter(data -> List.copyOf(data.recipes))
    ).apply(instance, recipes -> new NewDesigns(new LinkedHashSet<>(recipes))));

    public static final StreamCodec<ByteBuf, NewDesigns> STREAM_CODEC = ResourceLocation.STREAM_CODEC.apply(ByteBufCodecs.list())
            .map(recipes -> new NewDesigns(new LinkedHashSet<>(recipes)), data -> List.copyOf(data.recipes));

    public NewDesigns {
        recipes = Collections.unmodifiableSet(new LinkedHashSet<>(recipes));
    }

    public boolean has(ResourceLocation recipe) {
        return recipes.contains(recipe);
    }

    public NewDesigns with(Collection<ResourceLocation> more) {
        if (recipes.containsAll(more)) {
            return this;
        }
        Set<ResourceLocation> all = new LinkedHashSet<>(recipes);
        all.addAll(more);
        return new NewDesigns(all);
    }

    public NewDesigns without(Collection<ResourceLocation> fewer) {
        if (Collections.disjoint(recipes, fewer)) {
            return this;
        }
        Set<ResourceLocation> left = new LinkedHashSet<>(recipes);
        left.removeAll(fewer);
        return new NewDesigns(left);
    }

    public static NewDesigns of(ServerPlayer player) {
        return player.getData(ModAttachments.NEW_DESIGNS);
    }

    /**
     * After {@code player}'s milestones went from {@code before} to {@code after}: the designs of each milestone gained are new, and those
     * of each milestone taken away (a command) are no longer. Called by {@link Replicator#store}, so every way of unlocking counts.
     */
    static void unlockedChanged(ServerPlayer player, List<ResourceKey<Milestone>> before, List<ResourceKey<Milestone>> after) {
        Set<ResourceKey<Milestone>> gained = new HashSet<>(after);
        gained.removeAll(before);
        Set<ResourceKey<Milestone>> lost = new HashSet<>(before);
        lost.removeAll(after);
        if (gained.isEmpty() && lost.isEmpty()) {
            return;
        }
        List<ResourceLocation> added = designs(player, gained);
        List<ResourceLocation> removed = designs(player, lost);
        NewDesigns data = of(player);
        NewDesigns updated = data.without(removed).with(added);
        if (!updated.equals(data)) {
            store(player, updated);
        }
    }

    /** The client showed these rows: they are new no more. Ids that weren't new are ignored. */
    public static void seen(ServerPlayer player, Collection<ResourceLocation> recipes) {
        NewDesigns data = of(player);
        NewDesigns updated = data.without(recipes);
        if (updated != data) {
            store(player, updated);
        }
    }

    public static void store(ServerPlayer player, NewDesigns data) {
        player.setData(ModAttachments.NEW_DESIGNS, data);
        player.syncData(ModAttachments.NEW_DESIGNS);
    }

    /** The ids of the Replicator recipes {@code milestones} unlock. */
    private static List<ResourceLocation> designs(ServerPlayer player, Set<ResourceKey<Milestone>> milestones) {
        if (milestones.isEmpty()) {
            return List.of();
        }
        return player.server.getRecipeManager().getAllRecipesFor(ModRecipeTypes.REPLICATOR.get()).stream()
                .filter(holder -> milestones.contains(holder.value().milestone()))
                .map(holder -> holder.id())
                .toList();
    }
}
