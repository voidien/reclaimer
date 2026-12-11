package com.voidreclaimer.gametest.blackholes;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.api.blackhole.OrbitalComputerUpgrade;
import com.voidreclaimer.api.body.ModuleKind;
import com.voidreclaimer.blackhole.Gravimeter;
import com.voidreclaimer.blackhole.OrbitalComputer;
import com.voidreclaimer.body.Bodies;
import com.voidreclaimer.body.BodyData;
import com.voidreclaimer.gametest.TestPlayers;
import com.voidreclaimer.registry.ModDataComponents;
import com.voidreclaimer.registry.ModItems;
import com.voidreclaimer.registry.ModMaterials;
import com.voidreclaimer.replicator.Milestones;
import com.voidreclaimer.replicator.ReplicatorRecipe;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.RegistryOps;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Unit;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * The Orbital Computer, the Gravimeter's upgrade (Orbital Computer PR 1b; the owner's answer n1211b-orbq-form): the Replicator's recipe gives
 * a Gravimeter back carrying the {@code void_reclaimer:orbital_computer} mark, a body has the Orbital Computer while any module carrying it is
 * fitted, the Gravimeter or another, and a fitted one keeps the mark through the body's save.
 */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class OrbitalComputerGameTests {
    private OrbitalComputerGameTests() {}

    private static ItemStack carrying(ItemStack stack) {
        stack.set(ModDataComponents.ORBITAL_COMPUTER.get(), Unit.INSTANCE);
        return stack;
    }

    /**
     * {@code replicator/orbital_computer}, titled "Orbital Computer", at Starship, takes a Gravimeter and Void Alloy and gives back one
     * Gravimeter carrying the mark; the api's id is the registered component's.
     */
    @GameTest(template = "empty")
    public static void theRecipeGivesTheGravimeterBackCarryingTheOrbitalComputer(GameTestHelper helper) {
        helper.assertTrue(OrbitalComputerUpgrade.ID.equals(BuiltInRegistries.DATA_COMPONENT_TYPE.getKey(ModDataComponents.ORBITAL_COMPUTER.get())),
                "the api's id is not the registered component's");
        var holder = helper.getLevel().getServer().getRecipeManager().byKey(VoidReclaimer.id("replicator/orbital_computer")).orElse(null);
        helper.assertTrue(holder != null && holder.value() instanceof ReplicatorRecipe, "no Replicator recipe replicator/orbital_computer");
        ReplicatorRecipe recipe = (ReplicatorRecipe) holder.value();
        helper.assertTrue(recipe.results().size() == 1, "it gives " + recipe.results());
        ItemStack result = recipe.assemble(null, helper.getLevel().registryAccess());
        helper.assertTrue(result.is(ModItems.GRAVIMETER.get()) && result.getCount() == 1, "it gives " + result + ", not one Gravimeter");
        helper.assertTrue(OrbitalComputerUpgrade.carries(result), "the Gravimeter it gives does not carry the Orbital Computer: " + result.getComponentsPatch());
        helper.assertTrue(recipe.milestone().equals(Milestones.STARSHIP), "it opens at " + recipe.milestone().location());
        helper.assertTrue(recipe.title().map(title -> title.getString().equals("Orbital Computer")
                        || title.getContents() instanceof net.minecraft.network.chat.contents.TranslatableContents key
                        && key.getKey().equals("recipe.void_reclaimer.orbital_computer")).orElse(false),
                "its title is " + recipe.title());
        ItemStack plain = new ItemStack(ModItems.GRAVIMETER.get());
        helper.assertTrue(recipe.inputs().stream().anyMatch(input -> input.test(plain) && input.count() == 1),
                "it does not take one plain Gravimeter: " + recipe.inputs());
        helper.assertTrue(recipe.inputs().stream().anyMatch(input -> input.test(new ItemStack(ModMaterials.VOID_ALLOY.get(), 64))),
                "it takes no Void Alloy: " + recipe.inputs());
        helper.succeed();
    }

    /**
     * A body with no module carrying the mark has no Orbital Computer, a plain Gravimeter fitted included; a Gravimeter carrying it fitted
     * gives it, and so does another module carrying it (never a check for the Gravimeter item). A fitted one keeps the mark through the
     * body's save and is still fitted when read back.
     */
    @GameTest(template = "empty")
    public static void aBodyHasTheOrbitalComputerWhileAModuleCarryingItIsFittedAndKeepsItThroughASave(GameTestHelper helper) {
        ServerPlayer player = TestPlayers.join(helper);
        try {
            helper.assertFalse(OrbitalComputer.fitted(player), "a starter body has the Orbital Computer");
            TestPlayers.installModule(player, ModuleKind.SENSOR, 0, new ItemStack(ModItems.GRAVIMETER.get()));
            helper.assertTrue(Gravimeter.has(player) && !OrbitalComputer.fitted(player), "a plain Gravimeter gave the Orbital Computer");

            TestPlayers.installModule(player, ModuleKind.SENSOR, 0, carrying(new ItemStack(ModItems.GRAVIMETER.get())));
            helper.assertTrue(Gravimeter.has(player) && OrbitalComputer.fitted(player), "a Gravimeter carrying it did not give the Orbital Computer");

            RegistryOps<Tag> ops = RegistryOps.create(NbtOps.INSTANCE, helper.getLevel().registryAccess());
            BodyData before = Bodies.data(player);
            Tag saved = BodyData.CODEC.encodeStart(ops, before).getOrThrow();
            BodyData after = BodyData.CODEC.parse(ops, saved).getOrThrow();
            helper.assertTrue(after.fittedModules().stream().anyMatch(stack -> stack.is(ModItems.GRAVIMETER.get()) && OrbitalComputerUpgrade.carries(stack)),
                    "the saved body's Gravimeter lost the Orbital Computer: " + saved);
            helper.assertTrue(OrbitalComputerUpgrade.fitted(after), "the body read back has no Orbital Computer");

            TestPlayers.installModule(player, ModuleKind.SENSOR, 0, carrying(new ItemStack(ModItems.DUST_SENSOR.get())));
            helper.assertTrue(!Gravimeter.has(player) && OrbitalComputer.fitted(player), "a Dust Sensor carrying it did not give the Orbital Computer");
            helper.succeed();
        } finally {
            TestPlayers.remove(player);
        }
    }
}
