package com.voidreclaimer.gametest.body;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.api.body.ModuleStats;
import com.voidreclaimer.body.Bodies;
import com.voidreclaimer.body.BodyData;
import com.voidreclaimer.body.BuiltinBodies;
import com.voidreclaimer.body.Parts;
import com.voidreclaimer.body.RepairArm;
import com.voidreclaimer.body.ToolModules;
import com.voidreclaimer.body.Wear;
import com.voidreclaimer.dust.DustData;
import com.voidreclaimer.gametest.TestPlayers;
import com.voidreclaimer.registry.ModAttachments;
import com.voidreclaimer.registry.ModItems;
import com.voidreclaimer.replicator.DustCost;
import java.util.List;
import java.util.Map;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * A module's own condition (the owner's answer of 2026-11-13, Running page row {@code n1113v-gforce-frame-parts}): below half it loses
 * effect as a section does, a section's repair mends the modules on it at their cost too, and a Repair Arm finds a module worn on a sound
 * section. How G-force wears modules is in {@link GForceGameTests}.
 */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class ModuleWearGameTests {
    private ModuleWearGameTests() {}

    /**
     * A survival Colossus in deep space: Mk I thrusters and storage pods on every mount that takes one. Its sections are crafted ones, so
     * their repair has a price; the test pack's big bodies have iron blocks.
     */
    private static ServerPlayer colossusBody(GameTestHelper helper, double x) {
        ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, x + 0.5, 80, 0.5);
        Bodies.store(player, Bodies.preset(BuiltinBodies.COLOSSUS));
        return player;
    }

    /** The body's thruster mounts, in the body's own order. */
    private static List<BodyData.Mount> thrusters(BodyData body) {
        return body.modules().entrySet().stream().filter(entry -> {
            ModuleStats stats = Parts.module(entry.getValue());
            return stats != null && stats.thruster().isPresent();
        }).map(Map.Entry::getKey).toList();
    }

    private static BodyData withModule(BodyData body, BodyData.Mount mount, float condition) {
        return body.withModule(mount, Wear.withCondition(body.module(mount), condition));
    }

    /**
     * A thruster module at a quarter condition, on a new section, gives seven eighths of its thrust (1 less a quarter of the way it lost
     * from half to nothing); at half it gives it all; worn right out, nothing. Its section's loss multiplies its own.
     */
    @GameTest(template = "empty")
    public static void aModuleWornBelowHalfLosesEffect(GameTestHelper helper) {
        ServerPlayer player = colossusBody(helper, 528_000);
        try {
            BodyData body = Bodies.data(player);
            List<BodyData.Mount> thrusters = thrusters(body);
            helper.assertTrue(thrusters.size() >= 2, "the Colossus has " + thrusters.size() + " thrusters, too few to tell one worn from all");
            BodyData.Mount mount = thrusters.get(0);
            double own = Parts.module(body.module(mount)).thruster().get().thrust();
            double whole = Bodies.stats(player).flight().thrust();

            Bodies.store(player, withModule(body, mount, Wear.FULL_EFFECT));
            double half = Bodies.stats(player).flight().thrust();
            helper.assertTrue(Math.abs(half - whole) < 1e-6, "a thruster at half gave " + half + " of thrust, not all " + whole);

            Bodies.store(player, withModule(body, mount, 0.25f));
            double quarter = Bodies.stats(player).flight().thrust();
            double expected = whole - own * Wear.MAX_LOSS / 2;
            helper.assertTrue(Math.abs(quarter - expected) < 1e-4, "a thruster at a quarter left " + quarter + " of thrust, not " + expected);
            helper.assertTrue(Wear.condition(Bodies.data(player).section(mount.socket())) == 1f, "the module's section wore with it");

            Bodies.store(player, withModule(body, mount, 0f));
            double out = Bodies.stats(player).flight().thrust();
            helper.assertTrue(Math.abs(out - (whole - own)) < 1e-4, "a thruster worn right out still gave " + (out - whole + own) + " of thrust");
            helper.assertTrue(Wear.effect(Bodies.data(player), mount) == 0f, "a module worn right out still has effect");

            // Its section's loss counts with its own: each at a quarter, seven eighths of seven eighths.
            BodyData section = body.withSection(mount.socket(), Wear.withCondition(body.section(mount.socket()), 0.25f));
            helper.assertTrue(Math.abs(Wear.effect(section, mount) - 0.875f) < 1e-6, "a new module on a section at a quarter has "
                    + Wear.effect(section, mount) + " of its effect, not 0.875");
            float both = Wear.effect(withModule(section, mount, 0.25f), mount);
            helper.assertTrue(Math.abs(both - 0.875f * 0.875f) < 1e-6, "a module and its section at a quarter each give " + both + ", not 0.765625");
            helper.succeed();
        } finally {
            TestPlayers.remove(player);
        }
    }

    /** A section's repair mends the modules on it, at their cost too, and only those: a module on another section stays worn. */
    @GameTest(template = "empty")
    public static void aRepairMendsTheModulesOnTheSection(GameTestHelper helper) {
        ServerPlayer player = colossusBody(helper, 529_000);
        try {
            BodyData body = Bodies.data(player);
            List<BodyData.Mount> thrusters = thrusters(body);
            BodyData.Mount mount = thrusters.get(0);
            BodyData.Mount elsewhere = thrusters.stream().filter(other -> !other.socket().equals(mount.socket())).findFirst().orElse(null);
            helper.assertTrue(elsewhere != null, "every thruster of the Colossus is on one section");
            Bodies.store(player, withModule(withModule(body, mount, 0.5f), elsewhere, 0.5f));
            helper.assertTrue(Wear.lowest(Bodies.data(player), mount.socket()) == 0.5f, "a worn module did not count in its section's condition");

            player.setData(ModAttachments.DUST, DustData.of(0, 0, 0, 0));
            helper.assertFalse(Bodies.repair(player, mount.socket()), "a module mended with no dust");
            DustData dust = DustData.of(100, 100, 100, 100);
            player.setData(ModAttachments.DUST, dust);
            DustCost cost = Wear.repairCost(player.serverLevel().getRecipeManager(), Bodies.data(player).module(mount));
            helper.assertFalse(cost.isFree(), "a half-worn thruster costs nothing to mend");
            helper.assertTrue(Bodies.repair(player, mount.socket()), "a section whose module was worn was not repaired");
            BodyData after = Bodies.data(player);
            helper.assertTrue(Wear.condition(after.module(mount)) == 1f, "the repair left the module at " + Wear.condition(after.module(mount)));
            helper.assertTrue(Wear.condition(after.module(elsewhere)) == 0.5f, "the repair mended a module on another section");
            helper.assertTrue(player.getData(ModAttachments.DUST).equals(cost.takeFrom(dust)),
                    "the repair took " + player.getData(ModAttachments.DUST) + ", not the module's cost from " + dust);
            helper.assertFalse(Bodies.repair(player, mount.socket()), "a sound section and its modules were repaired again");

            // The section and its module both worn: one repair mends both and takes the two costs together.
            BodyData mended = Bodies.data(player);
            Bodies.store(player, withModule(mended.withSection(mount.socket(), Wear.withCondition(mended.section(mount.socket()), 0.5f)), mount, 0.5f));
            var recipes = player.serverLevel().getRecipeManager();
            DustCost.Builder sum = DustCost.builder();
            Wear.repairCost(recipes, Bodies.data(player).section(mount.socket())).amounts().forEach(sum::add);
            Wear.repairCost(recipes, Bodies.data(player).module(mount)).amounts().forEach(sum::add);
            DustCost both = sum.build();
            helper.assertTrue(Wear.repairCost(recipes, Bodies.data(player), mount.socket()).equals(both),
                    "the socket's cost " + Wear.repairCost(recipes, Bodies.data(player), mount.socket()) + " is not the section's and the module's " + both);
            player.setData(ModAttachments.DUST, dust);
            helper.assertTrue(Bodies.repair(player, mount.socket()), "a worn section with a worn module was not repaired");
            helper.assertTrue(Wear.lowest(Bodies.data(player), mount.socket()) == 1f, "the repair left the section or its module worn");
            helper.assertTrue(player.getData(ModAttachments.DUST).equals(both.takeFrom(dust)),
                    "the repair took " + player.getData(ModAttachments.DUST) + ", not the section's and the module's costs together from " + dust);
            helper.succeed();
        } finally {
            TestPlayers.remove(player);
        }
    }

    /** A Repair Arm takes a section whose only wear is a module on it as worn, and mends the module. */
    @GameTest(template = "empty")
    public static void aRepairArmFindsAModuleWornOnASoundSection(GameTestHelper helper) {
        ServerPlayer player = colossusBody(helper, 530_000);
        try {
            player.setData(ModAttachments.DUST, DustData.of(5000, 5000, 5000, 5000));
            BodyData.Mount mount = thrusters(Bodies.data(player)).get(0);
            Bodies.store(player, withModule(Bodies.data(player), mount, 0.4f));
            helper.assertTrue(mount.socket().equals(RepairArm.mostWorn(Bodies.data(player))),
                    "the arm picked " + RepairArm.mostWorn(Bodies.data(player)) + ", not the section with the worn module");
            player.getCooldowns().removeCooldown(ModItems.REPAIR_ARM.get());
            helper.assertTrue(ToolModules.REPAIR_ARM.get().use(player, new ItemStack(ModItems.REPAIR_ARM.get()), false, false), "the arm did nothing");
            helper.assertTrue(Wear.condition(Bodies.data(player).module(mount)) == 1f, "the arm left the module worn");
            helper.assertTrue(RepairArm.mostWorn(Bodies.data(player)) == null, "something is still worn after the arm");
            helper.succeed();
        } finally {
            TestPlayers.remove(player);
        }
    }
}
