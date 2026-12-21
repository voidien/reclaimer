package com.voidreclaimer.hint;

import com.mojang.logging.LogUtils;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.api.VoidReclaimerRegistries;
import com.voidreclaimer.api.event.HintShownEvent;
import com.voidreclaimer.api.hint.Hint;
import com.voidreclaimer.api.hint.HintCondition;
import com.voidreclaimer.network.HintPayload;
import com.voidreclaimer.registry.ModAttachments;
import com.voidreclaimer.registry.ModRegistries;
import com.voidreclaimer.replicator.Replicator;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import javax.annotation.Nullable;
import net.minecraft.core.Registry;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import org.slf4j.Logger;

/**
 * One-time hints (docs/design/ui.md, "Hints"), on the server. About once a second each player's card on show is ended when it is done
 * or its time is up; with none on show, the first hint due that the player hasn't seen is shown. One at a time, so hints due together
 * come one after another in their order.
 */
@EventBusSubscriber(modid = VoidReclaimer.MOD_ID)
public final class Hints {
    static final int CHECK_TICKS = 20;
    /** As with milestones, nothing in the first two seconds: the client must have its first copy of the data. */
    static final int GRACE_TICKS = 40;
    private static final Logger LOGGER = LogUtils.getLogger();
    /** Unknown condition ids already logged, so a broken pack says so once, not every second. */
    private static final Set<ResourceLocation> WARNED = ConcurrentHashMap.newKeySet();
    private static final Comparator<Map.Entry<ResourceKey<Hint>, Hint>> ORDER =
            Comparator.<Map.Entry<ResourceKey<Hint>, Hint>>comparingInt(entry -> entry.getValue().order())
                    .thenComparing(entry -> entry.getKey().location());

    /**
     * The card on show, server only and not saved: a card lost to a logout isn't shown again.
     *
     * @param id     the hint, or null for none
     * @param endsAt the server tick its time is up
     * @param folded the hints whose card went with its time up before their {@code until} was met, oldest first: the client keeps each as
     *               a line under the pinned objective until told it is done (sat-card-fold, 2026-12-20)
     */
    public record Showing(@Nullable ResourceLocation id, long endsAt, List<ResourceLocation> folded) {
        public static final Showing NONE = new Showing(null, 0L);

        public Showing {
            folded = List.copyOf(folded);
        }

        public Showing(@Nullable ResourceLocation id, long endsAt) {
            this(id, endsAt, List.of());
        }

        Showing withFolded(List<ResourceLocation> folded) {
            return new Showing(id, endsAt, folded);
        }
    }

    private Hints() {}

    @SubscribeEvent
    static void onPlayerTick(PlayerTickEvent.Post event) {
        if (event.getEntity() instanceof ServerPlayer player && !player.isSpectator() && player.tickCount >= GRACE_TICKS
                && player.tickCount % CHECK_TICKS == 0) {
            check(player);
        }
    }

    /**
     * One check: tells the client each folded hint that is now done, ends the card on show if it is done or its time is up (folding it when
     * it has an {@code until} still to meet), then, with none on show, shows the first hint due.
     */
    public static void check(ServerPlayer player) {
        long now = player.server.getTickCount();
        Registry<Hint> hints = registry(player);
        Showing showing = showing(player);
        if (!showing.folded().isEmpty()) {
            List<ResourceLocation> left = new ArrayList<>();
            for (ResourceLocation id : showing.folded()) {
                Hint hint = hints.get(id);
                if (hint == null || done(player, id, hint)) {
                    PacketDistributor.sendToPlayer(player, new HintPayload(id, false));
                } else {
                    left.add(id);
                }
            }
            if (left.size() != showing.folded().size()) {
                showing = showing.withFolded(left);
                player.setData(ModAttachments.HINT_SHOWING, showing);
            }
        }
        if (showing.id() != null) {
            Hint hint = hints.get(showing.id());
            boolean over = hint == null || done(player, showing.id(), hint);
            if (!over && now < showing.endsAt()) {
                return;
            }
            // A card whose time is up goes by itself on the client, which times it by the player's Notification Time, and one with an
            // until still to meet folds there into a line under the pinned objective: the server tells it when that is met.
            if (!over && folds(hint)) {
                fold(player, showing.id());
            }
            end(player, over);
        }
        HintData data = data(player);
        for (Map.Entry<ResourceKey<Hint>, Hint> entry : ordered(hints)) {
            ResourceLocation id = entry.getKey().location();
            Hint hint = entry.getValue();
            if (data.has(id) || !due(player, id, hint)) {
                continue;
            }
            // Already done (the player flew before the flight hint came up): they know, so it never shows.
            if (done(player, id, hint) || NeoForge.EVENT_BUS.post(new HintShownEvent(player, id, hint)).isCanceled()) {
                see(player, id);
                continue;
            }
            show(player, id, hint, now);
            return;
        }
    }

    /** Shows hint {@code id} now, whatever its conditions and whether it was seen, as a debug command does. False for no such hint. */
    public static boolean force(ServerPlayer player, ResourceLocation id) {
        Hint hint = registry(player).get(id);
        if (hint == null) {
            return false;
        }
        show(player, id, hint, player.server.getTickCount());
        return true;
    }

