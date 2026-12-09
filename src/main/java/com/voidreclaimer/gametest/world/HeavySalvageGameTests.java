package com.voidreclaimer.gametest.world;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.api.body.ModuleKind;
import com.voidreclaimer.body.BodyData;
import com.voidreclaimer.body.BodyRules;
import com.voidreclaimer.body.Bodies;
import com.voidreclaimer.body.BuiltinBodies;
import com.voidreclaimer.body.Modules;
import com.voidreclaimer.body.Parts;
import com.voidreclaimer.gametest.TestAreas;
import com.voidreclaimer.gametest.TestPlayers;
import com.voidreclaimer.registry.ModBlocks;
import com.voidreclaimer.registry.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * The Heavy Salvage Tool (IDEA-008, rows n1207c-heavy-cutter and n1207c-heavy-name): a Mech and up carries it, and only it cuts a heavy part
 * ({@code #void_reclaimer:heavy_salvage}) free. The test pack tags waxed chiseled copper heavy, so this holds for a block a pack adds too.
 */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class HeavySalvageGameTests {
    private static final BlockState HEAVY = Blocks.WAXED_CHISELED_COPPER.defaultBlockState();

    private HeavySalvageGameTests() {}

    /** A Mech with {@code tool} mounted and active, the hand empty. */
    static void mechWith(GameTestHelper helper, ServerPlayer player, Item tool) {
        Bodies.store(player, Bodies.preset(BuiltinBodies.MECH, true));
        var view = Bodies.view(player);
        BodyData.Mount mount = view.mounts().stream().filter(found -> found.kind() == ModuleKind.TOOL).findFirst().orElseThrow();
        ItemStack stack = new ItemStack(tool);
        helper.assertTrue(BodyRules.canInstallModule(view, mount, stack) == BodyRules.Check.OK, "a Mech refused " + stack + ": " + BodyRules.canInstallModule(view, mount, stack));
        Bodies.store(player, view.data().withModule(mount, stack));
        Bodies.store(player, Bodies.data(player).withActiveTool(Bodies.view(player).toolMounts().indexOf(mount)));
        player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        helper.assertTrue(Modules.activeType(player) == Parts.toolType(stack), stack + " isn't the active tool");
    }

    /** A Drone can't carry one; a Mech can. */
    @GameTest(template = "empty", timeoutTicks = 100)
    public static void aDroneCantCarryAHeavySalvageTool(GameTestHelper helper) {
        BlockPos origin = new BlockPos(211_200, 300, 0);
        TestAreas.inLoadedArea(helper, origin, 1, () -> {
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, origin.getX() + 0.5, origin.getY(), origin.getZ() + 0.5);
            try {
                // A Mk II core first, so the tool's tier is no bar and only the body's size refuses it.
                TestPlayers.installModule(player, ModuleKind.CORE, 0, new ItemStack(ModItems.CORE_MK2.get()));
                var view = Bodies.view(player);
                helper.assertTrue(Bodies.stats(player).size().equals(BuiltinBodies.DRONE_SIZE), "the body isn't a Drone");
                BodyData.Mount mount = view.mounts().stream().filter(found -> found.kind() == ModuleKind.TOOL).findFirst().orElseThrow();
                BodyRules.Check check = BodyRules.canInstallModule(view, mount, new ItemStack(ModItems.HEAVY_SALVAGE_TOOL.get()));
                helper.assertTrue(check == BodyRules.Check.TOO_SMALL, "a Drone with a Mk II core read " + check + " for one, not too small");
                mechWith(helper, player, ModItems.HEAVY_SALVAGE_TOOL.get());
                helper.succeed();
            } finally {
                TestPlayers.remove(player);
            }
        });
    }

    /** The Salvage Tool makes no headway on a heavy part and can't break it; the Heavy Salvage Tool cuts it free, fast. */
    @GameTest(template = "empty", timeoutTicks = 100)
    public static void onlyTheHeavySalvageToolCutsAHeavyPart(GameTestHelper helper) {
        BlockPos at = new BlockPos(211_600, 300, 0);
        TestAreas.inLoadedArea(helper, at, 1, () -> {
            ServerLevel space = TestPlayers.deepSpace(helper);
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, at.getX() + 1.5, at.getY(), at.getZ() + 0.5);
            try {
                helper.assertTrue(HEAVY.is(ModBlocks.HEAVY_SALVAGE), "the test pack's heavy block isn't tagged heavy");
                space.setBlock(at, HEAVY, 3);
                mechWith(helper, player, ModItems.SALVAGE_TOOL.get());
                helper.assertTrue(player.getDigSpeed(HEAVY, at) == 0f, "the Salvage Tool makes headway: " + player.getDigSpeed(HEAVY, at));
                helper.assertTrue(!player.gameMode.destroyBlock(at) && space.getBlockState(at).equals(HEAVY), "the Salvage Tool broke a heavy part");
                mechWith(helper, player, ModItems.HEAVY_SALVAGE_TOOL.get());
                float speed = player.getDigSpeed(HEAVY, at);
                helper.assertTrue(speed >= 20f, "the Heavy Salvage Tool cuts slowly: " + speed);
                helper.assertTrue(player.gameMode.destroyBlock(at) && space.getBlockState(at).isAir(), "the Heavy Salvage Tool didn't cut it free");
                helper.succeed();
            } finally {
                space.setBlock(at, Blocks.AIR.defaultBlockState(), 3);
                TestPlayers.remove(player);
            }
        });
    }
}
