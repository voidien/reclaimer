package com.voidreclaimer.registry;

import com.mojang.serialization.MapCodec;
import java.util.Set;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.parameters.LootContextParam;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.level.storage.loot.predicates.LootItemCondition;
import net.minecraft.world.level.storage.loot.predicates.LootItemConditionType;

/**
 * The loot condition {@code void_reclaimer:keeps_unread}: true when the block entity being broken keeps any stack it can't read
 * ({@link KeepsUnread#keepsAny}), false with no block entity. A keeping block's own item is the only thing that carries such stacks (L134),
 * so its loot drops the item when the block survives the explosion or keeps any: {@code survives_explosion} or this. Blown up with one, the
 * block's item comes whole, whatever the explosion's chance; with none, the chance stands.
 */
public final class KeepsUnreadCondition implements LootItemCondition {
    private static final KeepsUnreadCondition INSTANCE = new KeepsUnreadCondition();
    public static final MapCodec<KeepsUnreadCondition> CODEC = MapCodec.unit(INSTANCE);

    private KeepsUnreadCondition() {
    }

    @Override
    public LootItemConditionType getType() {
        return ModLootConditions.KEEPS_UNREAD.get();
    }

    @Override
    public Set<LootContextParam<?>> getReferencedContextParams() {
        return Set.of(LootContextParams.BLOCK_ENTITY);
    }

    @Override
    public boolean test(LootContext context) {
        return KeepsUnread.keepsAny(context.getParamOrNull(LootContextParams.BLOCK_ENTITY));
    }

    /** For a loot table's datagen. */
    public static LootItemCondition.Builder keepsUnread() {
        return () -> INSTANCE;
    }
}
