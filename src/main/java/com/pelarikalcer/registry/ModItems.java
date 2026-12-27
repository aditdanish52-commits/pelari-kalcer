package com.pelarikalcer.registry;

import com.pelarikalcer.PelariKalcer;
import com.pelarikalcer.item.KalcerMedal;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;
import net.neoforged.neoforge.common.DeferredSpawnEggItem;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModItems {
    private ModItems() {}

    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(PelariKalcer.MODID);

    public static final DeferredItem<KalcerMedal> MEDAL = ITEMS.register("kalcer_medal",
            () -> new KalcerMedal(new Item.Properties().stacksTo(1).rarity(Rarity.RARE)));
    public static final DeferredItem<DeferredSpawnEggItem> SPAWN_EGG = ITEMS.register("pelari_kalcer_spawn_egg",
            () -> new DeferredSpawnEggItem(ModEntities.RUNNER, 0x5B3A29, 0x1F5FD6, new Item.Properties()));
}
