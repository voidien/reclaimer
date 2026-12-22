package com.voidreclaimer.gametest.body;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.api.body.ModuleKind;
import com.voidreclaimer.body.Bodies;
import com.voidreclaimer.body.BodyData;
import com.voidreclaimer.body.BodyRules;
import com.voidreclaimer.body.BuiltinBodies;
import com.voidreclaimer.gametest.GameTestPack;
import com.voidreclaimer.gametest.TestPlayers;
import com.voidreclaimer.registry.ModItems;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** The socket on the Diver's back: it takes one pack at a time, any section of the type {@code void_reclaimer:pack}, a datapack's too. */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class DiverPackGameTests {
    private static final String BACK = "pack";

    private DiverPackGameTests() {}

    /** A pack made by the test pack alone: a loot table's item with a {@code void_reclaimer:section} component, no code. */
    private static ItemStack satchel(ServerPlayer player) {
        ServerLevel level = player.serverLevel();
        var table = level.getServer().reloadableRegistries().getLootTable(ResourceKey.create(Registries.LOOT_TABLE,
                ResourceLocation.fromNamespaceAndPath(GameTestPack.NAMESPACE, "packs/satchel")));
        var made = table.getRandomItems(new LootParams.Builder(level).withParameter(LootContextParams.ORIGIN, player.position())
                .create(LootContextParamSets.COMMAND));
        return made.isEmpty() ? ItemStack.EMPTY : made.get(0);
    }

    private static BodyRules.Check install(ServerPlayer player, String socket, ItemStack stack) {
        player.getInventory().items.set(0, stack);
        return Bodies.installSection(player, socket, 0);
    }

    private static int held(ServerPlayer player, Item item) {
        return player.getInventory().items.stream().filter(stack -> stack.is(item)).mapToInt(ItemStack::getCount).sum();
    }

    @GameTest(template = "empty", timeoutTicks = 60)
    public static void aDiversBackTakesOnePackAtATimeAndNothingElse(GameTestHelper helper) {
        ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, 1_716_000.5, 80, 0.5);
        try {
            Bodies.store(player, Bodies.preset(BuiltinBodies.DIVER));
            player.getInventory().clearContent();
            float bare = Bodies.stats(player).mass();
            helper.assertTrue(Bodies.view(player).missing().isEmpty(), "a Diver with no pack is short of " + Bodies.view(player).missing());
            ItemStack first = satchel(player);
            helper.assertTrue(first.is(Items.LEATHER), "the test pack made " + first);

            BodyRules.Check tank = install(player, BACK, new ItemStack(ModItems.DIVER_TANK.get()));
            helper.assertTrue(tank == BodyRules.Check.WRONG_SOCKET, "a tank on the hatch: " + tank);
            BodyRules.Check beside = install(player, "left_tank", first.copy());
            helper.assertTrue(beside == BodyRules.Check.WRONG_SOCKET, "a pack where a tank goes: " + beside);

            BodyRules.Check on = install(player, BACK, first.copy());
            helper.assertTrue(on == BodyRules.Check.OK, "the pack was refused: " + on);
            helper.assertTrue(held(player, Items.LEATHER) == 0, "the pack is on the back and in the inventory");
            helper.assertTrue(Math.abs(Bodies.stats(player).mass() - bare - 0.25f) < 1e-3, "it weighs " + (Bodies.stats(player).mass() - bare));

            // A second one takes its place and the first comes back.
            ItemStack second = satchel(player);
            second.set(DataComponents.CUSTOM_NAME, Component.literal("Second"));
            helper.assertTrue(install(player, BACK, second) == BodyRules.Check.OK, "the second pack was refused");
            helper.assertTrue(Bodies.data(player).section(BACK).getHoverName().getString().equals("Second"), "the first pack stayed on");
            helper.assertTrue(held(player, Items.LEATHER) == 1 && !player.getInventory().items.get(0).getHoverName().getString().equals("Second"),
                    "the first pack did not come back once");

            BodyRules.Check off = Bodies.removeSection(player, BACK);
            helper.assertTrue(off == BodyRules.Check.OK && held(player, Items.LEATHER) == 2, "taken off: " + off + ", " + held(player, Items.LEATHER) + " held");
            helper.succeed();
        } finally {
            TestPlayers.remove(player);
        }
    }

    /** No other body has the socket: a Mech refuses a pack, and a Diver that becomes one gets its pack back. */
    @GameTest(template = "empty", timeoutTicks = 60)
    public static void aDiverThatBecomesAMechGetsItsPackBack(GameTestHelper helper) {
        ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, 1_716_020.5, 80, 0.5);
        try {
            BodyData diver = Bodies.preset(BuiltinBodies.DIVER).withModule(new BodyData.Mount("suit", ModuleKind.CORE, 0), new ItemStack(ModItems.CORE_MK2.get()));
            Bodies.store(player, diver.withSection(BACK, satchel(player)));
            // Room for all that comes off.
            player.getInventory().clearContent();
            BodyRules.Change change = BodyRules.installSection(Bodies.view(player), "suit", new ItemStack(ModItems.MECH_TORSO.get()));
            long packs = change.returned().stream().filter(stack -> stack.is(Items.LEATHER)).count();
            helper.assertTrue(packs == 1 && change.body().section(BACK).isEmpty(), "the Mech step gave back " + packs + " packs");
            Bodies.store(player, Bodies.preset(BuiltinBodies.MECH));
            BodyRules.Check refused = install(player, BACK, satchel(player));
            helper.assertTrue(refused == BodyRules.Check.NO_SUCH_SOCKET, "a Mech said " + refused);
            helper.succeed();
        } finally {
            TestPlayers.remove(player);
        }
    }
}
