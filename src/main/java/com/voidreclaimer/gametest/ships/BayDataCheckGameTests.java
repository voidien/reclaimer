package com.voidreclaimer.gametest.ships;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.debug.BayDataCheck;
import com.voidreclaimer.station.BayCopy;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.SignBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * {@code debug bay datacheck} on a copy made by hand (no vessel or bay is needed: it reads only the copy and the registries): a sign's
 * kept text loads, data for stone (no block entity) and for a gone mod's block are told apart, and a chest whose kept data holds items is
 * named.
 */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class BayDataCheckGameTests {
    private BayDataCheckGameTests() {}

    @GameTest(template = "empty")
    public static void aCopysKeptDataIsReadLoadedAndItsItemsNamed(GameTestHelper helper) {
        var registries = helper.getLevel().registryAccess();
        BlockPos signAt = new BlockPos(0, 0, 0);
        BlockState sign = Blocks.OAK_SIGN.defaultBlockState();
        CompoundTag signData = new SignBlockEntity(signAt, sign).saveWithoutMetadata(registries);
        CompoundTag chestData = new CompoundTag();
        ListTag items = new ListTag();
        CompoundTag diamond = (CompoundTag) new ItemStack(Items.DIAMOND).save(registries);
        diamond.putByte("Slot", (byte) 0);
        items.add(diamond);
        chestData.put("Items", items);
        CompoundTag stray = new CompoundTag();
        stray.putInt("odd", 1);
        CompoundTag gone = new CompoundTag();
        gone.putString("Name", "a_gone_mod:engine");
        long[] places = {signAt.asLong(), new BlockPos(1, 0, 0).asLong(), new BlockPos(2, 0, 0).asLong(), new BlockPos(3, 0, 0).asLong(),
                new BlockPos(4, 0, 0).asLong()};
        List<CompoundTag> palette = List.of(NbtUtils.writeBlockState(sign), NbtUtils.writeBlockState(Blocks.CHEST.defaultBlockState()),
                NbtUtils.writeBlockState(Blocks.STONE.defaultBlockState()), gone);
        // The sign, the chest, stone with data, the gone block with data, and stone with none.
        BayCopy copy = new BayCopy(places, new int[] {0, 1, 2, 3, 2}, palette, 0L, false,
                Map.of(places[0], signData, places[1], chestData, places[2], stray, places[3], stray.copy()));
        BayDataCheck.Check check = BayDataCheck.check(helper.getLevel(), copy);
        String seen = check.copied() + " " + check.kept() + " " + check.loads() + " " + check.wontLoad().size() + " " + check.gone() + " "
                + check.noEntity() + " " + check.items();
        helper.assertTrue(seen.equals("5 4 2 0 1 1 [1, 0, 0 (minecraft:chest)]"),
                "the check (copied, kept, loads, would not, gone, no entity, items) reads " + seen);
        helper.assertTrue(check.byBlock().equals(Map.of("minecraft:oak_sign", 1, "minecraft:chest", 1, "minecraft:stone", 1, "a_gone_mod:engine", 1)),
                "counted by block: " + check.byBlock());
        helper.assertTrue(BayDataCheck.lines("deck", check).get(2).contains("1 hold items, which a copy must never keep: 1, 0, 0 (minecraft:chest)"),
                "the readout: " + BayDataCheck.lines("deck", check));
        helper.succeed();
    }
}
