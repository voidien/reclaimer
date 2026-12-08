package com.voidreclaimer.gametest.api;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.api.VoidReclaimerRegistries;
import com.voidreclaimer.api.component.ComponentKind;
import com.voidreclaimer.component.ComponentKinds;
import com.voidreclaimer.dust.DustData;
import com.voidreclaimer.dust.DustKinds;
import com.voidreclaimer.gametest.TestPlayers;
import com.voidreclaimer.registry.ModAttachments;
import com.voidreclaimer.replicator.Milestones;
import com.voidreclaimer.replicator.Replicator;
import com.voidreclaimer.replicator.ReplicatorLogic;
import com.voidreclaimer.replicator.ReplicatorRecipe;
import com.voidreclaimer.registry.ModMaterials;
import java.util.List;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Components (the owner's answers of 2026-11-05, `docs/design/plans.md`): the kinds, from data, and the item tags that say what counts. */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class ComponentGameTests {
    private static final ResourceLocation WIDGET = ResourceLocation.fromNamespaceAndPath("void_reclaimer_test", "widget");
    private static final ResourceLocation GHOST = ResourceLocation.fromNamespaceAndPath("void_reclaimer_test", "ghost");

    private ComponentGameTests() {}

    /** The shipped kinds load from the mod's data as written, each with the item the Fabricator makes for it. */
    @GameTest(template = "empty")
    public static void theShippedComponentKindsLoadWithTheirItems(GameTestHelper helper) {
        var access = helper.getLevel().registryAccess();
        var kinds = access.registryOrThrow(VoidReclaimerRegistries.COMPONENT_KIND);
        ComponentKinds.BUILTIN.forEach((id, kind) -> {
            ComponentKind loaded = kinds.get(id);
            helper.assertTrue(kind.equals(loaded), "the shipped kind " + id + " loaded as " + loaded + ", not " + kind);
            helper.assertTrue(BuiltInRegistries.ITEM.containsKey(kind.item()), "the item of " + id + " is not registered: " + kind.item());
        });
        helper.assertTrue(new ItemStack(ModMaterials.PLATE.get()).is(ComponentKinds.tag(ComponentKinds.PLATE)), "our plate is not in its own tag");
        helper.assertTrue(new ItemStack(ModMaterials.MOTOR.get()).is(ComponentKinds.tag(ComponentKinds.MOTOR)), "our motor is not in its own tag");
        helper.assertTrue(new ItemStack(ModMaterials.CIRCUIT.get()).is(ComponentKinds.tag(ComponentKinds.CIRCUIT)), "our circuit is not in its own tag");
        helper.assertTrue(new ItemStack(ModMaterials.POWER_CELL.get()).is(ComponentKinds.tag(ComponentKinds.POWER_CELL)), "our power cell is not in its own tag");
        helper.assertTrue(new ItemStack(ModMaterials.SUPERCONDUCTOR.get()).is(ComponentKinds.tag(ComponentKinds.SUPERCONDUCTOR)), "our superconductor is not in its own tag");
        helper.assertTrue(kinds.get(ComponentKinds.POWER_CELL).tier() == 2 && kinds.get(ComponentKinds.SUPERCONDUCTOR).tier() == 3, "the later kinds are not tiers 2 and 3");
        helper.succeed();
    }

    /** What stands in: an iron sheet is a plate, Crafts & Additions' motor a motor, TFMG's circuit board a circuit, and a block of stone nothing. */
    @GameTest(template = "empty")
    public static void itemsThatStandInCountAsTheKind(GameTestHelper helper) {
        var access = helper.getLevel().registryAccess();
        ItemStack ironSheet = new ItemStack(com.simibubi.create.AllItems.IRON_SHEET.get());
        helper.assertTrue(ComponentKinds.counts(ironSheet, ComponentKinds.PLATE), "an iron sheet is not a plate");
        helper.assertTrue(ComponentKinds.kindsOf(access, ironSheet).equals(List.of(ComponentKinds.PLATE)), "an iron sheet counts as " + ComponentKinds.kindsOf(access, ironSheet));
        helper.assertFalse(ComponentKinds.counts(ironSheet, ComponentKinds.MOTOR), "an iron sheet is a motor");
        for (var sheet : List.of(com.simibubi.create.AllItems.COPPER_SHEET, com.simibubi.create.AllItems.BRASS_SHEET, com.simibubi.create.AllItems.GOLDEN_SHEET)) {
            helper.assertTrue(ComponentKinds.counts(new ItemStack(sheet.get()), ComponentKinds.PLATE), sheet.getId() + " is not a plate");
        }
        helper.assertFalse(ComponentKinds.counts(new ItemStack(com.simibubi.create.AllItems.STURDY_SHEET.get()), ComponentKinds.PLATE), "a Sturdy Sheet is a plate");
        helper.assertTrue(ComponentKinds.counts(stack("createaddition:electric_motor"), ComponentKinds.MOTOR), "a Crafts & Additions motor is not a motor");
        helper.assertTrue(ComponentKinds.counts(stack("tfmg:circuit_board"), ComponentKinds.CIRCUIT), "a TFMG circuit board is not a circuit");
        helper.assertTrue(ComponentKinds.counts(stack("createaddition:capacitor"), ComponentKinds.POWER_CELL), "a Crafts & Additions capacitor is not a power cell");
        helper.assertTrue(ComponentKinds.counts(stack("tfmg:capacitor_item"), ComponentKinds.POWER_CELL), "a TFMG capacitor is not a power cell");
        helper.assertTrue(ComponentKinds.kindsOf(access, new ItemStack(ModMaterials.SUPERCONDUCTOR.get())).equals(List.of(ComponentKinds.SUPERCONDUCTOR)),
                "a superconductor counts as " + ComponentKinds.kindsOf(access, new ItemStack(ModMaterials.SUPERCONDUCTOR.get())));
        helper.assertTrue(ComponentKinds.kindsOf(access, new ItemStack(Items.STONE)).isEmpty(), "stone counts as a component");
        helper.assertTrue(ComponentKinds.kindsOf(access, ItemStack.EMPTY).isEmpty(), "nothing counts as a component");
        helper.succeed();
    }

    /** TFMG's steel, aluminium, cast iron, lead and nickel plates count as a Plate (the owner, 2026-12-07, IDEA-006: a second route),
     * so the Fabricator takes a steel plate where its Motor asks for a Plate; nothing of TFMG's is needed for a Plate of our own. */
    @GameTest(template = "empty")
    public static void tfmgPlatesCountAsAPlateInTheFabricator(GameTestHelper helper) {
        if (!net.neoforged.fml.ModList.get().isLoaded("tfmg")) {
            helper.fail("TFMG is a required mod and is not loaded");
        }
        for (String plate : List.of("tfmg:heavy_plate", "tfmg:aluminum_sheet", "tfmg:cast_iron_sheet", "tfmg:lead_sheet", "tfmg:nickel_sheet")) {
            helper.assertTrue(ComponentKinds.counts(stack(plate), ComponentKinds.PLATE), plate + " is not a plate");
        }
        var holder = helper.getLevel().getServer().getRecipeManager().byKey(VoidReclaimer.id("fabricator/motor")).orElse(null);
        helper.assertTrue(holder != null && holder.value() instanceof com.voidreclaimer.fabricator.FabricatingRecipe, "no Fabricator recipe fabricator/motor");
        var recipe = (com.voidreclaimer.fabricator.FabricatingRecipe) holder.value();
        helper.assertTrue(recipe.inputs().stream().anyMatch(input -> input.ingredient().test(stack("tfmg:heavy_plate"))),
                "the Fabricator's Motor does not take a TFMG steel plate for its Plate");
        helper.assertTrue(recipe.inputs().stream().anyMatch(input -> input.ingredient().test(new ItemStack(ModMaterials.PLATE.get()))),
                "the Fabricator's Motor no longer takes our own Plate");
        helper.succeed();
    }

    /** A pack's kind loads beside the shipped ones, sorts by its order, and what its tag holds counts: no code involved. */
    @GameTest(template = "empty")
    public static void aDatapackKindWidensWithItsTag(GameTestHelper helper) {
        var access = helper.getLevel().registryAccess();
        ComponentKind widget = ComponentKinds.get(access, WIDGET);
        helper.assertTrue(widget != null && widget.tier() == 3 && widget.order() == 200 && widget.item().equals(ResourceLocation.withDefaultNamespace("flint")),
                "the test pack's kind loaded as " + widget);
        helper.assertTrue(ComponentKinds.counts(new ItemStack(Items.STICK), WIDGET), "a stick is not a widget");
        helper.assertTrue(ComponentKinds.kindsOf(access, new ItemStack(Items.FLINT)).equals(List.of(WIDGET)), "flint counts as " + ComponentKinds.kindsOf(access, new ItemStack(Items.FLINT)));
        List<ResourceLocation> order = ComponentKinds.all(access).stream().map(ComponentKinds.Entry::id).toList();
        helper.assertTrue(order.indexOf(ComponentKinds.CIRCUIT) < order.indexOf(WIDGET), "the kinds are not in their order: " + order);
        helper.assertTrue(ComponentKinds.name(access, WIDGET).getString().contains("widget"), "a kind with no name is called " + ComponentKinds.name(access, WIDGET).getString());
        helper.succeed();
    }

    /** A kind whose item's mod is gone still loads, as every id in the mod's data does (rule 9), and an id that is no kind has a name. */
    @GameTest(template = "empty")
    public static void aKindWhoseItemIsGoneStillLoads(GameTestHelper helper) {
        var access = helper.getLevel().registryAccess();
        ComponentKind ghost = ComponentKinds.get(access, GHOST);
        helper.assertTrue(ghost != null && ghost.item().equals(ResourceLocation.fromNamespaceAndPath("gone_mod", "ghost_part")), "the ghost kind loaded as " + ghost);
        helper.assertTrue(ComponentKinds.get(access, ResourceLocation.fromNamespaceAndPath("gone_mod", "nothing")) == null, "an unknown kind was found");
        helper.assertTrue(ComponentKinds.name(access, ResourceLocation.fromNamespaceAndPath("gone_mod", "nothing")).getString().equals("gone_mod:nothing"), "an unknown kind has no plain name");
        helper.succeed();
    }

    /**
     * The reprice (step 4a, `docs/design/machines-and-materials.md`, "Components"): the Mech Torso takes a motor, a circuit and two plates
     * on top of 24 / 20 / 10 / 20 dust. A stand-in pays a kind, a plate short refuses it with nothing taken, and a Sturdy Sheet is no plate.
     * The Mech Core Kit, which holds the torso, takes the same components.
     */
    @GameTest(template = "empty")
    public static void aRepricedRecipeTakesItsComponentsAndPaysTheRestInDust(GameTestHelper helper) {
        var recipes = helper.getLevel().getServer().getRecipeManager();
        var torsoId = VoidReclaimer.id("replicator/mech_torso");
        var kitId = VoidReclaimer.id("replicator/mech_core_kit");
        var torso = (ReplicatorRecipe) recipes.byKey(torsoId).orElseThrow().value();
        var kit = (ReplicatorRecipe) recipes.byKey(kitId).orElseThrow().value();
        helper.assertTrue(torso.cost().get(DustKinds.METALLIC) == 24f && torso.cost().get(DustKinds.SILICATE) == 20f
                && torso.cost().get(DustKinds.ICE) == 10f && torso.cost().get(DustKinds.CARBON) == 20f, "the torso's dust is " + torso.cost());
        helper.assertTrue(kit.cost().get(DustKinds.METALLIC) == 32f && kit.cost().get(DustKinds.SILICATE) == 26f, "the kit's dust is " + kit.cost());

        ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, 0.5, 80, 0.5);
        player.getInventory().clearContent();
        Replicator.store(player, Replicator.data(player).withUnlocked(Milestones.EXPANSION));
        player.setData(ModAttachments.DUST, DustData.of(24, 20, 10, 20));
        helper.assertTrue(Replicator.queue(player, torsoId) == ReplicatorLogic.QueueResult.NOT_ENOUGH_DUST, "a torso with no components: the dust-only price is the one in reach, and short");

        ItemStack motor = stack("createaddition:electric_motor");
        player.getInventory().add(motor.copy());
        player.getInventory().add(new ItemStack(ModMaterials.CIRCUIT.get()));
        player.getInventory().add(new ItemStack(com.simibubi.create.AllItems.IRON_SHEET.get()));
        helper.assertTrue(Replicator.queue(player, torsoId) == ReplicatorLogic.QueueResult.NOT_ENOUGH_ITEMS, "a torso with a plate short");
        helper.assertTrue(player.getInventory().countItem(motor.getItem()) == 1 && player.getInventory().countItem(ModMaterials.CIRCUIT.get()) == 1
                && player.getInventory().countItem(com.simibubi.create.AllItems.IRON_SHEET.get()) == 1, "a refused torso took components");
        helper.assertTrue(player.getData(ModAttachments.DUST).get(DustKinds.METALLIC) == 24f, "a refused torso took dust");

        player.getInventory().add(new ItemStack(com.simibubi.create.AllItems.STURDY_SHEET.get()));
        helper.assertTrue(Replicator.queue(player, torsoId) == ReplicatorLogic.QueueResult.NOT_ENOUGH_ITEMS, "a Sturdy Sheet paid a plate");
        removeAll(player, com.simibubi.create.AllItems.STURDY_SHEET.get());

        player.getInventory().add(new ItemStack(ModMaterials.PLATE.get()));
        helper.assertTrue(Replicator.queue(player, torsoId) == ReplicatorLogic.QueueResult.QUEUED, "a torso with a stand-in motor, an iron sheet and our own plate");
        helper.assertTrue(player.getInventory().isEmpty(), "the torso left components in the inventory");
        helper.assertTrue(player.getData(ModAttachments.DUST).total() == 0f, "the torso left dust: " + player.getData(ModAttachments.DUST));

        player.getInventory().clearContent();
        player.setData(ModAttachments.DUST, DustData.of(32, 26, 12, 24));
        helper.assertTrue(Replicator.queue(player, kitId) == ReplicatorLogic.QueueResult.NOT_ENOUGH_DUST, "a kit with no components: the dust-only price is the one in reach, and short");
        player.getInventory().add(new ItemStack(ModMaterials.MOTOR.get()));
        player.getInventory().add(new ItemStack(ModMaterials.CIRCUIT.get()));
        player.getInventory().add(new ItemStack(ModMaterials.PLATE.get()));
        helper.assertTrue(Replicator.queue(player, kitId) == ReplicatorLogic.QueueResult.NOT_ENOUGH_ITEMS, "a kit with a plate short");
        player.getInventory().add(new ItemStack(ModMaterials.PLATE.get()));
        helper.assertTrue(Replicator.queue(player, kitId) == ReplicatorLogic.QueueResult.QUEUED, "a kit with its components");
        TestPlayers.remove(player);
        helper.succeed();
    }

    /**
     * The Starship's parts take the later kinds (step 4b): the Ion Drive a motor and a superconductor on top of 36 / 24 / 30 / 30 dust, Core Mk III a
     * superconductor, a circuit and 2 plates on top of 66 / 38 / 30 / 40. A power cell is no superconductor, and a plate short refuses the core.
     */
    @GameTest(template = "empty")
    public static void theStarshipsPartsTakeSuperconductorsAndPayTheRestInDust(GameTestHelper helper) {
        var recipes = helper.getLevel().getServer().getRecipeManager();
        var driveId = VoidReclaimer.id("replicator/ion_drive");
        var coreId = VoidReclaimer.id("replicator/core_mk3");
        var drive = (ReplicatorRecipe) recipes.byKey(driveId).orElseThrow().value();
        var core = (ReplicatorRecipe) recipes.byKey(coreId).orElseThrow().value();
        helper.assertTrue(drive.cost().get(DustKinds.METALLIC) == 36f && drive.cost().get(DustKinds.SILICATE) == 24f
                && drive.cost().get(DustKinds.ICE) == 30f && drive.cost().get(DustKinds.CARBON) == 30f, "the drive's dust is " + drive.cost());
        helper.assertTrue(core.cost().get(DustKinds.METALLIC) == 66f && core.cost().get(DustKinds.SILICATE) == 38f
                && core.cost().get(DustKinds.ICE) == 30f && core.cost().get(DustKinds.CARBON) == 40f, "the core's dust is " + core.cost());

        ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, 0.5, 80, 0.5);
        player.getInventory().clearContent();
        player.setData(ModAttachments.DUST, DustData.of(36, 24, 30, 30));
        Replicator.store(player, Replicator.data(player).withUnlocked(Milestones.EXPANSION));
        player.getInventory().add(new ItemStack(ModMaterials.MOTOR.get()));
        player.getInventory().add(new ItemStack(ModMaterials.SUPERCONDUCTOR.get()));
        helper.assertTrue(Replicator.queue(player, driveId) == ReplicatorLogic.QueueResult.LOCKED, "a superconductor opened the drive before the Starship");
        Replicator.store(player, Replicator.data(player).withUnlocked(Milestones.STARSHIP));
        removeAll(player, ModMaterials.SUPERCONDUCTOR.get());
        player.getInventory().add(new ItemStack(ModMaterials.POWER_CELL.get()));
        helper.assertTrue(Replicator.queue(player, driveId) == ReplicatorLogic.QueueResult.NOT_ENOUGH_ITEMS, "a power cell paid a superconductor");
        helper.assertTrue(player.getInventory().countItem(ModMaterials.MOTOR.get()) == 1 && player.getData(ModAttachments.DUST).total() == 120f,
                "a refused drive took something: " + player.getData(ModAttachments.DUST));
        player.getInventory().add(new ItemStack(ModMaterials.SUPERCONDUCTOR.get()));
        helper.assertTrue(Replicator.queue(player, driveId) == ReplicatorLogic.QueueResult.QUEUED, "a drive with its motor and superconductor");
        helper.assertTrue(player.getInventory().countItem(ModMaterials.POWER_CELL.get()) == 1 && player.getInventory().countItem(ModMaterials.MOTOR.get()) == 0
                && player.getInventory().countItem(ModMaterials.SUPERCONDUCTOR.get()) == 0, "the drive took the wrong components");

        player.getInventory().clearContent();
        player.setData(ModAttachments.DUST, DustData.of(66, 38, 30, 40));
        player.getInventory().add(new ItemStack(ModMaterials.SUPERCONDUCTOR.get()));
        player.getInventory().add(new ItemStack(ModMaterials.CIRCUIT.get()));
        player.getInventory().add(new ItemStack(ModMaterials.PLATE.get()));
        helper.assertTrue(Replicator.queue(player, coreId) == ReplicatorLogic.QueueResult.NOT_ENOUGH_ITEMS, "a core with a plate short");
        player.getInventory().add(new ItemStack(ModMaterials.PLATE.get()));
        helper.assertTrue(Replicator.queue(player, coreId) == ReplicatorLogic.QueueResult.QUEUED, "a core with its components");
        helper.assertTrue(player.getInventory().isEmpty(), "the core left components in the inventory");
        TestPlayers.remove(player);
        helper.succeed();
    }

    /** What {@code rolls} rolls of a locker table give, by item, with fixed seeds so a run never differs from the last. */
    private static java.util.Map<net.minecraft.world.item.Item, Integer> roll(net.minecraft.server.level.ServerLevel level,
            net.minecraft.resources.ResourceKey<net.minecraft.world.level.storage.loot.LootTable> table, int rolls) {
        var params = new net.minecraft.world.level.storage.loot.LootParams.Builder(level)
                .withParameter(net.minecraft.world.level.storage.loot.parameters.LootContextParams.ORIGIN, net.minecraft.world.phys.Vec3.ZERO)
                .create(net.minecraft.world.level.storage.loot.parameters.LootContextParamSets.CHEST);
        var loot = level.getServer().reloadableRegistries().getLootTable(table);
        java.util.Map<net.minecraft.world.item.Item, Integer> given = new java.util.HashMap<>();
        for (int seed = 0; seed < rolls; seed++) {
            for (ItemStack stack : loot.getRandomItems(params, seed)) {
                given.merge(stack.getItem(), stack.getCount(), Integer::sum);
            }
        }
        return given;
    }

    /**
     * Wrecks hold components by their size (step 5): rolled 300 times with fixed seeds, a small wreck's lockers give plates, motors and
     * circuits and nothing later, a medium one adds power cells, and a large or huge one superconductors. The scrap and ingots are still there.
     */
    @GameTest(template = "empty")
    public static void wrecksHoldComponentsByTheirSize(GameTestHelper helper) {
        var level = helper.getLevel();
        var small = roll(level, com.voidreclaimer.relic.BuiltinRelics.SMALL_LOOT, 300);
        var medium = roll(level, com.voidreclaimer.relic.BuiltinRelics.MEDIUM_LOOT, 300);
        var large = roll(level, com.voidreclaimer.relic.BuiltinRelics.LARGE_LOOT, 300);
        var huge = roll(level, com.voidreclaimer.relic.BuiltinRelics.HUGE_LOOT, 300);
        var plate = ModMaterials.PLATE.get();
        var motor = ModMaterials.MOTOR.get();
        var circuit = ModMaterials.CIRCUIT.get();
        var cell = ModMaterials.POWER_CELL.get();
        var superconductor = ModMaterials.SUPERCONDUCTOR.get();
        helper.assertTrue(small.getOrDefault(plate, 0) > 0 && small.getOrDefault(motor, 0) > 0 && small.getOrDefault(circuit, 0) > 0,
                "a small wreck gave no plate, motor or circuit: " + small);
        helper.assertTrue(small.getOrDefault(cell, 0) == 0 && small.getOrDefault(superconductor, 0) == 0, "a small wreck gave a late component: " + small);
        helper.assertTrue(small.getOrDefault(com.voidreclaimer.registry.ModItems.RELIC_SCRAP.get(), 0) > 0 && small.getOrDefault(Items.IRON_INGOT, 0) > 0,
                "a small wreck lost its scrap and ingots: " + small);
        helper.assertTrue(medium.getOrDefault(cell, 0) > 0, "a medium wreck gave no power cell: " + medium);
        helper.assertTrue(medium.getOrDefault(superconductor, 0) == 0, "a medium wreck gave a superconductor: " + medium);
        helper.assertTrue(large.getOrDefault(superconductor, 0) > 0, "a large wreck gave no superconductor: " + large);
        helper.assertTrue(huge.getOrDefault(superconductor, 0) > 0 && huge.getOrDefault(cell, 0) > 0 && huge.getOrDefault(plate, 0) > medium.getOrDefault(plate, 0),
                "a huge wreck gave too little: " + huge);
        helper.succeed();
    }

    /**
     * The Starship's blocks take their components (step 4c): the Relay two circuits and a power cell on top of 34 / 21 / 30 / 50 dust, and the
     * Helm, whose recipe also names the player's keys, two circuits on top of 32 / 14 / 20 / 50. A circuit short refuses either, with nothing taken.
     */
    @GameTest(template = "empty")
    public static void theStarshipsBlocksTakeTheirComponentsAndPayTheRestInDust(GameTestHelper helper) {
        var recipes = helper.getLevel().getServer().getRecipeManager();
        var relayId = VoidReclaimer.id("replicator/relay");
        var helmId = VoidReclaimer.id("replicator/helm");
        var relay = (ReplicatorRecipe) recipes.byKey(relayId).orElseThrow().value();
        var helm = (ReplicatorRecipe) recipes.byKey(helmId).orElseThrow().value();
        helper.assertTrue(relay.cost().get(DustKinds.METALLIC) == 34f && relay.cost().get(DustKinds.SILICATE) == 21f
                && relay.cost().get(DustKinds.ICE) == 30f && relay.cost().get(DustKinds.CARBON) == 50f, "the relay's dust is " + relay.cost());
        helper.assertTrue(helm.cost().get(DustKinds.METALLIC) == 32f && helm.cost().get(DustKinds.SILICATE) == 14f
                && helm.cost().get(DustKinds.ICE) == 20f && helm.cost().get(DustKinds.CARBON) == 50f, "the helm's dust is " + helm.cost());
        helper.assertTrue(helm.description().isPresent(), "the helm lost its description of keys");

        ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, 0.5, 80, 0.5);
        player.getInventory().clearContent();
        Replicator.store(player, Replicator.data(player).withUnlocked(Milestones.STARSHIP));
        player.setData(ModAttachments.DUST, DustData.of(34, 21, 30, 50));
        player.getInventory().add(new ItemStack(ModMaterials.CIRCUIT.get()));
        player.getInventory().add(new ItemStack(ModMaterials.POWER_CELL.get()));
        helper.assertTrue(Replicator.queue(player, relayId) == ReplicatorLogic.QueueResult.NOT_ENOUGH_ITEMS, "a relay with a circuit short");
        helper.assertTrue(player.getInventory().countItem(ModMaterials.CIRCUIT.get()) == 1 && player.getInventory().countItem(ModMaterials.POWER_CELL.get()) == 1
                && player.getData(ModAttachments.DUST).total() == 135f, "a refused relay took something: " + player.getData(ModAttachments.DUST));
        player.getInventory().add(new ItemStack(ModMaterials.CIRCUIT.get()));
        helper.assertTrue(Replicator.queue(player, relayId) == ReplicatorLogic.QueueResult.QUEUED, "a relay with its components");
        helper.assertTrue(player.getInventory().isEmpty(), "the relay left components in the inventory");

        player.setData(ModAttachments.DUST, DustData.of(32, 14, 20, 50));
        player.getInventory().add(new ItemStack(ModMaterials.CIRCUIT.get()));
        helper.assertTrue(Replicator.queue(player, helmId) == ReplicatorLogic.QueueResult.NOT_ENOUGH_ITEMS, "a helm with a circuit short");
        player.getInventory().add(new ItemStack(ModMaterials.CIRCUIT.get()));
        helper.assertTrue(Replicator.queue(player, helmId) == ReplicatorLogic.QueueResult.QUEUED, "a helm with its circuits");
        TestPlayers.remove(player);
        helper.succeed();
    }

    /**
     * The Mag Clamp is made at the Starship (it reached main with no recipe, so nothing could make it): two motors and a circuit on top of
     * 40 / 28 / 20 / 60 dust, with 60 / 40 / 20 / 60 as the second price for a body that holds none of them. A motor short refuses it with
     * nothing taken.
     */
    @GameTest(template = "empty")
    public static void theMagClampIsMadeAtTheStarshipFromMotorsACircuitAndDust(GameTestHelper helper) {
        var recipes = helper.getLevel().getServer().getRecipeManager();
        var id = VoidReclaimer.id("replicator/mag_clamp");
        var recipe = (ReplicatorRecipe) recipes.byKey(id).orElseThrow(() -> new AssertionError("the Mag Clamp has no Replicator recipe")).value();
        helper.assertTrue(recipe.results().size() == 1 && recipe.results().get(0).is(com.voidreclaimer.registry.ModItems.MAG_CLAMP.get()),
                "the recipe makes " + recipe.results());
        helper.assertTrue(recipe.milestone().equals(Milestones.STARSHIP), "the Mag Clamp opens at " + recipe.milestone());
        helper.assertTrue(recipe.category().equals(com.voidreclaimer.replicator.ReplicatorCategories.BLOCKS), "the Mag Clamp is filed under " + recipe.category());
        helper.assertTrue(recipe.cost().get(DustKinds.METALLIC) == 40f && recipe.cost().get(DustKinds.SILICATE) == 28f
                && recipe.cost().get(DustKinds.ICE) == 20f && recipe.cost().get(DustKinds.CARBON) == 60f, "the Mag Clamp's dust is " + recipe.cost());
        helper.assertTrue(recipe.inputs().stream().mapToInt(net.neoforged.neoforge.common.crafting.SizedIngredient::count).sum() == 3,
                "the Mag Clamp takes " + recipe.inputs());
        var dustOnly = recipe.dustOnly().orElseThrow(() -> new AssertionError("the Mag Clamp has no dust-only price"));
        helper.assertTrue(dustOnly.get(DustKinds.METALLIC) == 60f && dustOnly.get(DustKinds.SILICATE) == 40f
                && dustOnly.get(DustKinds.ICE) == 20f && dustOnly.get(DustKinds.CARBON) == 60f, "the Mag Clamp's dust alone is " + dustOnly);

        ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, 0.5, 80, 0.5);
        player.getInventory().clearContent();
        Replicator.store(player, Replicator.data(player).withUnlocked(Milestones.STARSHIP));
        player.setData(ModAttachments.DUST, DustData.of(40, 28, 20, 60));
        player.getInventory().add(new ItemStack(ModMaterials.MOTOR.get()));
        player.getInventory().add(new ItemStack(ModMaterials.CIRCUIT.get()));
        helper.assertTrue(Replicator.queue(player, id) == ReplicatorLogic.QueueResult.NOT_ENOUGH_ITEMS, "a Mag Clamp with a motor short");
        helper.assertTrue(player.getInventory().countItem(ModMaterials.MOTOR.get()) == 1 && player.getInventory().countItem(ModMaterials.CIRCUIT.get()) == 1
                && player.getData(ModAttachments.DUST).total() == 148f, "a refused Mag Clamp took something: " + player.getData(ModAttachments.DUST));
        player.getInventory().add(new ItemStack(ModMaterials.MOTOR.get()));
        helper.assertTrue(Replicator.queue(player, id) == ReplicatorLogic.QueueResult.QUEUED, "a Mag Clamp with its components");
        helper.assertTrue(player.getInventory().isEmpty(), "the Mag Clamp left components in the inventory");

        player.setData(ModAttachments.DUST, DustData.of(60, 40, 20, 60));
        helper.assertTrue(Replicator.queue(player, id) == ReplicatorLogic.QueueResult.QUEUED, "a Mag Clamp for dust alone, with no components held");
        TestPlayers.remove(player);
        helper.succeed();
    }

    /**
     * The Ship's sections and Core Kit take their components (step 4d): the keel 8 plates and a power cell on top of 86 / 82 / 60 / 70 dust, and
     * the kit (keel, bridge and bow in one job) 10 plates, a power cell and 3 circuits on top of 100 / 82 / 74 / 92. A plate short refuses the kit
     * with nothing taken, and a power cell is no plate.
     */
    @GameTest(template = "empty")
    public static void theShipsSectionsAndKitTakeTheirComponentsAndPayTheRestInDust(GameTestHelper helper) {
        var recipes = helper.getLevel().getServer().getRecipeManager();
        var keel = (ReplicatorRecipe) recipes.byKey(VoidReclaimer.id("replicator/ship_keel")).orElseThrow().value();
        var kitId = VoidReclaimer.id("replicator/ship_core_kit");
        var kit = (ReplicatorRecipe) recipes.byKey(kitId).orElseThrow().value();
        helper.assertTrue(keel.cost().get(DustKinds.METALLIC) == 86f && keel.cost().get(DustKinds.SILICATE) == 82f
                && keel.cost().get(DustKinds.ICE) == 60f && keel.cost().get(DustKinds.CARBON) == 70f, "the keel's dust is " + keel.cost());
        helper.assertTrue(kit.cost().get(DustKinds.METALLIC) == 100f && kit.cost().get(DustKinds.SILICATE) == 82f
                && kit.cost().get(DustKinds.ICE) == 74f && kit.cost().get(DustKinds.CARBON) == 92f, "the kit's dust is " + kit.cost());

        ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, 0.5, 80, 0.5);
        player.getInventory().clearContent();
        Replicator.store(player, Replicator.data(player).withUnlocked(Milestones.STARSHIP));
        player.setData(ModAttachments.DUST, DustData.of(100, 82, 74, 92));
        player.getInventory().add(new ItemStack(ModMaterials.PLATE.get(), 9));
        player.getInventory().add(new ItemStack(ModMaterials.POWER_CELL.get(), 2));
        player.getInventory().add(new ItemStack(ModMaterials.CIRCUIT.get(), 3));
        helper.assertTrue(Replicator.queue(player, kitId) == ReplicatorLogic.QueueResult.NOT_ENOUGH_ITEMS, "a kit with a plate short (a spare power cell is no plate)");
        helper.assertTrue(player.getInventory().countItem(ModMaterials.PLATE.get()) == 9 && player.getInventory().countItem(ModMaterials.POWER_CELL.get()) == 2
                && player.getInventory().countItem(ModMaterials.CIRCUIT.get()) == 3 && player.getData(ModAttachments.DUST).total() == 348f,
                "a refused kit took something: " + player.getData(ModAttachments.DUST));
        player.getInventory().add(new ItemStack(ModMaterials.PLATE.get()));
        helper.assertTrue(Replicator.queue(player, kitId) == ReplicatorLogic.QueueResult.QUEUED, "a kit with its components");
        helper.assertTrue(player.getInventory().countItem(ModMaterials.PLATE.get()) == 0 && player.getInventory().countItem(ModMaterials.POWER_CELL.get()) == 1
                && player.getInventory().countItem(ModMaterials.CIRCUIT.get()) == 0, "the kit took the wrong components");
        TestPlayers.remove(player);
        helper.succeed();
    }

    /**
     * The Shuttle's sections and Core Kit take their components (step 4d, second half): the hull 6 plates and a power cell on top of 70 / 67 / 50 / 55
     * dust, and the kit (hull, windshield and nose in one job) 10 plates, a power cell and 2 circuits on top of 84 / 74 / 64 / 75. A circuit short
     * refuses the kit with nothing taken, and a plate is no circuit.
     */
    @GameTest(template = "empty")
    public static void theShuttlesSectionsAndKitTakeTheirComponentsAndPayTheRestInDust(GameTestHelper helper) {
        var recipes = helper.getLevel().getServer().getRecipeManager();
        var hull = (ReplicatorRecipe) recipes.byKey(VoidReclaimer.id("replicator/shuttle_hull")).orElseThrow().value();
        var kitId = VoidReclaimer.id("replicator/shuttle_core_kit");
        var kit = (ReplicatorRecipe) recipes.byKey(kitId).orElseThrow().value();
        helper.assertTrue(hull.cost().get(DustKinds.METALLIC) == 70f && hull.cost().get(DustKinds.SILICATE) == 67f
                && hull.cost().get(DustKinds.ICE) == 50f && hull.cost().get(DustKinds.CARBON) == 55f, "the hull's dust is " + hull.cost());
        helper.assertTrue(kit.cost().get(DustKinds.METALLIC) == 84f && kit.cost().get(DustKinds.SILICATE) == 74f
                && kit.cost().get(DustKinds.ICE) == 64f && kit.cost().get(DustKinds.CARBON) == 75f, "the kit's dust is " + kit.cost());

        ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, 0.5, 80, 0.5);
        player.getInventory().clearContent();
        Replicator.store(player, Replicator.data(player).withUnlocked(Milestones.STARSHIP));
        player.setData(ModAttachments.DUST, DustData.of(84, 74, 64, 75));
        player.getInventory().add(new ItemStack(ModMaterials.PLATE.get(), 12));
        player.getInventory().add(new ItemStack(ModMaterials.POWER_CELL.get(), 2));
        player.getInventory().add(new ItemStack(ModMaterials.CIRCUIT.get(), 1));
        helper.assertTrue(Replicator.queue(player, kitId) == ReplicatorLogic.QueueResult.NOT_ENOUGH_ITEMS, "a kit with a circuit short (spare plates are no circuit)");
        helper.assertTrue(player.getInventory().countItem(ModMaterials.PLATE.get()) == 12 && player.getInventory().countItem(ModMaterials.POWER_CELL.get()) == 2
                && player.getInventory().countItem(ModMaterials.CIRCUIT.get()) == 1 && player.getData(ModAttachments.DUST).total() == 297f,
                "a refused kit took something: " + player.getData(ModAttachments.DUST));
        player.getInventory().add(new ItemStack(ModMaterials.CIRCUIT.get()));
        helper.assertTrue(Replicator.queue(player, kitId) == ReplicatorLogic.QueueResult.QUEUED, "a kit with its components");
        helper.assertTrue(player.getInventory().countItem(ModMaterials.PLATE.get()) == 2 && player.getInventory().countItem(ModMaterials.POWER_CELL.get()) == 1
                && player.getInventory().countItem(ModMaterials.CIRCUIT.get()) == 0, "the kit took the wrong components");
        TestPlayers.remove(player);
        helper.succeed();
    }

    /**
     * The machines take their components (step 4e): the Launch Controller 2 circuits and a power cell on top of 64 / 41 / 20 / 60 dust (a circuit
     * short refuses it with nothing taken), and the Fabricator's Solar Tracker Mk II a motor and a circuit after its tracker, sail and alloy.
     */
    @GameTest(template = "empty")
    public static void theMachinesTakeTheirComponentsAndPayTheRestInDust(GameTestHelper helper) {
        var recipes = helper.getLevel().getServer().getRecipeManager();
        var controllerId = VoidReclaimer.id("replicator/launch_controller");
        var controller = (ReplicatorRecipe) recipes.byKey(controllerId).orElseThrow().value();
        helper.assertTrue(controller.cost().get(DustKinds.METALLIC) == 64f && controller.cost().get(DustKinds.SILICATE) == 41f
                && controller.cost().get(DustKinds.ICE) == 20f && controller.cost().get(DustKinds.CARBON) == 60f, "the controller's dust is " + controller.cost());

        var tracker = (com.voidreclaimer.fabricator.FabricatingRecipe) recipes.byKey(VoidReclaimer.id("fabricator/solar_tracker_mk2")).orElseThrow().value();
        helper.assertTrue(tracker.inputs().size() >= 5, "the Mk II tracker takes its items, then a motor and a circuit: " + tracker.inputs());
        helper.assertTrue(tracker.inputs().stream().anyMatch(in -> in.test(new ItemStack(ModMaterials.MOTOR.get())))
                && tracker.inputs().stream().anyMatch(in -> in.test(new ItemStack(ModMaterials.CIRCUIT.get()))), "the Mk II tracker takes a motor and a circuit");
        helper.assertTrue(tracker.cost().get(DustKinds.METALLIC) == 28f && tracker.cost().get(DustKinds.SILICATE) == 50f
                && tracker.cost().get(DustKinds.ICE) == 0f && tracker.cost().get(DustKinds.CARBON) == 20f, "the Mk II tracker's dust is " + tracker.cost());

        ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, 0.5, 80, 0.5);
        player.getInventory().clearContent();
        Replicator.store(player, Replicator.data(player).withUnlocked(Milestones.STARSHIP));
        player.setData(ModAttachments.DUST, DustData.of(64, 41, 20, 60));
        player.getInventory().add(new ItemStack(ModMaterials.POWER_CELL.get(), 1));
        player.getInventory().add(new ItemStack(ModMaterials.CIRCUIT.get(), 1));
        helper.assertTrue(Replicator.queue(player, controllerId) == ReplicatorLogic.QueueResult.NOT_ENOUGH_ITEMS, "a controller with a circuit short");
        helper.assertTrue(player.getInventory().countItem(ModMaterials.POWER_CELL.get()) == 1 && player.getInventory().countItem(ModMaterials.CIRCUIT.get()) == 1
                && player.getData(ModAttachments.DUST).total() == 185f, "a refused controller took something: " + player.getData(ModAttachments.DUST));
        player.getInventory().add(new ItemStack(ModMaterials.CIRCUIT.get()));
        helper.assertTrue(Replicator.queue(player, controllerId) == ReplicatorLogic.QueueResult.QUEUED, "a controller with its components");
        helper.assertTrue(player.getInventory().countItem(ModMaterials.POWER_CELL.get()) == 0 && player.getInventory().countItem(ModMaterials.CIRCUIT.get()) == 0,
                "the controller took the wrong components");
        TestPlayers.remove(player);
        helper.succeed();
    }

    /**
     * The Dyson tier 2 parts take their components (step 4f): the Railgun Catcher a motor, a power cell and 2 plates on top of 90 / 50 / 30 / 50
     * dust. Plates short refuse it with nothing taken.
     */
    @GameTest(template = "empty")
    public static void theDysonPartsTakeTheirComponentsAndPayTheRestInDust(GameTestHelper helper) {
        var recipes = helper.getLevel().getServer().getRecipeManager();
        var id = VoidReclaimer.id("replicator/railgun_catcher");
        var catcher = (ReplicatorRecipe) recipes.byKey(id).orElseThrow().value();
        helper.assertTrue(catcher.cost().get(DustKinds.METALLIC) == 90f && catcher.cost().get(DustKinds.SILICATE) == 50f
                && catcher.cost().get(DustKinds.ICE) == 30f && catcher.cost().get(DustKinds.CARBON) == 50f, "the catcher's dust is " + catcher.cost());
        var core = (ReplicatorRecipe) recipes.byKey(VoidReclaimer.id("replicator/solar_core_mk3")).orElseThrow().value();
        helper.assertTrue(core.cost().get(DustKinds.METALLIC) == 136f && core.cost().get(DustKinds.CARBON) == 80f, "the Mk III core's dust is " + core.cost());

        ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, 0.5, 80, 0.5);
        player.getInventory().clearContent();
        Replicator.store(player, Replicator.data(player).withUnlocked(Milestones.DYSON_TIER_2));
        player.setData(ModAttachments.DUST, DustData.of(90, 50, 30, 50));
        player.getInventory().add(new ItemStack(ModMaterials.MOTOR.get(), 1));
        player.getInventory().add(new ItemStack(ModMaterials.POWER_CELL.get(), 1));
        player.getInventory().add(new ItemStack(ModMaterials.PLATE.get(), 1));
        helper.assertTrue(Replicator.queue(player, id) == ReplicatorLogic.QueueResult.NOT_ENOUGH_ITEMS, "a catcher with a plate short");
        helper.assertTrue(player.getInventory().countItem(ModMaterials.MOTOR.get()) == 1 && player.getInventory().countItem(ModMaterials.PLATE.get()) == 1
                && player.getData(ModAttachments.DUST).total() == 220f, "a refused catcher took something: " + player.getData(ModAttachments.DUST));
        player.getInventory().add(new ItemStack(ModMaterials.PLATE.get(), 1));
        helper.assertTrue(Replicator.queue(player, id) == ReplicatorLogic.QueueResult.QUEUED, "a catcher with its components");
        helper.assertTrue(player.getInventory().countItem(ModMaterials.MOTOR.get()) == 0 && player.getInventory().countItem(ModMaterials.POWER_CELL.get()) == 0
                && player.getInventory().countItem(ModMaterials.PLATE.get()) == 0, "the catcher took the wrong components");
        TestPlayers.remove(player);
        helper.succeed();
    }

    /**
     * One row with two prices (the owner's answer of 2026-11-15; the test pack's {@code replicator/two_prices}: 2 iron and 10 Metallic, or 30
     * Metallic alone). The Replicator pays the cheaper price the body can pay and takes items only at the price that takes them; a blueprint's
     * call never takes items; a recipe without {@code dust_only} keeps its one price ({@code items_too}).
     */
    @GameTest(template = "empty")
    public static void aRecipeWithTwoPricesIsPaidAtTheCheaperOneTheBodyCanPay(GameTestHelper helper) {
        var two = ResourceLocation.fromNamespaceAndPath("void_reclaimer_test", "replicator/two_prices");
        var one = ResourceLocation.fromNamespaceAndPath("void_reclaimer_test", "replicator/items_too");
        var recipes = helper.getLevel().getServer().getRecipeManager();
        var recipe = (ReplicatorRecipe) recipes.byKey(two).orElseThrow().value();
        helper.assertTrue(recipe.dustOnly().isPresent() && recipe.dustOnly().get().get(DustKinds.METALLIC) == 30f && recipe.cost().get(DustKinds.METALLIC) == 10f,
                "the test recipe's prices: " + recipe.cost() + " or " + recipe.dustOnly());
        helper.assertTrue(((ReplicatorRecipe) recipes.byKey(one).orElseThrow().value()).dustOnly().isEmpty(), "a recipe that does not opt in has one price");

        ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, 0.5, 80, 0.5);
        player.getInventory().clearContent();
        Replicator.store(player, Replicator.data(player).withUnlocked(Milestones.AWAKENING));

        // No iron: the dust alone, 30. Short of that, it is dust that is short, not iron the body never meant to use.
        player.setData(ModAttachments.DUST, DustData.of(29, 0, 0, 0));
        helper.assertTrue(Replicator.queue(player, two) == ReplicatorLogic.QueueResult.NOT_ENOUGH_DUST, "29 Metallic and no iron");
        player.setData(ModAttachments.DUST, DustData.of(30, 0, 0, 0));
        helper.assertTrue(Replicator.queue(player, two) == ReplicatorLogic.QueueResult.QUEUED, "30 Metallic and no iron");
        helper.assertTrue(player.getData(ModAttachments.DUST).total() == 0f, "the dust-only price took " + player.getData(ModAttachments.DUST));
        // A cancel gives back what the job paid: the dust alone, and no iron that was never taken.
        helper.assertTrue(Replicator.cancel(player, 0) && player.getData(ModAttachments.DUST).get(DustKinds.METALLIC) == 30f && player.getInventory().isEmpty(),
                "a cancelled dust-only job gave back " + player.getData(ModAttachments.DUST) + " and " + player.getInventory().countItem(Items.IRON_INGOT) + " iron");

        // The iron: 10 Metallic and the iron, the cheaper price.
        player.getInventory().add(new ItemStack(Items.IRON_INGOT, 2));
        player.setData(ModAttachments.DUST, DustData.of(100, 0, 0, 0));
        helper.assertTrue(Replicator.queue(player, two) == ReplicatorLogic.QueueResult.QUEUED, "2 iron and 100 Metallic");
        helper.assertTrue(player.getData(ModAttachments.DUST).get(DustKinds.METALLIC) == 90f && player.getInventory().countItem(Items.IRON_INGOT) == 0,
                "the component price took " + player.getData(ModAttachments.DUST) + " and left " + player.getInventory().countItem(Items.IRON_INGOT) + " iron");
        // A cancel gives back the dust and the iron it took.
        helper.assertTrue(Replicator.cancel(player, 0) && player.getData(ModAttachments.DUST).get(DustKinds.METALLIC) == 100f && player.getInventory().countItem(Items.IRON_INGOT) == 2,
                "a cancelled component job gave back " + player.getData(ModAttachments.DUST) + " and " + player.getInventory().countItem(Items.IRON_INGOT) + " iron");
        player.getInventory().clearContent();

        // Some of the iron and too little dust for either: the component price, short of iron, so the iron is what the body is told it lacks.
        player.getInventory().add(new ItemStack(Items.IRON_INGOT, 1));
        player.setData(ModAttachments.DUST, DustData.of(5, 0, 0, 0));
        helper.assertTrue(Replicator.queue(player, two) == ReplicatorLogic.QueueResult.NOT_ENOUGH_DUST, "5 Metallic is short of both");
        player.setData(ModAttachments.DUST, DustData.of(10, 0, 0, 0));
        helper.assertTrue(Replicator.queue(player, two) == ReplicatorLogic.QueueResult.NOT_ENOUGH_ITEMS, "one iron of two, dust for the component price only");
        helper.assertTrue(player.getInventory().countItem(Items.IRON_INGOT) == 1 && player.getData(ModAttachments.DUST).get(DustKinds.METALLIC) == 10f,
                "a refused recipe took something");

        // A blueprint's call never takes a player's items: with the iron in hand and dust for either price, it pays the dust alone.
        player.getInventory().add(new ItemStack(Items.IRON_INGOT, 1));
        player.setData(ModAttachments.DUST, DustData.of(100, 0, 0, 0));
        helper.assertTrue(Replicator.queue(player, two, false) == ReplicatorLogic.QueueResult.QUEUED, "a dust-only job");
        helper.assertTrue(player.getData(ModAttachments.DUST).get(DustKinds.METALLIC) == 70f && player.getInventory().countItem(Items.IRON_INGOT) == 2,
                "the dust-only price took " + player.getData(ModAttachments.DUST) + " and left " + player.getInventory().countItem(Items.IRON_INGOT) + " iron");

        // A recipe with one price is as it was: its items are missing, and nothing is taken.
        player.getInventory().clearContent();
        player.setData(ModAttachments.DUST, DustData.of(100, 0, 0, 0));
        helper.assertTrue(Replicator.queue(player, one) == ReplicatorLogic.QueueResult.NOT_ENOUGH_ITEMS, "a recipe with one price and no items");
        TestPlayers.remove(player);
        helper.succeed();
    }

    /**
     * A held Shift on Replicate pays dust alone (the owner's answer of 2026-11-16, "A held Shift on Replicate pays dust alone"): with the items and
     * dust for either price, the screen's {@code QUEUE_DUST_ONLY} takes the 30 Metallic and leaves the iron, where a plain {@code QUEUE} takes the
     * iron and 10 Metallic. A recipe with one price has no dust alone, so Shift queues it as ever. A body short of the dust alone is refused
     * with its iron untouched, though it could have paid the component price.
     */
    @GameTest(template = "empty")
    public static void aHeldShiftPaysTheDustAloneAndKeepsTheComponents(GameTestHelper helper) {
        var two = ResourceLocation.fromNamespaceAndPath("void_reclaimer_test", "replicator/two_prices");
        var one = ResourceLocation.fromNamespaceAndPath("void_reclaimer_test", "replicator/items_too");
        ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, 0.5, 80, 0.5);
        player.getInventory().clearContent();
        Replicator.store(player, Replicator.data(player).withUnlocked(Milestones.AWAKENING));

        // Iron and 100 Metallic: a plain Replicate takes the iron and 10, a Shift one takes 30 and keeps the iron.
        player.getInventory().add(new ItemStack(Items.IRON_INGOT, 2));
        player.setData(ModAttachments.DUST, DustData.of(100, 0, 0, 0));
        com.voidreclaimer.network.ReplicatorActionPayload.queueDustOnly(two).apply(player);
        helper.assertTrue(player.getData(ModAttachments.DUST).get(DustKinds.METALLIC) == 70f && player.getInventory().countItem(Items.IRON_INGOT) == 2,
                "a held Shift took " + player.getData(ModAttachments.DUST) + " and left " + player.getInventory().countItem(Items.IRON_INGOT) + " iron");
        helper.assertTrue(Replicator.data(player).jobs().size() == 1, "a held Shift queued one job");
        helper.assertTrue(Replicator.cancel(player, 0) && player.getData(ModAttachments.DUST).get(DustKinds.METALLIC) == 100f && player.getInventory().countItem(Items.IRON_INGOT) == 2,
                "a cancelled dust-only job gave back " + player.getData(ModAttachments.DUST));
        com.voidreclaimer.network.ReplicatorActionPayload.queue(two).apply(player);
        helper.assertTrue(player.getData(ModAttachments.DUST).get(DustKinds.METALLIC) == 90f && player.getInventory().countItem(Items.IRON_INGOT) == 0,
                "a plain Replicate took " + player.getData(ModAttachments.DUST) + " and left " + player.getInventory().countItem(Items.IRON_INGOT) + " iron");
        Replicator.cancel(player, 0);

        // Short of the 30 Metallic, with the iron and the 10 for the component price: a Shift one is refused, and the iron stays.
        player.getInventory().clearContent();
        player.getInventory().add(new ItemStack(Items.IRON_INGOT, 2));
        player.setData(ModAttachments.DUST, DustData.of(20, 0, 0, 0));
        helper.assertTrue(Replicator.queueDustAlone(player, two) == ReplicatorLogic.QueueResult.NOT_ENOUGH_DUST
                && player.getInventory().countItem(Items.IRON_INGOT) == 2 && player.getData(ModAttachments.DUST).get(DustKinds.METALLIC) == 20f,
                "a held Shift short of the dust alone took something");
        helper.assertTrue(Replicator.queue(player, two) == ReplicatorLogic.QueueResult.QUEUED, "a plain Replicate pays the component price it can");
        Replicator.cancel(player, 0);

        // One price: no dust alone, so Shift is a plain Replicate, which wants its iron.
        player.getInventory().clearContent();
        player.setData(ModAttachments.DUST, DustData.of(100, 0, 0, 0));
        helper.assertTrue(Replicator.queueDustAlone(player, one) == ReplicatorLogic.QueueResult.NOT_ENOUGH_ITEMS, "a Shift on a recipe with one price and no items");
        // ... and with its items (3 iron and a plank) it queues and takes them, as a plain Replicate does. A Shift path that never took items would
        // give the same refusal with none held, so the check above alone could not fail; this one fails when Shift leaves the iron and the plank.
        player.getInventory().add(new ItemStack(Items.IRON_INGOT, 3));
        player.getInventory().add(new ItemStack(Items.OAK_PLANKS, 1));
        helper.assertTrue(Replicator.queueDustAlone(player, one) == ReplicatorLogic.QueueResult.QUEUED, "a Shift on a recipe with one price and its items");
        helper.assertTrue(player.getInventory().countItem(Items.IRON_INGOT) == 0 && player.getInventory().countItem(Items.OAK_PLANKS) == 0
                && player.getData(ModAttachments.DUST).get(DustKinds.METALLIC) == 95f,
                "a Shift on a recipe with one price took " + player.getData(ModAttachments.DUST) + " and left " + player.getInventory().countItem(Items.IRON_INGOT)
                        + " iron and " + player.getInventory().countItem(Items.OAK_PLANKS) + " planks");
        Replicator.cancel(player, 0);
        TestPlayers.remove(player);
        helper.succeed();
    }

    /**
     * A blueprint queues a missing part whose recipe takes components (Thruster Mk II: a motor) at its dust-only price, and leaves the motor in
     * the inventory: it spends dust and never takes a player's items. It skipped such parts before the second price.
     */
    @GameTest(template = "empty")
    public static void aBlueprintQueuesAPartThatTakesComponentsAtItsDustOnlyPrice(GameTestHelper helper) {
        ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, 73_100.5, 80, 0.5);
        try {
            ItemStack stack = new ItemStack(com.voidreclaimer.registry.ModItems.BODY_BLUEPRINT.get());
            com.voidreclaimer.body.Blueprints.save(player, stack);
            com.voidreclaimer.body.Blueprint saved = stack.get(com.voidreclaimer.registry.ModDataComponents.BLUEPRINT.get());
            helper.assertTrue(saved != null && !saved.modules().isEmpty(), "the player's body has a module to name in the design");
            var mount = saved.modules().keySet().iterator().next();
            com.voidreclaimer.body.Blueprint design = new com.voidreclaimer.body.Blueprint(saved.coreSocket(), java.util.Map.of(),
                    java.util.Map.of(mount, com.voidreclaimer.registry.ModItems.THRUSTER_MK2.getId()), saved.cosmetics());

            player.getInventory().clearContent();
            player.getInventory().add(new ItemStack(ModMaterials.MOTOR.get()));
            Replicator.store(player, Replicator.data(player).withUnlocked(Milestones.EXPANSION));
            // Thruster Mk II is 30 / 10 / 0 / 10 in dust alone, 22 / 8 / 0 / 10 and a motor with the component.
            player.setData(ModAttachments.DUST, DustData.of(30, 10, 0, 10));
            int queued = com.voidreclaimer.body.Blueprints.queueMissing(player, design);
            helper.assertTrue(queued == 1 && Replicator.data(player).jobs().size() == 1, "queued " + queued);
            helper.assertTrue(player.getData(ModAttachments.DUST).total() == 0f, "the dust-only price took " + player.getData(ModAttachments.DUST));
            helper.assertTrue(player.getInventory().countItem(ModMaterials.MOTOR.get()) == 1, "a blueprint took the motor");
            helper.succeed();
        } finally {
            TestPlayers.remove(player);
        }
    }

    /** Takes every stack of {@code item} out of the inventory ({@code Inventory.removeItem} goes by the very stack, not by its kind). */
    private static void removeAll(ServerPlayer player, net.minecraft.world.item.Item item) {
        for (int slot = 0; slot < player.getInventory().getContainerSize(); slot++) {
            if (player.getInventory().getItem(slot).is(item)) {
                player.getInventory().setItem(slot, ItemStack.EMPTY);
            }
        }
    }

    private static ItemStack stack(String id) {
        return new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.parse(id)));
    }
}
