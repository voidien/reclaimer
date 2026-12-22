package com.voidreclaimer.body;

import com.voidreclaimer.api.body.Chassis;
import com.voidreclaimer.api.body.SectionStats;
import com.voidreclaimer.registry.ModDataComponents;
import com.voidreclaimer.registry.ModRecipeTypes;
import com.voidreclaimer.registry.ModTags;
import com.voidreclaimer.replicator.Replicator;
import com.voidreclaimer.replicator.ReplicatorData;
import com.voidreclaimer.replicator.ReplicatorLogic;
import com.voidreclaimer.replicator.ReplicatorRecipe;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeHolder;
import org.jetbrains.annotations.Nullable;

/** Saving a body to a Blueprint, building it from the inventory, and queueing what's missing in the Replicator. */
public final class Blueprints {
    private Blueprints() {}

    /** Whether the item holds a body's design ({@code #void_reclaimer:body_blueprints}). */
    public static boolean isBlueprint(ItemStack stack) {
        return stack.is(ModTags.BODY_BLUEPRINTS);
    }

    /** Saves the current body onto the blueprint item. */
    public static void save(ServerPlayer player, ItemStack blueprint) {
        blueprint.set(ModDataComponents.BLUEPRINT.get(), Blueprint.of(Bodies.data(player)));
        player.displayClientMessage(Component.translatable("message.void_reclaimer.blueprint.saved").withStyle(ChatFormatting.AQUA), true);
    }

    /**
     * What building a design came to: the parts neither the body nor the inventory had ({@code missing}), and the parts in the inventory
     * the body refused, a section above its core's tier, say ({@code refused}), each with how many.
     */
    public record Built(Map<Item, Integer> missing, Map<Item, Integer> refused) {}

    /** Builds the design, as {@link #build}, and returns what was missing. */
    public static Map<Item, Integer> apply(ServerPlayer player, Blueprint blueprint) {
        return build(player, blueprint).missing();
    }

    /**
     * Builds the design with what's in the inventory: the core section first, then the other sections, each after the one it hangs off, then modules, then the looks. Parts that are already right stay. Tells the player what was missing, what
     * wouldn't fit and which parts need a mod that isn't loaded, and only says it was built when none of these. A design of another
     * frame changes nothing ({@link #otherFrame}).
     */
    public static Built build(ServerPlayer player, Blueprint blueprint) {
        Built built = new Built(new LinkedHashMap<>(), new LinkedHashMap<>());
        if (saysOtherFrame(player, blueprint)) {
            return built;
        }
        BodyData body = Bodies.data(player);
        // A part whose mod has gone can't be looked up, so it is passed over here (Blueprint#item) and kept on the design.
        blueprint.core().filter(core -> !Blueprint.wants(core, body.core())).ifPresent(core ->
                install(player, core, slot -> Bodies.installSection(player, Bodies.data(player).coreSocket(), slot), built));
        // Parents first, as a socket takes a section only once the one it hangs off has one (a forearm before its hand).
        com.voidreclaimer.api.body.Chassis chassis = Bodies.view(player).chassis();
        blueprint.sectionItems().entrySet().stream().sorted(java.util.Comparator.comparingInt(entry -> BodyRules.depth(chassis, entry.getKey()))).forEach(entry -> {
            String socket = entry.getKey();
            Item item = entry.getValue();
            if (!socket.equals(blueprint.coreSocket()) && !Blueprint.wants(item, Bodies.data(player).section(socket))) {
                install(player, item, slot -> Bodies.installSection(player, socket, slot), built);
            }
        });
        blueprint.moduleItems().forEach((mount, item) -> {
            if (!Blueprint.wants(item, Bodies.data(player).module(mount))) {
                install(player, item, slot -> Bodies.installModule(player, mount, slot), built);
            }
        });
        Bodies.setCosmetics(player, blueprint.cosmetics());
        Map<ResourceLocation, Integer> gone = blueprint.goneParts();
        if (built.missing().isEmpty() && built.refused().isEmpty() && gone.isEmpty()) {
            player.displayClientMessage(Component.translatable("message.void_reclaimer.blueprint.applied").withStyle(ChatFormatting.AQUA), false);
        }
        if (!built.missing().isEmpty()) {
            player.displayClientMessage(Component.translatable("message.void_reclaimer.blueprint.missing", list(built.missing())).withStyle(ChatFormatting.GOLD), false);
        }
        if (!built.refused().isEmpty()) {
            player.displayClientMessage(Component.translatable("message.void_reclaimer.blueprint.refused", list(built.refused())).withStyle(ChatFormatting.GOLD), false);
        }
        if (!gone.isEmpty()) {
            // Named by id, as no loaded mod gives them a name.
            player.displayClientMessage(Component.translatable("message.void_reclaimer.blueprint.gone",
                    list(gone, id -> Component.literal(id.toString()))).withStyle(ChatFormatting.GOLD), false);
        }
        return built;
    }

