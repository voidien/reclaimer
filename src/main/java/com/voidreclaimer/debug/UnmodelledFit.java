package com.voidreclaimer.debug;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.api.body.ModuleStats;
import com.voidreclaimer.body.BodyData;
import com.voidreclaimer.body.BodyRules;
import com.voidreclaimer.body.BodyView;
import com.voidreclaimer.body.Bodies;
import com.voidreclaimer.body.HudLinks;
import com.voidreclaimer.body.Parts;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;
import java.util.function.Predicate;
import javax.annotation.Nullable;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

/**
 * {@code body fit <player> unmodelled list|next|all} (n1201c-fit-unmodelled): the modules of ours with no body model, the ones
 * {@code ModuleModelsListedTest.NO_MODEL_YET} names, fitted on the player's body to look at each on its mount when their art comes.
 * A module draws from {@code assets/void_reclaimer/geo/module/<path>.geo.json}; the server has no client resources, so the file is
 * looked for on the mod's own classpath, which holds it in a dev run and in the jar alike. {@code next} remembers, for each player
 * object, the last one it fitted and what that mount held before, and puts that back before fitting the next; nothing is saved.
 * {@code body fit <player> modules list|next|all} (fit-modules) does the same with every module of ours, to look at the models we have.
 */
public final class UnmodelledFit {
    private UnmodelledFit() {}

    /** The modules a command goes through, in order, and what its lines call them. */
    public record Picks(String words, List<ResourceLocation> ids) {
        public static Picks unmodelled() {
            return new Picks("modules with no model", UnmodelledFit.unmodelled());
        }

        public static Picks every() {
            return new Picks("modules", UnmodelledFit.modules());
        }
    }

    /** What {@code next} fitted last: the picks it was stepping through, its place in them, its mount, the module and what the mount held before. */
    private record Step(Picks picks, int at, BodyData.Mount mount, ItemStack fitted, ItemStack before) {}

    private static final Map<ServerPlayer, Step> LAST = new WeakHashMap<>();

    /** Whether {@code id} has a body model: its {@code .geo.json} under {@code geo/module} on the mod's classpath. */
    public static boolean hasModel(ResourceLocation id) {
        return UnmodelledFit.class.getResource("/assets/" + id.getNamespace() + "/geo/module/" + id.getPath() + ".geo.json") != null;
    }

    /** The ids of ours in {@code ids}, in their order, that {@code hasModel} says have no model. Other mods' modules are left out. */
    static List<ResourceLocation> unmodelled(Collection<ResourceLocation> ids, Predicate<ResourceLocation> hasModel) {
        return ids.stream().filter(id -> id.getNamespace().equals(VoidReclaimer.MOD_ID) && !hasModel.test(id)).toList();
    }

    /** Every registered module of ours, in registry order. */
    public static List<ResourceLocation> modules() {
        return unmodelled(registered(), id -> false);
    }

    /** Every registered module of ours with no model, in registry order. */
    public static List<ResourceLocation> unmodelled() {
        return unmodelled(registered(), UnmodelledFit::hasModel);
    }

    private static List<ResourceLocation> registered() {
        List<ResourceLocation> modules = new ArrayList<>();
        for (var item : BuiltInRegistries.ITEM) {
            if (Parts.module(new ItemStack(item)) != null) {
                modules.add(BuiltInRegistries.ITEM.getKey(item));
            }
        }
        return modules;
    }

    /** A mount as the chat names it: {@code sensor 0 on core}. */
    static String name(BodyData.Mount mount) {
        return mount.kind().getSerializedName() + " " + mount.index() + " on " + mount.socket();
    }

    private static ItemStack stack(ResourceLocation id) {
        return new ItemStack(BuiltInRegistries.ITEM.get(id));
    }

    /** The first mount of the module's kind, not in {@code taken}, that takes it, or the reason none does. */
    private record Place(@Nullable BodyData.Mount mount, String why) {}

    private static Place place(BodyView view, ItemStack stack, Set<BodyData.Mount> taken) {
        ModuleStats module = Parts.module(stack);
        BodyRules.Check last = null;
        boolean busy = false;
        for (BodyData.Mount mount : view.mounts()) {
            if (mount.kind() != module.kind()) {
                continue;
            }
            if (taken.contains(mount)) {
                busy = true;
                continue;
            }
            last = BodyRules.canInstallModule(view, mount, stack);
            if (last == BodyRules.Check.OK) {
                return new Place(mount, "");
            }
        }
        String kind = module.kind().getSerializedName();
        return new Place(null, last != null ? last.toString() : busy ? "every " + kind + " mount taken" : "no " + kind + " mount");
    }

