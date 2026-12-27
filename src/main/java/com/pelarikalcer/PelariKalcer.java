package com.pelarikalcer;

import com.pelarikalcer.entity.Runner;
import com.pelarikalcer.registry.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.CreativeModeTabs;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent;

/**
 * Pelari Kalcer: one trendy runner who jogs through the world with his towel and his song, and challenges anyone
 * who talks to him to a race. The loser's butt grows; the winner earns the Kalcer Medal.
 */
@Mod(PelariKalcer.MODID)
public class PelariKalcer {
    public static final String MODID = "pelarikalcer";
    public static final org.slf4j.Logger LOGGER = com.mojang.logging.LogUtils.getLogger();

    public PelariKalcer(IEventBus modBus, ModContainer container) {
        ModSounds.SOUNDS.register(modBus);
        ModEntities.ENTITIES.register(modBus);
        ModItems.ITEMS.register(modBus);
        ModAttachments.TYPES.register(modBus);
        container.registerConfig(ModConfig.Type.SERVER, Config.SPEC);
        modBus.addListener(PelariKalcer::attributes);
        modBus.addListener(PelariKalcer::tabs);
    }

    private static void attributes(EntityAttributeCreationEvent event) {
        event.put(ModEntities.RUNNER.get(), Runner.createAttributes().build());
    }

    private static void tabs(BuildCreativeModeTabContentsEvent event) {
        if (event.getTabKey() == CreativeModeTabs.SPAWN_EGGS) event.accept(ModItems.SPAWN_EGG.get());
        if (event.getTabKey() == CreativeModeTabs.TOOLS_AND_UTILITIES) event.accept(ModItems.MEDAL.get());
    }

    public static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(MODID, path);
    }
}