    /**
     * The name of the design's frame when that is another than the one the player's body is built on, or none. The body takes no such core
     * section ({@link BodyRules#otherFrame}), and the design's other parts are for the other frame: fitting or queueing them would strip
     * this body, or spend dust on parts it can't wear.
     */
    static Optional<Component> otherFrame(ServerPlayer player, Blueprint blueprint) {
        BodyView view = Bodies.view(player);
        return blueprint.core().map(core -> Parts.section(new ItemStack(core)))
                .filter(section -> BodyRules.otherFrame(view, section)).flatMap(SectionStats::chassis)
                .map(key -> {
                    Chassis chassis = view.layouts().apply(key);
                    return chassis == null ? Component.literal(key.location().toString()) : chassis.displayName(key.location());
                });
    }

    /** Whether the design is of another frame, said in chat with the way on: climb into a body of that frame first. */
    private static boolean saysOtherFrame(ServerPlayer player, Blueprint blueprint) {
        Optional<Component> frame = otherFrame(player, blueprint);
        frame.ifPresent(name -> player.displayClientMessage(Component.translatable("message.void_reclaimer.blueprint.other_frame", name)
                .withStyle(ChatFormatting.GOLD), false));
        return frame.isPresent();
    }

    /**
     * Queues the cheapest unlocked Replicator recipe for each missing part the Replicator isn't making already, until the queue is full.
     * Returns how many jobs were queued, and says so, with why when some part was not. A design whose core needs a mod that isn't loaded
     * queues nothing, as no body can be built from it until that mod is back, and the chat says why (the owner's answer to
     * n1201c-blueprint-gone-core-queue); a gone part elsewhere is only passed over. A design of another frame
     * queues nothing either ({@link #otherFrame}).
     */
    public static int queueMissing(ServerPlayer player, Blueprint blueprint) {
        Optional<ResourceLocation> goneCore = blueprint.goneCore();
        if (goneCore.isPresent()) {
            // Named by id, as no loaded mod gives it a name.
            player.displayClientMessage(Component.translatable("message.void_reclaimer.blueprint.queue_gone_core",
                    Component.literal(goneCore.get().toString())).withStyle(ChatFormatting.GOLD), false);
            return 0;
        }
        if (saysOtherFrame(player, blueprint)) {
            return 0;
        }
        Map<Item, Integer> missing = missing(player, blueprint);
        Map<Item, Integer> toMake = lessComing(missing, Replicator.data(player));
        Map<Item, Integer> noDesign = new LinkedHashMap<>();
        ReplicatorLogic.QueueResult refused = null;
        int queued = 0;
        List<RecipeHolder<ReplicatorRecipe>> recipes = player.serverLevel().getRecipeManager().getAllRecipesFor(ModRecipeTypes.REPLICATOR.get());
        for (Map.Entry<Item, Integer> entry : toMake.entrySet()) {
            Optional<RecipeHolder<ReplicatorRecipe>> recipe = recipes.stream()
                    .filter(h -> h.value().makes(entry.getKey()))
                    .filter(h -> Replicator.data(player).isUnlocked(h.value().milestone()))
                    // A blueprint spends dust; it never takes a player's items for them: a recipe that takes items is paid in dust alone at its second price.
                    .filter(h -> h.value().priceInDustAlone().isPresent())
                    // Cheapest per wanted part, so a missing hull queues the hull, not a whole kit.
                    .min(Comparator.comparingDouble(h -> h.value().priceInDustAlone().get().total() / h.value().count(entry.getKey())));
            if (recipe.isEmpty()) {
                noDesign.put(entry.getKey(), entry.getValue());
                continue;
            }
            int perJob = recipe.get().value().count(entry.getKey());
            for (int made = 0; made < entry.getValue(); made += perJob) {
                ReplicatorLogic.QueueResult result = Replicator.queue(player, recipe.get().id(), false);
                if (result != ReplicatorLogic.QueueResult.QUEUED) {
                    refused = refused == null ? result : refused;
                    break;
                }
                queued++;
            }
        }
        // Over the Replicator's own refusal in the same place, so it carries that reason on.
        player.displayClientMessage(queuedLine(queued, refused, !missing.isEmpty(), !noDesign.isEmpty()).withStyle(ChatFormatting.AQUA), true);
        if (!noDesign.isEmpty()) {
            player.displayClientMessage(Component.translatable("message.void_reclaimer.blueprint.queue_no_design", list(noDesign)).withStyle(ChatFormatting.GOLD), false);
        }
        return queued;
    }