    /** Fits {@code stack} on {@code mount} from nothing, as {@code body fit} does (a core takes the HUD Link on). */
    private static void fit(ServerPlayer player, BodyData.Mount mount, ItemStack stack) {
        BodyData body = Bodies.data(player);
        Bodies.store(player, HudLinks.keepOnSwap(body, new BodyRules.Change(body.withModule(mount, stack), List.of(body.module(mount))), mount).body());
    }

    /** {@code list}: each of the picks and where it would go on this body, or why it would not. */
    public static List<String> list(ServerPlayer player, Picks picks) {
        List<ResourceLocation> ids = picks.ids();
        BodyView view = Bodies.view(player);
        List<String> lines = new ArrayList<>();
        lines.add(ids.size() + " " + picks.words() + ":");
        for (ResourceLocation id : ids) {
            Place place = place(view, stack(id), Set.of());
            lines.add("  " + id.getPath() + ": " + (place.mount() != null ? "fits " + name(place.mount()) : place.why()));
        }
        return lines;
    }

    /**
     * {@code next}: puts back what the mount held before the last one {@code next} fitted (when that one is still there), then fits the
     * next of the picks that fits this body. After the last it says so and starts again from the first, as it does for other picks than
     * the last call's.
     */
    public static List<String> next(ServerPlayer player, Picks picks) {
        List<String> lines = new ArrayList<>();
        Step last = LAST.remove(player);
        int from = 0;
        if (last != null) {
            from = last.picks().equals(picks) ? last.at() + 1 : 0;
            BodyData body = Bodies.data(player);
            if (ItemStack.isSameItemSameComponents(body.module(last.mount()), last.fitted())) {
                Bodies.store(player, body.withModule(last.mount(), last.before()));
                lines.add("Took " + BuiltInRegistries.ITEM.getKey(last.fitted().getItem()).getPath() + " off " + name(last.mount())
                        + (last.before().isEmpty() ? "" : ", put back " + BuiltInRegistries.ITEM.getKey(last.before().getItem()).getPath()));
            }
        }
        List<ResourceLocation> ids = picks.ids();
        int skipped = 0;
        for (int at = from; at < ids.size(); at++) {
            ItemStack stack = stack(ids.get(at));
            BodyView view = Bodies.view(player);
            Place place = place(view, stack, Set.of());
            if (place.mount() == null) {
                skipped++;
                continue;
            }
            ItemStack before = view.data().module(place.mount());
            fit(player, place.mount(), stack);
            LAST.put(player, new Step(picks, at, place.mount(), stack, before));
            lines.add("Fitted " + ids.get(at).getPath() + " on " + name(place.mount()) + " (" + (at + 1) + " of " + ids.size()
                    + (skipped > 0 ? ", " + skipped + " skipped: they do not fit this body" : "") + ")");
            return lines;
        }
        lines.add("Done: no more of the " + ids.size() + " " + picks.words() + " fit this body; next starts again from the first");
        return lines;
    }

    /** {@code all}: fits every one of the picks that finds a free mount, each on its own, and names those that did not fit and why. */
    public static List<String> all(ServerPlayer player, Picks picks) {
        LAST.remove(player);
        List<ResourceLocation> ids = picks.ids();
        Set<BodyData.Mount> taken = new HashSet<>();
        List<String> fitted = new ArrayList<>();
        List<String> refused = new ArrayList<>();
        for (ResourceLocation id : ids) {
            ItemStack stack = stack(id);
            Place place = place(Bodies.view(player), stack, taken);
            if (place.mount() == null) {
                refused.add(id.getPath() + " (" + place.why() + ")");
                continue;
            }
            fit(player, place.mount(), stack);
            taken.add(place.mount());
            fitted.add(id.getPath() + " on " + name(place.mount()));
        }
        List<String> lines = new ArrayList<>();
        lines.add("Fitted " + fitted.size() + " of " + ids.size() + " " + picks.words() + ": " + String.join(", ", fitted));
        if (!refused.isEmpty()) {
            lines.add("Not fitted: " + String.join(", ", refused));
        }
        return lines;
    }
}
