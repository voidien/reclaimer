package com.voidreclaimer.gametest.world;

import com.google.gson.JsonObject;
import com.mojang.logging.LogUtils;
import com.mojang.serialization.JsonOps;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.api.relic.RelicDesign;
import com.voidreclaimer.relic.RelicField;
import com.voidreclaimer.relic.Relics;
import java.util.Map;
import java.util.TreeMap;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.RegistryOps;
import net.minecraft.server.MinecraftServer;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Wrecks are never written down: a world gives each one again from its seed. So a change to how one is made must leave every wreck that a
 * world already has a part of as it was. The numbers here were taken from the code before wreck-locked-room, by this same class, which is
 * why it uses nothing newer than that. If a wreck is meant to change, run the test and take the new numbers from its log.
 */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class WreckAsBeforeGameTests {
    private static final int SEEDS = 8;
    /** Each design built from a shape, and the sum over its wrecks of seeds 1 to {@link #SEEDS}: every block in order, with its state and its loot. */
    private static final Map<String, Long> BEFORE = Map.ofEntries(
            Map.entry("ark", -9042064386184194849L),
            Map.entry("crashed_skiff", 8227607238829094213L),
            Map.entry("crashed_transport", -5037622062848292281L),
            Map.entry("graveyard", 4670318545677318979L),
            Map.entry("great_ark", -700834892175861875L),
            Map.entry("great_mind", -7646980052411922807L),
            Map.entry("hulk", -4718836683531690258L),
            Map.entry("lattice", -1967725553094129707L),
            Map.entry("node", -7921223529456479657L),
            Map.entry("overseer", 7816878800019375547L),
            Map.entry("probe", 6497486823420404137L),
            Map.entry("skiff", 7117552974723757554L),
            Map.entry("transport", 6597274082155700588L));

    private WreckAsBeforeGameTests() {}

    /** Every built design, its locked room left out if it has one, gives the wrecks it gave before there were locked rooms. */
    @GameTest(template = "empty", timeoutTicks = 400)
    public static void aDesignWithoutALockedRoomGivesTheWreckItGaveBefore(GameTestHelper helper) {
        MinecraftServer server = helper.getLevel().getServer();
        Map<String, Long> now = new TreeMap<>();
        for (Relics.Entry entry : Relics.designs(server.registryAccess())) {
            if (!entry.id().getNamespace().equals(VoidReclaimer.MOD_ID) || entry.design().shape().built().isEmpty()) {
                continue;
            }
            Relics.Entry plain = new Relics.Entry(entry.id(), withoutRoom(server, entry.design()));
            long sum = 0;
            for (int seed = 1; seed <= SEEDS; seed++) {
                RelicField.Spot spot = new RelicField.Spot(0, 0, new BlockPos(500 + seed, 200, 500 - seed), seed * 7_368_787L, seed);
                for (Relics.Placed block : Relics.build(server, spot, plain)) {
                    sum = sum * 31 + (block.at().toShortString() + block.state() + block.tag() + block.loot()).hashCode();
                }
            }
            now.put(entry.id().getPath(), sum);
        }
        now.forEach((name, sum) -> LogUtils.getLogger().info("WRECK_AS_BEFORE {} {}", name, sum));
        helper.assertTrue(now.size() > 10, "only " + now.size() + " designs were built");
        helper.assertTrue(now.equals(BEFORE), "wrecks changed: now " + now + ", before " + BEFORE);
        helper.succeed();
    }

    /** Through the design's own JSON, so this reads the same with a locked room in the format as before it. */
    private static RelicDesign withoutRoom(MinecraftServer server, RelicDesign design) {
        var ops = RegistryOps.create(JsonOps.INSTANCE, server.registryAccess());
        JsonObject json = RelicDesign.CODEC.encodeStart(ops, design).getOrThrow().getAsJsonObject();
        json.remove("locked_room");
        return RelicDesign.CODEC.parse(ops, json).getOrThrow();
    }
}