    /** Forgets that the player saw hint {@code id}, or every hint when null, and ends the card on show and those hints' folded lines, so they come again. */
    public static void reset(ServerPlayer player, @Nullable ResourceLocation id) {
        store(player, id == null ? HintData.EMPTY : data(player).without(id));
        List<ResourceLocation> kept = new ArrayList<>();
        for (ResourceLocation folded : showing(player).folded()) {
            if (id == null || id.equals(folded)) {
                PacketDistributor.sendToPlayer(player, new HintPayload(folded, false));
            } else {
                kept.add(folded);
            }
        }
        end(player, true);
        player.setData(ModAttachments.HINT_SHOWING, showing(player).withFolded(kept));
    }

    /**
     * Whether a card whose time is up before it is done folds into a line under the pinned objective rather than going: it has an
     * {@code until}, and a mod registers that condition, so the server can say when it is met. The client asks the same.
     */
    public static boolean folds(Hint hint) {
        return folds(hint.until(), ModRegistries.HINT_CONDITIONS::containsKey);
    }

    /** {@link #folds(Hint)} for an {@code until} and the conditions registered. */
    public static boolean folds(Optional<ResourceLocation> until, java.util.function.Predicate<ResourceLocation> registered) {
        return until.filter(registered).isPresent();
    }

    /** A respawn keeps the folded lines the client still shows, so the server still tells it when each is done. */
    @SubscribeEvent
    static void onClone(PlayerEvent.Clone event) {
        if (event.getOriginal() instanceof ServerPlayer old && event.getEntity() instanceof ServerPlayer now && !showing(old).folded().isEmpty()) {
            now.setData(ModAttachments.HINT_SHOWING, showing(now).withFolded(showing(old).folded()));
        }
    }

    public static HintData data(ServerPlayer player) {
        return player.getData(ModAttachments.HINTS);
    }

    public static Showing showing(ServerPlayer player) {
        return player.getData(ModAttachments.HINT_SHOWING);
    }

    /** The hints in the order they are offered: by {@code order}, then by id. */
    public static List<Map.Entry<ResourceKey<Hint>, Hint>> ordered(Registry<Hint> hints) {
        return hints.entrySet().stream().sorted(ORDER).toList();
    }

    /** Whether it would come up now: its milestone reached, and its {@code when} true. */
    static boolean due(ServerPlayer player, ResourceLocation id, Hint hint) {
        if (hint.after().isPresent() && !Replicator.data(player).isUnlocked(hint.after().get())) {
            return false;
        }
        HintCondition when = condition(id, hint.when());
        return when != null && when.test(player);
    }

    /** Whether the player has done what it teaches: its {@code until} is true. A hint without one is never done early. */
    static boolean done(ServerPlayer player, ResourceLocation id, Hint hint) {
        Optional<HintCondition> until = hint.until().map(name -> condition(id, name));
        return until.isPresent() && until.get().test(player);
    }

    @Nullable
    private static HintCondition condition(ResourceLocation hint, ResourceLocation name) {
        HintCondition condition = ModRegistries.HINT_CONDITIONS.get(name);
        if (condition == null && WARNED.add(name)) {
            LOGGER.warn("Hint {} names the hint condition {}, which no mod registers; it is skipped until one does", hint, name);
        }
        return condition;
    }

    private static void show(ServerPlayer player, ResourceLocation id, Hint hint, long now) {
        // A card still on show that this one replaces (a forced one: the check shows none while one is on show) folds, as the client
        // folds it when the new card comes; the next check tells the client if it is done already.
        ResourceLocation replaced = showing(player).id();
        Hint old = replaced == null || replaced.equals(id) ? null : registry(player).get(replaced);
        if (old != null && folds(old)) {
            fold(player, replaced);
        }
        see(player, id);
        player.setData(ModAttachments.HINT_SHOWING, new Showing(id, now + hint.seconds() * 20L, showing(player).folded()));
        PacketDistributor.sendToPlayer(player, new HintPayload(id, true));
    }

    private static void fold(ServerPlayer player, ResourceLocation id) {
        Showing showing = showing(player);
        List<ResourceLocation> folded = new ArrayList<>(showing.folded());
        folded.remove(id);
        folded.add(id);
        player.setData(ModAttachments.HINT_SHOWING, showing.withFolded(folded));
    }

    /** Ends the card on show, keeping the folded lines; {@code tell} takes it down on the client too, for one that is done rather than out of time. */
    private static void end(ServerPlayer player, boolean tell) {
        Showing showing = showing(player);
        ResourceLocation id = showing.id();
        player.setData(ModAttachments.HINT_SHOWING, Showing.NONE.withFolded(showing.folded()));
        if (tell && id != null) {
            PacketDistributor.sendToPlayer(player, new HintPayload(id, false));
        }
    }

    private static void see(ServerPlayer player, ResourceLocation id) {
        store(player, data(player).with(id, player.serverLevel().getGameTime()));
    }

    private static void store(ServerPlayer player, HintData data) {
        if (!data.equals(data(player))) {
            player.setData(ModAttachments.HINTS, data);
        }
    }

    private static Registry<Hint> registry(ServerPlayer player) {
        return player.registryAccess().registryOrThrow(VoidReclaimerRegistries.HINT);
    }
}
