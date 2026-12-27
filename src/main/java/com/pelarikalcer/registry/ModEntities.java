package com.pelarikalcer.registry;

import com.pelarikalcer.PelariKalcer;
import com.pelarikalcer.entity.Runner;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModEntities {
    private ModEntities() {}

    public static final DeferredRegister<EntityType<?>> ENTITIES = DeferredRegister.create(Registries.ENTITY_TYPE, PelariKalcer.MODID);

    public static final DeferredHolder<EntityType<?>, EntityType<Runner>> RUNNER = ENTITIES.register("pelari_kalcer",
            () -> EntityType.Builder.of(Runner::new, MobCategory.CREATURE).sized(0.6F, 1.8F).eyeHeight(1.62F)
                    .clientTrackingRange(10).build("pelari_kalcer"));
}
