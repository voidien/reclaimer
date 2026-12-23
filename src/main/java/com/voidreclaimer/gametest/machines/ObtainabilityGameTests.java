package com.voidreclaimer.gametest.machines;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.api.body.Chassis;
import com.voidreclaimer.api.body.ModuleKind;
import com.voidreclaimer.api.body.Socket;
import com.voidreclaimer.api.milestone.Milestone;
import com.voidreclaimer.api.milestone.MilestoneContext;
import com.voidreclaimer.body.Bodies;
import com.voidreclaimer.body.BodyData;
import com.voidreclaimer.body.BodyRules;
import com.voidreclaimer.body.BodyView;
import com.voidreclaimer.body.BuiltinBodies;
import com.voidreclaimer.body.Parts;
import com.voidreclaimer.dust.DustData;
import com.voidreclaimer.gametest.TestPlayers;
import com.voidreclaimer.registry.ModAttachments;
import com.voidreclaimer.registry.ModDataComponents;
import com.voidreclaimer.registry.ModItems;
import com.voidreclaimer.registry.ModRecipeTypes;
import com.voidreclaimer.replicator.DustCost;
import com.voidreclaimer.replicator.Milestones;
import com.voidreclaimer.replicator.Replicator;
import com.voidreclaimer.replicator.ReplicatorData;
import com.voidreclaimer.replicator.ReplicatorJob;
import com.voidreclaimer.replicator.ReplicatorLogic;
import com.voidreclaimer.replicator.ReplicatorRecipe;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Everything obtainable: every section and module item can be made in survival (a Replicator recipe whose milestone can
 * be reached, at a price the biggest body can store) and installed into a body. Parts are found by their data
 * components, so a new part is covered without touching this class.
 */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class ObtainabilityGameTests {
    /** The Diver's pieces are in the creative tab only until its next PR (`diver-shell`) gives them recipes. */
    private static final Set<String> NOT_MADE_YET = Set.of("diver_suit", "diver_helmet", "diver_arm", "diver_leg", "diver_tank");

    private ObtainabilityGameTests() {}

    /** Sections and modules: every item of ours that carries a section or module component. */
    private static List<Item> parts() {
        return BuiltInRegistries.ITEM.entrySet().stream()
                .filter(e -> e.getKey().location().getNamespace().equals(VoidReclaimer.MOD_ID))
                .map(Map.Entry::getValue)
                .filter(item -> Parts.section(item.getDefaultInstance()) != null || Parts.module(item.getDefaultInstance()) != null)
                .sorted(Comparator.comparing(item -> BuiltInRegistries.ITEM.getKey(item).getPath()))
                .toList();
    }

    /** A player state that satisfies every built-in criterion kind, to ask whether a milestone can be reached at all. */
    private static MilestoneContext everythingDone() {
        Set<ResourceLocation> items = BuiltInRegistries.ITEM.keySet();
        DustData dust = DustData.of(1000, 1000, 1000, 1000);
        return new MilestoneContext(dust, dust, 1000, 100f, 4, items, Set.of(), com.voidreclaimer.earth.Sectors.COUNT);
    }

    /**
     * The milestones a player in {@code done} reaches, one after another as a check does, so a milestone that follows another
     * (milestone_reached) sees it. Schematic milestones count as found. Not every id at once: that would hide a loop or a misspelt id.
     */
    private static Set<ResourceLocation> reachable(net.minecraft.core.RegistryAccess access, MilestoneContext done) {
        Set<ResourceLocation> reached = new java.util.HashSet<>();
        for (Milestones.Entry entry : Milestones.all(access)) {
            if (entry.milestone().criterion() instanceof com.voidreclaimer.replicator.MilestoneCriteria.Taught) {
                reached.add(entry.key().location());
            }
        }
        boolean grew = true;
        while (grew) {
            grew = false;
            MilestoneContext context = done.withReached(reached);
            for (Milestones.Entry entry : Milestones.all(access)) {
                if (!reached.contains(entry.key().location()) && entry.milestone().isReached(context)) {
                    reached.add(entry.key().location());
                    grew = true;
                }
            }
        }
        return reached;
    }

    /** The most dust of any kind the biggest body can store: every chassis with Mk II storage pods on all storage mounts. */
    public static float biggestCapacity(ServerPlayer player) {
        return biggestCapacity(player, Integer.MAX_VALUE);
    }

    /** The same among the bodies of a size class below {@code rank}. */
    private static float biggestCapacity(ServerPlayer player, int rank) {
        float best = 0;
        for (ResourceKey<Chassis> key : chassisKeys()) {
            float held = capacity(player, key);
            if (Bodies.stats(player).sizeRank() < rank) {
                best = Math.max(best, held);
            }
        }
        return best;
    }

    /** The same for the body {@code key}. */
    private static float capacity(ServerPlayer player, ResourceKey<Chassis> key) {
        BodyData body = Bodies.preset(key);
        for (BodyData.Mount mount : List.copyOf(body.modules().keySet())) {
            if (mount.kind() == ModuleKind.STORAGE) {
                body = body.withModule(mount, new ItemStack(ModItems.STORAGE_MK2.get()));
            }
        }
        Bodies.store(player, body);
        return DustData.capacity(player);
    }

    /** The same pods hold more on a bigger body: a Mech more than a Drone, and the Colossus, the biggest, the most of any. */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aBiggerBodyHoldsMoreDust(GameTestHelper helper) {
        ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, 0.5, 80, 0.5);
        float drone = capacity(player, BuiltinBodies.DRONE);
        float mech = capacity(player, BuiltinBodies.MECH);
        float colossus = capacity(player, BuiltinBodies.COLOSSUS);
        float most = biggestCapacity(player);
        TestPlayers.remove(player);
        helper.assertTrue(drone < mech && mech < colossus && colossus == most,
                "a Drone holds " + drone + ", a Mech " + mech + ", a Colossus " + colossus + ", and the most any body holds is " + most);
        helper.succeed();
    }

    /** A body built from its basic parts flies at full speed: going over budget is what better parts cost, not the starting point. */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aBasicBodyFitsItsMassBudget(GameTestHelper helper) {
        ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, 0.5, 80, 0.5);
        List<String> over = new ArrayList<>();
        for (ResourceKey<Chassis> key : chassisKeys()) {
            Bodies.store(player, Bodies.preset(key));
            if (Bodies.stats(player).overloaded()) {
                over.add(key.location().getPath() + " " + Bodies.stats(player).mass() + " of " + Bodies.stats(player).massBudget());
            }
        }
        TestPlayers.remove(player);
        helper.assertTrue(over.isEmpty(), "over budget: " + String.join(", ", over));
        helper.succeed();
    }

    /**
     * Dust is paid in full when a job starts, so a body can only buy what it can hold, and a bigger body comes only as its Remote Shell. Each
     * size class's shell has to be affordable in a smaller body, or nobody can get there, and so do its spare core section and the kit with it. The
     * smallest class is where a player starts, so it needs no such thing. {@code ShellPricesInReachTest} reads the same at every setting of
     * {@code link.shellPrices}; the server has the recipes of one.
     */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void everyBodyCanBeBoughtInASmallerOne(GameTestHelper helper) {
        ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, 0.5, 80, 0.5);
        List<String> faults = new ArrayList<>();
        for (ResourceKey<Chassis> key : chassisKeys()) {
            BodyData body = Bodies.preset(key);
            Bodies.store(player, body);
            int rank = Bodies.stats(player).sizeRank();
            float capacity = biggestCapacity(player, rank);
            Item core = body.core().getItem();
            if (capacity <= 0f) {
                continue;
            }
            int shells = 0;
            for (RecipeHolder<ReplicatorRecipe> recipe : player.server.getRecipeManager().getAllRecipesFor(ModRecipeTypes.REPLICATOR.get())) {
                float price = recipe.value().cost().amounts().values().stream().max(Float::compare).orElse(0f);
                boolean shell = key.location().equals(recipe.value().result().get(ModDataComponents.SHELL_BODY.get()));
                shells += shell ? 1 : 0;
                if ((shell || recipe.value().count(core) > 0) && price > capacity) {
                    faults.add(recipe.id().getPath() + " costs " + price + " of one dust, and a smaller body holds " + capacity);
                }
            }
            if (shells == 0) {
                faults.add("no Replicator recipe makes a shell of the " + key.location().getPath());
            }
        }
        TestPlayers.remove(player);
        helper.assertTrue(faults.isEmpty(), String.join("; ", faults));
        helper.succeed();
    }

    /**
     * The recipe a player would use for {@code item}: the one with the fewest other parts, then the cheapest; never an upgrade that takes
     * the item it gives ({@link ReplicatorRecipe#makes}).
     */
    private static Optional<RecipeHolder<ReplicatorRecipe>> recipeFor(ServerPlayer player, Item item) {
        return player.server.getRecipeManager().getAllRecipesFor(ModRecipeTypes.REPLICATOR.get()).stream()
                .filter(holder -> holder.value().makes(item))
                .min(Comparator.<RecipeHolder<ReplicatorRecipe>>comparingInt(h -> h.value().totalCount())
                        .thenComparingDouble(h -> h.value().cost().total()));
    }

    /** Makes the recipe the way a player does: unlock its milestone, pay the dust, wait for the job, take the item. */
    public static String craft(ServerPlayer player, RecipeHolder<ReplicatorRecipe> holder) {
        ReplicatorRecipe recipe = holder.value();
        player.getInventory().clearContent();
        Replicator.store(player, ReplicatorData.EMPTY.withUnlocked(recipe.milestone()));
        DustData dust = DustData.of(0, 0, 0, 0);
        for (Map.Entry<ResourceLocation, Float> cost : recipe.cost().amounts().entrySet()) {
            dust = dust.with(cost.getKey(), cost.getValue());
        }
        player.setData(ModAttachments.DUST, dust);
        // What a recipe takes as items comes from elsewhere in the game: only its making is in question here.
        holder.value().inputs().forEach(input -> player.getInventory().add(input.getItems()[0].copy()));
        ReplicatorLogic.QueueResult queued = Replicator.queue(player, holder.id());
        if (queued != ReplicatorLogic.QueueResult.QUEUED) {
            return "queue refused: " + queued;
        }
        for (ResourceLocation kind : recipe.cost().amounts().keySet()) {
            float left = player.getData(ModAttachments.DUST).get(kind);
            if (left > 0.001f) {
                return "queued with " + left + " " + kind.getPath() + " left unpaid";
            }
        }
        for (var input : recipe.inputs()) {
            Item taken = input.getItems()[0].getItem();
            if (player.getInventory().countItem(taken) > 0) {
                return "queued without taking its " + taken;
            }
        }
        ReplicatorData data = Replicator.data(player);
        ReplicatorJob job = data.jobs().get(0);
        Replicator.store(player, data.withJobs(List.of(job.withProgress(job.total() - 1))));
        player.doTick();
        player.doTick();
        Replicator.collect(player);
        return null;
    }

    private static int slotOf(ServerPlayer player, Item item) {
        for (int slot = 0; slot < player.getInventory().items.size(); slot++) {
            if (player.getInventory().items.get(slot).is(item)) {
                return slot;
            }
        }
        return -1;
    }

    /** The built-in chassis in a fixed order: the map's own order differs between runs. */
    private static List<ResourceKey<Chassis>> chassisKeys() {
        return BuiltinBodies.CHASSIS.keySet().stream().sorted(Comparator.comparing(key -> key.location().getPath())).toList();
    }

    /** Installs the crafted section into some chassis that has a socket for it. Returns an error text, or null. */
    private static String installSection(ServerPlayer player, Item item) {
        List<String> tried = new ArrayList<>();
        for (ResourceKey<Chassis> key : chassisKeys()) {
            BodyData body = Bodies.preset(key);
            Chassis chassis = BuiltinBodies.CHASSIS.get(key);
            // The best core, so the tier gate (tested elsewhere) doesn't stand in the way of finding a socket.
            for (BodyData.Mount mount : List.copyOf(body.modules().keySet())) {
                if (mount.kind() == ModuleKind.CORE) {
                    body = body.withModule(mount, new ItemStack(ModItems.CORE_MK4.get()));
                }
            }
            Bodies.store(player, body);
            BodyView view = Bodies.view(player);
            for (Socket socket : chassis.sockets()) {
                int slot = slotOf(player, item);
                if (slot < 0) {
                    return "the crafted item is gone from the inventory";
                }
                BodyRules.Check check = BodyRules.canInstallSection(view, socket.id(), player.getInventory().items.get(slot));
                if (check != BodyRules.Check.OK) {
                    tried.add(key.location().getPath() + "/" + socket.id() + "=" + check);
                    continue;
                }
                BodyRules.Check result = Bodies.installSection(player, socket.id(), slot);
                if (result != BodyRules.Check.OK) {
                    // E.g. a swap that hands back more parts than the inventory has room for: try the next place.
                    tried.add(key.location().getPath() + "/" + socket.id() + " install=" + result);
                    continue;
                }
                ItemStack installed = Bodies.data(player).section(socket.id());
                return installed.is(item) ? null : "install said OK but the section is not on the body";
            }
        }
        return "fits no socket of any chassis (" + String.join(", ", tried) + ")";
    }

    /**
     * Installs the crafted module on some mount of some chassis, as the body comes and then with the strongest core it takes: no body comes
     * with the core a tier 4 module asks for. Returns an error text, or null.
     */
    private static String installModule(ServerPlayer player, Item item) {
        List<String> tried = new ArrayList<>();
        for (ResourceKey<Chassis> key : chassisKeys()) {
            Bodies.store(player, Bodies.preset(key));
            String error = installModule(player, key, item, tried);
            if (NO_MOUNT.equals(error)) {
                Bodies.store(player, withStrongestCore(Bodies.view(player)));
                error = installModule(player, key, item, tried);
            }
            if (!NO_MOUNT.equals(error)) {
                return error;
            }
        }
        return "fits no mount of any chassis (" + tried.size() + " tried, e.g. " + tried.stream().limit(3).collect(Collectors.joining(", ")) + ")";
    }

    private static final String NO_MOUNT = "no mount takes it";

    /** The body with a Core Mk IV on each core mount whose own rules take one. */
    private static BodyData withStrongestCore(BodyView view) {
        BodyData body = view.data();
        ItemStack core = new ItemStack(ModItems.CORE_MK4.get());
        for (BodyData.Mount mount : view.mounts()) {
            if (mount.kind() == ModuleKind.CORE && BodyRules.canInstallModule(view, mount, core) == BodyRules.Check.OK) {
                body = body.withModule(mount, core.copy());
            }
        }
        return body;
    }

    /** Tries every mount of the body worn. Null when it went on, {@link #NO_MOUNT} when none takes it, or what went wrong. */
    private static String installModule(ServerPlayer player, ResourceKey<Chassis> key, Item item, List<String> tried) {
        BodyView view = Bodies.view(player);
        for (BodyData.Mount mount : view.mounts()) {
            int slot = slotOf(player, item);
            if (slot < 0) {
                return "the crafted item is gone from the inventory";
            }
            BodyRules.Check check = BodyRules.canInstallModule(view, mount, player.getInventory().items.get(slot));
            if (check != BodyRules.Check.OK) {
                tried.add(key.location().getPath() + "/" + mount.socket() + ":" + mount.kind() + mount.index() + "=" + check);
                continue;
            }
            BodyRules.Check result = Bodies.installModule(player, mount, slot);
            if (result != BodyRules.Check.OK) {
                tried.add(key.location().getPath() + "/" + mount.socket() + " install=" + result);
                continue;
            }
            return Bodies.data(player).module(mount).is(item) ? null : "install said OK but the module is not on the body";
        }
        return NO_MOUNT;
    }

    @GameTest(template = "empty", timeoutTicks = 400)
    public static void everySectionAndModuleCanBeMadeAndInstalled(GameTestHelper helper) {
        ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, 94_000.5, 80, 0.5);
        try {
            List<Item> parts = parts();
            helper.assertTrue(parts.size() > 60, "found only " + parts.size() + " parts; the component scan is broken");
            float capacity = biggestCapacity(player);
            Set<ResourceLocation> reachable = reachable(player.registryAccess(), everythingDone());
            List<String> problems = new ArrayList<>();
            for (Item item : parts) {
                String name = BuiltInRegistries.ITEM.getKey(item).getPath();
                Optional<RecipeHolder<ReplicatorRecipe>> recipe = recipeFor(player, item);
                if (NOT_MADE_YET.contains(name)) {
                    recipe.ifPresent(made -> problems.add(name + ": has a recipe, take it off NOT_MADE_YET"));
                    continue;
                }
                if (recipe.isEmpty()) {
                    problems.add(name + ": no Replicator recipe makes it");
                    continue;
                }
                ReplicatorRecipe replicator = recipe.get().value();
                Milestone milestone = Milestones.get(player.registryAccess(), replicator.milestone());
                if (milestone == null) {
                    problems.add(name + ": milestone " + replicator.milestone().location() + " does not exist");
                    continue;
                }
                // An old part's milestone is reached by nothing but a schematic from a wreck, so finding one is its way in.
                if (milestone.criterion() instanceof com.voidreclaimer.replicator.MilestoneCriteria.Taught) {
                    Replicator.grant(player, replicator.milestone());
                } else if (!reachable.contains(replicator.milestone().location())) {
                    problems.add(name + ": milestone " + replicator.milestone().location() + " can never be reached");
                    continue;
                }
                for (Map.Entry<ResourceLocation, Float> cost : replicator.cost().amounts().entrySet()) {
                    if (cost.getValue() > capacity) {
                        problems.add(name + ": costs " + cost.getValue() + " " + cost.getKey().getPath() + " but the biggest body stores " + capacity);
                    }
                }
                String error = craft(player, recipe.get());
                if (error == null && slotOf(player, item) < 0) {
                    error = "the finished job did not deliver it";
                }
                if (error == null) {
                    error = Parts.section(item.getDefaultInstance()) != null ? installSection(player, item) : installModule(player, item);
                }
                if (error != null) {
                    problems.add(name + ": " + error);
                }
            }
            helper.assertTrue(problems.isEmpty(), problems.size() + " of " + parts.size() + " parts are not obtainable:\n" + String.join("\n", problems));
            helper.succeed();
        } finally {
            TestPlayers.remove(player);
        }
    }
}
