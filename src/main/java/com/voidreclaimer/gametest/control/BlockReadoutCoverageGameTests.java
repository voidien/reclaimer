package com.voidreclaimer.gametest.control;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.registry.ModBlocks;
import com.voidreclaimer.registry.ModDataMaps;
import com.voidreclaimer.registry.ModRegistries;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Block;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Every block a Display Link reads as a machine ({@code #void_reclaimer:display_machines}) or a far screen lists
 * ({@code #void_reclaimer:far_screens}) has a {@code void_reclaimer:readout} entry naming a registered kind, so a Control Panel row
 * shows its own lines, not a device's or nothing. The blocks whose kind is still to come are listed, and each must still have
 * none, so the list shrinks as each lands (the Control Panel plan's readout PRs, the owner's answer cp-readout-coverage).
 */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class BlockReadoutCoverageGameTests {
    /** The blocks whose readout kind has its own PR still to come; empty once the last lands. */
    static final Set<ResourceLocation> STILL_MISSING = Set.of(
            VoidReclaimer.id("fabricator"),
            VoidReclaimer.id("station_core"),
            VoidReclaimer.id("station_anchor"),
            VoidReclaimer.id("probe_launcher"),
            VoidReclaimer.id("artificial_mass"),
            VoidReclaimer.id("data_monolith"));

    private BlockReadoutCoverageGameTests() {}

    @GameTest(template = "empty")
    public static void everyMachineAndFarScreenBlockHasAReadoutKind(GameTestHelper helper) {
        Set<Block> blocks = new LinkedHashSet<>();
        for (var tag : List.of(ModBlocks.DISPLAY_MACHINES, ModBlocks.FAR_SCREENS)) {
            BuiltInRegistries.BLOCK.getTag(tag).orElseThrow().stream().map(Holder::value).forEach(blocks::add);
        }
        List<String> wrong = new ArrayList<>();
        for (Block block : blocks) {
            ResourceLocation id = BuiltInRegistries.BLOCK.getKey(block);
            ResourceLocation kind = block.builtInRegistryHolder().getData(ModDataMaps.READOUT);
            boolean listed = STILL_MISSING.contains(id);
            if (kind == null && !listed) {
                wrong.add(id + " has no readout entry");
            } else if (kind != null && listed) {
                wrong.add(id + " has its kind now: take it off STILL_MISSING");
            } else if (kind != null && ModRegistries.HOLO_READOUTS.get(kind) == null) {
                wrong.add(id + " is mapped to " + kind + ", which no kind has");
            }
        }
        for (ResourceLocation id : STILL_MISSING) {
            if (blocks.stream().noneMatch(block -> BuiltInRegistries.BLOCK.getKey(block).equals(id))) {
                wrong.add(id + " is listed but in neither tag");
            }
        }
        helper.assertTrue(wrong.isEmpty(), String.join("; ", wrong));
        helper.succeed();
    }
}
