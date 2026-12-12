package com.voidreclaimer.gametest.ships;

import com.voidreclaimer.gametest.HeldDecks;
import com.voidreclaimer.gametest.TestAreas;
import com.voidreclaimer.link.RelayBlockEntity;
import com.voidreclaimer.link.Relays;
import com.voidreclaimer.registry.ModAttachments;
import com.voidreclaimer.registry.ModBlocks;
import com.voidreclaimer.ship.Ships;
import com.voidreclaimer.space.ModDimensions;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import org.joml.Quaterniond;

/**
 * salvage-keeps-kept: a Relay and an Uplink Seat drop their ion shields as they go ({@code IonShields.dropAsItGoes}), so a ship taking one
 * aboard must not count as it going. Sable empties a {@link net.minecraft.world.Clearable} block before it copies it into a ship, so a
 * shielded Relay on a deck that is assembled drops nothing where it stood, and its copy aboard keeps its fitted shield and the one it kept.
 */
@GameTestHolder(AeronauticsGameTests.NAMESPACE)
@PrefixGameTestTemplate(false)
public final class ShieldAboardGameTests {
    private ShieldAboardGameTests() {}

    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aShieldedRelayAssembledIntoAShipDropsNothingAndStaysShielded(GameTestHelper helper) {
        ServerLevel space = helper.getLevel().getServer().getLevel(ModDimensions.DEEP_SPACE);
        BlockPos pos = new BlockPos(931_000, 230, 3_000);
        TestAreas.inEntityTickingArea(helper, space, pos, 2, () -> {
            space.getEntitiesOfClass(ItemEntity.class, new AABB(pos).inflate(12)).forEach(ItemEntity::discard);
            HeldDecks.Deck deck = HeldDecks.build(space, pos, 2, new Quaterniond(), (level, top) -> {
                level.setBlock(top, ModBlocks.RELAY.get().defaultBlockState(), 3);
                BlockEntity be = level.getBlockEntity(top);
                CompoundTag tag = new CompoundTag();
                tag.put("ion_shield", new ItemStack(Items.DIAMOND).save(level.registryAccess()));
                ListTag kept = new ListTag();
                kept.add(new ItemStack(Items.EMERALD).save(level.registryAccess()));
                tag.put("kept_ion_shields", kept);
                be.loadCustomOnly(tag, level.registryAccess());
            });
            try {
                List<ItemEntity> dropped = space.getEntitiesOfClass(ItemEntity.class, new AABB(pos).inflate(12));
                helper.assertTrue(dropped.isEmpty(), "assembling the deck dropped " + dropped.stream().map(item -> item.getItem().toString()).toList());
                List<RelayBlockEntity> aboard = Ships.entitiesOf(space, deck.ship()).stream()
                        .filter(RelayBlockEntity.class::isInstance).map(RelayBlockEntity.class::cast).toList();
                helper.assertTrue(aboard.size() == 1, "relays aboard: " + aboard.size());
                RelayBlockEntity relay = aboard.get(0);
                helper.assertTrue(relay.ionShield().is(Items.DIAMOND) && relay.keptIonShields().size() == 1,
                        "the relay aboard holds " + relay.ionShield() + " and keeps " + relay.keptIonShields());
            } finally {
                for (BlockEntity entity : Ships.entitiesOf(space, deck.ship())) {
                    if (entity instanceof RelayBlockEntity relay) {
                        space.setData(ModAttachments.RELAYS, Relays.of(space).without(relay.id()));
                        ((net.minecraft.world.Clearable) relay).clearContent();
                    }
                }
                deck.remove(space);
            }
            helper.succeed();
        });
    }
}
