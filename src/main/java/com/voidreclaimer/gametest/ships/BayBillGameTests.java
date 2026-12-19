package com.voidreclaimer.gametest.ships;

import static com.voidreclaimer.gametest.ships.BayWorkGameTests.bay;
import static com.voidreclaimer.gametest.ships.BayWorkGameTests.chest;
import static com.voidreclaimer.gametest.ships.BayWorkGameTests.plating;
import static com.voidreclaimer.gametest.ships.BayWorkGameTests.plot;
import static com.voidreclaimer.gametest.ships.BayWorkGameTests.tank;
import static com.voidreclaimer.gametest.ships.BayWorkGameTests.tidy;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.api.blockwear.BlockWearStage;
import com.voidreclaimer.api.dust.DustSource;
import com.voidreclaimer.blockwear.Ghosts;
import com.voidreclaimer.compat.cc.RepairBayPeripheral;
import com.voidreclaimer.debug.BayBill;
import com.voidreclaimer.dust.DustKinds;
import com.voidreclaimer.gametest.HeldDecks;
import com.voidreclaimer.gametest.TestAreas;
import com.voidreclaimer.gametest.TestEventListeners;
import com.voidreclaimer.gametest.TestPlayers;
import com.voidreclaimer.helper.RepairWork;
import com.voidreclaimer.station.RepairBayBlockEntity;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import org.joml.Quaterniond;

/** {@code debug bay bill} (standing yes, 12-19b): the bill a held vessel's work runs up, read against the storage beside the bay. */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class BayBillGameTests {
    private BayBillGameTests() {}

    /**
     * A held deck with a ghost of plating and a failing plating (three stages), a chest with one plating, a tank with 10 Metallic and 10
     * Silicate and no Forge Energy: the bay holds and is short of energy, so nothing is done, and the bill is one plating wanted and held,
     * 0.45 Metallic and 0.15 Silicate (three stages' mend, as {@code BayWorkGameTests} measures it paid), four steps of energy, short of
     * energy alone; the CC getNeeds says the same (bay-needs-cc).
     */
    @GameTest(template = "empty", timeoutTicks = 400)
    public static void aHeldVesselsBillIsItsItemsDustAndEnergyAgainstWhatIsToHand(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1_553_000, 120, 8);
        ServerLevel space = TestPlayers.deepSpace(helper);
        Block plating = plating();
        TestAreas.inEntityTickingArea(helper, space, pos, 2, () -> {
            HeldDecks.Deck deck = HeldDecks.build(space, pos, 1, new Quaterniond(), (level, top) -> {
                level.setBlock(top, plating.defaultBlockState().setValue(BlockWearStage.STAGE, BlockWearStage.FAILING), 3);
                level.setBlock(top.east(), plating.defaultBlockState(), 3);
            });
            helper.runAfterDelay(5, () -> {
                BlockPos crack = plot(deck, 0, 0);
                BlockPos ghost = plot(deck, 1, 0);
                helper.assertTrue(BlockWearStage.of(space.getBlockState(crack)) == BlockWearStage.FAILING && space.getBlockState(ghost).is(plating),
                        "the deck lacks its hulls: " + space.getBlockState(crack) + ", " + space.getBlockState(ghost));
                Ghosts.breakLeaving(space, ghost, false, null);
                TestEventListeners.MEND_CAUSES.put(crack, VoidReclaimer.id("none"));
                RepairBayBlockEntity bay = bay(space, pos);
                chest(space, pos).setItem(0, new ItemStack(plating, 1));
                DustSource dust = tank(space, pos);
                boolean given = dust != null && dust.give(Map.of(DustKinds.METALLIC, 10f, DustKinds.SILICATE, 10f), false);
                ResourceLocation item = BuiltInRegistries.ITEM.getKey(plating.asItem());
                helper.startSequence()
                        .thenWaitUntil(() -> helper.assertTrue(bay.held() != null && bay.status() == RepairBayBlockEntity.Status.SHORT,
                                "the bay holds nothing short yet: " + bay.status()))
                        .thenExecute(() -> {
                            RepairWork.Bill bill = bay.bill();
                            List<String> lines = bill == null ? List.of() : BayBill.lines("Bay", bill, bay.fePerBlock(), bay.energy().stored());
                            Map<String, Object> needs = new RepairBayPeripheral().getNeeds(bay);
                            long feShort = bill == null ? -1L : (long) bill.steps() * bay.fePerBlock() - bay.energy().stored();
                            TestEventListeners.MEND_CAUSES.remove(crack);
                            tidy(space, pos, deck);
                            helper.assertTrue(given, "the tank took no dust");
                            helper.assertTrue(bill != null, "a holding bay has no bill");
                            String counts = bill.ghosts() + " " + bill.unloaded() + " " + bill.notFromItems() + " " + bill.cracks() + " " + bill.stages();
                            helper.assertTrue(counts.equals("1 0 0 1 3"), "ghosts, unloaded, not from items, cracks and stages were " + counts);
                            helper.assertTrue(bill.items().equals(Map.of(item, 1L)) && bill.itemsHeld().equals(Map.of(item, 1L)),
                                    "items wanted " + bill.items() + ", held " + bill.itemsHeld());
                            float metallic = bill.dust().getOrDefault(DustKinds.METALLIC, -1f);
                            float silicate = bill.dust().getOrDefault(DustKinds.SILICATE, -1f);
                            helper.assertTrue(Math.abs(metallic - 0.45f) < 1e-3f && Math.abs(silicate - 0.15f) < 1e-3f,
                                    "three stages want " + bill.dust() + ", not 0.45 Metallic and 0.15 Silicate");
                            helper.assertTrue(Math.abs(bill.dustHeld().getOrDefault(DustKinds.METALLIC, -1f) - 10f) < 1e-3f,
                                    "the tank holds " + bill.dustHeld());
                            helper.assertTrue(lines.get(lines.size() - 1).equals("  Short of: Forge Energy"), "the bill says " + lines);
                            helper.assertTrue(needs != null && Boolean.FALSE.equals(needs.get("enough"))
                                            && Map.of(item.toString(), Map.of("need", 1L, "have", 1L, "short", 0L)).equals(needs.get("items"))
                                            && feShort > 0 && Long.valueOf(feShort).equals(((Map<?, ?>) needs.get("energy")).get("short")),
                                    "getNeeds says " + needs + ", not one plating had and " + feShort + " FE short");
                        })
                        .thenSucceed();
            });
        });
    }
}