    /** What Queue missing says it did: how many jobs, and why no more when a part was refused; or why there was nothing to queue. */
    private static MutableComponent queuedLine(int queued, @Nullable ReplicatorLogic.QueueResult refused, boolean anyMissing, boolean anyNoDesign) {
        String key = "message.void_reclaimer.blueprint.";
        if (refused != null) {
            Component why = Component.translatable("message.void_reclaimer.replicator." + refused.name().toLowerCase(Locale.ROOT));
            return queued == 0 ? Component.translatable(key + "queue_none_why", why)
                    : Component.translatable(key + (queued == 1 ? "queued_some_one" : "queued_some"), queued, why);
        }
        if (queued > 0) {
            return Component.translatable(key + (queued == 1 ? "queued_one" : "queued"), queued);
        }
        return Component.translatable(key + (!anyMissing ? "queue_none_missing" : anyNoDesign ? "queue_none" : "queue_none_coming"));
    }

    /**
     * {@code missing} less what the Replicator is making already: the results of the jobs in its queue, and what it has finished and holds
     * for want of room in the inventory. A second press of Queue missing would else pay for the same parts again.
     */
    private static Map<Item, Integer> lessComing(Map<Item, Integer> missing, ReplicatorData data) {
        List<ItemStack> coming = new ArrayList<>(data.buffer());
        data.jobs().forEach(job -> coming.addAll(job.results()));
        Map<Item, Integer> left = new LinkedHashMap<>();
        missing.forEach((item, count) -> {
            int more = count - coming.stream().filter(stack -> stack.is(item)).mapToInt(ItemStack::getCount).sum();
            if (more > 0) {
                left.put(item, more);
            }
        });
        return left;
    }

    /** Parts the design needs that neither the body nor the inventory has. A part whose mod has gone is not among them. */
    public static Map<Item, Integer> missing(ServerPlayer player, Blueprint blueprint) {
        BodyData body = Bodies.data(player);
        Map<Item, Integer> needed = new LinkedHashMap<>();
        blueprint.sectionItems().forEach((socket, item) -> {
            boolean have = socket.equals(blueprint.coreSocket()) ? Blueprint.wants(item, body.core()) : Blueprint.wants(item, body.section(socket));
            if (!have) {
                needed.merge(item, 1, Integer::sum);
            }
        });
        blueprint.moduleItems().forEach((mount, item) -> {
            if (!Blueprint.wants(item, body.module(mount))) {
                needed.merge(item, 1, Integer::sum);
            }
        });
        Inventory inventory = player.getInventory();
        Map<Item, Integer> missing = new LinkedHashMap<>();
        needed.forEach((item, count) -> {
            int short_ = count - inventory.countItem(item);
            if (short_ > 0) {
                missing.put(item, short_);
            }
        });
        return missing;
    }

    private interface Installer {
        BodyRules.Check install(int slot);
    }

    private static void install(ServerPlayer player, Item item, Installer installer, Built built) {
        int slot = slotOf(player.getInventory(), item, player);
        if (slot < 0) {
            built.missing().merge(item, 1, Integer::sum);
            return;
        }
        if (installer.install(slot) != BodyRules.Check.OK) {
            built.refused().merge(item, 1, Integer::sum);
        }
    }

    /**
     * The slot to fit {@code item} from, or -1: a plain one first, then a used one, and an artifact only when there's nothing else. A part
     * from an old starter body is passed over, as it no longer fits ({@link IssuedParts}).
     */
    private static int slotOf(Inventory inventory, Item item, net.minecraft.world.entity.player.Player player) {
        ItemStack plain = new ItemStack(item);
        int best = -1;
        int bestRank = Integer.MAX_VALUE;
        for (int slot = 0; slot < inventory.items.size(); slot++) {
            ItemStack stack = inventory.items.get(slot);
            if (stack.is(item) && IssuedParts.fits(player, stack)) {
                int rank = ItemStack.isSameItemSameComponents(stack, plain) ? 0 : com.voidreclaimer.relic.Artifact.of(stack) == null ? 1 : 2;
                if (rank < bestRank) {
                    best = slot;
                    bestRank = rank;
                }
            }
        }
        return best;
    }

    /** "2× Rotor Arm, 1× Thruster". */
    private static Component list(Map<Item, Integer> counts) {
        return list(counts, Item::getDescription);
    }

    /** The same, each named by {@code name}. */
    private static <T> Component list(Map<T, Integer> counts, Function<T, Component> name) {
        MutableComponent list = Component.empty();
        List<Map.Entry<T, Integer>> entries = new ArrayList<>(counts.entrySet());
        for (int i = 0; i < entries.size(); i++) {
            if (i > 0) {
                list.append(", ");
            }
            list.append(Component.translatable("message.void_reclaimer.blueprint.count", entries.get(i).getValue(),
                    name.apply(entries.get(i).getKey())));
        }
        return list;
    }
}
